package app.papertrail.reader.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class DataStoreSettingsRepository(private val dataStore: DataStore<Preferences>) :
  SettingsRepository {

  override val settings: Flow<AppSettings> = dataStore.data
    .catch { error ->
      if (error is IOException) {
        emit(emptyPreferences())
      } else {
        throw error
      }
    }
    .map { preferences ->
      AppSettings(
        unreadOnlyFeed = preferences[UNREAD_ONLY_FEED] ?: true,
        prefetch = PrefetchSettings(
          enabled = preferences[PREFETCH_ENABLED] ?: true,
          inbox = preferences[PREFETCH_INBOX] ?: true,
          later = preferences[PREFETCH_LATER] ?: true,
          archive = preferences[PREFETCH_ARCHIVE] ?: false,
          feed = FeedPrefetch.fromStorageValue(preferences[PREFETCH_FEED])
            ?: FeedPrefetch.UNREAD,
        ),
      )
    }

  override suspend fun setUnreadOnlyFeed(unreadOnly: Boolean) {
    dataStore.edit { preferences ->
      preferences[UNREAD_ONLY_FEED] = unreadOnly
    }
  }

  override suspend fun setPrefetchEnabled(enabled: Boolean) {
    dataStore.edit { preferences ->
      preferences[PREFETCH_ENABLED] = enabled
    }
  }

  override suspend fun setLocationPrefetchEnabled(
    location: BinaryPrefetchLocation,
    enabled: Boolean,
  ) {
    dataStore.edit { preferences ->
      val key = when (location) {
        BinaryPrefetchLocation.INBOX -> PREFETCH_INBOX
        BinaryPrefetchLocation.LATER -> PREFETCH_LATER
        BinaryPrefetchLocation.ARCHIVE -> PREFETCH_ARCHIVE
      }
      preferences[key] = enabled
    }
  }

  override suspend fun setFeedPrefetch(prefetch: FeedPrefetch) {
    dataStore.edit { preferences ->
      preferences[PREFETCH_FEED] = prefetch.storageValue
    }
  }

  private companion object {
    val UNREAD_ONLY_FEED = booleanPreferencesKey("unread_only_feed")
    val PREFETCH_ENABLED = booleanPreferencesKey("prefetch_enabled")
    val PREFETCH_INBOX = booleanPreferencesKey("prefetch_inbox")
    val PREFETCH_LATER = booleanPreferencesKey("prefetch_later")
    val PREFETCH_ARCHIVE = booleanPreferencesKey("prefetch_archive")
    val PREFETCH_FEED = stringPreferencesKey("prefetch_feed")
  }
}
