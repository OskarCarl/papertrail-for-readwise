package app.papertrail.reader.ui.reader

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.papertrail.reader.R
import app.papertrail.reader.ui.eink.EinkBlack

/** Border width for the e-ink placeholder (high contrast, ADR-0012). */
private val PLACEHOLDER_BORDER_WIDTH = 2.dp

/**
 * Space between the image placeholder and its caption.
 * Shared with [ReaderText.kt] measurement so rendered and measured heights match.
 */
internal val IMAGE_CAPTION_SPACE = 4.dp

/**
 * Line height of the caption text (MaterialTheme.typography.bodySmall).
 * Shared with [ReaderText.kt] measurement so rendered and measured heights match.
 */
internal val IMAGE_CAPTION_LINE_HEIGHT = 16.sp

/**
 * Renders an image block in the Reader View.
 *
 * When the image cannot be loaded (offline, failed, not yet cached), an e-ink-optimized
 * placeholder is shown instead: a solid black border with a centered image icon and an
 * optional caption. The placeholder is sized to the image's aspect ratio when known from
 * HTML width/height attributes, otherwise 16:9 (ADR-0021).
 *
 * Vertical spacing is controlled entirely by the block metrics in [ReaderTypography.kt]
 * (spaceBefore/spaceAfter); this composable adds no additional vertical padding so that
 * pagination measurement matches rendered height exactly.
 *
 * Tap-to-retry is not yet wired; that requires the ADR-0021/0023 download pipeline.
 */
@Composable
internal fun ReaderImageBlock(
  image: ReaderImage,
  modifier: Modifier = Modifier,
  onRetry: (() -> Unit)? = null,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    ReaderImagePlaceholder(
      image = image,
      onRetry = onRetry,
      modifier = Modifier.fillMaxWidth(),
    )
    if (image.alt.isNotEmpty()) {
      Text(
        text = image.alt,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
        color = EinkBlack,
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = IMAGE_CAPTION_SPACE),
      )
    }
  }
}

/**
 * E-ink-optimized image placeholder (ADR-0021, ADR-0012):
 * solid black border, centered image icon, aspect-ratio-aware sizing.
 */
@Composable
internal fun ReaderImagePlaceholder(
  image: ReaderImage,
  modifier: Modifier = Modifier,
  onRetry: (() -> Unit)? = null,
) {
  val description = if (image.alt.isNotEmpty()) {
    stringResource(R.string.reader_image_placeholder_description, image.alt)
  } else {
    stringResource(R.string.reader_image_placeholder)
  }
  Box(
    modifier = modifier
      .fillMaxWidth()
      .aspectRatio(image.aspectRatio)
      .border(PLACEHOLDER_BORDER_WIDTH, EinkBlack)
      .semantics { contentDescription = description }
      .then(
        if (onRetry != null) {
          Modifier.clickable(onClick = onRetry)
        } else {
          Modifier
        },
      ),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(16.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.Image,
        contentDescription = null,
        tint = EinkBlack,
        modifier = Modifier.size(48.dp),
      )
      if (onRetry != null) {
        Text(
          text = stringResource(R.string.reader_image_tap_to_retry),
          style = MaterialTheme.typography.bodySmall,
          textAlign = TextAlign.Center,
          color = EinkBlack,
          modifier = Modifier.padding(top = 8.dp),
        )
      }
    }
  }
}
