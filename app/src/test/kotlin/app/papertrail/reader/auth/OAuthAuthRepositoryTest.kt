package app.papertrail.reader.auth

import android.app.Application
import android.net.Uri
import app.papertrail.reader.auth.model.AuthState
import app.papertrail.reader.auth.model.OAuthClientRegistration
import app.papertrail.reader.auth.model.OAuthTokens
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
  fun successfulLoginExchangesWipesThenSavesTokens() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(events = events)
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe { events += "wipe" },
    )

    repository.completeTestLogin()

    assertEquals(listOf("exchange", "wipe", "save"), events)
    assertEquals(NEW_TOKENS, tokenStore.tokens)
    assertEquals(AuthState.LoggedIn, repository.state.value)
  }

  @Test
  fun successfulLogoutWipesThenClearsTokens() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS, events)
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe { events += "wipe" },
    )
    repository.restoreSession()

    repository.logout()

    assertEquals(listOf("wipe", "clear"), events)
    assertNull(tokenStore.tokens)
    assertEquals(AuthState.LoggedOut, repository.state.value)
    assertFalse(repository.logoutFailed.value)
  }

  @Test
  fun logoutWipeFailureRetainsSessionAndExposesSeparateError() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS, events)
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
    assertSame(OLD_TOKENS, tokenStore.tokens)
    assertEquals(AuthState.LoggedIn, repository.state.value)
    assertTrue(repository.logoutFailed.value)

    repository.dismissLogoutError()

    assertFalse(repository.logoutFailed.value)
    assertEquals(AuthState.LoggedIn, repository.state.value)
  }

  @Test
  fun loginWipeFailureDoesNotSaveNewTokens() = runTest {
    val events = mutableListOf<String>()
    val tokenStore = FakeTokenStore(OLD_TOKENS, events)
    val repository = createRepository(
      tokenStore,
      FakeOAuthOperations(events),
      AccountDataWipe {
        events += "wipe"
        throw IllegalStateException("wipe failed")
      },
    )

    repository.completeTestLogin()

    assertEquals(listOf("exchange", "wipe"), events)
    assertSame(OLD_TOKENS, tokenStore.tokens)
    assertEquals(
      AuthState.Error("Could not clear previous account data: wipe failed"),
      repository.state.value,
    )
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

  private suspend fun OAuthAuthRepository.completeTestLogin() {
    val authorizationUri = Uri.parse(checkNotNull(beginLogin()))
    val state = checkNotNull(authorizationUri.getQueryParameter("state"))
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

    private var registration = REGISTRATION

    override fun saveTokens(tokens: OAuthTokens) {
      events += "save"
      this.tokens = tokens
    }

    override fun loadTokens(): OAuthTokens? = tokens

    override fun clearTokens() {
      events += "clear"
      tokens = null
    }

    override fun saveClientRegistration(registration: OAuthClientRegistration) {
      this.registration = registration
    }

    override fun loadClientRegistration(): OAuthClientRegistration = registration
  }

  private class FakeOAuthOperations(private val events: MutableList<String>) : OAuthOperations {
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
    ): OAuthTokens = error("Not used in these tests")
  }

  private companion object {
    val OLD_TOKENS = OAuthTokens("old-access", "old-refresh", 1L)
    val NEW_TOKENS = OAuthTokens("new-access", "new-refresh", 2L)
    val REGISTRATION = OAuthClientRegistration("client-id", "client-secret")
    val ENDPOINTS = OAuthEndpoints(
      authorization = "https://example.com/authorize",
      token = "https://example.com/token",
      registration = "https://example.com/register",
    )
  }
}
