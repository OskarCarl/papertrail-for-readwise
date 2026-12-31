package app.papertrail.reader.ui.reader

import androidx.compose.ui.text.AnnotatedString

internal data class ReaderTextLine(val start: Int, val end: Int, val heightPx: Int)

internal data class MeasuredReaderBlock(
  val block: ReaderBlock,
  val lines: List<ReaderTextLine>,
  val topChromePx: Int,
  val bottomChromePx: Int,
)

internal data class ReaderPageBlock(
  val block: ReaderBlock,
  val text: AnnotatedString,
  val showTopChrome: Boolean,
  val showBottomChrome: Boolean,
  val heightPx: Int,
)

/** Paginates measured lines without losing or duplicating article text. */
internal fun paginateReaderBlocks(
  blocks: List<MeasuredReaderBlock>,
  viewportHeightPx: Int,
): List<List<ReaderPageBlock>> {
  if (viewportHeightPx <= 0) return emptyList()

  val pages = mutableListOf<List<ReaderPageBlock>>()
  var page = mutableListOf<ReaderPageBlock>()
  var usedHeight = 0

  fun finishPage() {
    if (page.isNotEmpty()) {
      pages += page
      page = mutableListOf()
      usedHeight = 0
    }
  }

  blocks.forEachIndexed { index, measured ->
    if (measured.lines.isEmpty()) return@forEachIndexed

    if (measured.block.kind in HEADING_KINDS && page.isNotEmpty()) {
      val headingHeight = measured.topChromePx + measured.lines.sumOf { it.heightPx }
      if (headingHeight <= viewportHeightPx) {
        var nextIndex = index + 1
        while (nextIndex < blocks.size && blocks[nextIndex].lines.isEmpty()) nextIndex++
        val next = blocks.getOrNull(nextIndex)
        val nextHeight = next?.let { it.topChromePx + it.lines.first().heightPx } ?: 0
        val headingBottomChrome = if (
          usedHeight + headingHeight + measured.bottomChromePx <= viewportHeightPx
        ) {
          measured.bottomChromePx
        } else {
          0
        }
        if (usedHeight + headingHeight + headingBottomChrome + nextHeight > viewportHeightPx) {
          // Keep the heading intact and reserve room for the first following line when possible.
          finishPage()
        }
      }
    }

    var lineIndex = 0
    var continuation = false

    while (lineIndex < measured.lines.size) {
      var topChrome = if (continuation) 0 else measured.topChromePx
      var showTopChrome = !continuation
      if (page.isNotEmpty() &&
        usedHeight + topChrome + measured.lines[lineIndex].heightPx > viewportHeightPx
      ) {
        finishPage()
      }
      if (page.isEmpty() &&
        topChrome + measured.lines[lineIndex].heightPx > viewportHeightPx &&
        topChrome > 0
      ) {
        // Exceptionally small viewports may not fit decorative spacing. Text takes priority.
        topChrome = 0
        showTopChrome = false
      }

      val availableForText = (viewportHeightPx - usedHeight - topChrome).coerceAtLeast(0)
      var endLine = lineIndex
      var textHeight = 0
      while (endLine < measured.lines.size &&
        textHeight + measured.lines[endLine].heightPx <= availableForText
      ) {
        textHeight += measured.lines[endLine].heightPx
        endLine++
      }
      if (endLine == lineIndex) {
        // A single line taller than the viewport still gets a page; Compose will clip only that
        // unavoidably oversized line rather than dropping the article's remaining content.
        endLine = lineIndex + 1
        textHeight = measured.lines[lineIndex].heightPx
      }

      val isLastSegment = endLine == measured.lines.size
      val desiredBottomChrome = if (isLastSegment) measured.bottomChromePx else 0
      val bottomChrome = if (
        usedHeight + topChrome + textHeight + desiredBottomChrome <= viewportHeightPx
      ) {
        desiredBottomChrome
      } else {
        0
      }
      val showBottomChrome = isLastSegment && bottomChrome == measured.bottomChromePx
      val start = measured.lines[lineIndex].start
      val end = measured.lines[endLine - 1].end
      page += ReaderPageBlock(
        block = measured.block,
        text = measured.block.text.subSequence(start, end),
        showTopChrome = showTopChrome,
        showBottomChrome = showBottomChrome,
        heightPx = topChrome + textHeight + bottomChrome,
      )
      usedHeight += topChrome + textHeight + bottomChrome
      lineIndex = endLine
      continuation = true
      if (!isLastSegment) finishPage()
    }
  }
  finishPage()
  return pages
}
