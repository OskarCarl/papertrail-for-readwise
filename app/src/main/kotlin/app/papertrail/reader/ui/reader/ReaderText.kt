package app.papertrail.reader.ui.reader

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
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
import app.papertrail.reader.data.image.ReaderImageStore
import app.papertrail.reader.settings.ReaderSettings
import java.util.concurrent.locks.ReentrantLock
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val TRAILING_GAP = 12.dp

/**
 * Maximum factor by which an image may be upscaled beyond its intrinsic pixel width.
 * Decorative images are often small; larger upscales look blurry on e-ink (ADR-0024).
 */
internal const val MAX_IMAGE_UPSCALE = 1.5f

/**
 * Height budget for a placeholder whose image size is unknown (no loaded dimensions and no
 * HTML-declared width/height), as a fraction of the page height. Unknown-size images get a
 * small placeholder instead of a full-width box (ADR-0049).
 */
internal const val UNKNOWN_SIZE_PLACEHOLDER_PAGE_FRACTION = 0.1f

/** Real pixel dimensions of a loaded image, fed back into measurement for repagination. */
internal data class LoadedImageDimensions(val widthPx: Int, val heightPx: Int) {
  val aspectRatio: Float get() = widthPx.toFloat() / heightPx.toFloat()
}

/**
 * Display width in pixels for an image block, shared by measurement and rendering so the
 * measured height always matches what is drawn.
 *
 * Three caps apply, the smallest wins:
 * - the available text width;
 * - the page height: the image (plus caption and block chrome) must fit on a single page
 *   (ADR-0024), so the width is derived from the aspect ratio and the remaining height;
 *   when the image size is unknown ([sizeKnown] is false), the height budget shrinks to
 *   [UNKNOWN_SIZE_PLACEHOLDER_PAGE_FRACTION] of the page, but never below
 *   [minContentHeightPx] plus chrome and caption, so the placeholder content (icon and
 *   tap-to-retry text) always fits;
 * - the upscale cap: never more than [MAX_IMAGE_UPSCALE] times the intrinsic width, when known
 *   (real pixels once loaded, otherwise the HTML-declared width).
 */
internal fun resolveImageDisplayWidthPx(
  availableTextWidthPx: Int,
  availablePageHeightPx: Int,
  topChromePx: Int,
  bottomChromePx: Int,
  captionHeightPx: Int,
  aspectRatio: Float,
  intrinsicWidthPx: Int?,
  sizeKnown: Boolean = true,
  minContentHeightPx: Int = 0,
): Int {
  val maxWidthByText = availableTextWidthPx.coerceAtLeast(1)
  val heightBudgetPx = if (sizeKnown) {
    availablePageHeightPx
  } else {
    minOf(
      maxOf(
        (availablePageHeightPx * UNKNOWN_SIZE_PLACEHOLDER_PAGE_FRACTION).toInt(),
        minContentHeightPx + topChromePx + bottomChromePx + captionHeightPx,
      ),
      availablePageHeightPx,
    )
  }
  val maxHeightByPage = (
    heightBudgetPx - topChromePx - bottomChromePx - captionHeightPx
    ).coerceAtLeast(1)
  val maxWidthByPage = (maxHeightByPage * aspectRatio).toInt().coerceAtLeast(1)
  val maxWidthByUpscale = intrinsicWidthPx
    ?.let { (it * MAX_IMAGE_UPSCALE).toInt().coerceAtLeast(1) }
    ?: Int.MAX_VALUE
  return minOf(maxWidthByText, maxWidthByPage, maxWidthByUpscale)
}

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
  imageStore: ReaderImageStore? = null,
  articleId: String = "",
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = settings.horizontalMarginsDp.dp),
  ) {
    blocks.forEachIndexed { index, block ->
      // key() prevents Compose from reusing a slot across different blocks after
      // repagination — an unkeyed slot could flash the previous block's image state.
      // Index is part of the key so identical duplicate blocks don't collide.
      key(block, index) {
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
          imageStore = imageStore,
          articleId = articleId,
        )
      }
    }
  }
}

@Composable
internal fun ReaderPageText(
  blocks: List<ReaderPageBlock>,
  settings: ReaderSettings,
  fontFamily: FontFamily,
  imageStore: ReaderImageStore? = null,
  articleId: String = "",
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = settings.horizontalMarginsDp.dp),
  ) {
    blocks.forEachIndexed { index, pageBlock ->
      // key() prevents Compose from reusing a slot across different blocks after
      // repagination — an unkeyed slot could flash the previous block's image state.
      // Index is part of the key so identical duplicate blocks don't collide.
      key(pageBlock.block, index) {
        ReaderBlockView(
          pageBlock = pageBlock,
          settings = settings,
          fontFamily = fontFamily,
          imageStore = imageStore,
          articleId = articleId,
        )
      }
    }
  }
}

