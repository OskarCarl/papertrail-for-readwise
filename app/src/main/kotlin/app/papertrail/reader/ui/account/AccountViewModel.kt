package app.papertrail.reader.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.papertrail.reader.auth.AuthRepository
import app.papertrail.reader.auth.model.AccountProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class AccountViewModel(
  private val authRepository: AuthRepository,
  private val logoutScope: CoroutineScope,
) : ViewModel() {

  val accountProfile: StateFlow<AccountProfile?> = authRepository.accountProfile

  private val _logoutFailed = MutableStateFlow(false)
  val logoutFailed: StateFlow<Boolean> = _logoutFailed.asStateFlow()

  private val _isRefreshing = MutableStateFlow(false)
  val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

  private val _refreshFailed = MutableStateFlow(false)
  val refreshFailed: StateFlow<Boolean> = _refreshFailed.asStateFlow()

  private val _isLoggingOut = MutableStateFlow(false)
  val isLoggingOut: StateFlow<Boolean> = _isLoggingOut.asStateFlow()

  init {
    viewModelScope.launch {
      authRepository.logoutFailed.collect { failed ->
        // Preserve repository-reported failures across Account destination recreation.
        if (failed) _logoutFailed.value = true
      }
    }
    // Retry identity recovery when opened if startup was offline or the session predates it.
    if (accountProfile.value == null) refresh()
  }

  fun refresh() {
    if (_isRefreshing.value) return
    viewModelScope.launch {
      _isRefreshing.value = true
      _refreshFailed.value = false
      try {
        authRepository.refreshAccountProfile()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        _refreshFailed.value = true
      } finally {
        _isRefreshing.value = false
      }
    }
  }

  fun logout() {
    if (_isLoggingOut.value) return
    _isLoggingOut.value = true
    _logoutFailed.value = false
    logoutScope.launch {
      try {
        // Logout must finish even if Back clears this ViewModel during the local wipe.
        authRepository.logout()
        _logoutFailed.value = authRepository.logoutFailed.value
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        _logoutFailed.value = true
      } finally {
        _isLoggingOut.value = false
      }
    }
  }

  fun dismissLogoutError() {
    _logoutFailed.value = false
    authRepository.dismissLogoutError()
  }

  companion object {
    fun factory(authRepository: AuthRepository, logoutScope: CoroutineScope) = viewModelFactory {
      initializer { AccountViewModel(authRepository, logoutScope) }
    }
  }
}
