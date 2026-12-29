package app.papertrail.reader.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import app.papertrail.reader.auth.model.OAuthClientRegistration
import app.papertrail.reader.auth.model.OAuthTokens
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Encrypts OAuth tokens and the client registration at rest with an AES-256-GCM
 * key held in the Android Keystore (ADR-0029). Key material never leaves the
 * Keystore; only ciphertext is written to SharedPreferences.
 *
 * Hand-rolled rather than androidx.security:security-crypto, which is deprecated
 * as of 1.1.0 (see ADR-0030). The prefs file is excluded from Auto Backup
 * (res/xml/backup_rules.xml) because the Keystore key does not survive a restore.
 */
class TokenStorage(context: Context) : TokenStore {

  private val prefs = context.applicationContext.getSharedPreferences(
    PREFS_NAME,
    Context.MODE_PRIVATE,
  )
  private val json = Json { ignoreUnknownKeys = true }
  private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

  @Synchronized
  override fun saveTokens(tokens: OAuthTokens) {
    prefs.edit().putString(KEY_TOKENS, encrypt(json.encodeToString(tokens))).apply()
  }

  @Synchronized
  override fun loadTokens(): OAuthTokens? = load(KEY_TOKENS)

  @Synchronized
  override fun clearTokens() {
    prefs.edit().remove(KEY_TOKENS).apply()
  }

  @Synchronized
  override fun saveClientRegistration(registration: OAuthClientRegistration) {
    prefs.edit().putString(KEY_REGISTRATION, encrypt(json.encodeToString(registration))).apply()
  }

  @Synchronized
  override fun loadClientRegistration(): OAuthClientRegistration? = load(KEY_REGISTRATION)

  private inline fun <reified T> load(key: String): T? {
    val encrypted = prefs.getString(key, null) ?: return null
    return try {
      json.decodeFromString<T>(decrypt(encrypted))
    } catch (e: Exception) {
      // Undecryptable (e.g. ciphertext restored without its Keystore key, or a
      // invalidated key): treat as absent and remove it.
      prefs.edit().remove(key).apply()
      null
    }
  }

  private fun encrypt(plaintext: String): String {
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
    val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
    // Fresh random IV per encryption; prepend it to the ciphertext.
    return Base64.getEncoder().encodeToString(cipher.iv + ciphertext)
  }

  private fun decrypt(encoded: String): String {
    val bytes = Base64.getDecoder().decode(encoded)
    require(bytes.size > IV_LENGTH_BYTES) { "Ciphertext too short" }
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(
      Cipher.DECRYPT_MODE,
      getOrCreateKey(),
      GCMParameterSpec(GCM_TAG_LENGTH_BITS, bytes, 0, IV_LENGTH_BYTES),
    )
    val plaintext = cipher.doFinal(bytes, IV_LENGTH_BYTES, bytes.size - IV_LENGTH_BYTES)
    return String(plaintext, Charsets.UTF_8)
  }

  private fun getOrCreateKey(): SecretKey {
    (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
    generator.init(
      KeyGenParameterSpec.Builder(
        KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build(),
    )
    return generator.generateKey()
  }

  private companion object {
    const val PREFS_NAME = "auth_tokens" // file name referenced by backup_rules.xml
    const val KEY_ALIAS = "papertrail_auth_key"
    const val KEY_TOKENS = "oauth_tokens"
    const val KEY_REGISTRATION = "oauth_client_registration"
    const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val IV_LENGTH_BYTES = 12
    const val GCM_TAG_LENGTH_BITS = 128
  }
}
