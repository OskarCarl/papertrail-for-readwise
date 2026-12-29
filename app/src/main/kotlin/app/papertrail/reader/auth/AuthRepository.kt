package app.papertrail.reader.auth

import app.papertrail.reader.auth.model.AccountProfile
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

  /** True when logout could not clear account data or tokens; this does not change [state]. */
  val logoutFailed: StateFlow<Boolean>

  /** Profile associated with the current encrypted session, if it has been verified. */
  val accountProfile: StateFlow<AccountProfile?>

  /**
   * Loads any stored session into [state]. Call once at app start. A missing profile
   * from an older session is recovered best-effort without failing startup offline.
   */
  suspend fun restoreSession()

  /**
   * Runs discovery + dynamic client registration (first time only) and builds
   * the authorization URL to open in a Custom Tab. Returns null on failure —
   * [state] is then [AuthState.Error] with a user-readable message.
   */
  suspend fun beginLogin(): String?

  /**
   * Handles the redirect to app.papertrail.reader://callback: validates the state,
   * exchanges the code, and verifies the account before changing local data. A different
   * or unknown account is wiped before tokens are stored; the same account keeps its cache.
   * Identity failure retains the previous session and data. Updates [state] on completion.
   */
  suspend fun completeLogin(callbackUri: String)

  /**
   * Clears an abandoned login when the host resumes without an OAuth callback.
   * Once a verified local wipe/save commit starts, cancellation is ignored until it finishes.
   */
  fun cancelLogin()

  /**
   * Returns a valid access token, refreshing it first if expired or about to
   * expire. Returns null when there is no session. Throws on network/refresh
   * failure so the API layer can apply its own retry policy (ADR-0011).
   */
  suspend fun accessToken(): String?

  /** Refreshes the current account profile without changing the login session. */
  suspend fun refreshAccountProfile()

  /**
   * Wipes account-scoped local data and deletes local tokens before exposing LoggedOut
   * (ADR-0025). On a wipe or token-storage failure, keeps the current session and sets
   * [logoutFailed]. Server-side revocation is best-effort and not yet implemented.
   */
  suspend fun logout()

  /** Clears the logout failure after the user has seen it. */
  fun dismissLogoutError()
}
