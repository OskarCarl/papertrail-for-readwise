package app.papertrail.reader.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import app.papertrail.reader.ui.eink.EinkToast
import app.papertrail.reader.ui.main.MainViewModel
import kotlinx.coroutines.delay

/** Shows app-level feedback across destinations, deferring to a screen's higher-priority toast. */
@Composable
internal fun AppFeedbackToast(
  message: String?,
  isBlocked: Boolean,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val currentOnDismiss = rememberUpdatedState(onDismiss)
  LaunchedEffect(message, isBlocked) {
    if (message != null && !isBlocked) {
      delay(MainViewModel.TOAST_MIN_DURATION_MS)
      currentOnDismiss.value()
    }
  }

  if (message != null && !isBlocked) {
    key(message) {
      EinkToast(text = message, modifier = modifier)
    }
  }
}
