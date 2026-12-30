package app.papertrail.reader.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import app.papertrail.reader.ui.eink.PapertrailTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class AppFeedbackToastTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun blockedFeedbackIsHiddenUntilPriorityToastClears() {
    val blocked = mutableStateOf(true)
    setFeedbackContent { blocked.value }

    composeRule.onNode(hasText("Debug account ready")).assertDoesNotExist()

    composeRule.runOnIdle { blocked.value = false }
    composeRule.onNode(hasText("Debug account ready")).assertExists()
  }

  private fun setFeedbackContent(isBlocked: () -> Boolean) {
    composeRule.setContent {
      PapertrailTheme {
        Box(modifier = Modifier.fillMaxSize()) {
          AppFeedbackToast(
            message = "Debug account ready",
            isBlocked = isBlocked(),
            onDismiss = {},
            modifier = Modifier.align(Alignment.BottomCenter),
          )
        }
      }
    }
  }
}
