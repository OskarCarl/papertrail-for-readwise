package app.papertrail.reader.ui.reader

import androidx.compose.ui.text.AnnotatedString

/** Text-only article content shared by Reader View and the future settings preview. */
data class ReaderBlock(val kind: ReaderBlockKind, val text: AnnotatedString, val depth: Int = 0)

enum class ReaderBlockKind {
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
}
