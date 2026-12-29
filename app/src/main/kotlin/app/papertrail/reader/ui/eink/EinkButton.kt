package app.papertrail.reader.ui.eink

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Outlined text/icon button with non-animated, monochrome press feedback. */
@Composable
internal fun EinkButton(
  text: String? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  shape: Shape = EinkFullRoundShape,
  icon: ImageVector? = null,
  iconContentDescription: String? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val highlighted = enabled && pressed

  Box(
    modifier = modifier
      .heightIn(min = 56.dp)
      .einkPressHighlight(
        pressed = pressed,
        shape = shape,
        enabled = enabled,
      )
      .border(
        width = 2.dp,
        color = EinkBlack,
        shape = shape,
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
      )
      .padding(horizontal = 24.dp, vertical = 12.dp),
    contentAlignment = Alignment.Center,
  ) {
    val contentColor = if (highlighted) EinkWhite else EinkBlack
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = iconContentDescription,
          tint = contentColor,
          modifier = Modifier.size(24.dp),
        )
        if (text != null) Spacer(Modifier.width(8.dp))
      }
      if (text != null) {
        Text(
          text = text,
          color = contentColor,
          style = MaterialTheme.typography.labelLarge,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}
