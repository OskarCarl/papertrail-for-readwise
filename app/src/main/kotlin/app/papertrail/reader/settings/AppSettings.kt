package app.papertrail.reader.settings

import app.papertrail.reader.data.ArticleLocation

data class AppSettings(
  val unreadOnlyFeed: Boolean = true,
  val prefetch: PrefetchSettings = PrefetchSettings(),
  val reader: ReaderSettings = ReaderSettings(),
)

data class PrefetchSettings(
  val enabled: Boolean = true,
  val inbox: Boolean = true,
  val later: Boolean = true,
  val archive: Boolean = false,
  val feed: FeedPrefetch = FeedPrefetch.UNREAD,
) {
  /** Policy for the future background sync engine; on-demand reads are not affected. */
  fun allows(location: ArticleLocation, isViewed: Boolean = false): Boolean {
    if (!enabled) return false
    return when (location) {
      ArticleLocation.INBOX -> inbox

      ArticleLocation.LATER -> later

      ArticleLocation.ARCHIVE -> archive

      ArticleLocation.FEED -> when (feed) {
        FeedPrefetch.NONE -> false
        FeedPrefetch.UNREAD -> !isViewed
        FeedPrefetch.ALL -> true
      }
    }
  }
}

enum class BinaryPrefetchLocation {
  INBOX,
  LATER,
  ARCHIVE,
}

enum class FeedPrefetch(val storageValue: String) {
  NONE("none"),
  UNREAD("unread"),
  ALL("all"),
  ;

  companion object {
    fun fromStorageValue(value: String?): FeedPrefetch? =
      entries.firstOrNull { it.storageValue == value }
  }
}
