package app.papertrail.reader.auth

import android.content.Context
import app.papertrail.reader.auth.model.AccountProfile
import app.papertrail.reader.auth.model.AuthState
import app.papertrail.reader.data.ArticleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Debug-only authentication decorator with a persistent, local-only sample account.
 * Real OAuth remains available through the delegate; the sample account never uses tokens
 * or network profile requests. Account data is wiped before the sample cache is seeded.
 */
class DebugAuthRepository(
  context: Context,
  private val delegate: AuthRepository,
  private val articleRepository: ArticleRepository,
) : AuthRepository {

  private val prefs = context.applicationContext.getSharedPreferences(
    PREFS_NAME,
    Context.MODE_PRIVATE,
  )
  private val mutationMutex = Mutex()

  // Also true while switching to the local account, so token access fails closed immediately.
  @Volatile
  private var localAccountActive = prefs.getBoolean(KEY_LOCAL_ACCOUNT, false)

  private val _state = MutableStateFlow<AuthState>(delegate.state.value)
  override val state: StateFlow<AuthState> = _state.asStateFlow()
  private val _loginInProgress = MutableStateFlow(delegate.loginInProgress.value)
  override val loginInProgress: StateFlow<Boolean> = _loginInProgress.asStateFlow()
  private val _logoutFailed = MutableStateFlow(delegate.logoutFailed.value)
  override val logoutFailed: StateFlow<Boolean> = _logoutFailed.asStateFlow()
  private val _accountProfile = MutableStateFlow<AccountProfile?>(delegate.accountProfile.value)
  override val accountProfile: StateFlow<AccountProfile?> = _accountProfile.asStateFlow()

  /** Replaces any current session and cache with the deterministic local sample account. */
  suspend fun loginWithSampleAccount(): Boolean = mutationMutex.withLock {
    val wasLocalAccountActive = localAccountActive
    localAccountActive = true
    _loginInProgress.value = true
    var created = false
    try {
      delegate.cancelLogin()
      delegate.logout()
      _logoutFailed.value = delegate.logoutFailed.value
      if (delegate.logoutFailed.value) {
        localAccountActive = wasLocalAccountActive
        if (localAccountActive) showLocalAccount() else syncFromDelegate()
        return@withLock false
      }

      _accountProfile.value = null
      prefs.edit().remove(KEY_LOCAL_ACCOUNT).apply()
      articleRepository.refresh()
      check(prefs.edit().putBoolean(KEY_LOCAL_ACCOUNT, true).commit())
      showLocalAccount()
      created = true
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      localAccountActive = false
      prefs.edit().remove(KEY_LOCAL_ACCOUNT).apply()
      _accountProfile.value = null
      _state.value = AuthState.Error("Could not create the local debug account")
    } finally {
      _loginInProgress.value = false
    }
    created
  }

  override suspend fun restoreSession() = mutationMutex.withLock {
    if (!prefs.getBoolean(KEY_LOCAL_ACCOUNT, false)) {
      localAccountActive = false
      delegate.restoreSession()
      syncFromDelegate()
      return@withLock
    }

    localAccountActive = true
    _loginInProgress.value = true
    try {
      // Clear any real tokens and account data before restoring the local-only identity.
      delegate.cancelLogin()
      delegate.logout()
      _logoutFailed.value = delegate.logoutFailed.value
      if (delegate.logoutFailed.value) {
        localAccountActive = false
        prefs.edit().remove(KEY_LOCAL_ACCOUNT).apply()
        syncFromDelegate()
        if (_state.value == AuthState.Unknown) {
          _state.value = AuthState.Error("Could not restore the local debug account")
        }
        return@withLock
      }
      articleRepository.refresh()
      localAccountActive = true
      showLocalAccount()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      localAccountActive = false
      _accountProfile.value = null
      _state.value = AuthState.Error("Could not restore the local debug account")
    } finally {
      _loginInProgress.value = false
    }
  }

  override suspend fun beginLogin(): String? = mutationMutex.withLock {
    if (localAccountActive) return@withLock null
    prefs.edit().remove(KEY_LOCAL_ACCOUNT).apply()
    _loginInProgress.value = true
    try {
      delegate.beginLogin()
    } finally {
      syncFromDelegate()
    }
  }

  override suspend fun completeLogin(callbackUri: String) = mutationMutex.withLock {
    if (localAccountActive) {
      // A late OAuth callback must not replace the local account or wipe its cache.
      delegate.cancelLogin()
      return@withLock
    }
    prefs.edit().remove(KEY_LOCAL_ACCOUNT).apply()
    try {
      delegate.completeLogin(callbackUri)
    } finally {
      syncFromDelegate()
    }
  }

  override fun cancelLogin() {
    delegate.cancelLogin()
    if (localAccountActive) {
      _loginInProgress.value = false
    } else {
      syncFromDelegate()
    }
  }

  override suspend fun accessToken(): String? = mutationMutex.withLock {
    if (localAccountActive) return@withLock null
    try {
      delegate.accessToken()
    } finally {
      syncFromDelegate()
    }
  }

  override suspend fun refreshAccountProfile() = mutationMutex.withLock {
    if (localAccountActive) return@withLock
    try {
      delegate.refreshAccountProfile()
    } finally {
      syncFromDelegate()
    }
  }

  override suspend fun logout() = mutationMutex.withLock {
    if (!localAccountActive) {
      prefs.edit().remove(KEY_LOCAL_ACCOUNT).apply()
      try {
        delegate.logout()
      } finally {
        syncFromDelegate()
      }
      return@withLock
    }

    delegate.logout()
    _logoutFailed.value = delegate.logoutFailed.value
    if (delegate.logoutFailed.value) {
      showLocalAccount()
      return@withLock
    }
    if (!prefs.edit().remove(KEY_LOCAL_ACCOUNT).commit()) {
      _logoutFailed.value = true
      showLocalAccount()
      return@withLock
    }
    localAccountActive = false
    _accountProfile.value = null
    _state.value = AuthState.LoggedOut
  }

  override fun dismissLogoutError() {
    delegate.dismissLogoutError()
    _logoutFailed.value = false
  }

  private fun showLocalAccount() {
    _accountProfile.value = LOCAL_PROFILE
    _state.value = AuthState.LoggedIn
  }

  private fun syncFromDelegate() {
    if (localAccountActive) return
    _state.value = delegate.state.value
    _loginInProgress.value = delegate.loginInProgress.value
    _logoutFailed.value = delegate.logoutFailed.value
    _accountProfile.value = delegate.accountProfile.value
  }

  private companion object {
    const val PREFS_NAME = "debug_auth"
    const val KEY_LOCAL_ACCOUNT = "local_sample_account"
    val LOCAL_PROFILE = AccountProfile(
      stableId = "debug|local-sample",
      email = "debug@example.invalid",
      displayName = "Local debug account",
    )
  }
}
