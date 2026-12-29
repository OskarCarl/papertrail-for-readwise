package app.papertrail.reader.ui.eink

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class EinkPopupPositionProviderTest {

  private val provider = EinkPopupPositionProvider(minimumAnchorHeightPx = 56)
  private val windowSize = IntSize(width = 720, height = 1280)
  private val popupSize = IntSize(width = 240, height = 224)

  @Test
  fun popupVerticalPositionIsConsistentAcrossAnchorHeights() {
    val tabAnchor = IntRect(left = 4, top = 1000, right = 500, bottom = 1056)
    val actionAnchor = IntRect(left = 600, top = 1004, right = 648, bottom = 1052)

    val tabPosition = positionFor(tabAnchor)
    val actionPosition = positionFor(actionAnchor)

    assertEquals(776, tabPosition.y)
    assertEquals(tabPosition.y, actionPosition.y)
  }

  @Test
  fun popupRemainsRightAlignedToItsOwnAnchor() {
    val tabAnchor = IntRect(left = 4, top = 1000, right = 500, bottom = 1056)
    val actionAnchor = IntRect(left = 600, top = 1004, right = 648, bottom = 1052)

    assertEquals(260, positionFor(tabAnchor).x)
    assertEquals(408, positionFor(actionAnchor).x)
  }

  private fun positionFor(anchorBounds: IntRect) = provider.calculatePosition(
    anchorBounds = anchorBounds,
    windowSize = windowSize,
    layoutDirection = LayoutDirection.Ltr,
    popupContentSize = popupSize,
  )
}
