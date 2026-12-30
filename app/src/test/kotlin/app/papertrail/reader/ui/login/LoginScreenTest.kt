package app.papertrail.reader.ui.login

import android.app.Application
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.center
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import app.papertrail.reader.auth.model.AuthState
import app.papertrail.reader.ui.eink.PapertrailTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class LoginScreenTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun shortPressRunsOrdinaryLogin() {
    var clicks = 0
    var longClicks = 0
    setLoginContent(onClick = { clicks++ }, onLongClick = { longClicks++ })

    composeRule.onNode(
      hasRole(Role.Button) and hasText("Sign in with Readwise"),
    ).performTouchInput {
      down(center)
      advanceEventTime(1_999)
      up()
    }

    assertEquals(1, clicks)
    assertEquals(0, longClicks)
  }

  @Test
  fun twoSecondPressRunsLongPressWithoutClick() {
    var clicks = 0
    var longClicks = 0
    setLoginContent(onClick = { clicks++ }, onLongClick = { longClicks++ })

    composeRule.onNode(
      hasRole(Role.Button) and hasText("Sign in with Readwise"),
    ).performTouchInput {
      down(center)
      advanceEventTime(2_000)
      up()
    }

    assertEquals(0, clicks)
    assertEquals(1, longClicks)
  }

  @Test
  fun longPressIsAvailableToAccessibilityServices() {
    var longClicks = 0
    setLoginContent(onLongClick = { longClicks++ })

    composeRule.onNode(
      hasRole(Role.Button) and hasText("Sign in with Readwise"),
    )
      .performSemanticsAction(SemanticsActions.OnLongClick)

    assertEquals(1, longClicks)
  }

  private fun setLoginContent(onClick: () -> Unit = {}, onLongClick: () -> Unit) {
    composeRule.setContent {
      PapertrailTheme {
        LoginContent(
          authState = AuthState.LoggedOut,
          loginInProgress = false,
          onSignIn = onClick,
          onSignInLongPress = onLongClick,
        )
      }
    }
  }
}
