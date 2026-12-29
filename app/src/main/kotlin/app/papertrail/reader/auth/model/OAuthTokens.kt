package app.papertrail.reader.auth.model

import kotlinx.serialization.Serializable

@Serializable
data class OAuthTokens(
  val accessToken: String,
  val refreshToken: String?,
  val expiresAtEpochSeconds: Long,
  val accountProfile: AccountProfile? = null,
)
