package app.papertrail.reader.auth.model

import kotlinx.serialization.Serializable

/** Account details safe to show in the app; [stableId] is never an email address. */
@Serializable
data class AccountProfile(
  val stableId: String,
  val email: String? = null,
  val displayName: String? = null,
)
