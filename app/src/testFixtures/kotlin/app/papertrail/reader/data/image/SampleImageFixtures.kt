package app.papertrail.reader.data.image

import android.content.Context
import app.papertrail.reader.data.local.AppDatabase
import app.papertrail.reader.data.local.ImageCacheEntity
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Bundled image fixtures pre-loaded into the [ReaderImageStore] cache so debug sample
 * articles render images without any network request.
 *
 * Seeding writes directly to the locations the store reads from — files in
 * `noBackupFilesDir/images` (directory name mirroring `AppContainer`) and metadata in the
 * Room `image_cache` table — because the store's public API intentionally exposes only
 * download-and-cache. Two values must stay in sync with production code:
 * - the SHA-256 URL hash algorithm (mirrors `ReaderImageStore`);
 * - the `images` directory name (mirrors `AppContainer`).
 * `SampleImageFixturesTest` verifies the cache-hit path end to end.
 */
object SampleImageFixtures {

  data class SampleImage(
    val url: String,
    val resourcePath: String,
    val mimeType: String,
    val fileExtension: String,
  )

  /** Real ratio 2:1; the sample article declares 1:1 to demonstrate repagination (ADR-0024). */
  val wideImage = SampleImage(
    url = "https://example.invalid/images/wide.png",
    resourcePath = "images/wide.png",
    mimeType = "image/png",
    fileExtension = "png",
  )

  /** Real ratio 1:2; the sample article declares no dimensions (16:9 placeholder). */
  val tallImage = SampleImage(
    url = "https://example.invalid/images/tall.png",
    resourcePath = "images/tall.png",
    mimeType = "image/png",
    fileExtension = "png",
  )

  val images = listOf(wideImage, tallImage)

  /** Sample article whose HTML references these images. */
  const val SAMPLE_ARTICLE_ID = "sample-inbox-images"

  /** Copies every fixture into the image cache. Idempotent; safe to call on each seed. */
  suspend fun seed(context: Context) = withContext(Dispatchers.IO) {
    val appContext = context.applicationContext
    val imagesDir = File(appContext.noBackupFilesDir, "images").apply { mkdirs() }
    val dao = AppDatabase.getInstance(
      appContext,
      allowDestructiveMigration = true,
    ).imageCacheDao()
    images.forEach { image ->
      val bytes = readResource(image.resourcePath)
      val hash = sha256(image.url)
      val file = File(imagesDir, "$hash.${image.fileExtension}")
      file.writeBytes(bytes)
      dao.upsert(
        ImageCacheEntity(
          urlHash = hash,
          url = image.url,
          filePath = file.absolutePath,
          mimeType = image.mimeType,
          sizeBytes = bytes.size.toLong(),
          lastAccessedEpoch = System.currentTimeMillis(),
          articleIdsJson = "[\"$SAMPLE_ARTICLE_ID\"]",
        ),
      )
    }
  }

  private fun readResource(path: String): ByteArray {
    val stream = checkNotNull(
      SampleImageFixtures::class.java.classLoader?.getResourceAsStream(path),
    ) { "Missing fixture resource: $path" }
    return stream.use { it.readBytes() }
  }

  /** Must stay identical to the hashing inside [ReaderImageStore]. */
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

  private const val HEX_DIGITS = "0123456789abcdef"
}
