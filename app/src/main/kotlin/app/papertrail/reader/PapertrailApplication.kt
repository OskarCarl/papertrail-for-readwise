package app.papertrail.reader

import android.app.Application
import app.papertrail.reader.di.AppContainer

class PapertrailApplication : Application() {

  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
  }
}
