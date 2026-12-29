package app.papertrail.reader.auth

import android.app.Application
import android.net.Uri
import app.papertrail.reader.auth.model.AccountProfile
import app.papertrail.reader.auth.model.AuthState
import app.papertrail.reader.auth.model.OAuthClientRegistration
import app.papertrail.reader.auth.model.OAuthTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class OAuthAuthRepositoryTest {

  @Test
  fun restoreSessionLoadsTokensAndProfile() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(VALID_TOKENS, events)
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe {},
    )

    repository.restoreSession()

    assertSame(VALID_TOKENS, tokenStore.tokens)
    assertEquals(OLD_PROFILE, repository.accountProfile.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
  }

  @Test
  fun restoreSessionRecoversMissingLegacyProfile() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS, events)
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe {},
    )

    repository.restoreSession()

    assertEquals(
      listOf("refresh:old-refresh", "save", "profile:refreshed-access", "save"),
      events,
    )
    assertEquals(NEW_PROFILE, repository.accountProfile.value)
    assertEquals(NEW_PROFILE, tokenStore.tokens?.accountProfile)
    assertEquals(AuthState.LoggedIn, repository.state.value)
  }

  @Test
  fun restoreSessionKeepsLegacySessionWhenProfileRecoveryFails() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS, events)
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ -> throw IllegalStateException("offline") }
    }
    val repository = createRepository(tokenStore, operations, AccountDataWipe {})

    repository.restoreSession()

    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertEquals(null, repository.accountProfile.value)
    assertEquals(null, tokenStore.tokens?.accountProfile)
    assertEquals(listOf("refresh:old-refresh", "save", "profile:refreshed-access"), events)
  }

  @Test
  fun successfulLoginFetchesProfileBeforeWipingAndSavingTokens() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(events = events)
    val operations = FakeOAuthOperations(events)
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )

    repository.completeTestLogin()

    assertEquals(
      listOf("exchange", "profile:new-access", "wipe", "save"),
      events,
    )
    assertEquals(listOf("new-access" to ENDPOINTS), operations.profileRequests)
    assertEquals(NEW_TOKENS.copy(accountProfile = NEW_PROFILE), tokenStore.tokens)
    assertEquals(NEW_PROFILE, repository.accountProfile.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertFalse(repository.loginInProgress.value)
  }

  @Test
  fun sameAccountLoginPreservesAccountData() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()

    repository.completeTestLogin()

    assertEquals(listOf("exchange", "profile:new-access", "save"), events)
    assertEquals(NEW_TOKENS.copy(accountProfile = NEW_PROFILE), tokenStore.tokens)
    assertEquals(NEW_PROFILE, repository.accountProfile.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
  }

  @Test
  fun differentAccountLoginWipesBeforeSavingTokens() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ -> DIFFERENT_PROFILE }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()

    repository.completeTestLogin()

    assertEquals(
      listOf("exchange", "profile:new-access", "wipe", "save"),
      events,
    )
    assertEquals(
      NEW_TOKENS.copy(accountProfile = DIFFERENT_PROFILE),
      tokenStore.tokens,
    )
    assertEquals(DIFFERENT_PROFILE, repository.accountProfile.value)
  }

  @Test
  fun loginWithUnknownPreviousProfileWipesConservatively() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS, events)
    var profileRecoveryFails = true
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ ->
        if (profileRecoveryFails) throw IllegalStateException("offline")
        NEW_PROFILE
      }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()
    events.clear()
    profileRecoveryFails = false

    repository.completeTestLogin()

    assertEquals(
      listOf("exchange", "profile:new-access", "wipe", "save"),
      events,
    )
    assertEquals(NEW_TOKENS.copy(accountProfile = NEW_PROFILE), tokenStore.tokens)
  }

  @Test
  fun loginWithBlankPreviousProfileIdWipesConservatively() = runTest {
    val events = mutableListOf<String>()
    val previousTokens = OLD_TOKENS.copy(accountProfile = AccountProfile(" "))
    val tokenStore = FakeTokenStore(previousTokens, events)
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()

    repository.completeTestLogin()

    assertEquals(
      listOf("exchange", "profile:new-access", "wipe", "save"),
      events,
    )
    assertEquals(NEW_TOKENS.copy(accountProfile = NEW_PROFILE), tokenStore.tokens)
  }

  @Test
  fun profileFetchFailureRetainsPreviousTokensAndData() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ -> throw IllegalStateException("profile failed") }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()

    repository.completeTestLogin()

    assertEquals(listOf("exchange", "profile:new-access"), events)
    assertSame(OLD_TOKENS_WITH_PROFILE, tokenStore.tokens)
    assertTrue(tokenStore.savedTokens.isEmpty())
    assertEquals(OLD_PROFILE, repository.accountProfile.value)
    assertEquals(
      AuthState.Error("Could not verify account: profile failed"),
      repository.state.value,
    )
  }

  @Test
  fun blankFetchedProfileIdRetainsPreviousTokensAndData() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ -> AccountProfile(" ") }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()

    repository.completeTestLogin()

    assertEquals(listOf("exchange", "profile:new-access"), events)
    assertSame(OLD_TOKENS_WITH_PROFILE, tokenStore.tokens)
    assertTrue(tokenStore.savedTokens.isEmpty())
    assertEquals(OLD_PROFILE, repository.accountProfile.value)
    assertEquals(
      AuthState.Error("Could not verify account: empty stable identifier"),
      repository.state.value,
    )
  }

  @Test
  fun loginWipeFailureDoesNotSaveNewTokens() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ -> DIFFERENT_PROFILE }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe {
        events += "wipe"
        throw IllegalStateException("wipe failed")
      },
    )
    repository.restoreSession()

    repository.completeTestLogin()

    assertEquals(listOf("exchange", "profile:new-access", "wipe"), events)
    assertSame(OLD_TOKENS_WITH_PROFILE, tokenStore.tokens)
    assertTrue(tokenStore.savedTokens.isEmpty())
    assertEquals(OLD_PROFILE, repository.accountProfile.value)
    assertEquals(
      AuthState.Error("Could not clear previous account data: wipe failed"),
      repository.state.value,
    )
  }

  @Test
  fun callbackWithoutPendingLoginShowsError() = runTest {
    val events = mutableListOf<String>()
    val repository = createRepository(
      FakeTokenStore(events = events),
      FakeOAuthOperations(events),
      AccountDataWipe { events += "wipe" },
    )

    repository.completeLogin("not-a-callback")

    assertEquals(
      AuthState.Error("Login callback received but no login is in progress"),
      repository.state.value,
    )
    assertTrue(events.isEmpty())
  }

  @Test
  fun callbackWithMismatchedStateDoesNotExchangeOrWipe() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()
    val state = repository.beginTestLogin()

    repository.completeLogin(
      "${OAuthClient.REDIRECT_URI}?code=test-code&state=${Uri.encode(state + "-wrong")}",
    )

    assertEquals(
      AuthState.Error("Invalid login callback (state mismatch)"),
      repository.state.value,
    )
    assertTrue(events.isEmpty())
    assertSame(OLD_TOKENS_WITH_PROFILE, tokenStore.tokens)
    assertEquals(OLD_PROFILE, repository.accountProfile.value)
    assertFalse(repository.loginInProgress.value)
  }

  @Test
  fun providerErrorCallbackShowsErrorWithoutExchange() = runTest {
    val events = mutableListOf<String>()
    val repository = createRepository(
      FakeTokenStore(events = events),
      FakeOAuthOperations(events),
      AccountDataWipe { events += "wipe" },
    )
    val state = repository.beginTestLogin()

    repository.completeLogin(
      "${OAuthClient.REDIRECT_URI}?error=access_denied&state=${Uri.encode(state)}",
    )

    assertEquals(AuthState.Error("Login failed: access_denied"), repository.state.value)
    assertTrue(events.isEmpty())
    assertFalse(repository.loginInProgress.value)
  }

  @Test
  fun cancelledLoginIgnoresLateCallbackWithoutTouchingSession() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()
    val state = repository.beginTestLogin()

    repository.cancelLogin()
    repository.completeLogin(
      "${OAuthClient.REDIRECT_URI}?code=test-code&state=${Uri.encode(state)}",
    )

    assertTrue(events.isEmpty())
    assertSame(OLD_TOKENS_WITH_PROFILE, tokenStore.tokens)
    assertEquals(OLD_PROFILE, repository.accountProfile.value)
    assertFalse(repository.loginInProgress.value)
  }

  @Test
  fun cancellationDuringProfileFetchPreventsLateSave() = runTest {
    val events = mutableListOf<String>()
    val fetchStarted = CompletableDeferred<Unit>()
    val finishFetch = CompletableDeferred<AccountProfile>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ ->
        fetchStarted.complete(Unit)
        finishFetch.await()
      }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()
    val state = repository.beginTestLogin()
    val login = async {
      repository.completeLogin(
        "${OAuthClient.REDIRECT_URI}?code=test-code&state=${Uri.encode(state)}",
      )
    }
    runCurrent()
    fetchStarted.await()

    repository.cancelLogin()
    finishFetch.complete(NEW_PROFILE)
    login.await()

    assertEquals(listOf("exchange", "profile:new-access"), events)
    assertSame(OLD_TOKENS_WITH_PROFILE, tokenStore.tokens)
    assertTrue(tokenStore.savedTokens.isEmpty())
    assertEquals(OLD_PROFILE, repository.accountProfile.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertFalse(repository.loginInProgress.value)
  }

  @Test
  fun olderLoginCannotFinishOrClearNewerLoginAttempt() = runTest {
    val events = mutableListOf<String>()
    val fetchStarted = CompletableDeferred<Unit>()
    val finishFetch = CompletableDeferred<AccountProfile>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ ->
        fetchStarted.complete(Unit)
        finishFetch.await()
      }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()
    val oldState = repository.beginTestLogin()
    val oldLogin = async {
      repository.completeLogin(
        "${OAuthClient.REDIRECT_URI}?code=test-code&state=${Uri.encode(oldState)}",
      )
    }
    runCurrent()
    fetchStarted.await()
    repository.beginTestLogin()

    finishFetch.complete(NEW_PROFILE)
    oldLogin.await()

    assertEquals(listOf("exchange", "profile:new-access"), events)
    assertSame(OLD_TOKENS_WITH_PROFILE, tokenStore.tokens)
    assertTrue(repository.loginInProgress.value)
    repository.cancelLogin()
  }

  @Test
  fun cancelDuringVerifiedWipeCannotLeavePreviousSessionWithWipedData() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val wipeStarted = CompletableDeferred<Unit>()
    val finishWipe = CompletableDeferred<Unit>()
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ -> DIFFERENT_PROFILE }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe {
        events += "wipe"
        wipeStarted.complete(Unit)
        finishWipe.await()
      },
    )
    val state = repository.beginTestLogin()
    val login = async {
      repository.completeLogin(
        "${OAuthClient.REDIRECT_URI}?code=test-code&state=${Uri.encode(state)}",
      )
    }
    runCurrent()
    wipeStarted.await()

    repository.cancelLogin()
    finishWipe.complete(Unit)
    login.await()

    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertEquals(DIFFERENT_PROFILE, repository.accountProfile.value)
    assertEquals(DIFFERENT_PROFILE, tokenStore.tokens?.accountProfile)
    assertFalse(repository.loginInProgress.value)
    assertEquals(listOf("exchange", "profile:new-access", "wipe", "save"), events)
  }

  @Test
  fun newerBeginIsIgnoredDuringVerifiedWipeCommit() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val wipeStarted = CompletableDeferred<Unit>()
    val finishWipe = CompletableDeferred<Unit>()
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ -> DIFFERENT_PROFILE }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe {
        wipeStarted.complete(Unit)
        finishWipe.await()
      },
    )
    val state = repository.beginTestLogin()
    val login = async {
      repository.completeLogin(
        "${OAuthClient.REDIRECT_URI}?code=test-code&state=${Uri.encode(state)}",
      )
    }
    runCurrent()
    wipeStarted.await()

    val newerLogin = async { repository.beginLogin() }
    runCurrent()
    assertNull(newerLogin.await())
    finishWipe.complete(Unit)
    login.await()

    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertEquals(DIFFERENT_PROFILE, tokenStore.tokens?.accountProfile)
    assertFalse(repository.loginInProgress.value)
    assertEquals(listOf("exchange", "profile:new-access", "save"), events)
  }

  @Test
  fun coroutineCancellationDuringVerifiedWipeStillCommitsSession() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val wipeStarted = CompletableDeferred<Unit>()
    val finishWipe = CompletableDeferred<Unit>()
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ -> DIFFERENT_PROFILE }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe {
        wipeStarted.complete(Unit)
        finishWipe.await()
      },
    )
    val state = repository.beginTestLogin()
    val login = async {
      repository.completeLogin(
        "${OAuthClient.REDIRECT_URI}?code=test-code&state=${Uri.encode(state)}",
      )
    }
    runCurrent()
    wipeStarted.await()

    login.cancel(CancellationException("caller cancelled"))
    finishWipe.complete(Unit)
    login.join()

    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertEquals(DIFFERENT_PROFILE, tokenStore.tokens?.accountProfile)
    assertFalse(repository.loginInProgress.value)
    assertEquals(listOf("exchange", "profile:new-access", "save"), events)
  }

  @Test
  fun tokenRefreshPreservesOmittedRefreshTokenAndProfile() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    val operations = FakeOAuthOperations(events).apply {
      refreshResult = OAuthTokens("refreshed-access", null, Long.MAX_VALUE)
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()

    val accessToken = repository.accessToken()

    assertEquals("refreshed-access", accessToken)
    assertEquals(listOf("refresh:old-refresh", "save"), events)
    assertEquals(
      OAuthTokens(
        accessToken = "refreshed-access",
        refreshToken = "old-refresh",
        expiresAtEpochSeconds = Long.MAX_VALUE,
        accountProfile = OLD_PROFILE,
      ),
      tokenStore.tokens,
    )
    assertEquals(OLD_PROFILE, repository.accountProfile.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
  }

  @Test
  fun staleTokenRefreshDoesNotOverwriteNewerRefreshedTokens() = runTest {
    val events = mutableListOf<String>()
    val firstRefreshStarted = CompletableDeferred<Unit>()
    val secondRefreshStarted = CompletableDeferred<Unit>()
    val finishFirstRefresh = CompletableDeferred<OAuthTokens>()
    val finishSecondRefresh = CompletableDeferred<OAuthTokens>()
    val tokenStore = FakeTokenStore(OLD_TOKENS_WITH_PROFILE, events)
    var refreshCount = 0
    val operations = FakeOAuthOperations(events).apply {
      refreshProvider = {
        refreshCount++
        when (refreshCount) {
          1 -> {
            firstRefreshStarted.complete(Unit)
            finishFirstRefresh.await()
          }

          2 -> {
            secondRefreshStarted.complete(Unit)
            finishSecondRefresh.await()
          }

          else -> error("Unexpected refresh")
        }
      }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()
    val firstRefresh = async { repository.accessToken() }
    runCurrent()
    firstRefreshStarted.await()
    val secondRefresh = async { repository.accessToken() }
    runCurrent()
    secondRefreshStarted.await()
    val firstTokens = OAuthTokens("first-access", "first-refresh", Long.MAX_VALUE)

    finishFirstRefresh.complete(firstTokens)
    assertEquals("first-access", firstRefresh.await())
    finishSecondRefresh.complete(OAuthTokens("second-access", null, Long.MAX_VALUE))

    assertNull(secondRefresh.await())
    assertEquals(
      listOf("refresh:old-refresh", "refresh:old-refresh", "save"),
      events,
    )
    assertEquals(firstTokens.copy(accountProfile = OLD_PROFILE), tokenStore.tokens)
    assertEquals(1, tokenStore.savedTokens.size)
  }

  @Test
  fun refreshAccountProfileFetchesAndSavesProfile() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(VALID_TOKENS, events)
    val operations = FakeOAuthOperations(events)
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()

    repository.refreshAccountProfile()

    assertEquals(listOf("profile:valid-access", "save"), events)
    assertEquals(listOf("valid-access" to ENDPOINTS), operations.profileRequests)
    assertEquals(VALID_TOKENS.copy(accountProfile = NEW_PROFILE), tokenStore.tokens)
    assertEquals(NEW_PROFILE, repository.accountProfile.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
  }

  @Test
  fun lateProfileRefreshAfterLogoutDoesNotRecreateSession() = runTest {
    val events = mutableListOf<String>()
    val fetchStarted = CompletableDeferred<Unit>()
    val finishFetch = CompletableDeferred<AccountProfile>()
    val tokenStore = FakeTokenStore(VALID_TOKENS, events)
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ ->
        fetchStarted.complete(Unit)
        finishFetch.await()
      }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()
    val refresh = async { repository.refreshAccountProfile() }
    runCurrent()
    fetchStarted.await()

    repository.logout()
    finishFetch.complete(NEW_PROFILE)
    refresh.await()

    assertEquals(listOf("profile:valid-access", "wipe", "clear"), events)
    assertNull(tokenStore.tokens)
    assertTrue(tokenStore.savedTokens.isEmpty())
    assertNull(repository.accountProfile.value)
    assertEquals(AuthState.LoggedOut, repository.state.value)
  }

  @Test
  fun lateProfileRefreshAfterSessionChangeDoesNotOverwriteReplacement() = runTest {
    val events = mutableListOf<String>()
    val fetchStarted = CompletableDeferred<Unit>()
    val finishFetch = CompletableDeferred<AccountProfile>()
    val tokenStore = FakeTokenStore(VALID_TOKENS, events)
    val operations = FakeOAuthOperations(events).apply {
      profileProvider = { _, _ ->
        fetchStarted.complete(Unit)
        finishFetch.await()
      }
    }
    val repository = createRepository(
      tokenStore,
      operations,
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()
    val refresh = async { repository.refreshAccountProfile() }
    runCurrent()
    fetchStarted.await()
    val replacementTokens = VALID_TOKENS.copy(
      accessToken = "replacement-access",
      accountProfile = DIFFERENT_PROFILE,
    )

    tokenStore.replaceTokens(replacementTokens)
    repository.restoreSession()
    finishFetch.complete(NEW_PROFILE)
    refresh.await()

    assertEquals(listOf("profile:valid-access"), events)
    assertSame(replacementTokens, tokenStore.tokens)
    assertTrue(tokenStore.savedTokens.isEmpty())
    assertEquals(DIFFERENT_PROFILE, repository.accountProfile.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
  }

  @Test
  fun successfulLogoutWipesThenClearsTokensAndProfile() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(VALID_TOKENS, events)
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()

    repository.logout()

    assertEquals(listOf("wipe", "clear"), events)
    assertNull(tokenStore.tokens)
    assertNull(repository.accountProfile.value)
    assertEquals(AuthState.LoggedOut, repository.state.value)
    assertFalse(repository.logoutFailed.value)
  }

  @Test
  fun logoutWipeFailureRetainsSessionAndProfileAndExposesSeparateError() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(VALID_TOKENS, events)
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe {
        events += "wipe"
        throw IllegalStateException("wipe failed")
      },
    )
    repository.restoreSession()

    repository.logout()

    assertEquals(listOf("wipe"), events)
    assertSame(VALID_TOKENS, tokenStore.tokens)
    assertEquals(OLD_PROFILE, repository.accountProfile.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertTrue(repository.logoutFailed.value)

    repository.dismissLogoutError()

    assertFalse(repository.logoutFailed.value)
    assertSame(VALID_TOKENS, tokenStore.tokens)
    assertEquals(OLD_PROFILE, repository.accountProfile.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
  }

  @Test
  fun logoutTokenClearFailureIsExposedWithoutEscaping() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(VALID_TOKENS, events).apply {
      clearError = IllegalStateException("clear failed")
    }
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()

    repository.logout()

    assertEquals(listOf("wipe", "clear"), events)
    assertSame(VALID_TOKENS, tokenStore.tokens)
    assertEquals(OLD_PROFILE, repository.accountProfile.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertTrue(repository.logoutFailed.value)
  }

  private fun TestScope.createRepository(
    tokenStore: TokenStore,
    operations: OAuthOperations,
    accountDataWipe: AccountDataWipe,
  ) = OAuthAuthRepository(
    tokenStore,
    operations,
    accountDataWipe,
    StandardTestDispatcher(testScheduler),
  )

  private suspend fun OAuthAuthRepository.beginTestLogin(): String {
    val authorizationUri = Uri.parse(checkNotNull(beginLogin()))
    return checkNotNull(authorizationUri.getQueryParameter("state"))
  }

  private suspend fun OAuthAuthRepository.completeTestLogin() {
    val state = beginTestLogin()
    completeLogin(
      "${OAuthClient.REDIRECT_URI}?code=test-code&state=${Uri.encode(state)}",
    )
  }

  private class FakeTokenStore(
    initialTokens: OAuthTokens? = null,
    private val events: MutableList<String>,
  ) : TokenStore {
    var tokens: OAuthTokens? = initialTokens
      private set

    val savedTokens = mutableListOf<OAuthTokens>()
    var clearError: Exception? = null
    private var registration: OAuthClientRegistration? = REGISTRATION

    override fun saveTokens(tokens: OAuthTokens) {
      events += "save"
      this.tokens = tokens
      savedTokens += tokens
    }

    override fun loadTokens(): OAuthTokens? = tokens

    override fun clearTokens() {
      events += "clear"
      clearError?.let { throw it }
      tokens = null
    }

    override fun saveClientRegistration(registration: OAuthClientRegistration) {
      this.registration = registration
    }

    override fun loadClientRegistration(): OAuthClientRegistration? = registration

    fun replaceTokens(tokens: OAuthTokens?) {
      this.tokens = tokens
    }
  }

  private class FakeOAuthOperations(private val events: MutableList<String>) : OAuthOperations {
    var refreshResult = OAuthTokens("refreshed-access", null, Long.MAX_VALUE)
    var refreshProvider: suspend (String) -> OAuthTokens = { refreshResult }
    var profileProvider: suspend (String, OAuthEndpoints) -> AccountProfile = { _, _ ->
      NEW_PROFILE
    }
    val profileRequests = mutableListOf<Pair<String, OAuthEndpoints>>()

    override suspend fun discover(): OAuthEndpoints = ENDPOINTS

    override suspend fun registerClient(registrationEndpoint: String): OAuthClientRegistration =
      REGISTRATION

    override suspend fun exchangeCode(
      tokenEndpoint: String,
      code: String,
      verifier: String,
      registration: OAuthClientRegistration,
    ): OAuthTokens {
      events += "exchange"
      return NEW_TOKENS
    }

    override suspend fun refreshTokens(
      tokenEndpoint: String,
      refreshToken: String,
      registration: OAuthClientRegistration,
    ): OAuthTokens {
      events += "refresh:$refreshToken"
      return refreshProvider(refreshToken)
    }

    override suspend fun fetchAccountProfile(
      accessToken: String,
      endpoints: OAuthEndpoints,
    ): AccountProfile {
      events += "profile:$accessToken"
      profileRequests += accessToken to endpoints
      return profileProvider(accessToken, endpoints)
    }
  }

  private companion object {
    val OLD_PROFILE = AccountProfile(
      stableId = "account-1",
      email = "old@example.com",
      displayName = "Old Name",
    )
    val NEW_PROFILE = AccountProfile(
      stableId = "account-1",
      email = "new@example.com",
      displayName = "New Name",
    )
    val DIFFERENT_PROFILE = AccountProfile(
      stableId = "account-2",
      email = "different@example.com",
      displayName = "Different Name",
    )
    val OLD_TOKENS = OAuthTokens("old-access", "old-refresh", 1L)
    val OLD_TOKENS_WITH_PROFILE = OLD_TOKENS.copy(accountProfile = OLD_PROFILE)
    val NEW_TOKENS = OAuthTokens("new-access", "new-refresh", 2L)
    val VALID_TOKENS = OAuthTokens(
      accessToken = "valid-access",
      refreshToken = "valid-refresh",
      expiresAtEpochSeconds = Long.MAX_VALUE,
      accountProfile = OLD_PROFILE,
    )
    val REGISTRATION = OAuthClientRegistration("client-id", "client-secret")
    val ENDPOINTS = OAuthEndpoints(
      authorization = "https://example.com/authorize",
      token = "https://example.com/token",
      registration = "https://example.com/register",
    )
  }
}
