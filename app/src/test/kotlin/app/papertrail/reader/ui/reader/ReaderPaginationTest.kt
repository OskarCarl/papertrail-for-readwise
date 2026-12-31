package app.papertrail.reader.ui.reader

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderPaginationTest {

  @Test
  fun longBlocksContinueWithoutLosingOrDuplicatingText() {
    val first = measuredBlock("abcdef", lineHeight = 40, bottomChrome = 10)
    val second = measuredBlock("ghijkl", lineHeight = 40, bottomChrome = 10)

    val pages = paginateReaderBlocks(listOf(first, second), viewportHeightPx = 100)

    assertTrue(pages.size > 1)
    assertEquals(
      "abcdefghijkl",
      pages.flatten().joinToString(separator = "") { it.text.text },
    )
    assertTrue(pages.flatten().all { it.heightPx <= 100 })
    assertEquals(3, pages.flatten().count { it.text.text in setOf("ab", "cd", "ef") })
  }

  @Test
  fun continuationDropsBlockSpacingButKeepsFinalSpacing() {
    val block = measuredBlock("ab", lineHeight = 60, topChrome = 20, bottomChrome = 10)

    val pages = paginateReaderBlocks(listOf(block), viewportHeightPx = 100)

    assertEquals(2, pages.size)
    assertTrue(pages[0].single().showTopChrome)
    assertFalse(pages[0].single().showBottomChrome)
    assertFalse(pages[1].single().showTopChrome)
    assertTrue(pages[1].single().showBottomChrome)
    assertEquals("ab", pages.flatten().joinToString("") { it.text.text })
  }

  @Test
  fun decorativeTopSpacingIsDroppedWhenOnlyTextCanFit() {
    val block = measuredBlock("a", lineHeight = 90, topChrome = 30, bottomChrome = 0)

    val pages = paginateReaderBlocks(listOf(block), viewportHeightPx = 100)

    assertEquals(1, pages.size)
    assertFalse(pages.single().single().showTopChrome)
    assertEquals(90, pages.single().single().heightPx)
  }

  @Test
  fun oversizedSingleLineStillGetsAPage() {
    val block = measuredBlock("a", lineHeight = 150)

    val pages = paginateReaderBlocks(listOf(block), viewportHeightPx = 100)

    assertEquals(1, pages.size)
    assertEquals("a", pages.single().single().text.text)
  }

  @Test
  fun headingAtPageBottomMovesToNextPageWithFollowingText() {
    val heading = measuredBlock(
      "H",
      lineHeight = 20,
      topChrome = 10,
      bottomChrome = 10,
      kind = ReaderBlockKind.HEADING_1,
    )

    val pages = paginateReaderBlocks(
      listOf(measuredBlock("ab", lineHeight = 30), heading, measuredBlock("x")),
      viewportHeightPx = 100,
    )

    assertEquals(listOf("ab", "Hx"), pageTexts(pages))
    assertTrue(pages[1].first().showTopChrome)
    assertTrue(pages[1].first().showBottomChrome)
  }

  @Test
  fun multilineHeadingMovesIntactInsteadOfSplitting() {
    val heading = measuredBlock(
      "HEAD",
      lineHeight = 20,
      kind = ReaderBlockKind.HEADING_2,
    )

    val pages = paginateReaderBlocks(
      listOf(measuredBlock("a", lineHeight = 60), heading, measuredBlock("x")),
      viewportHeightPx = 100,
    )

    assertEquals(listOf("a", "HEADx"), pageTexts(pages))
    assertEquals("HEAD", pages[1].first().text.text)
  }

  @Test
  fun oversizedHeadingStillSplitsAsFallback() {
    val heading = measuredBlock(
      "HEAD",
      lineHeight = 40,
      kind = ReaderBlockKind.HEADING_3,
    )

    val pages = paginateReaderBlocks(
      listOf(heading, measuredBlock("x")),
      viewportHeightPx = 100,
    )

    assertEquals(listOf("HE", "ADx"), pageTexts(pages))
    assertEquals("HEADx", pages.flatten().joinToString(separator = "") { it.text.text })
  }

  @Test
  fun ordinaryBlocksKeepGreedyPagination() {
    val pages = paginateReaderBlocks(
      listOf(
        measuredBlock("ab", lineHeight = 40),
        measuredBlock("H", lineHeight = 20),
        measuredBlock("x", lineHeight = 20),
      ),
      viewportHeightPx = 100,
    )

    assertEquals(listOf("abH", "x"), pageTexts(pages))
  }

  @Test
  fun lastLinesOfAPageRepeatAtTopOfTheNext() {
    val pages = paginateReaderBlocks(
      listOf(measuredBlock("abcdefgh", lineHeight = 20)),
      viewportHeightPx = 100,
      overlapLines = 2,
    )

    assertEquals(listOf("abcde", "defgh"), pageTexts(pages))
  }

  @Test
  fun pushedHeadingCarriesNoOverlap() {
    val heading = measuredBlock("H", lineHeight = 20, kind = ReaderBlockKind.HEADING_1)

    val pages = paginateReaderBlocks(
      listOf(measuredBlock("abcd"), heading, measuredBlock("x")),
      viewportHeightPx = 100,
      overlapLines = 2,
    )

    assertEquals(listOf("abcd", "Hx"), pageTexts(pages))
  }

  @Test
  fun overlapNeverCreatesAnOverlapOnlyPage() {
    val pages = paginateReaderBlocks(
      listOf(measuredBlock("abcde", lineHeight = 20)),
      viewportHeightPx = 100,
      overlapLines = 2,
    )

    assertEquals(listOf("abcde"), pageTexts(pages))
  }

  @Test
  fun overlapSpansBlocksAndAlwaysProgresses() {
    val pages = paginateReaderBlocks(
      listOf(measuredBlock("abcd"), measuredBlock("ef"), measuredBlock("ghijkl")),
      viewportHeightPx = 100,
      overlapLines = 2,
    )

    assertEquals(listOf("abcde", "defgh", "ghijk", "jkl"), pageTexts(pages))
  }

  @Test
  fun blankLinesAtPageStartArePruned() {
    val pages = paginateReaderBlocks(
      listOf(measuredBlock("ab", lineHeight = 50), measuredBlock("  \nc")),
      viewportHeightPx = 100,
    )

    assertEquals(listOf("ab", "c"), pageTexts(pages).map { it.trim() })
  }

  @Test
  fun linesInsideZoneAreRewrappedWithInset() {
    val text = "abcdefgh"
    val rewraps = mutableListOf<Pair<Int, Int>>()
    val block = measuredBlock(text).copy(
      layoutFrom = { offset, inset ->
        rewraps += offset to inset
        (offset until text.length).map { ReaderTextLine(it, it + 1, 20) }
      },
    )

    val pages = paginateReaderBlocks(
      listOf(block),
      viewportHeightPx = 100,
      zone = ReaderTextZone(startPx = 60, endPx = 100, insetPx = 10),
    )

    assertEquals(listOf("abcde", "fgh"), pageTexts(pages))
    assertEquals(listOf(0, 10), pages[0].map { it.endInsetPx })
    assertEquals(listOf("abc", "de"), pages[0].map { it.text.text })
    assertEquals(listOf(0), pages[1].map { it.endInsetPx })
    assertEquals(listOf(3 to 10, 5 to 0), rewraps)
  }

  @Test
  fun nonPositiveViewportProducesNoPages() {
    assertTrue(paginateReaderBlocks(listOf(measuredBlock("a")), 0).isEmpty())
  }

  @Test
  fun imageNeverSplitsAcrossPages() {
    // "ab" = 2 lines × 20px = 40px. Image = 90px. Viewport = 100px.
    // Page 1: "ab" (40px). Image (90px) doesn't fit (40+90=130 > 100), moves to page 2.
    // Page 2: image (90px). "cd" lines (20px each) don't fit (90+20=110 > 100), move to page 3.
    val image = measuredImageBlock(heightPx = 90)

    val pages = paginateReaderBlocks(
      listOf(measuredBlock("ab", lineHeight = 20), image, measuredBlock("cd", lineHeight = 20)),
      viewportHeightPx = 100,
    )

    assertEquals(3, pages.size)
    assertEquals("ab", pageTexts(pages)[0])
    // Page 2 must contain the image block (and only the image).
    val page2Kinds = pages[1].map { it.block.kind }
    assertEquals(listOf(ReaderBlockKind.IMAGE), page2Kinds)
    assertEquals("cd", pageTexts(pages)[2])
  }

  @Test
  fun imageTallerThanViewportGetsOwnPage() {
    val image = measuredImageBlock(heightPx = 150)

    val pages = paginateReaderBlocks(
      listOf(measuredBlock("ab", lineHeight = 20), image),
      viewportHeightPx = 100,
    )

    assertEquals(2, pages.size)
    assertEquals(ReaderBlockKind.IMAGE, pages[1].single().block.kind)
  }

  @Test
  fun imageFitsOnCurrentPageWhenRoomAvailable() {
    // "ab" = 2 lines × 20px = 40px. Image = 40px. "cd" = 2 lines × 10px = 20px.
    // Total: 40 + 40 + 20 = 100px = viewport. Everything fits on one page.
    val image = measuredImageBlock(heightPx = 40)

    val pages = paginateReaderBlocks(
      listOf(measuredBlock("ab", lineHeight = 20), image, measuredBlock("cd", lineHeight = 10)),
      viewportHeightPx = 100,
    )

    assertEquals(1, pages.size)
    assertEquals(3, pages.single().size)
    assertEquals(ReaderBlockKind.IMAGE, pages.single()[1].block.kind)
  }

  @Test
  fun imageIsNotTreatedAsBlankLineAtPageStart() {
    // "ab" = 2 lines × 30px = 60px. Image = 50px. Viewport = 100px.
    // 60 + 50 = 110 > 100, so image moves to page 2.
    // Even with empty alt text, the image must NOT be pruned as a blank line.
    val image = measuredImageBlock(heightPx = 50, altText = "")

    val pages = paginateReaderBlocks(
      listOf(measuredBlock("ab", lineHeight = 30), image),
      viewportHeightPx = 100,
    )

    assertEquals(2, pages.size)
    assertEquals(ReaderBlockKind.IMAGE, pages[1].single().block.kind)
  }

  @Test
  fun imagesAreExcludedFromOverlap() {
    // "abcd" = 4 lines × 20px = 80px. Image = 20px. "efgh" = 4 lines × 20px = 80px.
    // Viewport = 100px, overlap = 2 lines.
    val image = measuredImageBlock(heightPx = 20)

    val pages = paginateReaderBlocks(
      listOf(
        measuredBlock("abcd", lineHeight = 20),
        image,
        measuredBlock("efgh", lineHeight = 20),
      ),
      viewportHeightPx = 100,
      overlapLines = 2,
    )

    // Count total image block occurrences across all pages.
    // With overlap, text lines repeat but images must appear exactly once.
    val totalImageBlocks = pages.flatten().count { it.block.kind == ReaderBlockKind.IMAGE }
    assertEquals(1, totalImageBlocks)
  }

  private fun pageTexts(pages: List<List<ReaderPageBlock>>): List<String> =
    pages.map { page -> page.joinToString(separator = "") { it.text.text } }

  private fun measuredBlock(
    text: String,
    lineHeight: Int = 20,
    topChrome: Int = 0,
    bottomChrome: Int = 0,
    kind: ReaderBlockKind = ReaderBlockKind.PARAGRAPH,
  ): MeasuredReaderBlock {
    val annotated = AnnotatedString(text)
    return MeasuredReaderBlock(
      block = ReaderBlock(kind, annotated),
      lines = text.mapIndexed { index, _ ->
        ReaderTextLine(start = index, end = index + 1, heightPx = lineHeight)
      },
      topChromePx = topChrome,
      bottomChromePx = bottomChrome,
    )
  }

  private fun measuredImageBlock(
    heightPx: Int,
    altText: String = "Image",
    topChrome: Int = 0,
    bottomChrome: Int = 0,
  ): MeasuredReaderBlock {
    val image = ReaderImage(
      url = "https://example.com/image.png",
      alt = altText,
      widthPx = 800,
      heightPx = 600,
    )
    return MeasuredReaderBlock(
      block = ReaderBlock(
        kind = ReaderBlockKind.IMAGE,
        text = AnnotatedString(altText),
        image = image,
      ),
      lines = listOf(
        ReaderTextLine(start = 0, end = altText.length, heightPx = heightPx),
      ),
      topChromePx = topChrome,
      bottomChromePx = bottomChrome,
      layoutFrom = null,
    )
  }
}
