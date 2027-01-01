package app.papertrail.reader.ui.reader

import androidx.compose.ui.text.AnnotatedString

/** Article content shared by Reader View and the future settings preview. */
data class ReaderBlock(
  val kind: ReaderBlockKind,
  val text: AnnotatedString,
  val depth: Int = 0,
  /** Text right-aligned on the block's last line (e.g. reading time next to the author). */
  val trailing: String? = null,
  /** Image data when [kind] is [ReaderBlockKind.IMAGE]; null for text blocks. */
  val image: ReaderImage? = null,
)

/** An image extracted from article HTML (ADR-0021, ADR-0024). */
data class ReaderImage(
  /** HTTPS URL of the image; non-HTTPS URLs are rejected during parsing (ADR-0023). */
  val url: String,
  /** Alt text from the HTML `alt` attribute; may be empty. */
  val alt: String = "",
  /** Declared width in pixels from HTML; null when absent. */
  val widthPx: Int? = null,
  /** Declared height in pixels from HTML; null when absent. */
  val heightPx: Int? = null,
) {
  /** Aspect ratio (width / height) for placeholder sizing; defaults to 16:9 (ADR-0021). */
  val aspectRatio: Float
    get() {
      val w = widthPx
      val h = heightPx
      return if (w != null && h != null && w > 0 && h > 0) {
        w.toFloat() / h.toFloat()
      } else {
        DEFAULT_ASPECT_RATIO
      }
    }

  /** True when the HTML declared usable width and height attributes. */
  val hasDeclaredSize: Boolean
    get() = widthPx?.takeIf { it > 0 } != null && heightPx?.takeIf { it > 0 } != null

  private companion object {
    const val DEFAULT_ASPECT_RATIO = 16f / 9f
  }
}

enum class ReaderBlockKind {
  /** Article title built from metadata, not from the HTML body. */
  TITLE,

  /** Author line built from metadata, shown below [TITLE]. */
  AUTHOR,
  HEADING_1,
  HEADING_2,
  HEADING_3,
  HEADING_4,
  HEADING_5,
  HEADING_6,
  PARAGRAPH,
  BLOCK_QUOTE,
  CODE,
  LIST_ITEM,

  /** An image block; [ReaderBlock.image] carries the URL and dimensions (ADR-0021). */
  IMAGE,
}
