package app.papertrail.reader.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.papertrail.reader.auth.AuthRepository
import app.papertrail.reader.auth.model.AuthState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {

  val authState: StateFlow<AuthState> = authRepository.state

  val loginInProgress: StateFlow<Boolean> = authRepository.loginInProgress

  /**
   * Starts the OAuth flow; [onAuthorizationUrl] is called on the main thread
   * with the URL to open in a Custom Tab. Failures surface via [authState].
   */
  fun startLogin(onAuthorizationUrl: (String) -> Unit) {
    viewModelScope.launch {
      val url = authRepository.beginLogin()
      if (url != null) onAuthorizationUrl(url)
    }
  }

  companion object {
    fun factory(authRepository: AuthRepository) = viewModelFactory {
      initializer { LoginViewModel(authRepository) }
    }
  }
}
