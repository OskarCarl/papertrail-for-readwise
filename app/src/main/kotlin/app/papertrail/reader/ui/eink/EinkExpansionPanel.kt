package app.papertrail.reader.ui.eink

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.papertrail.reader.R

internal data class EinkExpansionCategorySwitch(
  val checked: Boolean,
  val contentDescription: String,
  val onCheckedChange: (Boolean) -> Unit,
  val enabled: Boolean = true,
)

/** A non-animated expansion panel with independent header and category-switch targets. */
@Composable
internal fun EinkExpansionPanel(
  title: String,
  expanded: Boolean,
  onExpandedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  categorySwitch: EinkExpansionCategorySwitch? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(EinkExpansionPanelShape)
      .background(EinkWhite)
      .border(width = 1.dp, color = EinkBlack, shape = EinkExpansionPanelShape),
  ) {
    ExpansionHeader(
      title = title,
      expanded = expanded,
      onExpandedChange = onExpandedChange,
      categorySwitch = categorySwitch,
    )
    if (expanded) {
      HorizontalDivider(thickness = 1.dp, color = EinkBlack)
      Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
  }
}

@Composable
private fun ExpansionHeader(
  title: String,
  expanded: Boolean,
  onExpandedChange: (Boolean) -> Unit,
  categorySwitch: EinkExpansionCategorySwitch?,
) {
  Box(modifier = Modifier.fillMaxWidth()) {
    val headerInteraction = remember { MutableInteractionSource() }
    val headerPressed by headerInteraction.collectIsPressedAsState()
    val headerContentColor = if (headerPressed) EinkWhite else EinkBlack
    val stateDescription = stringResource(
      if (expanded) R.string.expanded else R.string.collapsed,
    )

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .einkPressHighlight(pressed = headerPressed)
        .clickable(
          interactionSource = headerInteraction,
          indication = null,
          role = Role.Button,
          onClick = { onExpandedChange(!expanded) },
        )
        .semantics { this.stateDescription = stateDescription }
        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = title,
        color = headerContentColor,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f).padding(end = 16.dp),
      )
      if (categorySwitch != null) {
        Spacer(modifier = Modifier.width(56.dp))
        Spacer(modifier = Modifier.width(8.dp))
      }
      Icon(
        imageVector = if (expanded) {
          Icons.Outlined.KeyboardArrowUp
        } else {
          Icons.Outlined.KeyboardArrowDown
        },
        contentDescription = null,
        tint = headerContentColor,
        modifier = Modifier.size(24.dp),
      )
    }

    if (categorySwitch != null) {
      CategorySwitch(
        categorySwitch = categorySwitch,
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .padding(end = 48.dp),
      )
    }
  }
}

@Composable
private fun CategorySwitch(
  categorySwitch: EinkExpansionCategorySwitch,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val highlighted = categorySwitch.enabled && pressed
  val contentColor = if (highlighted) EinkWhite else EinkBlack

  Box(
    modifier = modifier
      .size(56.dp)
      .einkPressHighlight(
        pressed = pressed,
        shape = EinkControlShape,
        enabled = categorySwitch.enabled,
      )
      .toggleable(
        value = categorySwitch.checked,
        interactionSource = interactionSource,
        indication = null,
        enabled = categorySwitch.enabled,
        role = Role.Switch,
        onValueChange = categorySwitch.onCheckedChange,
      )
      .semantics { contentDescription = categorySwitch.contentDescription },
    contentAlignment = Alignment.Center,
  ) {
    EinkSwitch(
      checked = categorySwitch.checked,
      contentColor = contentColor,
      pressed = highlighted,
      enabled = categorySwitch.enabled,
    )
  }
}
