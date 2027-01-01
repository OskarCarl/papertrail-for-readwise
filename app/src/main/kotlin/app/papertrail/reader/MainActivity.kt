package app.papertrail.reader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import app.papertrail.reader.auth.OAuthClient
import app.papertrail.reader.data.ArticleRepository
import app.papertrail.reader.data.image.ReaderImageStore
import app.papertrail.reader.settings.SettingsRepository
import app.papertrail.reader.ui.PapertrailApp
import app.papertrail.reader.ui.eink.PapertrailTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

  private val container get() = (application as PapertrailApplication).container
  private val authRepository get() = container.authRepository
  private val articleRepository: ArticleRepository get() = container.articleRepository
  private val settingsRepository: SettingsRepository get() = container.settingsRepository
  private val readerImageStore: ReaderImageStore get() = container.readerImageStore
  private var oauthCallbackReceived = false

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    lifecycleScope.launch { authRepository.restoreSession() }
    handleOAuthCallback(intent)
    setContent {
      PapertrailTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          PapertrailApp(
            authRepository = authRepository,
            articleRepository = articleRepository,
            settingsRepository = settingsRepository,
            readerImageStore = readerImageStore,
            logoutScope = (application as PapertrailApplication).applicationScope,
          )
        }
      }
    }
  }

  override fun onResume() {
    super.onResume()
    if (oauthCallbackReceived) {
      oauthCallbackReceived = false
    } else {
      authRepository.cancelLogin()
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleOAuthCallback(intent)
  }

  private fun handleOAuthCallback(intent: Intent?) {
    val uri = intent?.data?.toString() ?: return
    if (uri.startsWith(OAuthClient.REDIRECT_URI)) {
      oauthCallbackReceived = true
      lifecycleScope.launch { authRepository.completeLogin(uri) }
    }
  }
}
