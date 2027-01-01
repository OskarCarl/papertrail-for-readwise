package app.papertrail.reader.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/** State for a single image, tracked by URL across recomposition and repagination. */
data class ReaderImageLoadState(
  /** Real image width in pixels, known after successful decode. */
  val widthPx: Int? = null,
  /** Real image height in pixels, known after successful decode. */
  val heightPx: Int? = null,
  /** Incremented on each tap-to-retry to re-trigger the load effect. */
  val retryCount: Int = 0,
)

/**
 * Tracks load state for all images in the current article, keyed by URL.
 *
 * When an image finishes loading with real dimensions, the state update triggers
 * recomposition, which re-runs measurement and repagination (ADR-0024). The pagination
 * engine uses the real dimensions (via [LoadedImageDimensions]) when available instead of
 * the HTML-declared or default aspect ratio.
 */
class ReaderImageStateStore {
  private val states = mutableStateMapOf<String, ReaderImageLoadState>()

  fun stateFor(url: String): ReaderImageLoadState = states[url] ?: ReaderImageLoadState()

  fun update(url: String, transform: (ReaderImageLoadState) -> ReaderImageLoadState) {
    states[url] = transform(states[url] ?: ReaderImageLoadState())
  }
}

/** CompositionLocal for the image state store, scoped to the current article. */
val LocalReaderImageStateStore = staticCompositionLocalOf<ReaderImageStateStore> {
  error("ReaderImageStateStore not provided")
}

@Composable
fun rememberReaderImageStateStore(articleId: String): ReaderImageStateStore =
  remember(articleId) { ReaderImageStateStore() }
