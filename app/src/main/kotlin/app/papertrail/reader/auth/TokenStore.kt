package app.papertrail.reader.auth

import app.papertrail.reader.auth.model.OAuthClientRegistration
import app.papertrail.reader.auth.model.OAuthTokens

/** Storage boundary that keeps authentication logic independently testable. */
interface TokenStore {
  fun saveTokens(tokens: OAuthTokens)

  fun loadTokens(): OAuthTokens?

  fun clearTokens()

  fun saveClientRegistration(registration: OAuthClientRegistration)

  fun loadClientRegistration(): OAuthClientRegistration?
}
