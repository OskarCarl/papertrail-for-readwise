package app.papertrail.reader.ui.account

import androidx.lifecycle.viewModelScope
import app.papertrail.reader.auth.AuthRepository
import app.papertrail.reader.auth.model.AccountProfile
import app.papertrail.reader.auth.model.AuthState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AccountViewModelTest {
  private lateinit var dispatcher: TestDispatcher
  private lateinit var applicationScope: CoroutineScope

  @Before
  fun setUp() {
    dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    applicationScope = CoroutineScope(SupervisorJob() + dispatcher)
  }

  @After
  fun tearDown() {
    applicationScope.cancel()
    Dispatchers.resetMain()
  }

  @Test
  fun missingProfileIsRefreshedWhenScreenOpens() = runTest(dispatcher) {
    val repository = FakeAuthRepository()

    AccountViewModel(repository, applicationScope)
    advanceUntilIdle()

    assertEquals(1, repository.refreshCount)
  }

  @Test
  fun reportsRepositoryLogoutFailureAndDismissesIt() = runTest(dispatcher) {
    val repository = FakeAuthRepository().apply { reportsLogoutFailure = true }
    val viewModel = AccountViewModel(repository, applicationScope)

    viewModel.logout()
    advanceUntilIdle()

    assertTrue(viewModel.logoutFailed.value)
    viewModel.dismissLogoutError()
    assertFalse(viewModel.logoutFailed.value)
    assertFalse(repository.logoutFailed.value)
  }

  @Test
  fun repositoryLogoutFailureIsVisibleInRecreatedViewModel() = runTest(dispatcher) {
    val repository = FakeAuthRepository().apply { reportsLogoutFailure = true }
    val firstViewModel = AccountViewModel(repository, applicationScope)
    firstViewModel.logout()
    advanceUntilIdle()
    firstViewModel.viewModelScope.cancel()

    val recreatedViewModel = AccountViewModel(repository, applicationScope)
    advanceUntilIdle()

    assertTrue(recreatedViewModel.logoutFailed.value)
  }

  @Test
  fun reportsUnexpectedLogoutFailure() = runTest(dispatcher) {
    val repository = FakeAuthRepository().apply {
      logoutError = IllegalStateException("storage failed")
    }
    val viewModel = AccountViewModel(repository, applicationScope)

    viewModel.logout()
    advanceUntilIdle()

    assertTrue(viewModel.logoutFailed.value)
  }

  @Test
  fun logoutFinishesAfterViewModelScopeIsCancelled() = runTest(dispatcher) {
    val logoutStarted = CompletableDeferred<Unit>()
    val finishLogout = CompletableDeferred<Unit>()
    val repository = FakeAuthRepository().apply {
      logoutProvider = {
        logoutStarted.complete(Unit)
        finishLogout.await()
      }
    }
    val viewModel = AccountViewModel(repository, applicationScope)

    viewModel.logout()
    advanceUntilIdle()
    logoutStarted.await()
    assertTrue(viewModel.isLoggingOut.value)

    viewModel.viewModelScope.cancel()
    finishLogout.complete(Unit)
    advanceUntilIdle()

    assertTrue(repository.logoutCompleted)
    assertFalse(viewModel.isLoggingOut.value)
  }

  private class FakeAuthRepository : AuthRepository {
    override val state = MutableStateFlow(AuthState.LoggedIn)
    override val loginInProgress = MutableStateFlow(false)
    override val accountProfile = MutableStateFlow<AccountProfile?>(null)
    override val logoutFailed = MutableStateFlow(false)

    var refreshCount = 0
    var reportsLogoutFailure = false
    var logoutError: Exception? = null
    var logoutProvider: suspend () -> Unit = {}
    var logoutCompleted = false

    override suspend fun beginLogin(): String? = null

    override suspend fun completeLogin(callbackUri: String) = Unit

    override fun cancelLogin() = Unit

    override suspend fun restoreSession() = Unit

    override suspend fun accessToken(): String? = "access"

    override suspend fun refreshAccountProfile() {
      refreshCount++
    }

    override suspend fun logout() {
      logoutProvider()
      logoutError?.let { throw it }
      logoutFailed.value = reportsLogoutFailure
      logoutCompleted = true
    }

    override fun dismissLogoutError() {
      logoutFailed.value = false
    }
  }
}
