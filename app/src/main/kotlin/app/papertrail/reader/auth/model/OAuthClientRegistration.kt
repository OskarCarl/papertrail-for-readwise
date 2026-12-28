package app.papertrail.reader.auth.model

import kotlinx.serialization.Serializable

@Serializable
data class OAuthClientRegistration(val clientId: String, val clientSecret: String)
