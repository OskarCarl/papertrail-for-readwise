package app.papertrail.reader.ui.eink

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val SegmentedBorderWidth = 1.dp
private val SegmentedDividerWidth = 1.dp
private val SegmentedMinWidth = 48.dp
private val SegmentedMinHeight = 48.dp
private val SegmentedHorizontalPadding = 12.dp
private val SegmentedCheckmarkSize = 18.dp
private val SegmentedCheckmarkGap = 8.dp

internal data class EinkSegmentedOption<T>(val value: T, val label: String)

/** A single-choice segmented button that uses [fallback] when its widest state cannot fit. */
@Composable
internal fun <T> EinkSingleChoiceSegmentedButton(
  options: List<EinkSegmentedOption<T>>,
  selected: T?,
  onSelected: (T) -> Unit,
  fallback: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  label: String? = null,
) {
  require(options.isNotEmpty()) { "A segmented button needs at least one option" }

  val density = LocalDensity.current
  val layoutDirection = LocalLayoutDirection.current
  val textMeasurer = rememberTextMeasurer()
  val textStyle = MaterialTheme.typography.labelLarge
  val settingLabelStyle = MaterialTheme.typography.bodyLarge
  val labelWidths = remember(options, textStyle, textMeasurer, density, layoutDirection) {
    options.map { option ->
      with(density) {
        textMeasurer.measure(
          text = option.label,
          style = textStyle,
          layoutDirection = layoutDirection,
          maxLines = 1,
          softWrap = false,
        ).size.width.toDp()
      }
    }
  }
  val settingLabelWidth = remember(
    label,
    settingLabelStyle,
    textMeasurer,
    density,
    layoutDirection,
  ) {
    if (label == null) {
      0.dp
    } else {
      with(density) {
        textMeasurer.measure(
          text = label,
          style = settingLabelStyle,
          layoutDirection = layoutDirection,
          maxLines = 1,
          softWrap = false,
        ).size.width.toDp()
      }
    }
  }
  val requiredWidth = einkSingleChoiceSegmentedButtonWidth(labelWidths)
  val labelSpace = if (label == null) 0.dp else settingLabelWidth + 16.dp
  val segmentWidths = options.mapIndexed { index, option ->
    einkSegmentWidth(
      labelWidth = labelWidths[index],
      selected = option.value == selected,
    )
  }

  BoxWithConstraints(
    modifier = modifier.fillMaxWidth().semantics {
      if (label != null) contentDescription = label
    },
  ) {
    if (requiredWidth + labelSpace <= maxWidth) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (label != null) {
          Text(
            text = label,
            color = EinkBlack,
            style = settingLabelStyle,
            modifier = Modifier.padding(end = 16.dp, top = 8.dp, bottom = 8.dp),
          )
        }
        Spacer(modifier = Modifier.weight(1f))
        Row(
          modifier = Modifier
            .width(requiredWidth)
            .selectableGroup()
            .height(IntrinsicSize.Min)
            .clip(EinkFullRoundShape)
            .background(EinkWhite)
            .border(
              width = SegmentedBorderWidth,
              color = einkSegmentedStrokeColor(enabled),
              shape = EinkFullRoundShape,
            ),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          options.forEachIndexed { index, option ->
            if (index > 0) {
              Spacer(
                modifier = Modifier
                  .fillMaxHeight()
                  .width(SegmentedDividerWidth)
                  .background(einkSegmentedStrokeColor(enabled)),
              )
            }
            key(option.value) {
              EinkSegment(
                label = option.label,
                selected = option.value == selected,
                enabled = enabled,
                onClick = { onSelected(option.value) },
                textStyle = textStyle,
                modifier = Modifier.weight(segmentWidths[index].value),
              )
            }
          }
        }
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (label == null) {
          Spacer(modifier = Modifier.weight(1f))
        } else {
          Text(
            text = label,
            color = EinkBlack,
            style = settingLabelStyle,
            modifier = Modifier.weight(1f).padding(end = 16.dp, top = 8.dp, bottom = 8.dp),
          )
        }
        fallback()
      }
    }
  }
}

@Composable
private fun EinkSegment(
  label: String,
  selected: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  textStyle: TextStyle,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val contentColor = einkSegmentContentColor(enabled = enabled, pressed = pressed)

  Row(
    modifier = modifier
      .defaultMinSize(minWidth = SegmentedMinWidth, minHeight = SegmentedMinHeight)
      .einkPressHighlight(
        pressed = pressed,
        shape = RectangleShape,
        enabled = enabled,
      )
      .selectable(
        selected = selected,
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.RadioButton,
        onClick = onClick,
      )
      .padding(horizontal = SegmentedHorizontalPadding, vertical = 4.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (selected) {
      Icon(
        imageVector = Icons.Outlined.Check,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(SegmentedCheckmarkSize),
      )
      Spacer(modifier = Modifier.width(SegmentedCheckmarkGap))
    }
    Text(
      text = label,
      color = contentColor,
      style = textStyle,
      maxLines = 1,
      softWrap = false,
    )
  }
}

internal fun einkSegmentContentColor(enabled: Boolean, pressed: Boolean): Color = when {
  !enabled -> EinkDisabledContent
  pressed -> EinkWhite
  else -> EinkBlack
}

internal fun einkSegmentedStrokeColor(enabled: Boolean): Color =
  if (enabled) EinkBlack else EinkDisabledContent

private fun einkSegmentWidth(labelWidth: Dp, selected: Boolean): Dp {
  val checkmarkWidth = if (selected) SegmentedCheckmarkSize + SegmentedCheckmarkGap else 0.dp
  return maxOf(
    SegmentedMinWidth,
    labelWidth + SegmentedHorizontalPadding * 2 + checkmarkWidth,
  )
}

/** Width for the widest allowed single-choice state, including one checkmark. */
internal fun einkSingleChoiceSegmentedButtonWidth(labelWidths: List<Dp>): Dp {
  require(labelWidths.isNotEmpty()) { "A segmented button needs at least one label" }

  val widestSegmentsWidth = labelWidths.indices.maxOf { selectedIndex ->
    labelWidths.mapIndexed { index, labelWidth ->
      einkSegmentWidth(labelWidth, selected = index == selectedIndex)
    }.fold(0.dp) { total, width -> total + width }
  }

  return widestSegmentsWidth + SegmentedDividerWidth * (labelWidths.size - 1) +
    SegmentedBorderWidth * 2
}
