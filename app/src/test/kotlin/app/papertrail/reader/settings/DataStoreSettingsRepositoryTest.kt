package app.papertrail.reader.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.papertrail.reader.settings.BinaryPrefetchLocation
import java.nio.file.Files
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataStoreSettingsRepositoryTest {

  @Test
  fun defaultsAndAllSettersArePersisted() = runTest {
    val file = Files.createTempFile("papertrail-settings", ".preferences_pb").toFile()
    file.delete()
    val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
    val repository = DataStoreSettingsRepository(dataStore)

    assertEquals(AppSettings(), repository.settings.first())

    repository.setUnreadOnlyFeed(false)
    repository.setPrefetchEnabled(false)
    repository.setLocationPrefetchEnabled(BinaryPrefetchLocation.INBOX, false)
    repository.setLocationPrefetchEnabled(BinaryPrefetchLocation.LATER, false)
    repository.setLocationPrefetchEnabled(BinaryPrefetchLocation.ARCHIVE, true)
    repository.setFeedPrefetch(FeedPrefetch.ALL)

    val settings = repository.settings.first()
    assertFalse(settings.unreadOnlyFeed)
    assertFalse(settings.prefetch.enabled)
    assertFalse(settings.prefetch.inbox)
    assertFalse(settings.prefetch.later)
    assertTrue(settings.prefetch.archive)
    assertEquals(FeedPrefetch.ALL, settings.prefetch.feed)

    repository.setPrefetchEnabled(true)
    assertEquals(
      settings.prefetch.copy(enabled = true),
      repository.settings.first().prefetch,
    )
    file.delete()
  }

  @Test
  fun invalidStoredFeedValueFallsBackToUnread() = runTest {
    val file = Files.createTempFile("papertrail-settings", ".preferences_pb").toFile()
    file.delete()
    val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
    dataStore.edit { preferences ->
      preferences[stringPreferencesKey("prefetch_feed")] = "invalid"
    }
    val repository = DataStoreSettingsRepository(dataStore)

    assertEquals(FeedPrefetch.UNREAD, repository.settings.first().prefetch.feed)
    file.delete()
  }
}
