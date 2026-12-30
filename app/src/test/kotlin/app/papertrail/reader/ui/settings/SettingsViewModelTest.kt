package app.papertrail.reader.ui.settings

import app.papertrail.reader.settings.AppSettings
import app.papertrail.reader.settings.BinaryPrefetchLocation
import app.papertrail.reader.settings.FakeSettingsRepository
import app.papertrail.reader.settings.FeedPrefetch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

  private val dispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun unreadOnlyFeedUpdateIsExposedAsSettingsState() = runTest(dispatcher) {
    val repository = FakeSettingsRepository()
    val viewModel = SettingsViewModel(repository)
    advanceUntilIdle()

    viewModel.setUnreadOnlyFeed(false)
    advanceUntilIdle()

    assertFalse(repository.currentSettings.unreadOnlyFeed)
    assertFalse(viewModel.requireSettings().unreadOnlyFeed)
  }

  @Test
  fun prefetchUpdatesRetainValuesWhileMasterIsOff() = runTest(dispatcher) {
    val repository = FakeSettingsRepository()
    val viewModel = SettingsViewModel(repository)
    advanceUntilIdle()

    viewModel.setLocationPrefetchEnabled(BinaryPrefetchLocation.INBOX, false)
    viewModel.setLocationPrefetchEnabled(BinaryPrefetchLocation.LATER, false)
    viewModel.setLocationPrefetchEnabled(BinaryPrefetchLocation.ARCHIVE, true)
    viewModel.setFeedPrefetch(FeedPrefetch.ALL)
    viewModel.setPrefetchEnabled(false)
    advanceUntilIdle()

    val disabled = viewModel.requireSettings().prefetch
    assertFalse(disabled.enabled)
    assertFalse(disabled.inbox)
    assertFalse(disabled.later)
    assertTrue(disabled.archive)
    assertEquals(FeedPrefetch.ALL, disabled.feed)

    viewModel.setPrefetchEnabled(true)
    advanceUntilIdle()

    assertEquals(disabled.copy(enabled = true), viewModel.requireSettings().prefetch)
  }

  @Test
  fun initialStateUsesRepositoryValues() = runTest(dispatcher) {
    val initial = AppSettings(unreadOnlyFeed = false)
    val viewModel = SettingsViewModel(FakeSettingsRepository(initial))
    advanceUntilIdle()

    assertEquals(initial, viewModel.requireSettings())
  }

  @Test
  fun initialStateWaitsForRepositoryEmission() = runTest(dispatcher) {
    val repository = FakeSettingsRepository(null)
    val viewModel = SettingsViewModel(repository)
    advanceUntilIdle()

    assertNull(viewModel.settings.value)

    repository.emitSettings(AppSettings(unreadOnlyFeed = false))
    advanceUntilIdle()

    assertFalse(viewModel.requireSettings().unreadOnlyFeed)
  }

  private fun SettingsViewModel.requireSettings(): AppSettings = requireNotNull(settings.value)
}
