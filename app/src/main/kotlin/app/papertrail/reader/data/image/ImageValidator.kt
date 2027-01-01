package app.papertrail.reader.data.image

import android.graphics.BitmapFactory

/**
 * Validates downloaded image bytes against the ADR-0023 allowlist and limits.
 *
 * A download is accepted only if BOTH the Content-Type header AND the file's magic bytes
 * match an allowlisted type. The header alone is never trusted — external hosts are
 * untrusted and can lie or be misconfigured.
 */
object ImageValidator {

  /** Maximum download size per image (ADR-0023). */
  const val MAX_SIZE_BYTES = 10 * 1024 * 1024 // 10 MB

  /** Maximum image dimension, checked via bounds-only decode before full decode (ADR-0023). */
  const val MAX_DIMENSION_PX = 4096

  /** Allowed MIME types (ADR-0023). */
  val ALLOWED_MIME_TYPES = setOf(
    "image/png",
    "image/jpeg",
    "image/gif",
    "image/webp",
    "image/svg+xml",
  )

  /** Maps a validated MIME type to a file extension for cache storage. */
  fun extensionForMimeType(mimeType: String): String = when (mimeType) {
    "image/png" -> "png"
    "image/jpeg" -> "jpg"
    "image/gif" -> "gif"
    "image/webp" -> "webp"
    "image/svg+xml" -> "svg"
    else -> throw IllegalArgumentException("Unsupported MIME type: $mimeType")
  }

  /**
   * Detects the image type from magic bytes. Returns the MIME type if the bytes match an
   * allowlisted format, or null if the format is unknown or not allowlisted.
   */
  fun detectMimeTypeFromMagicBytes(bytes: ByteArray): String? {
    if (bytes.size < 12) return null
    return when {
      // PNG: 89 50 4E 47 0D 0A 1A 0A
      bytes.size >= 8 &&
        bytes[0] == 0x89.toByte() &&
        bytes[1] == 0x50.toByte() &&
        bytes[2] == 0x4E.toByte() &&
        bytes[3] == 0x47.toByte() -> "image/png"

      // JPEG: FF D8 FF
      bytes[0] == 0xFF.toByte() &&
        bytes[1] == 0xD8.toByte() &&
        bytes[2] == 0xFF.toByte() -> "image/jpeg"

      // GIF: 47 49 46 38 (GIF8)
      bytes[0] == 0x47.toByte() &&
        bytes[1] == 0x49.toByte() &&
        bytes[2] == 0x46.toByte() &&
        bytes[3] == 0x38.toByte() -> "image/gif"

      // WebP: RIFF....WEBP
      bytes[0] == 0x52.toByte() &&
        bytes[1] == 0x49.toByte() &&
        bytes[2] == 0x46.toByte() &&
        bytes[3] == 0x46.toByte() &&
        bytes[8] == 0x57.toByte() &&
        bytes[9] == 0x45.toByte() &&
        bytes[10] == 0x42.toByte() &&
        bytes[11] == 0x50.toByte() -> "image/webp"

      // SVG: starts with <?xml or <svg (after optional whitespace/BOM)
      detectSvg(bytes) -> "image/svg+xml"

      else -> null
    }
  }

  private fun detectSvg(bytes: ByteArray): Boolean {
    // Skip UTF-8 BOM if present
    var offset = 0
    if (bytes.size >= 3 &&
      bytes[0] == 0xEF.toByte() &&
      bytes[1] == 0xBB.toByte() &&
      bytes[2] == 0xBF.toByte()
    ) {
      offset = 3
    }
    // Skip leading whitespace
    while (offset < bytes.size &&
      (
        bytes[offset] == ' '.code.toByte() ||
          bytes[offset] == '\t'.code.toByte() ||
          bytes[offset] == '\n'.code.toByte() ||
          bytes[offset] == '\r'.code.toByte()
        )
    ) {
      offset++
    }
    if (offset >= bytes.size) return false
    // Check for <?xml or <svg
    val remaining = bytes.copyOfRange(offset, minOf(offset + 256, bytes.size))
    val text = String(remaining, Charsets.UTF_8).trimStart()
    return text.startsWith("<?xml") || text.startsWith("<svg")
  }

  /**
   * Validates that the Content-Type header and magic bytes agree on an allowlisted type.
   * Returns the validated MIME type, or null if validation fails.
   */
  fun validateMimeType(contentTypeHeader: String?, bytes: ByteArray): String? {
    // Normalize the header: strip parameters like "; charset=utf-8"
    val headerMime = contentTypeHeader
      ?.substringBefore(';')
      ?.trim()
      ?.lowercase()
      ?: return null

    if (headerMime !in ALLOWED_MIME_TYPES) return null

    val magicMime = detectMimeTypeFromMagicBytes(bytes) ?: return null

    // Header and magic bytes must agree
    if (headerMime != magicMime) return null

    return headerMime
  }

  /**
   * Checks image dimensions via bounds-only decode (no pixel allocation).
   * Returns true if dimensions are within limits, false if they exceed them.
   * SVG has no bounds-only bitmap decode, so its declared dimensions (width/height
   * attributes, falling back to viewBox) are checked before any render (ADR-0023);
   * an SVG whose dimensions cannot be determined is rejected.
   */
  fun checkDimensions(bytes: ByteArray, mimeType: String): Boolean {
    if (mimeType == "image/svg+xml") {
      val dimensions = SvgSanitizer.extractDimensions(bytes) ?: return false
      return dimensions.first <= MAX_DIMENSION_PX && dimensions.second <= MAX_DIMENSION_PX
    }
    val options = BitmapFactory.Options().apply {
      inJustDecodeBounds = true
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    val width = options.outWidth
    val height = options.outHeight
    if (width <= 0 || height <= 0) return false
    return width <= MAX_DIMENSION_PX && height <= MAX_DIMENSION_PX
  }
}

/** Result of a validated image download. */
data class ValidatedImage(
  val bytes: ByteArray,
  val mimeType: String,
  val widthPx: Int?,
  val heightPx: Int?,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is ValidatedImage) return false
    return mimeType == other.mimeType &&
      widthPx == other.widthPx &&
      heightPx == other.heightPx &&
      bytes.contentEquals(other.bytes)
  }

  override fun hashCode(): Int {
    var result = bytes.contentHashCode()
    result = 31 * result + mimeType.hashCode()
    result = 31 * result + (widthPx ?: 0)
    result = 31 * result + (heightPx ?: 0)
    return result
  }
}
