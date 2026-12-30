package app.papertrail.reader.ui.settings

import android.app.Application
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.papertrail.reader.settings.AppSettings
import app.papertrail.reader.settings.FeedPrefetch
import app.papertrail.reader.settings.PrefetchSettings
import app.papertrail.reader.ui.eink.PapertrailTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

private fun hasSelected(selected: Boolean) =
  SemanticsMatcher.expectValue(SemanticsProperties.Selected, selected)

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SettingsScreenTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun openingPrefetchClosesViewSettings() {
    setSettingsContent()

    composeRule.onNodeWithText("Show only unread items in feed").assertExists()
    composeRule.onNodeWithText("Inbox").assertDoesNotExist()

    composeRule.onNode(hasRole(Role.Button) and hasText("Article prefetch")).performClick()

    composeRule.onNodeWithText("Show only unread items in feed").assertDoesNotExist()
    composeRule.onNodeWithText("Inbox").assertExists()
  }

  @Test
  fun categorySwitchDoesNotChangeExpansion() {
    var settings = AppSettings()
    setSettingsContent(
      settings = settings,
      initialExpandedSection = SettingsSection.PREFETCH,
      onPrefetchEnabledChange = { enabled ->
        settings = settings.copy(prefetch = settings.prefetch.copy(enabled = enabled))
      },
    )

    composeRule.onNode(hasRole(Role.Switch) and hasContentDescription("Enable prefetch"))
      .performClick()

    assertFalse(settings.prefetch.enabled)
    composeRule.onNodeWithText("Inbox").assertExists()
    composeRule.onNodeWithText("Show only unread items in feed").assertDoesNotExist()
  }

  @Test
  fun feedPrefetchSegmentsChangeSelection() {
    var selected = FeedPrefetch.UNREAD
    setSettingsContent(
      initialExpandedSection = SettingsSection.PREFETCH,
      onFeedPrefetchChange = { selected = it },
    )

    composeRule.onNode(hasRole(Role.RadioButton) and hasText("None")).performClick()

    assertEquals(FeedPrefetch.NONE, selected)
  }

  @Test
  fun feedPrefetchHasSpacingBelowPreviousDivider() {
    setSettingsContent(initialExpandedSection = SettingsSection.PREFETCH)

    val archiveBounds = composeRule.onNode(hasRole(Role.Switch) and hasText("Archive"))
      .getUnclippedBoundsInRoot()
    val feedBounds = composeRule.onNode(hasContentDescription("Feed")).getUnclippedBoundsInRoot()

    assertEquals(9.dp.value, (feedBounds.top - archiveBounds.bottom).value, 0.5f)
  }

  @Test
  fun masterOffKeepsContentsVisibleButDisabled() {
    setSettingsContent(
      settings = AppSettings(prefetch = PrefetchSettings(enabled = false)),
      initialExpandedSection = SettingsSection.PREFETCH,
    )

    composeRule.onNodeWithText("Inbox").assertExists()
    composeRule.onNode(hasRole(Role.Switch) and hasText("Inbox")).assertIsNotEnabled()
    composeRule.onNodeWithText("Later").assertExists()
    composeRule.onNodeWithText("Archive").assertExists()
    composeRule.onNodeWithText("Feed").assertExists()
  }

  @Test
  fun narrowFallbackMenuExposesSelectedItem() {
    setSettingsContent(
      initialExpandedSection = SettingsSection.PREFETCH,
      modifier = Modifier.width(240.dp),
    )

    composeRule.onNode(hasRole(Role.RadioButton) and hasText("Unread")).assertDoesNotExist()
    composeRule.onNode(hasRole(Role.Button) and hasText("Unread")).performClick()

    composeRule.onNode(hasText("Unread") and hasSelected(true)).assertExists()
    composeRule.onNode(hasText("None") and hasSelected(false)).assertExists()
    composeRule.onNode(hasText("All") and hasSelected(false)).assertExists()
  }

  @Test
  fun aboutNavigatesWithoutChangingSettingsExpansion() {
    var aboutClicks = 0
    setSettingsContent(onAbout = { aboutClicks++ })

    composeRule.onNode(hasRole(Role.Button) and hasText("About")).performClick()

    assertEquals(1, aboutClicks)
    composeRule.onNodeWithText("Show only unread items in feed").assertExists()
    composeRule.onNodeWithText("Inbox").assertDoesNotExist()
  }

  @Test
  fun loadingSettingsKeepsBackAvailableWithoutShowingDefaults() {
    setSettingsContent(settings = null)

    composeRule.onNodeWithText("Loading settings…").assertExists()
    composeRule.onNodeWithContentDescription("Back").assertExists()
    composeRule.onNodeWithText("Show only unread items in feed").assertDoesNotExist()
  }

  private fun setSettingsContent(
    settings: AppSettings? = AppSettings(),
    initialExpandedSection: SettingsSection? = SettingsSection.VIEW,
    onAbout: () -> Unit = {},
    onPrefetchEnabledChange: (Boolean) -> Unit = {},
    onFeedPrefetchChange: (FeedPrefetch) -> Unit = {},
    modifier: Modifier = Modifier,
  ) {
    composeRule.setContent {
      PapertrailTheme {
        SettingsContent(
          settings = settings,
          onBack = {},
          onAbout = onAbout,
          onUnreadOnlyFeedChange = {},
          onPrefetchEnabledChange = onPrefetchEnabledChange,
          onLocationPrefetchEnabledChange = { _, _ -> },
          onFeedPrefetchChange = onFeedPrefetchChange,
          modifier = modifier,
          initialExpandedSection = initialExpandedSection,
        )
      }
    }
  }
}
