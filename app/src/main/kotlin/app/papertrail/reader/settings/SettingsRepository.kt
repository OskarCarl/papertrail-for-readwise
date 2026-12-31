package app.papertrail.reader.settings

import kotlinx.coroutines.flow.Flow

/** Device-level preferences retained across logout and account switches (ADR-0025). */
interface SettingsRepository {
  val settings: Flow<AppSettings>

  suspend fun setUnreadOnlyFeed(unreadOnly: Boolean)

  suspend fun setPrefetchEnabled(enabled: Boolean)

  /** Inbox, Later, and Archive use binary switches; Feed uses [setFeedPrefetch]. */
  suspend fun setLocationPrefetchEnabled(location: BinaryPrefetchLocation, enabled: Boolean)

  suspend fun setFeedPrefetch(prefetch: FeedPrefetch)

  suspend fun setReaderSettings(settings: ReaderSettings)
}
