package app.papertrail.reader.ui.eink

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** A binary switch with immediate state changes and no animation (ADR-0012). */
@Composable
internal fun EinkSwitch(
  checked: Boolean,
  contentColor: Color,
  pressed: Boolean,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  Canvas(modifier = modifier.size(width = 44.dp, height = 26.dp)) {
    val trackColor = if (enabled && pressed) EinkBlack else EinkWhite
    val switchColor = if (enabled) contentColor else EinkDisabledContent
    val strokeWidth = 2.dp.toPx()
    val thumbRadius = 9.dp.toPx()
    val thumbInset = 4.dp.toPx()
    val cornerRadius = CornerRadius(size.height / 2)
    val centerY = size.height / 2
    val centerX = if (checked) {
      size.width - thumbInset - thumbRadius
    } else {
      thumbInset + thumbRadius
    }

    drawRoundRect(
      color = trackColor,
      topLeft = Offset.Zero,
      size = size,
      cornerRadius = cornerRadius,
    )
    drawRoundRect(
      color = switchColor,
      topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
      size = Size(
        width = size.width - strokeWidth,
        height = size.height - strokeWidth,
      ),
      cornerRadius = cornerRadius,
      style = Stroke(width = strokeWidth),
    )
    drawCircle(
      color = if (checked) switchColor else trackColor,
      radius = thumbRadius,
      center = Offset(centerX, centerY),
    )
    if (!checked) {
      drawCircle(
        color = switchColor,
        radius = thumbRadius - strokeWidth / 2,
        center = Offset(centerX, centerY),
        style = Stroke(width = strokeWidth),
      )
    }
  }
}
