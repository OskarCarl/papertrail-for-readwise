package app.papertrail.reader.ui.main

import androidx.lifecycle.SavedStateHandle
import androidx.paging.PagingData
import androidx.paging.testing.asSnapshot
import app.papertrail.reader.data.Article
import app.papertrail.reader.data.ArticleLocation
import app.papertrail.reader.data.ArticleRepository
import app.papertrail.reader.data.FakeArticleRepository
import app.papertrail.reader.data.SampleArticles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
  }

  @Test
  fun selectingLocationShowsOnlyThatLocationsArticles() = runTest(dispatcher) {
    ArticleLocation.entries.forEach { location ->
      val viewModel = MainViewModel(FakeArticleRepository(), SavedStateHandle())
      viewModel.selectLocation(location)
      advanceUntilIdle()

      val expected = SampleArticles.all.filter { it.location == location }
      val articles = viewModel.articles.take(1).asSnapshot()
      assertEquals(location, viewModel.uiState.value.selectedLocation)
      assertEquals(expected.map { it.id }.toSet(), articles.map { it.id }.toSet())
      assertTrue(articles.all { it.location == location })
    }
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
    advanceUntilIdle()

    assertEquals(1, repository.refreshCount)
    assertFalse(viewModel.uiState.value.isRefreshing)
    assertFalse(viewModel.uiState.value.refreshFailed)
  }

  @Test
  fun refreshFailureIsExposedWithoutEscaping() = runTest(dispatcher) {
    val repository = RecordingArticleRepository(SampleArticles.all).apply {
      refreshError = IllegalStateException("failed")
    }
    val viewModel = MainViewModel(repository, SavedStateHandle())
    advanceUntilIdle()

    viewModel.refresh()
    advanceUntilIdle()

    assertEquals(1, repository.refreshCount)
    assertFalse(viewModel.uiState.value.isRefreshing)
    assertTrue(viewModel.uiState.value.refreshFailed)
  }

  private class RecordingArticleRepository(private val articles: List<Article>) :
    ArticleRepository {
    var refreshCount = 0
    var refreshError: Exception? = null

    override fun observeArticles(location: ArticleLocation): Flow<PagingData<Article>> =
      flowOf(PagingData.from(articles.filter { it.location == location }))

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
