package app.papertrail.reader.auth

import android.net.Uri
import app.papertrail.reader.auth.model.AuthState
import app.papertrail.reader.auth.model.OAuthClientRegistration
import java.net.URLEncoder
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Hand-rolled OAuth 2.0 + PKCE implementation (ADR-0029), following poc/auth.py. */
class OAuthAuthRepository(
  private val tokenStorage: TokenStore,
  private val oAuthClient: OAuthOperations,
  private val accountDataWipe: AccountDataWipe,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AuthRepository {

  private val _state = MutableStateFlow<AuthState>(AuthState.Unknown)
  override val state: StateFlow<AuthState> = _state.asStateFlow()
  private val _loginInProgress = MutableStateFlow(false)
  override val loginInProgress: StateFlow<Boolean> = _loginInProgress.asStateFlow()
  private val _logoutFailed = MutableStateFlow(false)
  override val logoutFailed: StateFlow<Boolean> = _logoutFailed.asStateFlow()

  private var cachedEndpoints: OAuthEndpoints? = null
  private var pendingLogin: PendingLogin? = null

  private data class PendingLogin(
    val verifier: String,
    val state: String,
    val endpoints: OAuthEndpoints,
    val registration: OAuthClientRegistration,
  )

  override suspend fun restoreSession() = withContext(ioDispatcher) {
    _state.value =
      if (tokenStorage.loadTokens() != null) AuthState.LoggedIn else AuthState.LoggedOut
  }

  override suspend fun beginLogin(): String? = withContext(ioDispatcher) {
    _loginInProgress.value = true
    try {
      val endpoints = endpoints()
      val registration = tokenStorage.loadClientRegistration()
        ?: oAuthClient.registerClient(endpoints.registration).also {
          tokenStorage.saveClientRegistration(it)
        }
      val verifier = PkceGenerator.generateVerifier()
      val state = PkceGenerator.generateState()
      pendingLogin = PendingLogin(verifier, state, endpoints, registration)
      buildAuthorizationUrl(
        authorizationEndpoint = endpoints.authorization,
        clientId = registration.clientId,
        challenge = PkceGenerator.generateChallenge(verifier),
        state = state,
      )
    } catch (e: Exception) {
      _loginInProgress.value = false
      _state.value = AuthState.Error("Could not start login: ${e.message}")
      null
    }
  }

  override suspend fun completeLogin(callbackUri: String) = withContext(ioDispatcher) {
    try {
      val pending = pendingLogin
      if (pending == null) {
        _state.value = AuthState.Error("Login callback received but no login is in progress")
        return@withContext
      }
      val uri = Uri.parse(callbackUri)
      val error = uri.getQueryParameter("error")
      if (error != null) {
        pendingLogin = null
        _state.value = AuthState.Error("Login failed: $error")
        return@withContext
      }
      val code = uri.getQueryParameter("code")
      val returnedState = uri.getQueryParameter("state")
      if (code == null || returnedState != pending.state) {
        _state.value = AuthState.Error("Invalid login callback (state mismatch)")
        return@withContext
      }
      val tokens = try {
        oAuthClient.exchangeCode(
          pending.endpoints.token,
          code,
          pending.verifier,
          pending.registration,
        )
      } catch (e: Exception) {
        _state.value = AuthState.Error("Token exchange failed: ${e.message}")
        return@withContext
      }
      try {
        // No stable Reader account ID is available yet, so every login is treated as a
        // potential account switch. This is deliberately conservative for privacy.
        // TODO(sync): Compare stable Reader account IDs and preserve same-account offline data.
        accountDataWipe.wipe()
      } catch (e: Exception) {
        _state.value = AuthState.Error("Could not clear previous account data: ${e.message}")
        return@withContext
      }
      tokenStorage.saveTokens(tokens)
      pendingLogin = null
      _state.value = AuthState.LoggedIn
    } finally {
      _loginInProgress.value = false
    }
  }

  override fun cancelLogin() {
    if (!_loginInProgress.value) return
    pendingLogin = null
    _loginInProgress.value = false
  }

  override suspend fun accessToken(): String? = withContext(ioDispatcher) {
    val tokens = tokenStorage.loadTokens() ?: return@withContext null
    if (Instant.now().epochSecond < tokens.expiresAtEpochSeconds - EXPIRY_BUFFER_SECONDS) {
      return@withContext tokens.accessToken
    }
    val refreshToken = tokens.refreshToken ?: return@withContext null
    val registration = tokenStorage.loadClientRegistration() ?: return@withContext null
    val refreshed = oAuthClient.refreshTokens(endpoints().token, refreshToken, registration)
    // The server may omit a new refresh token; keep the old one in that case.
    val merged = refreshed.copy(refreshToken = refreshed.refreshToken ?: refreshToken)
    tokenStorage.saveTokens(merged)
    merged.accessToken
  }

  override suspend fun logout() = withContext(ioDispatcher) {
    _logoutFailed.value = false
    try {
      accountDataWipe.wipe()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // Keep the existing session and tokens if private data could not be removed safely.
      _logoutFailed.value = true
      return@withContext
    }
    tokenStorage.clearTokens()
    pendingLogin = null
    _loginInProgress.value = false
    _state.value = AuthState.LoggedOut
    // TODO: best-effort server-side token revocation (ADR-0025).
  }

  override fun dismissLogoutError() {
    _logoutFailed.value = false
  }

  private suspend fun endpoints(): OAuthEndpoints =
    cachedEndpoints ?: oAuthClient.discover().also { cachedEndpoints = it }

  private fun buildAuthorizationUrl(
    authorizationEndpoint: String,
    clientId: String,
    challenge: String,
    state: String,
  ): String {
    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
    return buildString {
      append(authorizationEndpoint)
      append("?response_type=code")
      append("&client_id=").append(encode(clientId))
      append("&redirect_uri=").append(encode(OAuthClient.REDIRECT_URI))
      append("&scope=").append(encode(OAuthClient.SCOPES))
      append("&code_challenge=").append(encode(challenge))
      append("&code_challenge_method=S256")
      append("&state=").append(encode(state))
    }
  }

  private companion object {
    const val EXPIRY_BUFFER_SECONDS = 60L
  }
}
