package app.papertrail.reader.ui.eink

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.center
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class EinkButtonTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun parentGestureCancellationDoesNotTriggerLongPress() {
    var clicks = 0
    var longClicks = 0
    composeRule.setContent {
      PapertrailTheme {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        ) {
          Spacer(Modifier.height(100.dp))
          EinkButton(
            text = "Debug sign in",
            onClick = { clicks++ },
            onLongClick = { longClicks++ },
          )
          Spacer(Modifier.height(2_000.dp))
        }
      }
    }

    composeRule.onNode(hasText("Debug sign in")).performTouchInput {
      down(center)
      moveBy(Offset(x = 0f, y = -100f))
      advanceEventTime(2_100)
      up()
    }

    assertEquals(0, clicks)
    assertEquals(0, longClicks)
  }

  @Test
  fun disabledColorsUseGrayBorderAndIconWithBlackText() {
    val colors = einkButtonColors(enabled = false, highlighted = false)

    assertEquals(EinkDisabledContent, colors.border)
    assertEquals(EinkDisabledContent, colors.icon)
    assertEquals(EinkBlack, colors.text)
  }

  @Test
  fun enabledPressedColorsRemainInverted() {
    val colors = einkButtonColors(enabled = true, highlighted = true)

    assertEquals(EinkBlack, colors.border)
    assertEquals(EinkWhite, colors.icon)
    assertEquals(EinkWhite, colors.text)
  }
}
