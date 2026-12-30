package app.papertrail.reader.ui.eink

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** A navigation row matching expansion headers without joining their accordion state. */
@Composable
internal fun EinkNavigationPanel(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val contentColor = if (pressed) EinkWhite else EinkBlack

  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(EinkExpansionPanelShape)
      .background(EinkWhite)
      .border(width = 1.dp, color = EinkBlack, shape = EinkExpansionPanelShape)
      .heightIn(min = 56.dp)
      .einkPressHighlight(pressed = pressed)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      color = contentColor,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.weight(1f).padding(end = 16.dp),
    )
    Icon(
      imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
      contentDescription = null,
      tint = contentColor,
      modifier = Modifier.size(24.dp),
    )
  }
}
