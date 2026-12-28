package app.papertrail.reader.auth.model

sealed interface AuthState {
  data object Unknown : AuthState

  data object LoggedOut : AuthState

  data object LoggedIn : AuthState

  data class Error(val message: String) : AuthState
}
