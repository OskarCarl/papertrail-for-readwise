package app.papertrail.reader.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.papertrail.reader.settings.AppSettings
import app.papertrail.reader.settings.BinaryPrefetchLocation
import app.papertrail.reader.settings.FeedPrefetch
import app.papertrail.reader.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val settingsRepository: SettingsRepository) : ViewModel() {

  val settings: StateFlow<AppSettings?> = settingsRepository.settings.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = null,
  )

  fun setUnreadOnlyFeed(unreadOnly: Boolean) {
    viewModelScope.launch { settingsRepository.setUnreadOnlyFeed(unreadOnly) }
  }

  fun setPrefetchEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setPrefetchEnabled(enabled) }
  }

  fun setLocationPrefetchEnabled(location: BinaryPrefetchLocation, enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.setLocationPrefetchEnabled(location, enabled)
    }
  }

  fun setFeedPrefetch(prefetch: FeedPrefetch) {
    viewModelScope.launch { settingsRepository.setFeedPrefetch(prefetch) }
  }

  companion object {
    fun factory(settingsRepository: SettingsRepository) = viewModelFactory {
      initializer { SettingsViewModel(settingsRepository) }
    }
  }
}
