package app.papertrail.reader.di

import android.content.Context
import app.papertrail.reader.auth.AuthRepository
import app.papertrail.reader.auth.OAuthAuthRepository
import app.papertrail.reader.auth.OAuthClient
import app.papertrail.reader.auth.TokenStorage
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/** Simple manual dependency injection — no framework. */
class AppContainer(context: Context) {

  private val httpClient = HttpClient(Android) {
    install(ContentNegotiation) {
      json(Json { ignoreUnknownKeys = true })
    }
  }

  val authRepository: AuthRepository = OAuthAuthRepository(
    tokenStorage = TokenStorage(context),
    oAuthClient = OAuthClient(httpClient),
  )
}
