package app.papertrail.reader.auth

import app.papertrail.reader.auth.model.OAuthClientRegistration
import app.papertrail.reader.auth.model.OAuthTokens
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.ParametersBuilder
import io.ktor.http.contentType
import io.ktor.http.parameters
import java.time.Instant
import java.util.Base64
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Readwise OAuth 2.0 endpoints, from the discovery document. */
data class OAuthEndpoints(val authorization: String, val token: String, val registration: String)

/**
 * HTTP client for the Readwise OAuth server: discovery, dynamic client
 * registration, token exchange and refresh. Mirrors poc/auth.py and
 * docs/API_KNOWLEDGE.md.
 */
class OAuthClient(private val http: HttpClient) : OAuthOperations {

  override suspend fun discover(): OAuthEndpoints {
    val doc: DiscoveryDocument = http.get(DISCOVERY_URL).body()
    return OAuthEndpoints(
      authorization = doc.authorizationEndpoint,
      token = doc.tokenEndpoint,
      registration = doc.registrationEndpoint,
    )
  }

  override suspend fun registerClient(registrationEndpoint: String): OAuthClientRegistration {
    val response: RegistrationResponse = http.post(registrationEndpoint) {
      contentType(ContentType.Application.Json)
      setBody(
        RegistrationRequest(
          clientName = CLIENT_NAME,
          redirectUris = listOf(REDIRECT_URI),
          grantTypes = listOf("authorization_code", "refresh_token"),
          tokenEndpointAuthMethod = "client_secret_basic",
        ),
      )
    }.body()
    return OAuthClientRegistration(response.clientId, response.clientSecret)
  }

  override suspend fun exchangeCode(
    tokenEndpoint: String,
    code: String,
    verifier: String,
    registration: OAuthClientRegistration,
  ): OAuthTokens = tokenRequest(tokenEndpoint, registration) {
    append("grant_type", "authorization_code")
    append("code", code)
    append("redirect_uri", REDIRECT_URI)
    append("code_verifier", verifier)
  }

  override suspend fun refreshTokens(
    tokenEndpoint: String,
    refreshToken: String,
    registration: OAuthClientRegistration,
  ): OAuthTokens = tokenRequest(tokenEndpoint, registration) {
    append("grant_type", "refresh_token")
    append("refresh_token", refreshToken)
  }

  private suspend fun tokenRequest(
    tokenEndpoint: String,
    registration: OAuthClientRegistration,
    form: ParametersBuilder.() -> Unit,
  ): OAuthTokens {
    val response: TokenResponse = http.submitForm(
      url = tokenEndpoint,
      formParameters = parameters(form),
    ) {
      val credentials = Base64.getEncoder().encodeToString(
        "${registration.clientId}:${registration.clientSecret}".toByteArray(Charsets.UTF_8),
      )
      header(HttpHeaders.Authorization, "Basic $credentials")
    }.body()
    return OAuthTokens(
      accessToken = response.accessToken,
      refreshToken = response.refreshToken,
      expiresAtEpochSeconds =
        Instant.now().epochSecond + (response.expiresIn ?: DEFAULT_EXPIRES_IN_SECONDS),
    )
  }

  companion object {
    const val DISCOVERY_URL = "https://readwise.io/o/.well-known/oauth-authorization-server"
    const val REDIRECT_URI = "app.papertrail.reader://callback"
    const val SCOPES = "openid read write"
    const val CLIENT_NAME = "papertrail"
    private const val DEFAULT_EXPIRES_IN_SECONDS = 3600L
  }
}

@Serializable
private data class DiscoveryDocument(
  @SerialName("authorization_endpoint") val authorizationEndpoint: String,
  @SerialName("token_endpoint") val tokenEndpoint: String,
  @SerialName("registration_endpoint") val registrationEndpoint: String,
)

@Serializable
private data class RegistrationRequest(
  @SerialName("client_name") val clientName: String,
  @SerialName("redirect_uris") val redirectUris: List<String>,
  @SerialName("grant_types") val grantTypes: List<String>,
  @SerialName("token_endpoint_auth_method") val tokenEndpointAuthMethod: String,
)

@Serializable
private data class RegistrationResponse(
  @SerialName("client_id") val clientId: String,
  @SerialName("client_secret") val clientSecret: String,
)

@Serializable
private data class TokenResponse(
  @SerialName("access_token") val accessToken: String,
  @SerialName("refresh_token") val refreshToken: String? = null,
  @SerialName("expires_in") val expiresIn: Long? = null,
)
