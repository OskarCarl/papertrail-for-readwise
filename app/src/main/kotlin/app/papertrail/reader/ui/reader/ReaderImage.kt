package app.papertrail.reader.ui.reader

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.papertrail.reader.R
import app.papertrail.reader.data.image.ReaderImageStore
import app.papertrail.reader.ui.eink.EinkBlack
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import java.io.File

/** Border width for the e-ink placeholder (high contrast, ADR-0012). */
private val PLACEHOLDER_BORDER_WIDTH = 2.dp

/**
 * Space between the image placeholder and its caption.
 * Shared with [ReaderText.kt] measurement so rendered and measured heights match.
 */
internal val IMAGE_CAPTION_SPACE = 4.dp

/**
 * Minimum placeholder box height so the icon and the "tap to retry" text always fit
 * (16dp padding + 48dp icon + 8dp + text line + 16dp padding + border, with margin).
 * Shared with [ReaderText.kt] measurement so unknown-size placeholders are never clipped.
 */
internal val MIN_PLACEHOLDER_HEIGHT = 112.dp

/**
 * Width modifier for image content: the measured display width when pagination provides one
 * (page-fit and upscale caps, ADR-0024), otherwise the full available width. Measurement and
 * rendering must agree, so the width is computed once in [rememberMeasuredReaderBlocks] and
 * carried here via [ReaderPageBlock.imageWidthPx].
 */
@Composable
private fun imageWidthModifier(imageWidthPx: Int?): Modifier {
  val widthDp = imageWidthPx?.let { with(LocalDensity.current) { it.toDp() } }
  return if (widthDp != null) Modifier.width(widthDp) else Modifier.fillMaxWidth()
}

/**
 * Renders an image block in the Reader View with Coil-based loading (ADR-0021, ADR-0023).
 *
 * Loading flow:
 * 1. Check [ReaderImageStore] cache → if hit, decode and display.
 * 2. If miss, show e-ink placeholder. Tap-to-retry triggers a validated download.
 * 3. On successful download, the image is cached and displayed; real dimensions are
 *    reported to [ReaderImageStateStore] which triggers repagination (ADR-0024).
 *
 * Vertical spacing is controlled entirely by the block metrics in [ReaderTypography.kt]
 * (spaceBefore/spaceAfter); this composable adds no additional vertical padding so that
 * pagination measurement matches rendered height exactly.
 */
