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
}
