package app.papertrail.reader.auth

/** Account-scoped local data that must be removed before auth state changes accounts. */
fun interface AccountDataWipe {
  suspend fun wipe()
}
