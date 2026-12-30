package app.papertrail.reader.ui.about

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.papertrail.reader.ui.eink.PapertrailTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private val previewNotice = AboutNotice(
  id = "preview",
  name = "Example library",
  version = "1.0.0",
  authors = "Example author",
  sourceUrl = "https://example.com",
  licenses = listOf(
    AboutLicenseNotice(
      name = "MIT",
      url = "https://opensource.org/license/mit",
      text = "Preview license text",
    ),
  ),
)

private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class AboutScreenTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun aboutShowsAppDetailsAndExpandsNotices() {
    setAboutContent()

    composeRule.onNodeWithText("Papertrail").assertExists()
    composeRule.onNodeWithText("1.2 (42)").assertExists()
    composeRule.onNodeWithText("Oskar Carl").assertExists()
    composeRule.onNodeWithText("MIT").assertExists()
    composeRule.onNodeWithText("Example library").assertDoesNotExist()

    composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Third-party licenses"))
    composeRule.onNode(hasRole(Role.Button) and hasText("Third-party licenses")).performClick()

    composeRule.onNodeWithText("1 bundled notice").assertExists()
    composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Example library"))
    composeRule.onNodeWithText("Example library").assertExists()
    composeRule.onNodeWithText("Version: 1.0.0").assertExists()
    composeRule.onNodeWithText("Author / copyright: Example author").assertExists()
    composeRule.onNodeWithText("Preview license text").assertExists()

    composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Third-party licenses"))
    composeRule.onNode(hasRole(Role.Button) and hasText("Third-party licenses")).performClick()
    composeRule.onNodeWithText("Example library").assertDoesNotExist()
  }

  @Test
  fun repositoryButtonUsesCallbackAndDisplaysErrors() {
    var repositoryClicks = 0
    setAboutContent(
      repositoryError = true,
      onRepositoryClick = { repositoryClicks++ },
    )

    composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Open source repository"))
    composeRule.onNodeWithText("Open source repository").performClick()

    assertEquals(1, repositoryClicks)
    composeRule.onNodeWithText("No browser is available to open the repository.").assertExists()
  }

  @Test
  fun repositoryIntentUsesActionView() {
    val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    val url = "https://github.com/OskarCarl/papertrail-for-readwise"

    assertTrue(openExternalUrl(activity, url))

    val intent = shadowOf(activity).nextStartedActivity
    assertEquals(Intent.ACTION_VIEW, intent.action)
    assertEquals(Uri.parse(url), intent.data)
  }

  @Test
  fun generatedNoticesAreBundledAndIncludeLicenseTexts() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    val notices = loadAboutNotices(context)

    assertTrue(notices.isNotEmpty())
    assertTrue(
      notices.all { notice ->
        notice.licenses.isNotEmpty() && notice.licenses.all { license ->
          !license.text.isNullOrBlank()
        }
      },
    )
  }

  private fun setAboutContent(
    noticesState: AboutNoticesUiState = AboutNoticesUiState(
      notices = listOf(previewNotice),
      isLoading = false,
    ),
    repositoryError: Boolean = false,
    onRepositoryClick: () -> Unit = {},
  ) {
    composeRule.setContent {
      PapertrailTheme {
        AboutContent(
          versionName = "1.2",
          versionCode = 42,
          repositoryUrl = "https://github.com/OskarCarl/papertrail-for-readwise",
          noticesState = noticesState,
          repositoryError = repositoryError,
          onBack = {},
          onRepositoryClick = onRepositoryClick,
          modifier = Modifier.size(360.dp, 800.dp),
        )
      }
    }
  }
}
