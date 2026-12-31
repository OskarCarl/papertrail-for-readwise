package app.papertrail.reader.settings

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderSettingsTest {

  @Test
  fun defaultsMatchReaderViewAdrs() {
    assertEquals(
      ReaderSettings(
        typeface = ReaderTypeface.LITERATA,
        fontSizeSp = 20,
        lineSpacing = 1.5f,
        horizontalMarginsDp = 32,
        justifyText = false,
        textDirection = ReaderTextDirection.LTR,
        showPagingButtons = true,
        pageTurnTapRegionsEnabled = true,
        pageTurnLayout = ReaderPageTurnLayout.STANDARD,
      ),
      AppSettings().reader,
    )
  }

  @Test
  fun typefaceStorageValuesAreStableAndParseSafely() {
    assertEquals(
      listOf(
        "literata",
        "piazzolla",
        "source_serif_4",
        "inter",
        "source_sans_3",
        "atkinson_hyperlegible",
        "opendyslexic",
      ),
      ReaderTypeface.entries.map { it.storageValue },
    )
    ReaderTypeface.entries.forEach { typeface ->
      assertEquals(typeface, ReaderTypeface.fromStorageValue(typeface.storageValue))
    }
    assertNull(ReaderTypeface.fromStorageValue("invalid"))
    assertNull(ReaderTypeface.fromStorageValue(null))
  }

  @Test
  fun textDirectionStorageValuesAreStableAndParseSafely() {
    assertEquals(listOf("ltr", "rtl"), ReaderTextDirection.entries.map { it.storageValue })
    ReaderTextDirection.entries.forEach { direction ->
      assertEquals(direction, ReaderTextDirection.fromStorageValue(direction.storageValue))
    }
    assertNull(ReaderTextDirection.fromStorageValue("invalid"))
    assertNull(ReaderTextDirection.fromStorageValue(null))
  }

  @Test
  fun pageTurnLayoutStorageValuesAreStableAndParseSafely() {
    assertEquals(
      listOf("standard", "switched"),
      ReaderPageTurnLayout.entries.map { it.storageValue },
    )
    ReaderPageTurnLayout.entries.forEach { layout ->
      assertEquals(layout, ReaderPageTurnLayout.fromStorageValue(layout.storageValue))
    }
    assertNull(ReaderPageTurnLayout.fromStorageValue("invalid"))
    assertNull(ReaderPageTurnLayout.fromStorageValue(null))
  }

  @Test
  fun fakeRepositoryReplacesOnlyReaderSettings() = runTest {
    val initial = AppSettings(
      unreadOnlyFeed = false,
      prefetch = PrefetchSettings(enabled = false, feed = FeedPrefetch.ALL),
    )
    val repository = FakeSettingsRepository(initial)
    val reader = ReaderSettings(
      typeface = ReaderTypeface.INTER,
      fontSizeSp = 24,
      lineSpacing = 1.8f,
      horizontalMarginsDp = 48,
      justifyText = true,
      textDirection = ReaderTextDirection.RTL,
      showPagingButtons = false,
      pageTurnTapRegionsEnabled = false,
      pageTurnLayout = ReaderPageTurnLayout.SWITCHED,
    )

    repository.setReaderSettings(reader)

    assertEquals(initial.copy(reader = reader), repository.currentSettings)
  }
}
