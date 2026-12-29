package app.papertrail.reader.ui.eink

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/** Draws the control surface and optional press inversion with its shape. */
internal fun Modifier.einkPressHighlight(
  pressed: Boolean,
  shape: Shape = EinkControlShape,
  enabled: Boolean = true,
  containerColor: Color = EinkWhite,
  pressedContainerColor: Color = EinkBlack,
): Modifier = background(
  color = if (enabled && pressed) pressedContainerColor else containerColor,
  shape = shape,
)
