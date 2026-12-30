package app.papertrail.reader.ui.eink

import android.app.Application
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

private fun hasSelected(selected: Boolean) =
  SemanticsMatcher.expectValue(SemanticsProperties.Selected, selected)

private val segmentOptions = listOf(
  EinkSegmentedOption(value = "none", label = "None"),
  EinkSegmentedOption(value = "unread", label = "Unread"),
  EinkSegmentedOption(value = "all", label = "All"),
)

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class EinkSegmentedButtonTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun selectingSegmentUpdatesSelectionSemantics() {
    var selected by mutableStateOf("unread")
    setSegmentedContent(selected = { selected }, onSelected = { selected = it })

    val none = composeRule.onNode(hasRole(Role.RadioButton) and hasText("None"))
    val unread = composeRule.onNode(hasRole(Role.RadioButton) and hasText("Unread"))
    unread.assert(hasSelected(true))
    none.assert(hasSelected(false))
    none.assertHeightIsEqualTo(48.dp)
    composeRule.onNode(hasContentDescription("Feed")).assertExists()
    composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
      .assertExists()

    none.performClick()

    assertEquals("none", selected)
    none.assert(hasSelected(true))
    unread.assert(hasSelected(false))
    composeRule.onNodeWithText("Menu fallback").assertDoesNotExist()
  }

  @Test
  fun labelAndControlShareRowWithControlAtTrailingEdge() {
    setSegmentedContent()

    val labelBounds = composeRule.onNodeWithText("Feed").getUnclippedBoundsInRoot()
    val groupBounds = composeRule.onNode(hasContentDescription("Feed")).getUnclippedBoundsInRoot()
    val firstBounds = composeRule.onNode(hasRole(Role.RadioButton) and hasText("None"))
      .getUnclippedBoundsInRoot()
    val lastBounds = composeRule.onNode(hasRole(Role.RadioButton) and hasText("All"))
      .getUnclippedBoundsInRoot()

    assertTrue(labelBounds.right <= firstBounds.left)
    assertEquals(
      (labelBounds.top + labelBounds.bottom).value / 2,
      (firstBounds.top + firstBounds.bottom).value / 2,
      1f,
    )
    assertEquals(groupBounds.right.value, lastBounds.right.value, 0.5f)
  }

  @Test
  fun selectionKeepsOuterEdgesFixedAndSegmentsFillWidth() {
    var selected by mutableStateOf("unread")
    setSegmentedContent(selected = { selected }, onSelected = { selected = it })
    val none = composeRule.onNode(hasRole(Role.RadioButton) and hasText("None"))
    val unread = composeRule.onNode(hasRole(Role.RadioButton) and hasText("Unread"))
    val all = composeRule.onNode(hasRole(Role.RadioButton) and hasText("All"))
    val initialLeft = none.getUnclippedBoundsInRoot().left
    val initialRight = all.getUnclippedBoundsInRoot().right

    none.performClick()

    val noneBounds = none.getUnclippedBoundsInRoot()
    val unreadBounds = unread.getUnclippedBoundsInRoot()
    val allBounds = all.getUnclippedBoundsInRoot()
    assertEquals(initialLeft.value, noneBounds.left.value, 0.5f)
    assertEquals(initialRight.value, allBounds.right.value, 0.5f)
    assertEquals((noneBounds.right + 1.dp).value, unreadBounds.left.value, 0.5f)
    assertEquals((unreadBounds.right + 1.dp).value, allBounds.left.value, 0.5f)
    assertTrue((noneBounds.right - noneBounds.left).value >= 48f)
    assertTrue((unreadBounds.right - unreadBounds.left).value >= 48f)
    assertTrue((allBounds.right - allBounds.left).value >= 48f)
  }

  @Test
  fun narrowLayoutUsesFallbackInsteadOfClippingSegments() {
    setSegmentedContent(modifier = Modifier.width(100.dp))

    val fallbackBounds = composeRule.onNodeWithText("Menu fallback").getUnclippedBoundsInRoot()
    val groupBounds = composeRule.onNode(hasContentDescription("Feed")).getUnclippedBoundsInRoot()
    composeRule.onNodeWithText("Menu fallback").assertExists()
    composeRule.onNode(hasRole(Role.RadioButton) and hasText("None")).assertDoesNotExist()
    assertEquals(groupBounds.right.value, fallbackBounds.right.value, 0.5f)
  }

  @Test
  fun disabledSegmentsDoNotChangeSelection() {
    var selected = "unread"
    setSegmentedContent(
      selected = { selected },
      onSelected = { selected = it },
      enabled = false,
    )

    composeRule.onNode(hasRole(Role.RadioButton) and hasText("None"))
      .assertIsNotEnabled()
      .performClick()

    assertEquals("unread", selected)
  }

  @Test
  fun disabledStylingShadesContentAndStrokes() {
    assertEquals(EinkDisabledContent, einkSegmentContentColor(enabled = false, pressed = false))
    assertEquals(EinkDisabledContent, einkSegmentContentColor(enabled = false, pressed = true))
    assertEquals(EinkDisabledContent, einkSegmentedStrokeColor(enabled = false))
    assertEquals(EinkBlack, einkSegmentContentColor(enabled = true, pressed = false))
    assertEquals(EinkWhite, einkSegmentContentColor(enabled = true, pressed = true))
    assertEquals(EinkBlack, einkSegmentedStrokeColor(enabled = true))
  }

  @Test
  fun widthBudgetIncludesOnlyTheWidestAllowedSingleSelection() {
    assertEquals(
      226.dp,
      einkSingleChoiceSegmentedButtonWidth(listOf(40.dp, 60.dp, 20.dp)),
    )
  }

  private fun setSegmentedContent(
    selected: () -> String = { "unread" },
    onSelected: (String) -> Unit = {},
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
  ) {
    composeRule.setContent {
      PapertrailTheme {
        EinkSingleChoiceSegmentedButton(
          options = segmentOptions,
          selected = selected(),
          onSelected = onSelected,
          fallback = { Text("Menu fallback") },
          modifier = modifier,
          enabled = enabled,
          label = "Feed",
        )
      }
    }
  }
}
