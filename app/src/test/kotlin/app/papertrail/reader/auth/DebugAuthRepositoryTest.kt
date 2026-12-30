package app.papertrail.reader.auth

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.papertrail.reader.auth.model.AccountProfile
import app.papertrail.reader.auth.model.AuthState
import app.papertrail.reader.data.ArticleRepository
import app.papertrail.reader.data.FakeArticleRepository
import app.papertrail.reader.ui.login.createLoginLongPressAction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DebugAuthRepositoryTest {

  private lateinit var context: Application

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    context.getSharedPreferences("debug_auth", Application.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()
  }

  @Test
  fun sampleLoginWipesPreviousAccountBeforeSeedingAndUsesNoTokens() = runTest {
    val articles = RecordingArticleRepository()
    val delegate = FakeAuthRepository().apply {
      state.value = AuthState.LoggedIn
      accountProfile.value = REAL_PROFILE
      logoutProvider = {
        articles.clearCache()
        accountProfile.value = null
        state.value = AuthState.LoggedOut
      }
    }
    val repository = DebugAuthRepository(context, delegate, articles)
    val feedback = mutableListOf<String>()
    val action = createLoginLongPressAction(
      authRepository = repository,
      scope = this,
      feedbackDispatcher = UnconfinedTestDispatcher(testScheduler),
      onFeedback = feedback::add,
    )

    checkNotNull(action).invoke()
    advanceUntilIdle()

    assertEquals(listOf("Debug account ready"), feedback)
    assertEquals(listOf("wipe", "seed"), articles.events)
    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertEquals("debug@example.invalid", repository.accountProfile.value?.email)
    assertNull(repository.accessToken())
    assertEquals(0, delegate.accessTokenCalls)

    repository.refreshAccountProfile()
    assertEquals(0, delegate.profileRefreshCalls)
  }

  @Test
  fun sampleSessionRestoresOfflineWithFreshSampleCache() = runTest {
    val firstArticles = RecordingArticleRepository()
    val firstDelegate = FakeAuthRepository(firstArticles)
    DebugAuthRepository(context, firstDelegate, firstArticles).loginWithSampleAccount()

    val restoredArticles = RecordingArticleRepository()
    val restoredDelegate = FakeAuthRepository(restoredArticles)
    val restored = DebugAuthRepository(context, restoredDelegate, restoredArticles)
    restored.restoreSession()

    assertEquals(listOf("wipe", "seed"), restoredArticles.events)
    assertEquals(AuthState.LoggedIn, restored.state.value)
    assertEquals("debug@example.invalid", restored.accountProfile.value?.email)
    assertEquals(0, restoredDelegate.restoreCalls)
    assertNull(restored.accessToken())
  }

  @Test
  fun logoutWipesSampleCacheAndClearsPersistentSession() = runTest {
    val articles = RecordingArticleRepository()
    val delegate = FakeAuthRepository(articles)
    val repository = DebugAuthRepository(context, delegate, articles)
    repository.loginWithSampleAccount()

    repository.logout()

    assertEquals(listOf("wipe", "seed", "wipe"), articles.events)
    assertEquals(AuthState.LoggedOut, repository.state.value)
    assertNull(repository.accountProfile.value)
    assertFalse(repository.logoutFailed.value)

    val restoredDelegate = FakeAuthRepository()
    val restored = DebugAuthRepository(context, restoredDelegate, RecordingArticleRepository())
    restored.restoreSession()
    assertEquals(1, restoredDelegate.restoreCalls)
    assertEquals(AuthState.LoggedOut, restored.state.value)
  }

  @Test
  fun lateOAuthCallbackCannotReplaceSampleAccount() = runTest {
    val delegate = FakeAuthRepository()
    val repository = DebugAuthRepository(context, delegate, RecordingArticleRepository())
    repository.loginWithSampleAccount()

    repository.completeLogin("app.papertrail.reader://callback?code=late")

    assertEquals(0, delegate.completeLoginCalls)
    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertEquals("debug@example.invalid", repository.accountProfile.value?.email)
  }

  @Test
  fun sampleLoginWaitsForOngoingOAuthCallbackBeforeWiping() = runTest {
    val articles = RecordingArticleRepository()
    val callbackStarted = CompletableDeferred<Unit>()
    val finishCallback = CompletableDeferred<Unit>()
    val delegate = FakeAuthRepository(articles).apply {
      completeLoginProvider = {
        callbackStarted.complete(Unit)
        finishCallback.await()
        accountProfile.value = REAL_PROFILE
        state.value = AuthState.LoggedIn
      }
    }
    val repository = DebugAuthRepository(context, delegate, articles)
    val callbackJob = launch { repository.completeLogin("app.papertrail.reader://callback") }
    callbackStarted.await()

    var created = false
    val sampleJob = launch { created = repository.loginWithSampleAccount() }
    runCurrent()

    assertEquals(0, delegate.logoutCalls)
    finishCallback.complete(Unit)
    callbackJob.join()
    sampleJob.join()

    assertTrue(created)
    assertEquals(listOf("wipe", "seed"), articles.events)
    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertEquals("debug@example.invalid", repository.accountProfile.value?.email)
  }

  @Test
  fun failedAccountWipeDoesNotCreateSampleSessionAndReportsFailure() = runTest {
    val articles = RecordingArticleRepository()
    val delegate = FakeAuthRepository().apply {
      state.value = AuthState.LoggedIn
      accountProfile.value = REAL_PROFILE
      logoutFailed.value = true
    }
    val repository = DebugAuthRepository(context, delegate, articles)
    val feedback = mutableListOf<String>()
    val action = createLoginLongPressAction(
      authRepository = repository,
      scope = this,
      feedbackDispatcher = UnconfinedTestDispatcher(testScheduler),
      onFeedback = feedback::add,
    )

    action?.invoke()
    advanceUntilIdle()

    assertEquals(listOf("Could not create the local debug account"), feedback)
    assertTrue(articles.events.isEmpty())
    assertTrue(repository.logoutFailed.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertEquals(REAL_PROFILE, repository.accountProfile.value)
  }

  @Test
  fun failedRestoreWipeShowsErrorInsteadOfLeavingSessionUnknown() = runTest {
    context.getSharedPreferences("debug_auth", Application.MODE_PRIVATE)
      .edit()
      .putBoolean("local_sample_account", true)
      .commit()
    val delegate = FakeAuthRepository().apply {
      state.value = AuthState.Unknown
      logoutFailed.value = true
    }
    val repository = DebugAuthRepository(context, delegate, RecordingArticleRepository())

    repository.restoreSession()

    assertTrue(repository.state.value is AuthState.Error)
    assertTrue(repository.logoutFailed.value)
  }

  @Test
  fun pendingSampleSessionFailsClosedBeforeRestore() = runTest {
    context.getSharedPreferences("debug_auth", Application.MODE_PRIVATE)
      .edit()
      .putBoolean("local_sample_account", true)
      .commit()
    val delegate = FakeAuthRepository()
    val repository = DebugAuthRepository(context, delegate, RecordingArticleRepository())

    assertNull(repository.accessToken())
    assertNull(repository.beginLogin())
    repository.refreshAccountProfile()

    assertEquals(0, delegate.accessTokenCalls)
    assertEquals(0, delegate.profileRefreshCalls)
  }

  @Test
  fun realLoginAfterFailedRestoreDoesNotRestoreSampleSession() = runTest {
    context.getSharedPreferences("debug_auth", Application.MODE_PRIVATE)
      .edit()
      .putBoolean("local_sample_account", true)
      .commit()
    val delegate = FakeAuthRepository().apply {
      state.value = AuthState.Unknown
      logoutFailed.value = true
    }
    val repository = DebugAuthRepository(context, delegate, RecordingArticleRepository())
    repository.restoreSession()
    delegate.logoutFailed.value = false

    assertEquals("https://example.invalid/auth", repository.beginLogin())

    val restoredDelegate = FakeAuthRepository()
    val restored = DebugAuthRepository(
      context,
      restoredDelegate,
      RecordingArticleRepository(),
    )
    restored.restoreSession()
    assertEquals(1, restoredDelegate.restoreCalls)
  }

  private class RecordingArticleRepository : ArticleRepository by FakeArticleRepository() {
    val events = mutableListOf<String>()

    override suspend fun refresh() {
      events += "seed"
    }

    override suspend fun clearCache() {
      events += "wipe"
    }
  }

  private class FakeAuthRepository(private val articles: RecordingArticleRepository? = null) :
    AuthRepository {
    override val state = MutableStateFlow<AuthState>(AuthState.LoggedOut)
    override val loginInProgress = MutableStateFlow(false)
    override val logoutFailed = MutableStateFlow(false)
    override val accountProfile = MutableStateFlow<AccountProfile?>(null)

    var logoutProvider: suspend () -> Unit = {
      if (!logoutFailed.value) {
        articles?.clearCache()
        accountProfile.value = null
        state.value = AuthState.LoggedOut
      }
    }
    var accessTokenCalls = 0
    var profileRefreshCalls = 0
    var restoreCalls = 0
    var completeLoginCalls = 0
    var logoutCalls = 0
    var completeLoginProvider: suspend () -> Unit = {}

    override suspend fun restoreSession() {
      restoreCalls++
    }

    override suspend fun beginLogin(): String? = "https://example.invalid/auth"

    override suspend fun completeLogin(callbackUri: String) {
      completeLoginCalls++
      completeLoginProvider()
    }

    override fun cancelLogin() = Unit

    override suspend fun accessToken(): String? {
      accessTokenCalls++
      return "real-token"
    }

    override suspend fun refreshAccountProfile() {
      profileRefreshCalls++
    }

    override suspend fun logout() {
      logoutCalls++
      logoutProvider()
    }

    override fun dismissLogoutError() {
      logoutFailed.value = false
    }
  }

  private companion object {
    val REAL_PROFILE = AccountProfile(
      stableId = "https://readwise.io/|real-user",
      email = "real@example.com",
    )
  }
}
