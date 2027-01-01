package app.papertrail.reader.ui.reader

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.papertrail.reader.settings.ReaderSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ReaderTextTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun renderedTextUsesTheSameLineBreaksAsMeasurement() {
    val text = "Measured and rendered text must wrap identically so page breaks " +
      "never clip article content. "
    val block = ReaderBlock(
      kind = ReaderBlockKind.PARAGRAPH,
      text = AnnotatedString(text.repeat(4)),
    )
    val settings = ReaderSettings(fontSizeSp = 20)
    val pageBlock = ReaderPageBlock(
      block = block,
      text = block.text,
      showTopChrome = true,
      showBottomChrome = true,
      heightPx = 1,
    )
    var rendered: TextLayoutResult? = null
    lateinit var density: Density
    lateinit var textMeasurer: TextMeasurer

    composeRule.setContent {
      density = LocalDensity.current
      textMeasurer = rememberTextMeasurer()
      Box(modifier = androidx.compose.ui.Modifier.width(240.dp)) {
        ReaderBlockView(
          pageBlock = pageBlock,
          settings = settings,
          fontFamily = FontFamily.Default,
          onTextLayout = { rendered = it },
        )
      }
    }
    composeRule.waitUntil(timeoutMillis = 5_000) { rendered != null }

    val expected = with(density) {
      textMeasurer.measure(
        text = block.text,
        style = readerTextStyle(block, settings, FontFamily.Default),
        overflow = TextOverflow.Clip,
        softWrap = true,
        maxLines = Int.MAX_VALUE,
        constraints = Constraints(maxWidth = 240.dp.roundToPx()),
      )
    }
    val actual = requireNotNull(rendered)
    assertEquals(expected.lineCount, actual.lineCount)
    for (line in 0 until expected.lineCount) {
      assertEquals(expected.getLineStart(line), actual.getLineStart(line))
      assertEquals(expected.getLineEnd(line), actual.getLineEnd(line))
    }
  }

  @Test
  fun readerStylesDoNotInheritMaterialLetterSpacing() {
    val settings = ReaderSettings()
    val paragraph = ReaderBlock(ReaderBlockKind.PARAGRAPH, AnnotatedString("Paragraph"))
    val heading = ReaderBlock(ReaderBlockKind.HEADING_1, AnnotatedString("Heading"))

    assertEquals(0.sp, readerTextStyle(paragraph, settings, FontFamily.Default).letterSpacing)
    assertEquals(0.sp, readerTextStyle(heading, settings, FontFamily.Default).letterSpacing)
    assertEquals(
      FontWeight.Bold,
      readerTextStyle(heading, settings, FontFamily.Default).fontWeight,
    )
  }

  @Test
  fun imageWidthIsCappedByTextWidthWhenItFitsThePage() {
    // 2:1 image, plenty of page height, no intrinsic width known: full text width wins.
    val width = resolveImageDisplayWidthPx(
      availableTextWidthPx = 1000,
      availablePageHeightPx = 2000,
      topChromePx = 0,
      bottomChromePx = 0,
      captionHeightPx = 0,
      aspectRatio = 2f,
      intrinsicWidthPx = null,
    )
    assertEquals(1000, width)
  }

  @Test
  fun imageWidthIsCappedSoHeightFitsOnSinglePage() {
    // 1:2 (tall) image: page height 1000 minus 100 chrome/caption leaves 900px height,
    // so the width must shrink to 450px even though the text column is 1000px wide.
    val width = resolveImageDisplayWidthPx(
      availableTextWidthPx = 1000,
      availablePageHeightPx = 1000,
      topChromePx = 60,
      bottomChromePx = 20,
      captionHeightPx = 20,
      aspectRatio = 0.5f,
      intrinsicWidthPx = null,
    )
    assertEquals(450, width)
  }

  @Test
  fun imageWidthRespectsChromeAndCaptionInPageCap() {
    // Wide 4:1 image where the page cap (not the text width) is the binding constraint.
    val width = resolveImageDisplayWidthPx(
      availableTextWidthPx = 1000,
      availablePageHeightPx = 300,
      topChromePx = 50,
      bottomChromePx = 50,
      captionHeightPx = 0,
      aspectRatio = 4f,
      intrinsicWidthPx = null,
    )
    // (300 - 100) * 4 = 800 < 1000 text width.
    assertEquals(800, width)
  }

  @Test
  fun imageUpscaleIsCappedAtOneAndAHalfTimesIntrinsicWidth() {
    val width = resolveImageDisplayWidthPx(
      availableTextWidthPx = 1000,
      availablePageHeightPx = 2000,
      topChromePx = 0,
      bottomChromePx = 0,
      captionHeightPx = 0,
      aspectRatio = 2f,
      intrinsicWidthPx = 200,
    )
    assertEquals(300, width)
  }

  @Test
  fun imageDownscaleBelowIntrinsicWidthIsNotCapped() {
    // Intrinsic 800px wide but only 500px of text width: downscale freely.
    val width = resolveImageDisplayWidthPx(
      availableTextWidthPx = 500,
      availablePageHeightPx = 2000,
      topChromePx = 0,
      bottomChromePx = 0,
      captionHeightPx = 0,
      aspectRatio = 2f,
      intrinsicWidthPx = 800,
    )
    assertEquals(500, width)
  }

  @Test
  fun unknownSizePlaceholderIsConstrainedToSmallFractionOfPage() {
    // No loaded or declared dimensions: the height budget shrinks to 10% of the page.
    // 16:9 default ratio, 2000px page, no chrome/caption: (200) * 16/9 = 355px wide.
    val width = resolveImageDisplayWidthPx(
      availableTextWidthPx = 1000,
      availablePageHeightPx = 2000,
      topChromePx = 0,
      bottomChromePx = 0,
      captionHeightPx = 0,
      aspectRatio = 16f / 9f,
      intrinsicWidthPx = null,
      sizeKnown = false,
    )
    assertEquals((200 * 16 / 9), width)
    assertTrue(width < 1000 / 2)
  }

  @Test
  fun unknownSizePlaceholderIsAtLeastLargeEnoughForItsContent() {
    // The 10% fraction (200px) is smaller than the content minimum (400px) plus chrome
    // (100px), so the budget grows to 500px; after chrome, 400px of content height remains.
    val width = resolveImageDisplayWidthPx(
      availableTextWidthPx = 1000,
      availablePageHeightPx = 2000,
      topChromePx = 60,
      bottomChromePx = 40,
      captionHeightPx = 0,
      aspectRatio = 16f / 9f,
      intrinsicWidthPx = null,
      sizeKnown = false,
      minContentHeightPx = 400,
    )
    assertEquals((400 * 16 / 9), width)
  }

  @Test
  fun unknownSizePlaceholderMinimumNeverExceedsPageHeight() {
    // Tiny page: the content minimum is clamped to the page height so nothing overflows.
    val width = resolveImageDisplayWidthPx(
      availableTextWidthPx = 1000,
      availablePageHeightPx = 300,
      topChromePx = 0,
      bottomChromePx = 0,
      captionHeightPx = 0,
      aspectRatio = 1f,
      intrinsicWidthPx = null,
      sizeKnown = false,
      minContentHeightPx = 1000,
    )
    assertEquals(300, width)
  }
}