@Composable
internal fun ReaderBlockView(
  pageBlock: ReaderPageBlock,
  settings: ReaderSettings,
  fontFamily: FontFamily,
  imageStore: ReaderImageStore? = null,
  articleId: String = "",
  onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
  val block = pageBlock.block
  val metrics = readerBlockMetrics(block)

  // Image blocks render via Coil with placeholder fallback (ADR-0021, ADR-0023).
  if (block.kind == ReaderBlockKind.IMAGE && block.image != null) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          top = if (pageBlock.showTopChrome) metrics.spaceBefore else 0.dp,
          bottom = if (pageBlock.showBottomChrome) metrics.spaceAfter else 0.dp,
        ),
    ) {
      if (imageStore != null) {
        ReaderImageBlock(
          image = block.image,
          imageStore = imageStore,
          articleId = articleId,
          imageWidthPx = pageBlock.imageWidthPx,
        )
      } else {
        // Preview/test context without image store — placeholder only.
        ReaderImagePlaceholder(
          image = block.image,
          imageWidthPx = pageBlock.imageWidthPx,
        )
      }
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
  availablePageHeightPx: Int,
  /** Map of image URL → real pixel dimensions. Triggers remeasurement when images load. */
  loadedImages: Map<String, LoadedImageDimensions> = emptyMap(),
): List<MeasuredReaderBlock>? {
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()
  val session = remember(textMeasurer) { ReaderTextMeasurementSession(textMeasurer) }
  // Caption style must match the rendered MaterialTheme.typography.bodySmall caption in
  // ReaderImageBlock exactly, so measured and rendered heights agree at any alt length.
  val captionStyle = MaterialTheme.typography.bodySmall
  return produceState<List<MeasuredReaderBlock>?>(
    initialValue = null,
    blocks,
    settings,
    fontFamily,
    availableTextWidthPx,
    availablePageHeightPx,
    density,
    session,
    loadedImages,
    captionStyle,
  ) {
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
          // When the image has loaded, its real dimensions replace the HTML-declared
          // ones, triggering repagination (ADR-0024). The display width is capped so the
          // image fits on a single page and is never upscaled beyond MAX_IMAGE_UPSCALE.
          if (block.kind == ReaderBlockKind.IMAGE && block.image != null) {
            val image = block.image
            val loaded = loadedImages[image.url]
            val effectiveAspectRatio = loaded?.aspectRatio ?: image.aspectRatio
            // Size is known once the image loaded or the HTML declared dimensions;
            // otherwise the placeholder stays small (ADR-0049).
            val sizeKnown = loaded != null || image.hasDeclaredSize
            // Caption height is measured with the same style and wrap width as the
            // rendered caption (fillMaxWidth Text in ReaderImageBlock), so alt text of
            // arbitrary length wraps identically in measurement and rendering.
            val captionHeightPx = if (image.alt.isNotEmpty()) {
              val captionLayout = session.withMeasure {
                textMeasurer.measure(
                  text = image.alt,
                  style = captionStyle,
                  softWrap = true,
                  maxLines = Int.MAX_VALUE,
                  constraints = Constraints(maxWidth = availableTextWidthPx.coerceAtLeast(1)),
                )
              }
              captionLayout.size.height + IMAGE_CAPTION_SPACE.roundToPx()
            } else {
              0
            }
            val imageWidthPx = resolveImageDisplayWidthPx(
              availableTextWidthPx = availableTextWidthPx - horizontalChrome,
              availablePageHeightPx = availablePageHeightPx,
              topChromePx = topChromePx,
              bottomChromePx = bottomChromePx,
              captionHeightPx = captionHeightPx,
              aspectRatio = effectiveAspectRatio,
              intrinsicWidthPx = loaded?.widthPx ?: image.widthPx,
              sizeKnown = sizeKnown,
              minContentHeightPx = MIN_PLACEHOLDER_HEIGHT.roundToPx(),
            )
            val imageHeightPx = (imageWidthPx / effectiveAspectRatio).toInt()
              // The rendered placeholder enforces MIN_PLACEHOLDER_HEIGHT (touch target,
              // ADR-0012); measurement must apply the same floor whenever the placeholder
              // is what renders (image not loaded), so measured and rendered heights agree.
              .coerceAtLeast(
                if (loaded == null) MIN_PLACEHOLDER_HEIGHT.roundToPx() else 0,
              )
            val totalHeight = imageHeightPx + captionHeightPx
            return@with MeasuredReaderBlock(
              block = block,
              lines = listOf(
                ReaderTextLine(start = 0, end = block.text.length, heightPx = totalHeight),
              ),
              topChromePx = topChromePx,
              bottomChromePx = bottomChromePx,
              layoutFrom = null, // Images never re-wrap around floating buttons.
              imageWidthPx = imageWidthPx,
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
