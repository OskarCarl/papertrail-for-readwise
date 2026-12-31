package app.papertrail.reader.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull

class FakeSettingsRepository(initialSettings: AppSettings? = AppSettings()) : SettingsRepository {
  private val mutableSettings = MutableStateFlow(initialSettings)
  override val settings: Flow<AppSettings> = mutableSettings.filterNotNull()

  val currentSettings: AppSettings
    get() = requireNotNull(mutableSettings.value)

  fun emitSettings(settings: AppSettings) {
    mutableSettings.value = settings
  }

  override suspend fun setUnreadOnlyFeed(unreadOnly: Boolean) {
    mutableSettings.value = currentSettings.copy(unreadOnlyFeed = unreadOnly)
  }

  override suspend fun setPrefetchEnabled(enabled: Boolean) {
    mutableSettings.value = currentSettings.copy(
      prefetch = currentSettings.prefetch.copy(enabled = enabled),
    )
  }

  override suspend fun setLocationPrefetchEnabled(
    location: BinaryPrefetchLocation,
    enabled: Boolean,
  ) {
    val prefetch = currentSettings.prefetch
    val updated = when (location) {
      BinaryPrefetchLocation.INBOX -> prefetch.copy(inbox = enabled)
      BinaryPrefetchLocation.LATER -> prefetch.copy(later = enabled)
      BinaryPrefetchLocation.ARCHIVE -> prefetch.copy(archive = enabled)
    }
    mutableSettings.value = currentSettings.copy(prefetch = updated)
  }

  override suspend fun setFeedPrefetch(prefetch: FeedPrefetch) {
    mutableSettings.value = currentSettings.copy(
      prefetch = currentSettings.prefetch.copy(feed = prefetch),
    )
  }

  override suspend fun setReaderSettings(settings: ReaderSettings) {
    mutableSettings.value = currentSettings.copy(reader = settings)
  }
}
