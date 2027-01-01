package app.papertrail.reader.data.image

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ImageValidatorTest {

  // --- Magic byte detection ---

  @Test
  fun detectsPngFromMagicBytes() {
    val png = byteArrayOf(
      0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
      0, 0, 0, 0, // rest of header + padding
    )
    assertEquals("image/png", ImageValidator.detectMimeTypeFromMagicBytes(png))
  }

  @Test
  fun detectsJpegFromMagicBytes() {
    val jpeg = byteArrayOf(
      0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
      0, 0, 0, 0, 0, 0, 0, 0,
    )
    assertEquals("image/jpeg", ImageValidator.detectMimeTypeFromMagicBytes(jpeg))
  }

  @Test
  fun detectsGifFromMagicBytes() {
    val gif = "GIF89a".toByteArray() + ByteArray(20)
    assertEquals("image/gif", ImageValidator.detectMimeTypeFromMagicBytes(gif))
  }

  @Test
  fun detectsWebpFromMagicBytes() {
    val webp = byteArrayOf(
      0x52, 0x49, 0x46, 0x46, // RIFF
      0, 0, 0, 0, // size placeholder
      0x57, 0x45, 0x42, 0x50, // WEBP
    )
    assertEquals("image/webp", ImageValidator.detectMimeTypeFromMagicBytes(webp))
  }

  @Test
  fun detectsSvgFromXmlDeclaration() {
    val svg = """<?xml version="1.0"?><svg xmlns="http://www.w3.org/2000/svg"></svg>"""
      .toByteArray()
    assertEquals("image/svg+xml", ImageValidator.detectMimeTypeFromMagicBytes(svg))
  }

  @Test
  fun detectsSvgFromBareSvgTag() {
    val svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>".toByteArray()
    assertEquals("image/svg+xml", ImageValidator.detectMimeTypeFromMagicBytes(svg))
  }

  @Test
  fun detectsSvgWithUtf8Bom() {
    val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    val svg = bom + "<svg></svg>".toByteArray()
    assertEquals("image/svg+xml", ImageValidator.detectMimeTypeFromMagicBytes(svg))
  }

  @Test
  fun rejectsUnknownMagicBytes() {
    val random = byteArrayOf(0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B)
    assertNull(ImageValidator.detectMimeTypeFromMagicBytes(random))
  }

  @Test
  fun rejectsTooShortInput() {
    assertNull(ImageValidator.detectMimeTypeFromMagicBytes(byteArrayOf(0x89.toByte(), 0x50)))
  }

  @Test
  fun rejectsHtmlDisguisedAsImage() {
    val html = "<html><body>not an image</body></html>".toByteArray()
      .let { it + ByteArray(20) } // pad to min length
    assertNull(ImageValidator.detectMimeTypeFromMagicBytes(html))
  }

  // --- MIME type validation (header + magic bytes must agree) ---

  @Test
  fun acceptsMatchingPngHeaderAndMagicBytes() {
    val png = byteArrayOf(
      0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
      0, 0, 0, 0,
    )
    assertEquals("image/png", ImageValidator.validateMimeType("image/png", png))
  }

  @Test
  fun acceptsContentTypeWithCharsetParameter() {
    val png = byteArrayOf(
      0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
      0, 0, 0, 0,
    )
    assertEquals(
      "image/png",
      ImageValidator.validateMimeType("image/png; charset=binary", png),
    )
  }

  @Test
  fun rejectsHeaderMagicByteMismatch() {
    // Header says PNG but bytes are JPEG
    val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0, 0, 0, 0, 0, 0, 0, 0, 0)
    assertNull(ImageValidator.validateMimeType("image/png", jpeg))
  }

  @Test
  fun rejectsNonAllowlistedHeader() {
    val png = byteArrayOf(
      0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
      0, 0, 0, 0,
    )
    assertNull(ImageValidator.validateMimeType("image/tiff", png))
    assertNull(ImageValidator.validateMimeType("text/html", png))
    assertNull(ImageValidator.validateMimeType("application/pdf", png))
  }

  @Test
  fun rejectsNullHeader() {
    val png = byteArrayOf(
      0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
      0, 0, 0, 0,
    )
    assertNull(ImageValidator.validateMimeType(null, png))
  }

  @Test
  fun rejectsHeaderWhenMagicBytesUnknown() {
    val unknown =
      byteArrayOf(0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B)
    assertNull(ImageValidator.validateMimeType("image/png", unknown))
  }

  // --- Extension mapping ---

  @Test
  fun mapsMimeTypesToExtensions() {
    assertEquals("png", ImageValidator.extensionForMimeType("image/png"))
    assertEquals("jpg", ImageValidator.extensionForMimeType("image/jpeg"))
    assertEquals("gif", ImageValidator.extensionForMimeType("image/gif"))
    assertEquals("webp", ImageValidator.extensionForMimeType("image/webp"))
    assertEquals("svg", ImageValidator.extensionForMimeType("image/svg+xml"))
  }

  // --- Dimension checks ---

  @Test
  fun svgDimensionCheckRejectsOversized() {
    val svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"99999\" height=\"99999\"></svg>"
      .toByteArray()
    assertFalse(ImageValidator.checkDimensions(svg, "image/svg+xml"))
  }

  @Test
  fun svgDimensionCheckAcceptsWithinLimits() {
    val svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\"></svg>"
      .toByteArray()
    assertTrue(ImageValidator.checkDimensions(svg, "image/svg+xml"))
  }

  @Test
  fun svgDimensionCheckRejectsUndeterminableDimensions() {
    val svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>".toByteArray()
    assertFalse(ImageValidator.checkDimensions(svg, "image/svg+xml"))
  }

  // --- Constants ---

  @Test
  fun maxSizeIs10Mb() {
    assertEquals(10 * 1024 * 1024, ImageValidator.MAX_SIZE_BYTES)
  }

  @Test
  fun maxDimensionIs4096() {
    assertEquals(4096, ImageValidator.MAX_DIMENSION_PX)
  }

  @Test
  fun allowlistContainsExpectedTypes() {
    assertTrue(ImageValidator.ALLOWED_MIME_TYPES.contains("image/png"))
    assertTrue(ImageValidator.ALLOWED_MIME_TYPES.contains("image/jpeg"))
    assertTrue(ImageValidator.ALLOWED_MIME_TYPES.contains("image/gif"))
    assertTrue(ImageValidator.ALLOWED_MIME_TYPES.contains("image/webp"))
    assertTrue(ImageValidator.ALLOWED_MIME_TYPES.contains("image/svg+xml"))
    assertEquals(5, ImageValidator.ALLOWED_MIME_TYPES.size)
  }
}
