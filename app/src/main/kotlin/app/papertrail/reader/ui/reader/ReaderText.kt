package app.papertrail.reader.ui.reader

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.papertrail.reader.settings.ReaderSettings
import java.util.concurrent.locks.ReentrantLock
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val TRAILING_GAP = 12.dp

/**
 * Serializes access to [TextMeasurer], which is not thread-safe. Reader View measures text from
 * background coroutines on [Dispatchers.Default]; without this lock, overlapping coroutines could
 * corrupt the measurer's internal cache. All measurement flows through [withMeasure].
 */
class ReaderTextMeasurementSession(private val textMeasurer: TextMeasurer) {
  private val lock = ReentrantLock()

  fun <T> withMeasure(block: () -> T): T {
    lock.lock()
    try {
      return block()
    } finally {
      lock.unlock()
    }
  }
}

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

  // Image blocks render as placeholders, not text (ADR-0021).
  if (block.kind == ReaderBlockKind.IMAGE && block.image != null) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          top = if (pageBlock.showTopChrome) metrics.spaceBefore else 0.dp,
          bottom = if (pageBlock.showBottomChrome) metrics.spaceAfter else 0.dp,
        ),
    ) {
      ReaderImageBlock(image = block.image)
    }
    return
  }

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
      val style = readerTextStyle(block, settings, fontFamily)
      val extraLine = if (block.trailing != null && pageBlock.trailingOnOwnLine) {
        with(LocalDensity.current) { style.lineHeight.toDp() }
      } else {
        0.dp
      }
      BasicText(
        text = pageBlock.text,
        modifier = Modifier
          .fillMaxWidth()
          .padding(
            start = metrics.contentPadding + metrics.borderWidth,
            end = metrics.contentPadding +
              (if (metrics.startBorderOnly) 0.dp else metrics.borderWidth) +
              with(LocalDensity.current) { pageBlock.endInsetPx.toDp() },
            top = if (pageBlock.showTopChrome) metrics.contentPadding else 0.dp,
            bottom = (if (pageBlock.showBottomChrome) metrics.contentPadding else 0.dp) +
              extraLine,
          ),
        style = style,
        softWrap = true,
        overflow = TextOverflow.Clip,
        onTextLayout = onTextLayout ?: {},
      )
      if (block.trailing != null) {
        BasicText(
          text = block.trailing,
          modifier = Modifier.align(Alignment.BottomEnd),
          style = style,
          softWrap = false,
        )
      }
    }
  }
}

private fun TextLayoutResult.toReaderLines(offset: Int): List<ReaderTextLine> =
  (0 until lineCount).map { index ->
    val top = if (index == 0) 0f else getLineTop(index)
    val bottom = if (index == lineCount - 1) size.height.toFloat() else getLineBottom(index)
    ReaderTextLine(
      start = offset + getLineStart(index),
      end = offset + getLineEnd(index),
      heightPx = (bottom - top).roundToInt(),
    )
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
  val session = remember(textMeasurer) { ReaderTextMeasurementSession(textMeasurer) }
  return produceState<List<MeasuredReaderBlock>?>(
    initialValue = null,
    blocks,
    settings,
    fontFamily,
    availableTextWidthPx,
    density,
    session,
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
          val verticalBorder = if (metrics.startBorderOnly) 0.dp else metrics.borderWidth
          val topChromePx = (
            metrics.spaceBefore + metrics.contentPadding + verticalBorder
            ).roundToPx()
          val bottomChromePx = (
            metrics.spaceAfter + metrics.contentPadding + verticalBorder
            ).roundToPx()

          // Images are atomic blocks: a single "line" spanning the full image height.
          // They never split across pages (ADR-0012, ADR-0024) and never re-wrap.
          // Vertical spacing comes solely from topChromePx/bottomChromePx (block metrics);
          // ReaderImageBlock adds no extra padding, so measured and rendered heights match.
          if (block.kind == ReaderBlockKind.IMAGE && block.image != null) {
            val maxImageWidth = (availableTextWidthPx - horizontalChrome).coerceAtLeast(1)
            val imageHeightPx = (maxImageWidth / block.image.aspectRatio).toInt()
            // Caption height uses the same line height and spacing as the rendered
            // MaterialTheme.typography.bodySmall caption in ReaderImageBlock.
            val captionHeightPx = if (block.image.alt.isNotEmpty()) {
              IMAGE_CAPTION_LINE_HEIGHT.toPx().roundToInt() + IMAGE_CAPTION_SPACE.roundToPx()
            } else {
              0
            }
            val totalHeight = imageHeightPx + captionHeightPx
            return@with MeasuredReaderBlock(
              block = block,
              lines = listOf(
                ReaderTextLine(start = 0, end = block.text.length, heightPx = totalHeight),
              ),
              topChromePx = topChromePx,
              bottomChromePx = bottomChromePx,
              layoutFrom = null, // Images never re-wrap around floating buttons.
            )
          }

          val style = readerTextStyle(block, settings, fontFamily)
          val maxTextWidth = (availableTextWidthPx - horizontalChrome).coerceAtLeast(1)
          val layout = session.withMeasure {
            textMeasurer.measure(
              text = block.text,
              style = style,
              overflow = TextOverflow.Clip,
              softWrap = true,
              maxLines = Int.MAX_VALUE,
              constraints = Constraints(maxWidth = maxTextWidth),
            )
          }
          val trailingOnOwnLine = block.trailing?.let { trailing ->
            if (layout.lineCount == 0) {
              // Empty text (e.g. blank author with reading time): trailing always gets its own line.
              true
            } else {
              val trailingWidth = session.withMeasure {
                textMeasurer.measure(trailing, style, softWrap = false).size.width
              }
              layout.getLineRight(layout.lineCount - 1) + TRAILING_GAP.roundToPx() +
                trailingWidth > maxTextWidth
            }
          } ?: false
          val textLines = layout.toReaderLines(offset = 0)
          val lines = if (trailingOnOwnLine) {
            textLines + ReaderTextLine(
              start = block.text.length,
              end = block.text.length,
              heightPx = style.lineHeight.roundToPx(),
            )
          } else {
            textLines
          }
          MeasuredReaderBlock(
            block = block,
            lines = lines,
            trailingOnOwnLine = trailingOnOwnLine,
            topChromePx = topChromePx,
            bottomChromePx = bottomChromePx,
            layoutFrom = { offset, insetPx ->
              session.withMeasure {
                textMeasurer.measure(
                  text = block.text.subSequence(offset, block.text.length),
                  style = style,
                  overflow = TextOverflow.Clip,
                  softWrap = true,
                  maxLines = Int.MAX_VALUE,
                  constraints = Constraints(maxWidth = (maxTextWidth - insetPx).coerceAtLeast(1)),
                ).toReaderLines(offset)
              }
            },
          )
        }
      }
    }
  }.value
}
