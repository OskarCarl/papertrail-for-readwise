package app.papertrail.reader

import android.app.Application
import app.papertrail.reader.data.image.createReaderImageLoader
import app.papertrail.reader.di.AppContainer
import app.papertrail.reader.di.createAppContainer
import coil3.SingletonImageLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PapertrailApplication : Application() {

  lateinit var container: AppContainer
    private set

  internal val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onCreate() {
    super.onCreate()
    // Reader-view image decoding: SVG support via AndroidSVG, Coil disk cache disabled
    // (ReaderImageStore owns persistence) — ADR-0021, ADR-0023.
    SingletonImageLoader.setSafe { createReaderImageLoader(it) }
    container = createAppContainer(this)
    // Cache reconciliation is best-effort; a damaged cache must not crash app launch.
    applicationScope.launch {
      try {
        container.articleRepository.refresh()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // The user can retry from the Main View. Do not log paths or account data (ADR-0006).
      }
    }
  }
}
