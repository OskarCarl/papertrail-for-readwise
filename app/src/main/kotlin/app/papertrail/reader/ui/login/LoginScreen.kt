package app.papertrail.reader.ui.login

import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.papertrail.reader.R
import app.papertrail.reader.auth.model.AuthState
import app.papertrail.reader.ui.eink.EinkButton
import app.papertrail.reader.ui.eink.PapertrailTheme

private const val SIGN_IN_LONG_PRESS_TIMEOUT_MILLIS = 2_000L

@Composable
fun LoginScreen(
  viewModel: LoginViewModel,
  onSignInLongPress: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val authState by viewModel.authState.collectAsStateWithLifecycle()
  val loginInProgress by viewModel.loginInProgress.collectAsStateWithLifecycle()

  LoginContent(
    authState = authState,
    loginInProgress = loginInProgress,
    onSignIn = {
      viewModel.startLogin { url ->
        // System browser / Custom Tab only — never an embedded WebView (ADR-0029).
        CustomTabsIntent.Builder()
          .setStartAnimations(context, R.anim.no_animation, R.anim.no_animation)
          .setExitAnimations(context, R.anim.no_animation, R.anim.no_animation)
          .build()
          .launchUrl(context, Uri.parse(url))
      }
    },
    onSignInLongPress = onSignInLongPress,
    modifier = modifier,
  )
}

@Composable
internal fun LoginContent(
  authState: AuthState,
  loginInProgress: Boolean,
  onSignIn: () -> Unit,
  onSignInLongPress: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Scaffold(modifier = modifier) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(32.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineLarge,
      )
      Text(
        text = stringResource(R.string.app_tagline),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(top = 16.dp),
      )
      if (authState is AuthState.Error) {
        Text(
          text = authState.message,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(top = 24.dp),
        )
      }
      EinkButton(
        text = stringResource(
          if (loginInProgress) R.string.login_in_progress else R.string.sign_in_with_readwise,
        ),
        onClick = onSignIn,
        onLongClick = onSignInLongPress,
        longPressTimeoutMillis = SIGN_IN_LONG_PRESS_TIMEOUT_MILLIS,
        enabled = !loginInProgress,
        modifier = Modifier.padding(top = 32.dp),
      )
    }
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun LoginScreenPreview() {
  PapertrailTheme {
    LoginContent(AuthState.LoggedOut, loginInProgress = false, onSignIn = {})
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun LoginScreenInProgressPreview() {
  PapertrailTheme {
    LoginContent(AuthState.LoggedOut, loginInProgress = true, onSignIn = {})
  }
}
