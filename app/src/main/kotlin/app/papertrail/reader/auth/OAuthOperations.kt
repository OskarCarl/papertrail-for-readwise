package app.papertrail.reader.auth

import app.papertrail.reader.auth.model.AccountProfile
import app.papertrail.reader.auth.model.OAuthClientRegistration
import app.papertrail.reader.auth.model.OAuthTokens

/** Network boundary for OAuth discovery, registration, exchange, and refresh. */
interface OAuthOperations {
  suspend fun discover(): OAuthEndpoints

  suspend fun registerClient(registrationEndpoint: String): OAuthClientRegistration

  suspend fun exchangeCode(
    tokenEndpoint: String,
    code: String,
    verifier: String,
    registration: OAuthClientRegistration,
  ): OAuthTokens

  suspend fun refreshTokens(
    tokenEndpoint: String,
    refreshToken: String,
    registration: OAuthClientRegistration,
  ): OAuthTokens

  /** Returns the verified OIDC identity and, when available, legacy profile details. */
  suspend fun fetchAccountProfile(accessToken: String, endpoints: OAuthEndpoints): AccountProfile
}
