package app.papertrail.reader.ui.login

import app.papertrail.reader.auth.AuthRepository
import app.papertrail.reader.auth.DebugAuthRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Supplies the local-account action only when debug authentication is installed. */
fun createLoginLongPressAction(
  authRepository: AuthRepository,
  scope: CoroutineScope,
  feedbackDispatcher: CoroutineDispatcher,
  onFeedback: (String) -> Unit,
): (() -> Unit)? {
  val debugRepository = authRepository as? DebugAuthRepository ?: return null
  return {
    scope.launch {
      val created = debugRepository.loginWithSampleAccount()
      withContext(feedbackDispatcher) {
        // Debug-only strings are deliberately kept out of release resources.
        onFeedback(
          if (created) {
            "Debug account ready"
          } else {
            "Could not create the local debug account"
          },
        )
      }
    }
  }
}
