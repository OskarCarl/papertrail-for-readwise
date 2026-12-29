package app.papertrail.reader.ui.eink

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

private val popupAnchorMinHeight = 56.dp

/** A menu without Material3 DropdownMenu's expand transition (ADR-0012). */
@Composable
internal fun EinkPopupMenu(
  expanded: Boolean,
  onDismissRequest: () -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) {
  if (!expanded) return

  val minimumAnchorHeightPx = with(LocalDensity.current) {
    popupAnchorMinHeight.roundToPx()
  }
  val positionProvider = remember(minimumAnchorHeightPx) {
    EinkPopupPositionProvider(minimumAnchorHeightPx)
  }

  Popup(
    popupPositionProvider = positionProvider,
    onDismissRequest = onDismissRequest,
    properties = PopupProperties(focusable = true),
  ) {
    Column(
      modifier = Modifier
        .width(IntrinsicSize.Min)
        .background(color = EinkWhite, shape = EinkControlShape)
        .border(width = 1.dp, color = EinkBlack, shape = EinkControlShape)
        .clip(EinkControlShape),
      content = content,
    )
  }
}

/** Aligns popup bottoms above a standard-height anchor centered on the actual anchor. */
internal class EinkPopupPositionProvider(private val minimumAnchorHeightPx: Int) :
  PopupPositionProvider {
  override fun calculatePosition(
    anchorBounds: IntRect,
    windowSize: IntSize,
    layoutDirection: LayoutDirection,
    popupContentSize: IntSize,
  ): IntOffset {
    val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
    val x = (anchorBounds.right - popupContentSize.width).coerceIn(0, maxX)
    val anchorCenterY = (anchorBounds.top + anchorBounds.bottom) / 2
    val normalizedAnchorHeight = maxOf(anchorBounds.height, minimumAnchorHeightPx)
    val normalizedAnchorTop = anchorCenterY - normalizedAnchorHeight / 2
    val y = (normalizedAnchorTop - popupContentSize.height).coerceAtLeast(0)
    return IntOffset(x, y)
  }
}
