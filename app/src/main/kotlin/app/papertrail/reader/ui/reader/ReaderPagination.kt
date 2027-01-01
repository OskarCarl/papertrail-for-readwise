package app.papertrail.reader.ui.reader

import androidx.compose.ui.text.AnnotatedString

internal data class ReaderTextLine(val start: Int, val end: Int, val heightPx: Int)

internal data class MeasuredReaderBlock(
  val block: ReaderBlock,
  val lines: List<ReaderTextLine>,
  val topChromePx: Int,
  val bottomChromePx: Int,
  /** Set during measurement: [block.trailing] did not fit after the text and needs an extra line. */
  val trailingOnOwnLine: Boolean = false,
  /**
   * Re-wraps the block text from [offset] (a line start) leaving `insetPx` free at the end of each
   * line. Null when the block can't be narrowed. Returned offsets are absolute.
   */
  val layoutFrom: ((offset: Int, insetPx: Int) -> List<ReaderTextLine>)? = null,
  /**
   * Display width computed during measurement for IMAGE blocks (page-fit and upscale caps,
   * ADR-0024). Null for text blocks; rendering falls back to the full text width when null.
   */
  val imageWidthPx: Int? = null,
)

internal data class ReaderPageBlock(
  val block: ReaderBlock,
  val text: AnnotatedString,
  val showTopChrome: Boolean,
  val showBottomChrome: Boolean,
  val heightPx: Int,
  /** Space kept free at the end of every line so text flows around floating controls. */
  val endInsetPx: Int = 0,
  /** Whether the block's trailing text was measured as needing its own line. */
  val trailingOnOwnLine: Boolean = false,
  /** Measured display width for IMAGE blocks; null falls back to the full text width. */
  val imageWidthPx: Int? = null,
)

/**
 * Vertical band `[startPx, endPx)` of a page in which lines are wrapped [insetPx] narrower, so text
 * flows around floating controls (the page-turn buttons) instead of running underneath them.
 */
internal data class ReaderTextZone(val startPx: Int, val endPx: Int, val insetPx: Int)

/** Lines of [measured] shown on a page, all wrapped with the same [insetPx]. */
private class PageSegment(
  val measured: MeasuredReaderBlock,
  val lines: List<ReaderTextLine>,
  val insetPx: Int,
)

private fun MeasuredReaderBlock.isBlankLine(line: ReaderTextLine): Boolean =
  block.kind != ReaderBlockKind.IMAGE &&
    block.trailing == null &&
    block.text.text.substring(line.start, line.end).isBlank()

/**
 * Paginates measured lines without losing article text. The last [overlapLines] lines of each page
 * are repeated at the top of the next one (capped to half the viewport); blank lines at the
 * start of a page are dropped. Lines inside [zone] are re-wrapped narrower.
 */
