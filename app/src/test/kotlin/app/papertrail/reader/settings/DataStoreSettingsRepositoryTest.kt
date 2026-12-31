package app.papertrail.reader.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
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

  @Test
  fun readerSettingsRoundTripPersistsEveryField() = runTest {
    val file = Files.createTempFile("papertrail-settings", ".preferences_pb").toFile()
    file.delete()
    val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
    val repository = DataStoreSettingsRepository(dataStore)
    val reader = ReaderSettings(
      typeface = ReaderTypeface.OPENDYSLEXIC,
      fontSizeSp = 32,
      lineSpacing = 2.0f,
      horizontalMarginsDp = 64,
      justifyText = true,
      textDirection = ReaderTextDirection.RTL,
      showPagingButtons = false,
      pageTurnTapRegionsEnabled = false,
      pageTurnLayout = ReaderPageTurnLayout.SWITCHED,
    )

    repository.setReaderSettings(reader)

    assertEquals(
      AppSettings(reader = reader),
      DataStoreSettingsRepository(dataStore).settings.first(),
    )
    file.delete()
  }

  @Test
  fun invalidStoredReaderEnumsFallBackFieldByField() = runTest {
    val file = Files.createTempFile("papertrail-settings", ".preferences_pb").toFile()
    file.delete()
    val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
    dataStore.edit { preferences ->
      preferences[stringPreferencesKey("reader_typeface")] = "invalid"
      preferences[stringPreferencesKey("reader_text_direction")] = "invalid"
      preferences[stringPreferencesKey("reader_page_turn_layout")] = "invalid"
      preferences[intPreferencesKey("reader_font_size_sp")] = 28
      preferences[floatPreferencesKey("reader_line_spacing")] = 1.8f
      preferences[intPreferencesKey("reader_horizontal_margins_dp")] = 48
      preferences[booleanPreferencesKey("reader_justify_text")] = true
    }
    val repository = DataStoreSettingsRepository(dataStore)

    assertEquals(
      ReaderSettings(
        fontSizeSp = 28,
        lineSpacing = 1.8f,
        horizontalMarginsDp = 48,
        justifyText = true,
      ),
      repository.settings.first().reader,
    )
    file.delete()
  }

  @Test
  fun fontSizeValidationAcceptsWholeSpStepsAndRejectsInvalidValues() = runTest {
    val file = Files.createTempFile("papertrail-settings", ".preferences_pb").toFile()
    file.delete()
    val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
    val repository = DataStoreSettingsRepository(dataStore)
    val key = intPreferencesKey("reader_font_size_sp")

    (16..32).forEach { fontSize ->
      dataStore.edit { preferences -> preferences[key] = fontSize }
      assertEquals(fontSize, repository.settings.first().reader.fontSizeSp)
    }
    listOf(Int.MIN_VALUE, 15, 33, Int.MAX_VALUE).forEach { fontSize ->
      dataStore.edit { preferences -> preferences[key] = fontSize }
      assertEquals(
        "font size $fontSize",
        ReaderSettings().fontSizeSp,
        repository.settings.first().reader.fontSizeSp,
      )
    }
    file.delete()
  }

  @Test
  fun lineSpacingValidationAcceptsTenthStepsAndRejectsInvalidValues() = runTest {
    val file = Files.createTempFile("papertrail-settings", ".preferences_pb").toFile()
    file.delete()
    val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
    val repository = DataStoreSettingsRepository(dataStore)
    val key = floatPreferencesKey("reader_line_spacing")

    (12..20).forEach { step ->
      val lineSpacing = step / 10f
      dataStore.edit { preferences -> preferences[key] = lineSpacing }
      assertEquals(
        lineSpacing,
        repository.settings.first().reader.lineSpacing,
        0f,
      )
    }
    listOf(
      Float.NEGATIVE_INFINITY,
      -1f,
      0f,
      1.1f,
      1.20001f,
      1.25f,
      1.50001f,
      1.55f,
      2.1f,
      Float.POSITIVE_INFINITY,
      Float.NaN,
    ).forEach { lineSpacing ->
      dataStore.edit { preferences -> preferences[key] = lineSpacing }
      assertEquals(
        "line spacing $lineSpacing",
        ReaderSettings().lineSpacing,
        repository.settings.first().reader.lineSpacing,
        0f,
      )
    }
    file.delete()
  }

  @Test
  fun horizontalMarginsValidationAcceptsEightDpStepsAndRejectsInvalidValues() = runTest {
    val file = Files.createTempFile("papertrail-settings", ".preferences_pb").toFile()
    file.delete()
    val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
    val repository = DataStoreSettingsRepository(dataStore)
    val key = intPreferencesKey("reader_horizontal_margins_dp")

    (16..64 step 8).forEach { margins ->
      dataStore.edit { preferences -> preferences[key] = margins }
      assertEquals(margins, repository.settings.first().reader.horizontalMarginsDp)
    }
    listOf(Int.MIN_VALUE, 0, 15, 17, 20, 65, Int.MAX_VALUE).forEach { margins ->
      dataStore.edit { preferences -> preferences[key] = margins }
      assertEquals(
        "margins $margins",
        ReaderSettings().horizontalMarginsDp,
        repository.settings.first().reader.horizontalMarginsDp,
      )
    }
    file.delete()
  }

  @Test
  fun invalidNumericValuesDoNotResetValidReaderFields() = runTest {
    val file = Files.createTempFile("papertrail-settings", ".preferences_pb").toFile()
    file.delete()
    val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
    dataStore.edit { preferences ->
      preferences[stringPreferencesKey("reader_typeface")] = ReaderTypeface.INTER.storageValue
      preferences[intPreferencesKey("reader_font_size_sp")] = 15
      preferences[floatPreferencesKey("reader_line_spacing")] = 1.7f
      preferences[intPreferencesKey("reader_horizontal_margins_dp")] = 20
    }
    val repository = DataStoreSettingsRepository(dataStore)

    assertEquals(
      ReaderSettings(typeface = ReaderTypeface.INTER, lineSpacing = 1.7f),
      repository.settings.first().reader,
    )
    file.delete()
  }
}
