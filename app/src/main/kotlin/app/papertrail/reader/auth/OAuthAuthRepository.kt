package app.papertrail.reader.auth

import android.net.Uri
import app.papertrail.reader.auth.model.AccountProfile
import app.papertrail.reader.auth.model.AuthState
import app.papertrail.reader.auth.model.OAuthClientRegistration
import app.papertrail.reader.auth.model.OAuthTokens
import java.net.URLEncoder
import java.time.Instant
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
  private val _accountProfile = MutableStateFlow<AccountProfile?>(null)
  override val accountProfile: StateFlow<AccountProfile?> = _accountProfile.asStateFlow()

  private var cachedEndpoints: OAuthEndpoints? = null
  private val loginLock = Any()

  @Volatile
  private var pendingLogin: PendingLogin? = null
  private val sessionMutex = Mutex()
  private val sessionGeneration = AtomicLong(0)

  private data class PendingLogin(
    val generation: Long,
    val verifier: String,
    val state: String,
    val endpoints: OAuthEndpoints,
    val registration: OAuthClientRegistration,
  ) {
    @Volatile
    var commitInProgress: Boolean = false
  }

  private data class AccessTokenSnapshot(
    val generation: Long,
    val tokens: OAuthTokens?,
    val validAccessToken: String?,
  )

  override suspend fun restoreSession() = withContext(ioDispatcher) {
    val refreshLegacyProfile = sessionMutex.withLock {
      sessionGeneration.incrementAndGet()
      synchronized(loginLock) {
        pendingLogin = null
        _loginInProgress.value = false
      }
      val tokens = tokenStorage.loadTokens()
      _accountProfile.value = tokens?.accountProfile
      _state.value = if (tokens != null) AuthState.LoggedIn else AuthState.LoggedOut
      tokens != null && tokens.accountProfile == null
    }
    if (refreshLegacyProfile) {
      try {
        // Sessions saved before profile support get their verified identity back
        // without making network availability a requirement for app startup.
        refreshAccountProfile()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Keep the restored session. The Account page offers an explicit retry.
      }
    }
  }

  override suspend fun beginLogin(): String? = withContext(ioDispatcher) {
    val loginGeneration = synchronized(loginLock) {
      if (pendingLogin?.commitInProgress == true) return@withContext null
      sessionGeneration.incrementAndGet()
      pendingLogin = null
      _loginInProgress.value = true
      sessionGeneration.get()
    }
    try {
      val endpoints = endpoints()
      val registration = tokenStorage.loadClientRegistration()
        ?: oAuthClient.registerClient(endpoints.registration).also {
          tokenStorage.saveClientRegistration(it)
        }
      val verifier = PkceGenerator.generateVerifier()
      val state = PkceGenerator.generateState()
      val pending = PendingLogin(loginGeneration, verifier, state, endpoints, registration)
      val installed = synchronized(loginLock) {
        if (loginGeneration == sessionGeneration.get()) {
          pendingLogin = pending
          true
        } else {
          false
        }
      }
      if (!installed) return@withContext null
      buildAuthorizationUrl(
        authorizationEndpoint = endpoints.authorization,
        clientId = registration.clientId,
        challenge = PkceGenerator.generateChallenge(verifier),
        state = state,
      )
    } catch (e: CancellationException) {
      clearLoginIfCurrent(loginGeneration)
      throw e
    } catch (e: Exception) {
      if (clearLoginIfCurrent(loginGeneration)) {
        _state.value = AuthState.Error("Could not start login: ${e.message}")
      }
      null
    }
  }

  override suspend fun completeLogin(callbackUri: String) = withContext(ioDispatcher) {
    val pending = synchronized(loginLock) { pendingLogin }
    if (pending == null) {
      _state.value = AuthState.Error("Login callback received but no login is in progress")
      return@withContext
    }
    try {
      if (!isCurrentLogin(pending)) return@withContext
      val uri = Uri.parse(callbackUri)
      val error = uri.getQueryParameter("error")
      if (error != null) {
        setLoginError(pending, "Login failed: $error")
        return@withContext
      }
      val code = uri.getQueryParameter("code")
      val returnedState = uri.getQueryParameter("state")
      if (code == null || returnedState != pending.state) {
        setLoginError(pending, "Invalid login callback (state mismatch)")
        return@withContext
      }

      val tokens = try {
        oAuthClient.exchangeCode(
          pending.endpoints.token,
          code,
          pending.verifier,
          pending.registration,
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        setLoginError(pending, "Token exchange failed: ${e.message}")
        return@withContext
      }
      if (!isCurrentLogin(pending)) return@withContext

      // Identity must be verified before any old account data is removed or new
      // tokens are saved. A failure therefore leaves the previous session intact.
      val profile = try {
        oAuthClient.fetchAccountProfile(tokens.accessToken, pending.endpoints)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        setLoginError(pending, "Could not verify account: ${e.message}")
        return@withContext
      }
      if (profile.stableId.isBlank()) {
        setLoginError(pending, "Could not verify account: empty stable identifier")
        return@withContext
      }

      sessionMutex.withLock {
        val commitStarted = synchronized(loginLock) {
          if (!isCurrentLogin(pending)) {
            false
          } else {
            // Once local data is being replaced, cancellation and newer login
            // attempts must not leave the previous session with a wiped cache.
            pending.commitInProgress = true
            true
          }
        }
        if (!commitStarted) return@withLock
        try {
          withContext(NonCancellable) {
            val previousProfile = tokenStorage.loadTokens()?.accountProfile
            val sameAccount = previousProfile?.stableId?.isNotBlank() == true &&
              previousProfile.stableId == profile.stableId
            if (!sameAccount) {
              try {
                accountDataWipe.wipe()
              } catch (e: CancellationException) {
                throw e
              } catch (e: Exception) {
                setLoginError(pending, "Could not clear previous account data: ${e.message}")
                return@withContext
              }
            }
            synchronized(loginLock) {
              // Restore/logout are excluded by sessionMutex; cancel/begin are
              // excluded by commitInProgress. Save the verified session atomically.
              if (isCurrentLogin(pending)) {
                tokenStorage.saveTokens(tokens.copy(accountProfile = profile))
                sessionGeneration.incrementAndGet()
                pendingLogin = null
                _accountProfile.value = profile
                _loginInProgress.value = false
                _state.value = AuthState.LoggedIn
              }
            }
          }
        } finally {
          synchronized(loginLock) {
            pending.commitInProgress = false
          }
        }
      }
    } finally {
      synchronized(loginLock) {
        if (pendingLogin === pending) {
          pendingLogin = null
          _loginInProgress.value = false
        }
      }
    }
  }

  override fun cancelLogin() {
    synchronized(loginLock) {
      if (pendingLogin?.commitInProgress == true) return
      if (_loginInProgress.value || pendingLogin != null) {
        sessionGeneration.incrementAndGet()
        pendingLogin = null
        _loginInProgress.value = false
      }
    }
  }

  override suspend fun accessToken(): String? = withContext(ioDispatcher) {
    val snapshot = sessionMutex.withLock {
      val tokens = tokenStorage.loadTokens()
      AccessTokenSnapshot(
        generation = sessionGeneration.get(),
        tokens = tokens,
        validAccessToken = tokens
          ?.takeIf {
            Instant.now().epochSecond < it.expiresAtEpochSeconds - EXPIRY_BUFFER_SECONDS
          }
          ?.accessToken,
      )
    }
    snapshot.validAccessToken?.let { return@withContext it }
    val tokens = snapshot.tokens ?: return@withContext null
    val refreshToken = tokens.refreshToken ?: return@withContext null
    val registration = tokenStorage.loadClientRegistration() ?: return@withContext null
    val refreshed = oAuthClient.refreshTokens(endpoints().token, refreshToken, registration)
    // The server may omit a new refresh token; keep the old one and the profile.
    val merged = refreshed.copy(
      refreshToken = refreshed.refreshToken ?: refreshToken,
      accountProfile = refreshed.accountProfile ?: tokens.accountProfile,
    )
    var result: String? = null
    sessionMutex.withLock {
      // Another refresh may have saved newer tokens without changing the generation.
      // Discard this result rather than overwrite them; a rotated refresh token can
      // require re-authentication in this rare race, but cross-session writes are unsafe.
      if (snapshot.generation != sessionGeneration.get() || tokenStorage.loadTokens() != tokens) {
        return@withLock
      }
      tokenStorage.saveTokens(merged)
      _accountProfile.value = merged.accountProfile
      result = merged.accessToken
    }
    result
  }

  override suspend fun refreshAccountProfile() = withContext(ioDispatcher) {
    val generation = sessionMutex.withLock { sessionGeneration.get() }
    if (tokenStorage.loadTokens() == null) return@withContext
    val token = accessToken() ?: return@withContext
    val profile = oAuthClient.fetchAccountProfile(token, endpoints())
    sessionMutex.withLock {
      // Never write a late result into a logged-out or replacement session.
      if (generation != sessionGeneration.get()) return@withLock
      val currentTokens = tokenStorage.loadTokens() ?: return@withLock
      val currentProfile = currentTokens.accountProfile
      if (currentProfile != null && currentProfile.stableId != profile.stableId) {
        throw IllegalStateException("Account identity changed during profile refresh")
      }
      tokenStorage.saveTokens(currentTokens.copy(accountProfile = profile))
      _accountProfile.value = profile
    }
  }

  override suspend fun logout() = withContext(ioDispatcher) {
    _logoutFailed.value = false
    sessionMutex.withLock {
      // Invalidate login, profile, and refresh requests before starting the local wipe.
      sessionGeneration.incrementAndGet()
      synchronized(loginLock) {
        pendingLogin = null
        _loginInProgress.value = false
      }
      try {
        accountDataWipe.wipe()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Keep the existing session and tokens if private data could not be removed safely.
        _logoutFailed.value = true
        return@withLock
      }
      try {
        tokenStorage.clearTokens()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // The wipe already ran; retain the session so the user can retry logout.
        _logoutFailed.value = true
        return@withLock
      }
      _accountProfile.value = null
      _state.value = AuthState.LoggedOut
      // TODO: best-effort server-side token revocation (ADR-0025).
    }
  }

  override fun dismissLogoutError() {
    _logoutFailed.value = false
  }

  private fun isCurrentLogin(pending: PendingLogin): Boolean =
    pending.generation == sessionGeneration.get() && pendingLogin === pending

  private fun setLoginError(pending: PendingLogin, message: String) {
    synchronized(loginLock) {
      if (isCurrentLogin(pending)) {
        _state.value = AuthState.Error(message)
      }
    }
  }

  private fun clearLoginIfCurrent(generation: Long): Boolean = synchronized(loginLock) {
    if (generation != sessionGeneration.get()) {
      false
    } else {
      pendingLogin = null
      _loginInProgress.value = false
      true
    }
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
