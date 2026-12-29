package app.papertrail.reader.ui.main

import androidx.lifecycle.SavedStateHandle
import app.papertrail.reader.data.Article
import app.papertrail.reader.data.ArticleLocation
import app.papertrail.reader.data.ArticleRepository
import app.papertrail.reader.data.FakeArticleRepository
import app.papertrail.reader.data.SampleArticles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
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
    assertEquals(ArticleLocation.INBOX, state.selectedLocation)
    assertEquals(SampleArticles.all.filter { it.location == ArticleLocation.INBOX }, state.articles)
    assertFalse(state.isLoading)
  }

  @Test
  fun selectingLocationShowsOnlyThatLocationsArticles() = runTest(dispatcher) {
    val viewModel = MainViewModel(FakeArticleRepository(), SavedStateHandle())
    advanceUntilIdle()

    ArticleLocation.entries.forEach { location ->
      viewModel.selectLocation(location)
      advanceUntilIdle()

      val state = viewModel.uiState.value
      assertEquals(location, state.selectedLocation)
      assertEquals(SampleArticles.all.filter { it.location == location }, state.articles)
      assertTrue(state.articles.all { it.location == location })
    }
  }

  @Test
  fun emptyRepositoryProducesAnEmptyList() = runTest(dispatcher) {
    val viewModel = MainViewModel(FakeArticleRepository(emptyList()), SavedStateHandle())
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.articles.isEmpty())
    assertFalse(viewModel.uiState.value.isLoading)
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
  }

  private class RecordingArticleRepository(private val articles: List<Article>) :
    ArticleRepository {
    var refreshCount = 0

    override fun observeArticles(location: ArticleLocation): Flow<List<Article>> =
      flowOf(articles.filter { it.location == location })

    override suspend fun refresh() {
      refreshCount++
    }
  }
}
