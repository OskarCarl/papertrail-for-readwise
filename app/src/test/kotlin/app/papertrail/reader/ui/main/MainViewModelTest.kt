package app.papertrail.reader.ui.main

import androidx.lifecycle.SavedStateHandle
import androidx.paging.PagingData
import androidx.paging.testing.asSnapshot
import app.papertrail.reader.data.Article
import app.papertrail.reader.data.ArticleLocation
import app.papertrail.reader.data.ArticleRepository
import app.papertrail.reader.data.FakeArticleRepository
import app.papertrail.reader.data.SampleArticles
import app.papertrail.reader.data.isViewed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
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
class MainViewModelTest {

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
  fun initiallyShowsInboxArticles() = runTest(dispatcher) {
    val viewModel = MainViewModel(FakeArticleRepository(), SavedStateHandle())
    advanceUntilIdle()

    val state = viewModel.uiState.value
    val articles = viewModel.articles.take(1).asSnapshot()
    assertEquals(ArticleLocation.INBOX, state.selectedLocation)
    assertEquals(listOf("sample-inbox-2", "sample-inbox-1"), articles.map { it.id })
    assertFalse(state.isRefreshing)
    assertNull(viewModel.toastMessage.value)
  }

  @Test
  fun selectingLocationShowsOnlyThatLocationsArticles() = runTest(dispatcher) {
    ArticleLocation.entries.forEach { location ->
      val viewModel = MainViewModel(FakeArticleRepository(), SavedStateHandle())
      viewModel.selectLocation(location)
      advanceUntilIdle()

      val expected = SampleArticles.all.filter { article ->
        article.location == location &&
          (location != ArticleLocation.FEED || !article.isViewed)
      }
      val articles = viewModel.articles.take(1).asSnapshot()
      assertEquals(location, viewModel.uiState.value.selectedLocation)
      assertEquals(expected.map { it.id }.toSet(), articles.map { it.id }.toSet())
      assertTrue(articles.all { it.location == location })
    }
  }

  @Test
  fun feedHidesViewedItemsByDefaultAndShowsThemWhenEnabled() = runTest(dispatcher) {
    val feedArticles = listOf(
      feedArticle("null", null),
      feedArticle("zero", 0.0),
      feedArticle("threshold", 0.01),
      feedArticle("viewed", 0.010_001),
      feedArticle("complete", 1.0),
    )
    val viewModel = MainViewModel(FakeArticleRepository(feedArticles), SavedStateHandle())
    viewModel.selectLocation(ArticleLocation.FEED)
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.showViewedFeedItems)
    assertEquals(
      setOf("null", "zero", "threshold"),
      viewModel.articles.take(1).asSnapshot().map { it.id }.toSet(),
    )

