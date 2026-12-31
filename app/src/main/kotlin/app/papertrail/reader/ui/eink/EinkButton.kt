package app.papertrail.reader.ui.eink

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withTimeout

internal data class EinkButtonColors(val border: Color, val icon: Color, val text: Color)

internal fun einkButtonColors(enabled: Boolean, highlighted: Boolean): EinkButtonColors {
  val contentColor = if (highlighted) EinkWhite else EinkBlack
  return EinkButtonColors(
    border = if (enabled) EinkBlack else EinkDisabledContent,
    icon = if (enabled) contentColor else EinkDisabledContent,
    text = contentColor,
  )
}

/** Outlined text/icon button with non-animated, monochrome press feedback. */
@Composable
internal fun EinkButton(
  text: String? = null,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
  longPressTimeoutMillis: Long = 2_000L,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  shape: Shape = EinkFullRoundShape,
  contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
  icon: ImageVector? = null,
  iconContentDescription: String? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val highlighted = enabled && pressed
  val clickModifier = if (onLongClick == null) {
    Modifier.clickable(
      interactionSource = interactionSource,
      indication = null,
      enabled = enabled,
      role = Role.Button,
      onClick = onClick,
    )
  } else {
    Modifier.longClickable(
      enabled = enabled,
      interactionSource = interactionSource,
      onClickAction = onClick,
      onLongClickAction = onLongClick,
      timeoutMillis = longPressTimeoutMillis,
    )
  }

  val colors = einkButtonColors(enabled = enabled, highlighted = highlighted)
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
        color = colors.border,
        shape = shape,
      )
      .then(clickModifier)
      .padding(contentPadding),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = iconContentDescription,
          tint = colors.icon,
          modifier = Modifier.size(24.dp),
        )
        if (text != null) Spacer(Modifier.width(8.dp))
      }
      if (text != null) {
        Text(
          text = text,
          color = colors.text,
          style = MaterialTheme.typography.labelLarge,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

/** Touch handling with an explicit long-press timeout; semantics remain accessible. */
@Composable
private fun Modifier.longClickable(
  enabled: Boolean,
  interactionSource: MutableInteractionSource,
  onClickAction: () -> Unit,
  onLongClickAction: () -> Unit,
  timeoutMillis: Long,
): Modifier {
  val currentOnClick = rememberUpdatedState(onClickAction)
  val currentOnLongClick = rememberUpdatedState(onLongClickAction)

  return this
    .semantics(mergeDescendants = true) {
      role = Role.Button
      if (enabled) {
        onClick {
          currentOnClick.value()
          true
        }
        onLongClick {
          currentOnLongClick.value()
          true
        }
      } else {
        disabled()
      }
    }
    .pointerInput(enabled, interactionSource, timeoutMillis) {
      if (!enabled) return@pointerInput
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        val press = PressInteraction.Press(down.position)
        interactionSource.tryEmit(press)
        var pressReleased = false
        try {
          var longPressTriggered = false
          val up = try {
            withTimeout(timeoutMillis) { waitForUpOrCancellation() }
          } catch (_: PointerEventTimeoutCancellationException) {
            longPressTriggered = true
            currentOnLongClick.value()
            waitForUpOrCancellation()
          }
          up?.consume()
          if (up != null) {
            interactionSource.tryEmit(PressInteraction.Release(press))
            pressReleased = true
          }
          if (!longPressTriggered && up != null) {
            currentOnClick.value()
          }
        } finally {
          if (!pressReleased) {
            interactionSource.tryEmit(PressInteraction.Cancel(press))
          }
        }
      }
    }
}
