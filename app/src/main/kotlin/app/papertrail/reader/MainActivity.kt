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
import app.papertrail.reader.ui.PapertrailApp
import app.papertrail.reader.ui.theme.PapertrailTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

  private val authRepository get() = (application as PapertrailApplication).container.authRepository

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    lifecycleScope.launch { authRepository.restoreSession() }
    handleOAuthCallback(intent)
    setContent {
      PapertrailTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          PapertrailApp(authRepository)
        }
      }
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
      lifecycleScope.launch { authRepository.completeLogin(uri) }
    }
  }
}
