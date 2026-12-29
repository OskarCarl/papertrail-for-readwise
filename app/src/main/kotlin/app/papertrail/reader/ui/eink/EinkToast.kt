package app.papertrail.reader.ui.eink

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val EinkToastMinHeight = 56.dp
private val EinkToastHorizontalPadding = 24.dp
private val EinkToastVerticalPadding = 12.dp

/** A high-contrast, non-animated toast with a pill shape for single-line text. */
@Composable
internal fun EinkToast(text: String, modifier: Modifier = Modifier) {
  val density = LocalDensity.current
  val layoutDirection = LocalLayoutDirection.current
  val textMeasurer = rememberTextMeasurer()
  val textStyle = MaterialTheme.typography.bodyLarge.copy(
    color = EinkBlack,
    textAlign = TextAlign.Center,
  )

  BoxWithConstraints(modifier = modifier) {
    val maxTextWidth = (maxWidth - EinkToastHorizontalPadding * 2).coerceAtLeast(0.dp)
    val maxTextWidthPx = with(density) { maxTextWidth.roundToPx() }
    val textLayout = remember(
      text,
      textStyle,
      textMeasurer,
      maxTextWidthPx,
      density,
      layoutDirection,
    ) {
      textMeasurer.measure(
        text = text,
        style = textStyle,
        layoutDirection = layoutDirection,
        constraints = Constraints(maxWidth = maxTextWidthPx),
      )
    }
    val singleLineTextHeight = remember(
      text,
      textStyle,
      textMeasurer,
      density,
      layoutDirection,
    ) {
      with(density) {
        textMeasurer.measure(
          text = text,
          style = textStyle,
          layoutDirection = layoutDirection,
          maxLines = 1,
        ).size.height.toDp()
      }
    }
    val shape = if (textLayout.lineCount == 1) EinkFullRoundShape else EinkControlShape

    Box(
      modifier = Modifier
        .padding(bottom = einkToastBottomGap(singleLineTextHeight))
        .semantics { liveRegion = LiveRegionMode.Polite }
        .defaultMinSize(minHeight = EinkToastMinHeight)
        .background(color = EinkWhite, shape = shape)
        .border(width = 2.dp, color = EinkBlack, shape = shape)
        .padding(
          horizontal = EinkToastHorizontalPadding,
          vertical = EinkToastVerticalPadding,
        ),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = text,
        style = textStyle,
      )
    }
  }
}

internal fun einkToastBottomGap(singleLineTextHeight: Dp): Dp {
  val singleLinePillHeight = maxOf(
    EinkToastMinHeight,
    singleLineTextHeight + EinkToastVerticalPadding * 2,
  )
  return singleLinePillHeight / 2
}
