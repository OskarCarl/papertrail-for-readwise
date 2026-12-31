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
}
