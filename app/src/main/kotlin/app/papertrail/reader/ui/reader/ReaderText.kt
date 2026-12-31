package app.papertrail.reader.ui.reader

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.papertrail.reader.settings.ReaderSettings
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shared article text rendering for Reader View and the future deterministic Settings preview. */
@Composable
fun ReaderArticleText(
  blocks: List<ReaderBlock>,
  settings: ReaderSettings,
  fontFamily: FontFamily,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = settings.horizontalMarginsDp.dp),
  ) {
    blocks.forEach { block ->
      ReaderBlockView(
        pageBlock = ReaderPageBlock(
          block = block,
          text = block.text,
          showTopChrome = true,
          showBottomChrome = true,
          heightPx = 0,
        ),
        settings = settings,
        fontFamily = fontFamily,
      )
    }
  }
}

@Composable
internal fun ReaderPageText(
  blocks: List<ReaderPageBlock>,
  settings: ReaderSettings,
  fontFamily: FontFamily,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = settings.horizontalMarginsDp.dp),
  ) {
    blocks.forEach { block ->
      ReaderBlockView(
        pageBlock = block,
        settings = settings,
        fontFamily = fontFamily,
      )
    }
  }
}

@Composable
internal fun ReaderBlockView(
  pageBlock: ReaderPageBlock,
  settings: ReaderSettings,
  fontFamily: FontFamily,
  onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
  val block = pageBlock.block
  val metrics = readerBlockMetrics(block)
  val borderColor = Color.Black
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = metrics.horizontalInset)
      .padding(
        top = if (pageBlock.showTopChrome) metrics.spaceBefore else 0.dp,
        bottom = if (pageBlock.showBottomChrome) metrics.spaceAfter else 0.dp,
      ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .then(
          if (metrics.borderWidth > 0.dp && metrics.startBorderOnly) {
            Modifier.drawBehind {
              val width = metrics.borderWidth.toPx()
              drawRect(
                color = borderColor,
                topLeft = Offset.Zero,
                size = Size(width, size.height),
              )
            }
          } else if (metrics.borderWidth > 0.dp) {
            Modifier.border(metrics.borderWidth, borderColor)
          } else {
            Modifier
          },
        ),
    ) {
      BasicText(
        text = pageBlock.text,
        modifier = Modifier
          .fillMaxWidth()
          .padding(
            start = metrics.contentPadding + metrics.borderWidth,
            end = metrics.contentPadding +
              if (metrics.startBorderOnly) 0.dp else metrics.borderWidth,
            top = if (pageBlock.showTopChrome) metrics.contentPadding else 0.dp,
            bottom = if (pageBlock.showBottomChrome) metrics.contentPadding else 0.dp,
          ),
        style = readerTextStyle(block, settings, fontFamily),
        softWrap = true,
        overflow = TextOverflow.Clip,
        onTextLayout = onTextLayout ?: {},
      )
    }
  }
}

@Composable
internal fun rememberMeasuredReaderBlocks(
  blocks: List<ReaderBlock>,
  settings: ReaderSettings,
  fontFamily: FontFamily,
  availableTextWidthPx: Int,
): List<MeasuredReaderBlock>? {
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()
  return produceState<List<MeasuredReaderBlock>?>(
    initialValue = null,
    blocks,
    settings,
    fontFamily,
    availableTextWidthPx,
    density,
    textMeasurer,
  ) {
    value = null
    value = withContext(Dispatchers.Default) {
      blocks.map { block ->
        val metrics = readerBlockMetrics(block)
        with(density) {
          val horizontalBorder = if (metrics.startBorderOnly) {
            metrics.borderWidth
          } else {
            metrics.borderWidth * 2
          }
          val horizontalChrome = (
            metrics.horizontalInset + metrics.contentPadding * 2 + horizontalBorder
            ).roundToPx()
          val layout = textMeasurer.measure(
            text = block.text,
            style = readerTextStyle(block, settings, fontFamily),
            overflow = TextOverflow.Clip,
            softWrap = true,
            maxLines = Int.MAX_VALUE,
            constraints = Constraints(
              maxWidth = (availableTextWidthPx - horizontalChrome).coerceAtLeast(1),
            ),
          )
          val lines = (0 until layout.lineCount).map { index ->
            val top = if (index == 0) 0f else layout.getLineTop(index)
            val bottom = if (index == layout.lineCount - 1) {
              layout.size.height.toFloat()
            } else {
              layout.getLineBottom(index)
            }
            ReaderTextLine(
              start = layout.getLineStart(index),
              end = layout.getLineEnd(index),
              heightPx = (bottom - top).roundToInt(),
            )
          }
          val verticalBorder = if (metrics.startBorderOnly) 0.dp else metrics.borderWidth
          MeasuredReaderBlock(
            block = block,
            lines = lines,
            topChromePx = (
              metrics.spaceBefore + metrics.contentPadding + verticalBorder
              ).roundToPx(),
            bottomChromePx = (
              metrics.spaceAfter + metrics.contentPadding + verticalBorder
              ).roundToPx(),
          )
        }
      }
    }
  }.value
}
