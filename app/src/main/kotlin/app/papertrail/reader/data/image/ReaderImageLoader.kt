package app.papertrail.reader.data.image

import android.content.Context
import coil3.ImageLoader
import coil3.request.CachePolicy
import coil3.svg.SvgDecoder

/**
 * Creates the Coil [ImageLoader] for reader-view images (ADR-0021, ADR-0023).
 *
 * Coil's role is **decoder + memory cache only**. The disk cache is **disabled** —
 * [ReaderImageStore] owns persistence (files in `filesDir/images` + Room metadata).
 * Two independent disk caches with separate eviction policies would fight each other.
 *
 * Network fetching is NOT handled by Coil — [ReaderImageStore] performs all downloads
 * with full ADR-0023 validation (MIME + magic bytes, size/dimension caps, HTTPS-only,
 * redirect caps, timeouts). Coil decodes from the validated local files.
 *
 * SVG decoding uses AndroidSVG via `coil-svg` (Apache-2.0, no JS engine, XXE fixed
 * in AndroidSVG ≥ 1.3). SVG sanitization happens in [ReaderImageStore] before caching.
 */
fun createReaderImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
  .components {
    add(SvgDecoder.Factory())
  }
  .memoryCachePolicy(CachePolicy.ENABLED)
  .diskCachePolicy(CachePolicy.DISABLED)
  .networkCachePolicy(CachePolicy.DISABLED)
  .build()