    viewModel.setShowViewedFeedItems(true)
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.showViewedFeedItems)
    assertEquals(
      feedArticles.map { it.id }.toSet(),
      viewModel.articles.take(1).asSnapshot().map { it.id }.toSet(),
    )
  }

  @Test
  fun viewedFilterDoesNotApplyToOtherLists() = runTest(dispatcher) {
    val viewedInboxArticle = SampleArticles.all.first().copy(readingProgress = 0.5)
    val viewModel = MainViewModel(
      FakeArticleRepository(listOf(viewedInboxArticle)),
      SavedStateHandle(),
    )
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.showViewedFeedItems)
    assertEquals(
      listOf(viewedInboxArticle.id),
      viewModel.articles.take(1).asSnapshot().map { it.id },
    )
  }

  @Test
  fun showViewedFeedItemsIsSavedAndRestored() = runTest(dispatcher) {
    val savedStateHandle = SavedStateHandle()
    val viewModel = MainViewModel(FakeArticleRepository(), savedStateHandle)
    viewModel.setShowViewedFeedItems(true)

    assertEquals(
      true,
      savedStateHandle.get<Boolean>(MainViewModel.SHOW_VIEWED_FEED_ITEMS_KEY),
    )

    val restoredViewModel = MainViewModel(FakeArticleRepository(), savedStateHandle)
    advanceUntilIdle()

    assertTrue(restoredViewModel.uiState.value.showViewedFeedItems)
  }

  @Test
  fun emptyRepositoryProducesAnEmptyList() = runTest(dispatcher) {
    val viewModel = MainViewModel(FakeArticleRepository(emptyList()), SavedStateHandle())
    advanceUntilIdle()

    assertTrue(viewModel.articles.take(1).asSnapshot().isEmpty())
    assertFalse(viewModel.uiState.value.isRefreshing)
  }

  @Test
  fun selectedLocationIsSavedAndRestored() = runTest(dispatcher) {
    val savedStateHandle = SavedStateHandle()
    val viewModel = MainViewModel(FakeArticleRepository(), savedStateHandle)
    viewModel.selectLocation(ArticleLocation.LATER)
    assertEquals("later", savedStateHandle.get<String>(MainViewModel.SELECTED_LOCATION_KEY))
    advanceUntilIdle()

    val restoredViewModel = MainViewModel(
      FakeArticleRepository(),
      SavedStateHandle(
        mapOf(MainViewModel.SELECTED_LOCATION_KEY to ArticleLocation.LATER.apiValue),
      ),
    )
    advanceUntilIdle()

    assertEquals(ArticleLocation.LATER, restoredViewModel.uiState.value.selectedLocation)
  }

  @Test
  fun refreshDelegatesToRepository() = runTest(dispatcher) {
    val repository = RecordingArticleRepository(SampleArticles.all)
    val viewModel = MainViewModel(repository, SavedStateHandle())
    advanceUntilIdle()

    viewModel.refresh()
    runCurrent()

    assertEquals(1, repository.refreshCount)
    assertFalse(viewModel.uiState.value.isRefreshing)
    assertFalse(viewModel.uiState.value.refreshFailed)
    assertEquals(MainToastType.REFRESH_COMPLETE, viewModel.toastMessage.value?.type)
    advanceUntilIdle()
  }

  @Test
  fun refreshFailureIsExposedWithoutEscaping() = runTest(dispatcher) {
    val repository = RecordingArticleRepository(SampleArticles.all).apply {
      refreshError = IllegalStateException("failed")
    }
    val viewModel = MainViewModel(repository, SavedStateHandle())
    advanceUntilIdle()

    viewModel.refresh()
    runCurrent()

    assertEquals(1, repository.refreshCount)
    assertFalse(viewModel.uiState.value.isRefreshing)
    assertTrue(viewModel.uiState.value.refreshFailed)
    assertEquals(MainToastType.REFRESH_FAILED, viewModel.toastMessage.value?.type)
    advanceUntilIdle()
  }

  @Test
  fun manualRefreshToastRemainsVisibleForMinimumDuration() = runTest(dispatcher) {
    val viewModel =
      MainViewModel(RecordingArticleRepository(SampleArticles.all), SavedStateHandle())
    advanceUntilIdle()

    viewModel.refresh()
    runCurrent()
    val shownMessage = requireNotNull(viewModel.toastMessage.value)

    advanceTimeBy(MainViewModel.TOAST_MIN_DURATION_MS - 1)
    runCurrent()
    assertEquals(shownMessage, viewModel.toastMessage.value)

    advanceTimeBy(1)
    runCurrent()
    assertNull(viewModel.toastMessage.value)
  }

  @Test
  fun rapidManualRefreshCompletionsAreQueued() = runTest(dispatcher) {
    val repository = RecordingArticleRepository(SampleArticles.all)
    val viewModel = MainViewModel(repository, SavedStateHandle())
    advanceUntilIdle()

    viewModel.refresh()
    runCurrent()
    val firstMessage = requireNotNull(viewModel.toastMessage.value)

    repository.refreshError = IllegalStateException("failed")
    viewModel.refresh()
    runCurrent()
    assertEquals(firstMessage, viewModel.toastMessage.value)

    advanceTimeBy(MainViewModel.TOAST_MIN_DURATION_MS)
    runCurrent()
    val secondMessage = requireNotNull(viewModel.toastMessage.value)
    assertEquals(MainToastType.REFRESH_FAILED, secondMessage.type)
    assertTrue(secondMessage.id > firstMessage.id)

    advanceTimeBy(MainViewModel.TOAST_MIN_DURATION_MS - 1)
    runCurrent()
    assertEquals(secondMessage, viewModel.toastMessage.value)

    advanceTimeBy(1)
    runCurrent()
    assertNull(viewModel.toastMessage.value)
  }

  @Test
  fun automaticRepositoryRefreshDoesNotShowToast() = runTest(dispatcher) {
    val repository = RecordingArticleRepository(SampleArticles.all)
    val viewModel = MainViewModel(repository, SavedStateHandle())
    advanceUntilIdle()

    repository.refresh()
    advanceUntilIdle()

    assertEquals(1, repository.refreshCount)
    assertNull(viewModel.toastMessage.value)
  }

  private fun feedArticle(id: String, readingProgress: Double?) = SampleArticles.all.first().copy(
    id = id,
    location = ArticleLocation.FEED,
    readingProgress = readingProgress,
  )

  private class RecordingArticleRepository(private val articles: List<Article>) :
    ArticleRepository {
    var refreshCount = 0
    var refreshError: Exception? = null

    override fun observeArticles(
      location: ArticleLocation,
      includeViewed: Boolean,
    ): Flow<PagingData<Article>> = flowOf(
      PagingData.from(
        articles.filter { article ->
          article.location == location &&
            (includeViewed || location != ArticleLocation.FEED || !article.isViewed)
        },
      ),
    )

    override fun observeArticle(id: String): Flow<Article?> =
      flowOf(articles.firstOrNull { it.id == id })

    override suspend fun getArticle(id: String): Article? = articles.firstOrNull { it.id == id }

    override suspend fun getArticleHtml(id: String): String? = SampleArticles.htmlById[id]

    override suspend fun refresh() {
      refreshCount++
      refreshError?.let { throw it }
    }

    override suspend fun clearCache() = Unit
  }
}
