package app.papertrail.reader.auth

import app.papertrail.reader.auth.model.AuthState
import kotlinx.coroutines.flow.StateFlow

/**
 * Stable authentication interface (ADR-0029): the hand-rolled OAuth
 * implementation can be swapped (e.g. to AppAuth) without touching feature code.
 */
interface AuthRepository {

  val state: StateFlow<AuthState>

  /** True while authorization or callback handling is in progress. */
  val loginInProgress: StateFlow<Boolean>

  /** True when a logout wipe failed; unlike login errors, this does not change [state]. */
  val logoutFailed: StateFlow<Boolean>

  /** Loads any stored session into [state]. Call once at app start. */
  suspend fun restoreSession()

  /**
   * Runs discovery + dynamic client registration (first time only) and builds
   * the authorization URL to open in a Custom Tab. Returns null on failure —
   * [state] is then [AuthState.Error] with a user-readable message.
   */
  suspend fun beginLogin(): String?

  /**
   * Handles the redirect to app.papertrail.reader://callback: validates the
   * state parameter, exchanges the authorization code, wipes potential previous-account
   * data, and stores the tokens. Updates [state] to [AuthState.LoggedIn] or [AuthState.Error].
   */
  suspend fun completeLogin(callbackUri: String)

  /** Clears an abandoned login when the host resumes without an OAuth callback. */
  fun cancelLogin()

  /**
   * Returns a valid access token, refreshing it first if expired or about to
   * expire. Returns null when there is no session. Throws on network/refresh
   * failure so the API layer can apply its own retry policy (ADR-0011).
   */
  suspend fun accessToken(): String?

  /**
   * Wipes account-scoped local data and deletes local tokens before exposing LoggedOut
   * (ADR-0025). On failure, keeps the current session and sets [logoutFailed].
   * Server-side revocation is best-effort and not yet implemented.
   */
  suspend fun logout()

  /** Clears the logout failure after the user has seen it. */
  fun dismissLogoutError()
}
