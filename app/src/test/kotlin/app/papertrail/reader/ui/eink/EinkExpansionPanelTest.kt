package app.papertrail.reader.ui.eink

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class EinkExpansionPanelTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun collapsedContentIsAbsentAndHeaderExposesState() {
    var expanded by mutableStateOf(false)
    composeRule.setContent {
      EinkExpansionPanel(
        title = "Prefetch articles",
        expanded = expanded,
        onExpandedChange = { expanded = it },
      ) {
        Text("Inbox")
      }
    }

    composeRule.onNodeWithText("Inbox").assertDoesNotExist()
    composeRule.onNode(hasRole(Role.Button) and hasText("Prefetch articles"))
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Collapsed"))

    composeRule.onNode(hasRole(Role.Button) and hasText("Prefetch articles")).performClick()

    assertTrue(expanded)
    composeRule.onNodeWithText("Inbox").assertExists()
    composeRule.onNode(hasRole(Role.Button) and hasText("Prefetch articles"))
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expanded"))
  }

  @Test
  fun disabledCategorySwitchDoesNotDisableExpansion() {
    var expanded by mutableStateOf(false)
    var categoryChanges = 0
    composeRule.setContent {
      EinkExpansionPanel(
        title = "Prefetch articles",
        expanded = expanded,
        onExpandedChange = { expanded = it },
        categorySwitch = EinkExpansionCategorySwitch(
          checked = false,
          contentDescription = "Enable prefetch",
          onCheckedChange = { categoryChanges++ },
          enabled = false,
        ),
      ) {
        Text("Inbox")
      }
    }

    composeRule.onNode(hasRole(Role.Switch) and hasContentDescription("Enable prefetch"))
      .assertIsNotEnabled()
      .performClick()
    assertFalse(expanded)
    assertTrue(categoryChanges == 0)

    composeRule.onNode(hasRole(Role.Button) and hasText("Prefetch articles")).performClick()

    assertTrue(expanded)
    assertTrue(categoryChanges == 0)
  }
}
