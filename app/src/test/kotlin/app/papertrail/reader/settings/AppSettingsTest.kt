package app.papertrail.reader.settings

import app.papertrail.reader.data.ArticleLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {

  @Test
  fun defaultsMatchSelectedPrototypeBehavior() {
    assertEquals(
      AppSettings(
        unreadOnlyFeed = true,
        prefetch = PrefetchSettings(
          enabled = true,
          inbox = true,
          later = true,
          archive = false,
          feed = FeedPrefetch.UNREAD,
        ),
      ),
      AppSettings(),
    )
  }

  @Test
  fun masterSwitchDisablesEveryLocationWithoutChangingSubordinateValues() {
    val settings = PrefetchSettings(
      enabled = false,
      inbox = false,
      later = true,
      archive = true,
      feed = FeedPrefetch.ALL,
    )

    ArticleLocation.entries.forEach { location ->
      assertFalse(settings.allows(location))
    }
    assertFalse(settings.inbox)
    assertTrue(settings.later)
    assertTrue(settings.archive)
    assertEquals(FeedPrefetch.ALL, settings.feed)
  }

  @Test
  fun binaryLocationSwitchesControlOnlyTheirOwnLocation() {
    val settings = PrefetchSettings(inbox = false, later = true, archive = false)

    assertFalse(settings.allows(ArticleLocation.INBOX))
    assertTrue(settings.allows(ArticleLocation.LATER))
    assertFalse(settings.allows(ArticleLocation.ARCHIVE))
  }

  @Test
  fun feedPolicyDistinguishesNoneUnreadAndAll() {
    val base = PrefetchSettings()

    assertFalse(base.copy(feed = FeedPrefetch.NONE).allows(ArticleLocation.FEED))
    assertTrue(base.allows(ArticleLocation.FEED, isViewed = false))
    assertFalse(base.allows(ArticleLocation.FEED, isViewed = true))
    assertTrue(
      base.copy(feed = FeedPrefetch.ALL).allows(ArticleLocation.FEED, isViewed = true),
    )
  }

  @Test
  fun feedStorageValuesHaveSafeFallbackParsing() {
    FeedPrefetch.entries.forEach { prefetch ->
      assertEquals(prefetch, FeedPrefetch.fromStorageValue(prefetch.storageValue))
    }
    assertEquals(null, FeedPrefetch.fromStorageValue("invalid"))
    assertEquals(null, FeedPrefetch.fromStorageValue(null))
  }
}
