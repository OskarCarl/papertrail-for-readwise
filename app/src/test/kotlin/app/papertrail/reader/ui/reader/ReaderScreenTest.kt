package app.papertrail.reader.ui.reader

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.papertrail.reader.data.SampleArticles
import app.papertrail.reader.settings.ReaderPageTurnLayout
import app.papertrail.reader.settings.ReaderSettings
import app.papertrail.reader.ui.eink.PapertrailTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ReaderScreenTest {

  @get:Rule
  val composeRule = createComposeRule()

  private val article = SampleArticles.all.first()
  private val blocks = List(40) { index ->
    ReaderBlock(
      kind = ReaderBlockKind.PARAGRAPH,
      text = AnnotatedString(
        "Readable article text $index with enough words to wrap across several lines on a narrow screen.",
      ),
    )
  }

  @Before
  fun setUp() {
    composeRule.mainClock.autoAdvance = true
  }

  @Test
  fun controlsStayVisibleUntilCenterTogglesThem() {
    var backClicks = 0
    setReaderContent(onBack = { backClicks++ })

    composeRule.onNodeWithContentDescription("Back").assertExists()
    composeRule.onNodeWithText("Back").assertDoesNotExist()
    advanceClock(5_000)
    composeRule.onNodeWithContentDescription("Back").assertExists()

    composeRule.onNodeWithContentDescription("Hide reader controls").performClick()
    composeRule.onNodeWithContentDescription("Back").assertDoesNotExist()
    advanceClock(5_000)
    composeRule.onNodeWithContentDescription("Back").assertDoesNotExist()

    composeRule.onNodeWithContentDescription("Show reader controls").performClick()
    composeRule.onNodeWithContentDescription("Back").performClick()
    assertEquals(1, backClicks)
  }

  @Test
  fun turningPagesWithRegionsOrButtonsHidesControls() {
    setReaderContent(settings = ReaderSettings())
    clickRegion("Next page", index = 0)
    composeRule.onNodeWithContentDescription("Back").assertDoesNotExist()

    composeRule.onNodeWithContentDescription("Show reader controls").performClick()
    composeRule.onNodeWithContentDescription("Back").assertExists()
    pagingButton("Next page").performClick()
    composeRule.onNodeWithContentDescription("Back").assertDoesNotExist()
  }

  @Test
  fun standardLayoutUsesComplementaryPageRegions() {
    setReaderContent(settings = ReaderSettings(showPagingButtons = false))

    clickRegion("Next page", index = 0) // Bottom band.
    awaitPage(2)
    clickRegion("Previous page", index = 0) // Top band.
    awaitPage(1)
    clickRegion("Next page", index = 1) // Middle-right.
    awaitPage(2)
    clickRegion("Previous page", index = 1) // Middle-left.
    awaitPage(1)
  }

  @Test
  fun switchedLayoutMirrorsTopAndBottomRegions() {
    setReaderContent(
      settings = ReaderSettings(
        showPagingButtons = false,
        pageTurnLayout = ReaderPageTurnLayout.SWITCHED,
      ),
    )

    clickRegion("Next page", index = 0) // Top band.
    awaitPage(2)
    clickRegion("Previous page", index = 0) // Bottom band.
    awaitPage(1)
    clickRegion("Next page", index = 1) // Middle-right remains Next.
    awaitPage(2)
    clickRegion("Previous page", index = 1) // Middle-left remains Previous.
    awaitPage(1)
  }

  @Test
  fun standardLayoutUsesCircularPagingButtonsAtBottom() {
    setReaderContent(
      settings = ReaderSettings(pageTurnTapRegionsEnabled = false),
    )

    val previousBounds = pagingButton("Previous page").getUnclippedBoundsInRoot()
    val nextBounds = pagingButton("Next page").getUnclippedBoundsInRoot()
    val pageCountBounds = composeRule.onNode(hasText("Page ", substring = true))
      .getUnclippedBoundsInRoot()

    assertEquals(56.dp.value, (previousBounds.right - previousBounds.left).value, 0.5f)
    assertEquals(56.dp.value, (previousBounds.bottom - previousBounds.top).value, 0.5f)
    assertEquals(56.dp.value, (nextBounds.right - nextBounds.left).value, 0.5f)
    assertEquals(56.dp.value, (nextBounds.bottom - nextBounds.top).value, 0.5f)
    assertTrue(previousBounds.bottom <= nextBounds.top)
    assertTrue(nextBounds.bottom > pageCountBounds.bottom)
  }

  @Test
  @Config(sdk = [35])
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun switchedLayoutPlacesPagingButtonsAtTopWithoutOverlappingBack() {
    setReaderContent(
      settings = ReaderSettings(
        pageTurnLayout = ReaderPageTurnLayout.SWITCHED,
        pageTurnTapRegionsEnabled = false,
      ),
      screenWidthDp = 240,
    )

    val backBounds = composeRule.onNodeWithContentDescription("Back").getUnclippedBoundsInRoot()
    composeRule.onNodeWithText("Back").assertDoesNotExist()
    assertEquals(56.dp.value, (backBounds.right - backBounds.left).value, 0.5f)
    assertEquals(56.dp.value, (backBounds.bottom - backBounds.top).value, 0.5f)
    val pageCountBounds = composeRule.onNode(hasText("Page ", substring = true))
      .getUnclippedBoundsInRoot()

    for (description in listOf("Previous page", "Next page")) {
      val buttonBounds = pagingButton(description).getUnclippedBoundsInRoot()
      assertTrue(buttonBounds.bottom < pageCountBounds.top)
      assertTrue(
        buttonBounds.left >= backBounds.right ||
          buttonBounds.right <= backBounds.left ||
          buttonBounds.top >= backBounds.bottom ||
          buttonBounds.bottom <= backBounds.top,
      )
    }
  }

  @Test
  fun switchedPagingButtonsRemainVisibleWhenReaderUiIsHidden() {
    setReaderContent(
      settings = ReaderSettings(
        pageTurnLayout = ReaderPageTurnLayout.SWITCHED,
        pageTurnTapRegionsEnabled = false,
      ),
    )

    composeRule.onNodeWithContentDescription("Hide reader controls").performClick()

    composeRule.onNodeWithContentDescription("Back").assertDoesNotExist()
    pagingButton("Previous page").assertExists()
    pagingButton("Next page").assertExists()
  }

  @Test
  fun disablingPageRegionsLeavesCenterActive() {
    setReaderContent(
      settings = ReaderSettings(
        showPagingButtons = false,
        pageTurnTapRegionsEnabled = false,
      ),
    )

    composeRule.onAllNodesWithContentDescription("Next page").assertCountEquals(2)
    composeRule.onAllNodesWithContentDescription("Previous page").assertCountEquals(2)
    for (index in 0 until 2) {
      composeRule.onAllNodesWithContentDescription("Next page")[index].assertIsNotEnabled()
      composeRule.onAllNodesWithContentDescription("Previous page")[index].assertIsNotEnabled()
    }

    composeRule.onNodeWithContentDescription("Hide reader controls").performClick()
    composeRule.onNodeWithContentDescription("Back").assertDoesNotExist()
    composeRule.onNodeWithContentDescription("Show reader controls").assertExists()
  }

  @Test
  fun pagingButtonsAreDisabledAtArticleBoundaries() {
    setReaderContent(settings = ReaderSettings(pageTurnTapRegionsEnabled = false))

    pagingButton("Previous page").assertIsNotEnabled()
    pagingButton("Next page").assertIsEnabled()
    val pageCount = pageLabel().substringAfterLast(' ').toInt()
    assertTrue(pageCount > 1)

    for (page in 2..pageCount) {
      pagingButton("Next page").performClick()
      awaitPage(page)
    }
    pagingButton("Next page").assertIsNotEnabled()
    pagingButton("Previous page").assertIsEnabled()
  }

  @Test
  fun keepsCurrentPageWhenSettingsTriggerRemeasurement() {
    var settings by mutableStateOf(ReaderSettings(pageTurnTapRegionsEnabled = false))
    composeRule.setContent {
      PapertrailTheme {
        ReaderArticle(
          article = article,
          blocks = blocks,
          settings = settings,
          imageStore = null,
          onBack = {},
          modifier = Modifier.size(320.dp, 240.dp),
        )
      }
    }
    awaitArticleText()
    pagingButton("Next page").performClick()
    awaitPage(2)
    pagingButton("Next page").performClick()
    awaitPage(3)

    settings = settings.copy(justifyText = true)
    composeRule.waitForIdle()
    awaitArticleText()

    awaitPage(3)
  }

  @Test
  fun statusBackIsAvailableWhileSystemBarsAreHidden() {
    var backClicks = 0
    composeRule.setContent {
      PapertrailTheme {
        ReaderStatus(message = "Loading", onBack = { backClicks++ })
      }
    }

    composeRule.onNodeWithText("Back").assertDoesNotExist()
    composeRule.onNodeWithContentDescription("Back").performClick()
    assertEquals(1, backClicks)
  }

  private fun setReaderContent(
    settings: ReaderSettings = ReaderSettings(),
    onBack: () -> Unit = {},
    screenWidthDp: Int = 320,
  ) {
    composeRule.setContent {
      PapertrailTheme {
        ReaderArticle(
          article = article,
          blocks = blocks,
          settings = settings,
          imageStore = null,
          onBack = onBack,
          modifier = Modifier.size(screenWidthDp.dp, 240.dp),
        )
      }
    }
    awaitArticleText()
  }

  private fun awaitArticleText() {
    composeRule.waitUntil(timeoutMillis = 5_000) {
      composeRule.onAllNodes(hasText("Readable article text", substring = true))
        .fetchSemanticsNodes().isNotEmpty()
    }
  }

  private fun pagingButton(description: String) =
    composeRule.onNode(hasContentDescription(description) and hasRole(Role.Button))

  private fun clickRegion(description: String, index: Int) {
    composeRule.onAllNodesWithContentDescription(description)[index].performClick()
  }

  private fun awaitPage(page: Int) {
    composeRule.waitUntil(timeoutMillis = 5_000) {
      pageLabel().startsWith("Page $page ")
    }
  }

  /** Page turns hide the controls, so reveal them again to read the page count. */
  private fun pageLabel(): String {
    val label = hasText("Page ", substring = true)
    if (composeRule.onAllNodes(label).fetchSemanticsNodes().isEmpty()) {
      composeRule.onNodeWithContentDescription("Show reader controls").performClick()
    }
    val nodes = composeRule.onAllNodes(label).fetchSemanticsNodes()
    check(nodes.size == 1) { "Expected one page label, found ${nodes.size}" }
    return nodes.single().config[SemanticsProperties.Text].single().text
  }

  private fun advanceClock(milliseconds: Long) {
    composeRule.mainClock.advanceTimeBy(milliseconds)
    composeRule.waitForIdle()
  }
}
