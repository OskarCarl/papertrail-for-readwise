package app.papertrail.reader.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlin.math.roundToInt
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
        reader = ReaderSettings(
          typeface = ReaderTypeface.fromStorageValue(preferences[READER_TYPEFACE])
            ?: ReaderTypeface.LITERATA,
          fontSizeSp = preferences[READER_FONT_SIZE_SP]
            ?.takeIf { it in 16..32 }
            ?: ReaderSettings().fontSizeSp,
          lineSpacing = preferences[READER_LINE_SPACING].validLineSpacing(),
          horizontalMarginsDp = preferences[READER_HORIZONTAL_MARGINS_DP]
            ?.takeIf { it in 16..64 && (it - 16) % 8 == 0 }
            ?: ReaderSettings().horizontalMarginsDp,
          justifyText = preferences[READER_JUSTIFY_TEXT] ?: false,
          textDirection = ReaderTextDirection.fromStorageValue(
            preferences[READER_TEXT_DIRECTION],
          ) ?: ReaderTextDirection.LTR,
          showPagingButtons = preferences[READER_SHOW_PAGING_BUTTONS] ?: true,
          pageTurnTapRegionsEnabled = preferences[READER_PAGE_TURN_TAP_REGIONS_ENABLED]
            ?: true,
          pageTurnLayout = ReaderPageTurnLayout.fromStorageValue(
            preferences[READER_PAGE_TURN_LAYOUT],
          ) ?: ReaderPageTurnLayout.STANDARD,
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

  override suspend fun setReaderSettings(settings: ReaderSettings) {
    dataStore.edit { preferences ->
      preferences[READER_TYPEFACE] = settings.typeface.storageValue
      preferences[READER_FONT_SIZE_SP] = settings.fontSizeSp
      preferences[READER_LINE_SPACING] = settings.lineSpacing
      preferences[READER_HORIZONTAL_MARGINS_DP] = settings.horizontalMarginsDp
      preferences[READER_JUSTIFY_TEXT] = settings.justifyText
      preferences[READER_TEXT_DIRECTION] = settings.textDirection.storageValue
      preferences[READER_SHOW_PAGING_BUTTONS] = settings.showPagingButtons
      preferences[READER_PAGE_TURN_TAP_REGIONS_ENABLED] =
        settings.pageTurnTapRegionsEnabled
      preferences[READER_PAGE_TURN_LAYOUT] = settings.pageTurnLayout.storageValue
    }
  }

  private fun Float?.validLineSpacing(): Float {
    val default = ReaderSettings().lineSpacing
    if (this == null || !isFinite()) return default

    val step = (this * 10).roundToInt()
    return takeIf {
      step in 12..20 && it == step / 10f
    } ?: default
  }

  private companion object {
    val UNREAD_ONLY_FEED = booleanPreferencesKey("unread_only_feed")
    val PREFETCH_ENABLED = booleanPreferencesKey("prefetch_enabled")
    val PREFETCH_INBOX = booleanPreferencesKey("prefetch_inbox")
    val PREFETCH_LATER = booleanPreferencesKey("prefetch_later")
    val PREFETCH_ARCHIVE = booleanPreferencesKey("prefetch_archive")
    val PREFETCH_FEED = stringPreferencesKey("prefetch_feed")
    val READER_TYPEFACE = stringPreferencesKey("reader_typeface")
    val READER_FONT_SIZE_SP = intPreferencesKey("reader_font_size_sp")
    val READER_LINE_SPACING = floatPreferencesKey("reader_line_spacing")
    val READER_HORIZONTAL_MARGINS_DP = intPreferencesKey("reader_horizontal_margins_dp")
    val READER_JUSTIFY_TEXT = booleanPreferencesKey("reader_justify_text")
    val READER_TEXT_DIRECTION = stringPreferencesKey("reader_text_direction")
    val READER_SHOW_PAGING_BUTTONS = booleanPreferencesKey("reader_show_paging_buttons")
    val READER_PAGE_TURN_TAP_REGIONS_ENABLED =
      booleanPreferencesKey("reader_page_turn_tap_regions_enabled")
    val READER_PAGE_TURN_LAYOUT = stringPreferencesKey("reader_page_turn_layout")
  }
}
