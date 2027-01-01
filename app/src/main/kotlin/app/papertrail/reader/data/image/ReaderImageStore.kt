package app.papertrail.reader.data.image

import app.papertrail.reader.data.local.ImageCacheDao
import app.papertrail.reader.data.local.ImageCacheEntity
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.URI
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Downloads, validates (ADR-0023), and caches reader-view images (ADR-0021).
 *
 * Storage: bytes in `filesDir/images/<sha256(url)>.<ext>`, metadata in Room `image_cache`.
 * Coil's disk cache is disabled — this store owns persistence; Coil owns pixels.
 *
 * Pre-fetch (ADR-0021 background downloading) is not implemented here; this store handles
 * on-demand loads triggered by the reader view (initial display + tap-to-retry).
 */
class ReaderImageStore(
  private val imagesDir: File,
  private val imageCacheDao: ImageCacheDao,
  private val httpClient: HttpClient = defaultHttpClient(),
) {

  /**
   * Returns the cached image file for [url], or null if not cached.
   * Updates last-accessed time for LRU tracking.
   */
  suspend fun getCached(url: String): File? = withContext(Dispatchers.IO) {
    val hash = sha256(url)
    val entity = imageCacheDao.getByUrlHash(hash) ?: return@withContext null
    val file = File(entity.filePath)
    if (!file.isFile) {
      // Orphaned metadata — clean up.
      imageCacheDao.deleteByUrlHash(hash)
      return@withContext null
    }
    imageCacheDao.markAccessed(hash, System.currentTimeMillis())
    file
  }

  /**
   * Downloads and validates an image from [url], caches it, and returns the cached file.
   * Returns null if the download or validation fails (ADR-0023).
   *
   * All ADR-0023 rules apply: HTTPS-only, max 5 redirects, 15s connect / 30s read timeout,
   * 10 MB max size, MIME header + magic bytes must match allowlist, max 4096×4096 px.
   */
  suspend fun downloadAndCache(url: String, articleId: String? = null): File? =
    withContext(Dispatchers.IO) {
      // HTTPS-only (ADR-0023)
      val uri = try {
        URI(url)
      } catch (_: Exception) {
        return@withContext null
      }
      if (!uri.scheme.equals("https", ignoreCase = true)) return@withContext null
      if (uri.host.isNullOrEmpty()) return@withContext null

      val validated = downloadValidated(url) ?: return@withContext null

      // Sanitize SVG before caching (ADR-0023 defense in depth)
      val finalBytes = if (validated.mimeType == "image/svg+xml") {
        SvgSanitizer.sanitize(validated.bytes) ?: return@withContext null
      } else {
        validated.bytes
      }

      val hash = sha256(url)
      val extension = ImageValidator.extensionForMimeType(validated.mimeType)
      val file = File(imagesDir, "$hash.$extension")

      if (!writeFileAtomically(file, finalBytes)) return@withContext null

      val existing = imageCacheDao.getByUrlHash(hash)
      val articleIds = parseArticleIds(existing?.articleIdsJson)
      if (articleId != null && articleId !in articleIds) {
        articleIds.add(articleId)
      }
      imageCacheDao.upsert(
        ImageCacheEntity(
          urlHash = hash,
          url = url,
          filePath = file.absolutePath,
          mimeType = validated.mimeType,
          sizeBytes = finalBytes.size.toLong(),
          lastAccessedEpoch = System.currentTimeMillis(),
          articleIdsJson = Json.encodeToString(articleIds),
        ),
      )
      evictLruToBudget()
      file
    }

  /** Deletes a cached image by URL. */
  suspend fun evict(url: String) = withContext(Dispatchers.IO) {
    val hash = sha256(url)
    val entity = imageCacheDao.getByUrlHash(hash) ?: return@withContext
    val file = File(entity.filePath)
    // Only drop the metadata once the file is gone — a failed delete must not strand
    // an orphan file that no metadata-driven eviction can ever reach.
    if (file.delete() || !file.exists()) {
      imageCacheDao.deleteByUrlHash(hash)
    }
  }

  /** Removes all cached images. Used during account data wipe (ADR-0025). */
  suspend fun clear() = withContext(Dispatchers.IO) {
    imageCacheDao.deleteAll()
    imagesDir.listFiles()?.forEach { it.delete() }
  }

  /**
   * Evicts least-recently-used images until the cache fits within [MAX_CACHE_BYTES]
   * (ADR-0021 LRU eviction). The just-cached image has the newest access time, so it is
   * evicted last. Starting value, tunable — ADR-0021 intends this to become a user setting.
   */
  private suspend fun evictLruToBudget() {
    sweepOrphanFiles()
    var totalBytes = imageCacheDao.totalSizeBytes()
    if (totalBytes <= MAX_CACHE_BYTES) return
    for (entity in imageCacheDao.getAllByLeastRecentlyUsed()) {
      if (totalBytes <= MAX_CACHE_BYTES) break
      val file = File(entity.filePath)
      // Keep the row when the delete fails so a later eviction retries instead of
      // stranding an orphan file with no metadata.
      if (!file.delete() && file.exists()) continue
      imageCacheDao.deleteByUrlHash(entity.urlHash)
      totalBytes -= entity.sizeBytes
    }
  }

  /**
   * Deletes cached-looking files in [imagesDir] that have no metadata row — leftovers
   * from a process death between writeFileAtomically and the upsert. Temp files
   * (".img-*.tmp") never match the name pattern, so an in-flight concurrent download
   * is never disturbed; a file swept inside the tiny write-to-upsert window self-heals
   * (getCached drops the dangling row and a retry re-downloads).
   */
  private suspend fun sweepOrphanFiles() {
    val knownHashes = imageCacheDao.getAllUrlHashes().toSet()
    imagesDir.listFiles { file ->
      file.isFile &&
        CACHED_FILE_NAME_REGEX.matches(file.name) &&
        file.nameWithoutExtension !in knownHashes
    }?.forEach { it.delete() }
  }

  /**
   * Downloads from [url] with full ADR-0023 validation.
   * Handles redirects (max 5), timeouts, size caps, MIME verification, dimension checks.
   */
  private suspend fun downloadValidated(url: String): ValidatedImage? {
    var currentUrl = url
    repeat(MAX_REDIRECTS + 1) { redirectCount ->
      val uri = try {
        URI(currentUrl)
      } catch (_: Exception) {
        return null
      }
      // Every redirect hop must be HTTPS (ADR-0023)
      if (!uri.scheme.equals("https", ignoreCase = true)) return null
      // Article-controlled URLs must not target non-public addresses (SSRF):
      // loopback, private, link-local, multicast, or IPv6 unique-local hosts.
      if (uri.host.isNullOrEmpty() || !isPublicHost(uri.host!!)) return null

      val response = try {
        httpClient.get(currentUrl) {
          header(HttpHeaders.Accept, ALLOWED_ACCEPT_HEADER)
        }
      } catch (_: Exception) {
        return null
      }

      when {
        response.status.isSuccess() -> {
          val contentType = response.headers[HttpHeaders.ContentType]

          // Size cap (ADR-0023): reject up front when the server declares an oversized
          // body, then stream with a hard byte budget so a chunked/infinite body can
          // never OOM the app before validation runs.
          val contentLength = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
          if (contentLength != null && contentLength > ImageValidator.MAX_SIZE_BYTES) {
            discardBody(response) // Body is never read — release the connection.
            return null
          }
          val bytes = try {
            response.bodyAsChannel().readCapped(ImageValidator.MAX_SIZE_BYTES)
          } catch (_: Exception) {
            return null
          }
          if (bytes == null) return null // Exceeded the size cap mid-stream

          // MIME verification: header AND magic bytes must match allowlist (ADR-0023)
          val mimeType = ImageValidator.validateMimeType(contentType, bytes) ?: return null

          // Dimension check via bounds-only decode (ADR-0023)
          if (!ImageValidator.checkDimensions(bytes, mimeType)) return null

          // Extract dimensions for the validated result
          val dimensions = if (mimeType == "image/svg+xml") {
            SvgSanitizer.extractDimensions(bytes)
          } else {
            val options = android.graphics.BitmapFactory.Options().apply {
              inJustDecodeBounds = true
            }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            if (options.outWidth > 0 && options.outHeight > 0) {
              Pair(options.outWidth, options.outHeight)
            } else {
              null
            }
          }

          return ValidatedImage(
            bytes = bytes,
            mimeType = mimeType,
            widthPx = dimensions?.first,
            heightPx = dimensions?.second,
          )
        }

        response.status == HttpStatusCode.MovedPermanently ||
          response.status == HttpStatusCode.Found ||
          response.status == HttpStatusCode.SeeOther ||
          response.status == HttpStatusCode.TemporaryRedirect ||
          response.status.value == 308 -> {
          if (redirectCount >= MAX_REDIRECTS) {
            discardBody(response) // Release the connection; the body is never read.
            return null
          }
          val location = response.headers[HttpHeaders.Location]
          if (location == null) {
            discardBody(response)
            return null
          }
          // Resolve relative redirects
          currentUrl = try {
            URI(currentUrl).resolve(location).toString()
          } catch (_: Exception) {
            discardBody(response)
            return null
          }
        }

        else -> {
          discardBody(response) // Release the connection; the body is never read.
          return null
        }
      }
    }
    return null
  }

  /**
   * Discards an unread response body so the underlying connection is released back to the
   * engine instead of leaking (the Android engine cannot reuse a connection whose body was
   * never consumed). Used on every path that returns without reading the body.
   */
  private suspend fun discardBody(response: HttpResponse) {
    response.bodyAsChannel().cancel(CancellationException("Response body discarded"))
  }

  /**
   * Reads the channel into memory, returning null (and cancelling the channel) if the
   * body exceeds [maxBytes]. Bounds memory usage regardless of Content-Length honesty.
   */
  private suspend fun ByteReadChannel.readCapped(maxBytes: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    try {
      while (true) {
        val read = readAvailable(buffer, 0, buffer.size)
        if (read == -1) break
        if (out.size() + read > maxBytes) {
          cancel(CancellationException("Image exceeds the size cap"))
          return null
        }
        out.write(buffer, 0, read)
      }
    } catch (_: Exception) {
      cancel(CancellationException("Image stream failed"))
      return null
    }
    return out.toByteArray()
  }

  /**
   * Writes [bytes] to [file] atomically (temp file + rename). Returns false on any
   * IOException (e.g. full disk) so callers can honor the null-on-failure contract
   * instead of crashing the reader.
   */
  private fun writeFileAtomically(file: File, bytes: ByteArray): Boolean {
    try {
      if (!imagesDir.isDirectory && !imagesDir.mkdirs() && !imagesDir.isDirectory) {
        throw IOException("Could not create images directory: $imagesDir")
      }
      val temporary = File.createTempFile(".img-", ".tmp", imagesDir)
      try {
        FileOutputStream(temporary).use { output ->
          output.write(bytes)
          output.fd.sync()
        }
        if (!temporary.renameTo(file)) {
          temporary.copyTo(file, overwrite = true)
          temporary.delete()
        }
      } finally {
        if (temporary.exists()) temporary.delete()
      }
      return true
    } catch (_: IOException) {
      return false
    }
  }

  /**
   * Resolves [host] and returns true only if every address is public. Blocks loopback,
   * private (RFC 1918), link-local, multicast, and IPv6 unique-local (fc00::/7) targets
   * so article-controlled image URLs cannot reach internal services (SSRF).
   *
   * Residual risk: DNS rebinding between this check and the connection is not mitigated
   * (the HTTP engine re-resolves); accepted for the reader's threat model.
   */
  private fun isPublicHost(host: String): Boolean {
    val addresses = try {
      InetAddress.getAllByName(host)
    } catch (_: Exception) {
      return false
    }
    if (addresses.isEmpty()) return false
    return addresses.all { address ->
      !address.isAnyLocalAddress &&
        !address.isLoopbackAddress &&
        !address.isLinkLocalAddress &&
        !address.isSiteLocalAddress &&
        !address.isMulticastAddress &&
        !isIpv6UniqueLocal(address)
    }
  }

  /** IPv6 unique-local addresses (fc00::/7) are not covered by isSiteLocalAddress. */
  private fun isIpv6UniqueLocal(address: InetAddress): Boolean {
    val bytes = address.address
    return bytes.size == 16 && bytes[0].toInt() and 0xfe == 0xfc
  }

  private fun parseArticleIds(json: String?): MutableSet<String> {
    if (json.isNullOrEmpty()) return mutableSetOf()
    return try {
      Json.decodeFromString<Set<String>>(json).toMutableSet()
    } catch (_: Exception) {
      mutableSetOf()
    }
  }

  private fun sha256(value: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    return buildString(digest.size * 2) {
      digest.forEach { byte ->
        val unsigned = byte.toInt() and 0xff
        append(HEX_DIGITS[unsigned ushr 4])
        append(HEX_DIGITS[unsigned and 0x0f])
      }
    }
  }

  private companion object {
    const val MAX_REDIRECTS = 5
    const val CONNECT_TIMEOUT_MS = 15_000L
    const val READ_TIMEOUT_MS = 30_000L

    /** Total image-cache budget in bytes (ADR-0021 LRU eviction; starting value, tunable). */
    const val MAX_CACHE_BYTES = 50L * 1024 * 1024
    const val HEX_DIGITS = "0123456789abcdef"

    /** Cache file names are `<sha256 hex>.<ext>`; anything else (temp files) is ignored. */
    val CACHED_FILE_NAME_REGEX = Regex("""[0-9a-f]{64}\.[a-z0-9]+""")

    const val ALLOWED_ACCEPT_HEADER =
      "image/png,image/jpeg,image/gif,image/webp,image/svg+xml"

    fun defaultHttpClient(): HttpClient = HttpClient(Android) {
      install(HttpTimeout) {
        connectTimeoutMillis = CONNECT_TIMEOUT_MS
        requestTimeoutMillis = READ_TIMEOUT_MS
        socketTimeoutMillis = READ_TIMEOUT_MS
      }
      followRedirects = false // We handle redirects manually for per-hop validation
    }
  }
}
