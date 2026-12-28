package app.papertrail.reader.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** PKCE (RFC 7636) with S256 only — the Readwise server rejects `plain` (ADR-0029). */
object PkceGenerator {

  private val secureRandom = SecureRandom()
  private val base64Url = Base64.getUrlEncoder().withoutPadding()

  fun generateVerifier(): String {
    val bytes = ByteArray(VERIFIER_BYTES)
    secureRandom.nextBytes(bytes)
    return base64Url.encodeToString(bytes)
  }

  fun generateChallenge(verifier: String): String {
    val digest = MessageDigest.getInstance(
      "SHA-256",
    ).digest(verifier.toByteArray(Charsets.US_ASCII))
    return base64Url.encodeToString(digest)
  }

  /** Cryptographically random `state` parameter, validated on the redirect callback (ADR-0029). */
  fun generateState(): String {
    val bytes = ByteArray(STATE_BYTES)
    secureRandom.nextBytes(bytes)
    return base64Url.encodeToString(bytes)
  }

  private const val VERIFIER_BYTES = 48 // -> 64 base64url chars, within RFC 7636's 43..128
  private const val STATE_BYTES = 16
}
