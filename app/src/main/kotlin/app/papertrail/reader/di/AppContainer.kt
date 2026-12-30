package app.papertrail.reader.di

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.datastore.preferences.preferencesDataStore
import app.papertrail.reader.auth.AccountDataWipe
import app.papertrail.reader.auth.AuthRepository
import app.papertrail.reader.auth.OAuthAuthRepository
import app.papertrail.reader.auth.OAuthClient
import app.papertrail.reader.auth.TokenStorage
import app.papertrail.reader.data.ArticleRepository
import app.papertrail.reader.data.RoomArticleRepository
import app.papertrail.reader.data.SampleArticleHtmlProvider
import app.papertrail.reader.data.local.AppDatabase
import app.papertrail.reader.data.local.FileArticleContentStore
import app.papertrail.reader.settings.DataStoreSettingsRepository
import app.papertrail.reader.settings.SettingsRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import java.io.File
import kotlinx.serialization.json.Json

private val Context.settingsDataStore by preferencesDataStore(name = "papertrail-settings")

/** Simple manual dependency injection — no framework. */
class AppContainer(context: Context) {

  private val appContext = context.applicationContext
  private val isDebugBuild =
    (appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
  private val httpClient = HttpClient(Android) {
    install(ContentNegotiation) {
      json(Json { ignoreUnknownKeys = true })
    }
  }

  // Metadata remains in the backed-up Room DB; reproducible HTML is not backed up (ADR-0032).
  private val contentStore = FileArticleContentStore(
    File(appContext.noBackupFilesDir, "article-html"),
  )
  private val database = AppDatabase.getInstance(
    appContext,
    allowDestructiveMigration = isDebugBuild,
  )
  val articleRepository: ArticleRepository = RoomArticleRepository(
    articleDao = database.articleDao(),
    contentStore = contentStore,
    htmlProvider = SampleArticleHtmlProvider(),
    seedMockContent = isDebugBuild,
  )
  val settingsRepository: SettingsRepository = DataStoreSettingsRepository(
    appContext.settingsDataStore,
  )

  val authRepository: AuthRepository = OAuthAuthRepository(
    tokenStorage = TokenStorage(appContext),
    oAuthClient = OAuthClient(httpClient),
    accountDataWipe = AccountDataWipe { articleRepository.clearCache() },
  )
}
