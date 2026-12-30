package app.papertrail.reader.ui.login

import app.papertrail.reader.auth.AuthRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

/** Release builds have no alternative login gesture. */
fun createLoginLongPressAction(
  authRepository: AuthRepository,
  scope: CoroutineScope,
  feedbackDispatcher: CoroutineDispatcher,
  onFeedback: (String) -> Unit,
): (() -> Unit)? = null