internal fun paginateReaderBlocks(
  blocks: List<MeasuredReaderBlock>,
  viewportHeightPx: Int,
  overlapLines: Int = 0,
  zone: ReaderTextZone? = null,
): List<List<ReaderPageBlock>> {
  if (viewportHeightPx <= 0) return emptyList()

  val pages = mutableListOf<List<ReaderPageBlock>>()
  var page = mutableListOf<ReaderPageBlock>()
  var segments = mutableListOf<PageSegment>()
  var usedHeight = 0
  // False while the page only holds overlap lines from the previous page.
  var hasNew = false

  fun insetAt(measured: MeasuredReaderBlock, y: Int, height: Int): Int = when {
    zone == null || measured.layoutFrom == null || measured.block.trailing != null -> 0
    y < zone.endPx && y + height > zone.startPx -> zone.insetPx
    else -> 0
  }

  fun overlapSeed(): List<PageSegment> {
    val seed = ArrayDeque<PageSegment>()
    var remaining = overlapLines
    var height = 0
    val maxHeight = viewportHeightPx / 2
    walk@ for (segment in segments.asReversed()) {
      // Skip blocks with trailing text (e.g. the author row) and image blocks;
      // continue collecting from earlier ones.
      if (segment.measured.block.trailing != null) continue
      if (segment.measured.block.kind == ReaderBlockKind.IMAGE) continue
      var from = segment.lines.size
      while (from > 0 && remaining > 0) {
        val lineHeight = segment.lines[from - 1].heightPx
        if (height + lineHeight > maxHeight) break@walk
        height += lineHeight
        remaining--
        from--
      }
      if (from < segment.lines.size) {
        seed.addFirst(
          PageSegment(
            segment.measured,
            segment.lines.subList(from, segment.lines.size),
            segment.insetPx,
          ),
        )
      }
      if (remaining == 0) break
    }
    while (seed.isNotEmpty()) {
      val head = seed.first()
      val start = head.lines.indexOfFirst { !head.measured.isBlankLine(it) }
      seed.removeFirst()
      if (start >= 0) {
        seed.addFirst(
          PageSegment(head.measured, head.lines.subList(start, head.lines.size), head.insetPx),
        )
        break
      }
    }
    return seed
  }

  fun finishPage(carryOverlap: Boolean = true) {
    if (!hasNew) return
    pages += page
    val seed = if (carryOverlap && overlapLines > 0) overlapSeed() else emptyList()
    page = mutableListOf()
    segments = mutableListOf()
    usedHeight = 0
    hasNew = false
    for (segment in seed) {
      val height = segment.lines.sumOf { it.heightPx }
      page += ReaderPageBlock(
        block = segment.measured.block,
        text = segment.measured.block.text.subSequence(
          segment.lines.first().start,
          segment.lines.last().end,
        ),
        showTopChrome = false,
        showBottomChrome = false,
        heightPx = height,
        endInsetPx = segment.insetPx,
        trailingOnOwnLine = segment.measured.trailingOnOwnLine,
        imageWidthPx = segment.measured.imageWidthPx,
      )
      segments += segment
      usedHeight += height
    }
  }

  blocks.forEachIndexed { index, measured ->
    if (measured.lines.isEmpty()) return@forEachIndexed

    if (measured.block.kind in HEADING_KINDS && hasNew) {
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
          // The heading starts a fresh section, so no overlap lines are carried over.
          finishPage(carryOverlap = false)
        }
      }
    }

    // Lines still to place; re-wrapped whenever the line crosses into or out of the zone.
    var lines = measured.lines
    var currentInset = 0
    var lineIndex = 0
    var continuation = false

    while (lineIndex < lines.size) {
      var topChrome = if (continuation) 0 else measured.topChromePx
      var showTopChrome = !continuation
      while (page.isNotEmpty() &&
        usedHeight + topChrome + lines[lineIndex].heightPx > viewportHeightPx
      ) {
        if (hasNew) {
          finishPage()
        } else {
          // Overlap lines leave no room for new text; drop them.
          page.clear()
          segments.clear()
          usedHeight = 0
        }
      }
      if (page.isEmpty()) {
        while (lineIndex < lines.size && measured.isBlankLine(lines[lineIndex])) lineIndex++
        if (lineIndex == lines.size) break
      }
      if (page.isEmpty() &&
        topChrome + lines[lineIndex].heightPx > viewportHeightPx &&
        topChrome > 0
      ) {
        // Exceptionally small viewports may not fit decorative spacing. Text takes priority.
        topChrome = 0
        showTopChrome = false
      }

      val wantedInset = insetAt(measured, usedHeight + topChrome, lines[lineIndex].heightPx)
      if (wantedInset != currentInset) {
        val rewrapped = measured.layoutFrom?.invoke(lines[lineIndex].start, wantedInset)
        if (!rewrapped.isNullOrEmpty()) {
          lines = rewrapped
          lineIndex = 0
          currentInset = wantedInset
        }
      }

      val availableForText = (viewportHeightPx - usedHeight - topChrome).coerceAtLeast(0)
      var endLine = lineIndex
      var textHeight = 0
      var zoneChange = false
      while (endLine < lines.size && textHeight + lines[endLine].heightPx <= availableForText) {
        if (endLine > lineIndex &&
          insetAt(measured, usedHeight + topChrome + textHeight, lines[endLine].heightPx) !=
          currentInset
        ) {
          zoneChange = true
          break
        }
        textHeight += lines[endLine].heightPx
        endLine++
      }
      if (endLine == lineIndex) {
        // A single line taller than the viewport still gets a page; Compose will clip only that
        // unavoidably oversized line rather than dropping the article's remaining content.
        endLine = lineIndex + 1
        textHeight = lines[lineIndex].heightPx
      }

      val isLastSegment = endLine == lines.size
      val desiredBottomChrome = if (isLastSegment) measured.bottomChromePx else 0
      val bottomChrome = if (
        usedHeight + topChrome + textHeight + desiredBottomChrome <= viewportHeightPx
      ) {
        desiredBottomChrome
      } else {
        0
      }
      val showBottomChrome = isLastSegment && bottomChrome == measured.bottomChromePx
      val placed = lines.subList(lineIndex, endLine)
      page += ReaderPageBlock(
        block = measured.block,
        text = measured.block.text.subSequence(placed.first().start, placed.last().end),
        showTopChrome = showTopChrome,
        showBottomChrome = showBottomChrome,
        heightPx = topChrome + textHeight + bottomChrome,
        endInsetPx = currentInset,
        trailingOnOwnLine = measured.trailingOnOwnLine,
        imageWidthPx = measured.imageWidthPx,
      )
      segments += PageSegment(measured, placed, currentInset)
      hasNew = true
      usedHeight += topChrome + textHeight + bottomChrome
      lineIndex = endLine
      continuation = true
      if (!isLastSegment && !zoneChange) finishPage()
    }
  }
  finishPage()
  return pages
}