@Composable
internal fun ReaderImageBlock(
  image: ReaderImage,
  imageStore: ReaderImageStore,
  articleId: String,
  imageWidthPx: Int? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val stateStore = LocalReaderImageStateStore.current
  val loadState = stateStore.stateFor(image.url)

  // The loaded image file, or null if not yet available.
  val imageFile by produceState<File?>(
    initialValue = null,
    key1 = image.url,
    key2 = loadState.retryCount,
  ) {
    if (loadState.retryCount > 0) {
      // Explicit retry (tap-to-retry). A retry from the error placeholder means the
      // cached file failed to decode — evict it so the retry re-downloads instead of
      // reloading the same corrupt bytes forever.
      imageStore.evict(image.url)
      val downloaded = imageStore.downloadAndCache(image.url, articleId)
      if (downloaded != null) {
        value = downloaded
      }
      return@produceState
    }

    // Not retrying — check cache first; on miss show the placeholder and wait for
    // an explicit retry (no automatic download without pre-fetch, ADR-0021).
    val cached = imageStore.getCached(image.url)
    if (cached != null) {
      value = cached
    }
  }

  /** Handles tap-to-retry with connectivity check (ADR-0021). */
  fun handleRetry() {
    if (!context.isNetworkAvailable()) {
      // Offline — show toast, do not attempt download (ADR-0021).
      Toast.makeText(
        context,
        context.getString(R.string.reader_image_offline),
        Toast.LENGTH_SHORT,
      ).show()
      return
    }
    stateStore.update(image.url) { state ->
      state.copy(retryCount = state.retryCount + 1)
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (imageFile != null) {
      // Image file is available — decode and display via Coil.
      // The incoming modifier is applied once, on the outer Column — not again here.
      ReaderLoadedImage(
        file = imageFile!!,
        image = image,
        stateStore = stateStore,
        onRetry = ::handleRetry,
        imageWidthPx = imageWidthPx,
        retryCount = loadState.retryCount,
      )
    } else {
      // Placeholder with tap-to-retry (ADR-0021).
      ReaderImagePlaceholder(
        image = image,
        onRetry = ::handleRetry,
        imageWidthPx = imageWidthPx,
      )
    }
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
 * Renders a successfully loaded image via Coil, reporting real dimensions
 * back to the state store for repagination (ADR-0024).
 */
@Composable
private fun ReaderLoadedImage(
  file: File,
  image: ReaderImage,
  stateStore: ReaderImageStateStore,
  onRetry: () -> Unit,
  imageWidthPx: Int? = null,
  retryCount: Int = 0,
) {
  val context = LocalContext.current
  var painterState by remember(file, retryCount) {
    mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
  }

  // Keyed on retryCount as well as the file: a retry re-downloads to the same
  // content-hash path, and an unchanged model would keep the stale (failed) painter.
  val request = remember(file, retryCount) {
    ImageRequest.Builder(context)
      .data(file)
      .diskCachePolicy(CachePolicy.DISABLED)
      .memoryCachePolicy(CachePolicy.ENABLED)
      .build()
  }

  // Track the painter state to detect successful load and extract dimensions.
  val painter = coil3.compose.rememberAsyncImagePainter(
    model = request,
    onState = { state -> painterState = state },
  )

  // Report real dimensions to the state store when the image loads successfully.
  LaunchedEffect(painterState) {
    val state = painterState
    if (state is AsyncImagePainter.State.Success) {
      val width = state.painter.intrinsicSize.width
      val height = state.painter.intrinsicSize.height
      if (width > 0 && height > 0 && !width.isInfinite() && !height.isInfinite()) {
        stateStore.update(image.url) {
          it.copy(
            widthPx = width.toInt(),
            heightPx = height.toInt(),
          )
        }
      }
    }
  }

  when (val state = painterState) {
    is AsyncImagePainter.State.Success -> {
      val width = state.painter.intrinsicSize.width
      val height = state.painter.intrinsicSize.height
      val aspectRatio = if (width > 0 && height > 0 &&
        !width.isInfinite() && !height.isInfinite()
      ) {
        width / height
      } else {
        image.aspectRatio
      }
      Box(
        modifier = Modifier
          .then(imageWidthModifier(imageWidthPx))
          .aspectRatio(aspectRatio),
        contentAlignment = Alignment.Center,
      ) {
        androidx.compose.foundation.Image(
          painter = state.painter,
          // Empty alt means decorative — null description, not the placeholder string.
          contentDescription = if (image.alt.isNotEmpty()) image.alt else null,
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    is AsyncImagePainter.State.Error -> {
      ReaderImagePlaceholder(
        image = image,
        onRetry = onRetry,
        imageWidthPx = imageWidthPx,
      )
    }

    else -> {
      // Loading or Empty — show placeholder.
      ReaderImagePlaceholder(
        image = image,
        imageWidthPx = imageWidthPx,
      )
    }
  }
}

/**
 * E-ink-optimized image placeholder (ADR-0021, ADR-0012):
 * solid black border, centered image icon, aspect-ratio-aware sizing.
 * Minimum 48dp touch target for tap-to-retry.
 */
@Composable
internal fun ReaderImagePlaceholder(
  image: ReaderImage,
  modifier: Modifier = Modifier,
  onRetry: (() -> Unit)? = null,
  imageWidthPx: Int? = null,
) {
  val description = if (image.alt.isNotEmpty()) {
    stringResource(R.string.reader_image_placeholder_description, image.alt)
  } else {
    stringResource(R.string.reader_image_placeholder)
  }
  Box(
    modifier = modifier
      .then(imageWidthModifier(imageWidthPx))
      // heightIn must precede aspectRatio: aspectRatio coerces its computed height into
      // the incoming constraints, so the minimum is only honored when set first.
      // Guarantees the 48dp+ touch target even for very wide aspect ratios (ADR-0012).
      .heightIn(min = MIN_PLACEHOLDER_HEIGHT)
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

/**
 * Returns true if the device has an active network connection (ADR-0018/ADR-0021).
 * Deliberately does NOT require NET_CAPABILITY_VALIDATED: on connections where the
 * captive-portal probe does not pass a working network would be reported offline,
 * and tap-to-retry is the only download path — images would never load. A genuinely
 * failed download still lands on the error placeholder.
 */
private fun Context.isNetworkAvailable(): Boolean {
  val connectivityManager =
    getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return false
  val network = connectivityManager.activeNetwork ?: return false
  val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
  return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
