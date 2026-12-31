package app.papertrail.reader.ui.reader

import app.papertrail.reader.data.ArticleRepository
import app.papertrail.reader.data.FakeArticleRepository
import app.papertrail.reader.data.SampleArticles
import app.papertrail.reader.settings.FakeSettingsRepository
import app.papertrail.reader.settings.ReaderSettings
import java.io.IOException
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelTest {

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
  fun loadsArticleDetailHtmlIntoNativeBlocks() = runTest(dispatcher) {
    val viewModel = ReaderViewModel(
      FakeArticleRepository(),
      FakeSettingsRepository(),
      articleId = "sample-inbox-1",
      parsingDispatcher = dispatcher,
    )
    advanceUntilIdle()

    val state = viewModel.uiState.value as ReaderUiState.Ready
    assertEquals("sample-inbox-1", state.article.id)
    assertTrue(state.blocks.isNotEmpty())
    assertEquals(ReaderSettings(), viewModel.settings.value)
  }

  @Test
  fun missingArticleHasDedicatedError() = runTest(dispatcher) {
    val viewModel = ReaderViewModel(
      FakeArticleRepository(),
      FakeSettingsRepository(),
      articleId = "missing",
      parsingDispatcher = dispatcher,
    )
    advanceUntilIdle()

    val state = viewModel.uiState.value as ReaderUiState.Error
    assertEquals(ReaderLoadError.ARTICLE_NOT_FOUND, state.reason)
  }

  @Test
  fun unavailableHtmlKeepsArticleMetadataForErrorUi() = runTest(dispatcher) {
    val viewModel = ReaderViewModel(
      FakeArticleRepository(),
      FakeSettingsRepository(),
      articleId = "sample-later-2",
      parsingDispatcher = dispatcher,
    )
    advanceUntilIdle()

    val state = viewModel.uiState.value as ReaderUiState.Error
    assertEquals(ReaderLoadError.CONTENT_UNAVAILABLE, state.reason)
    assertEquals("sample-later-2", state.article?.id)
  }

  @Test
  fun htmlWithoutReadableTextHasDedicatedError() = runTest(dispatcher) {
    val article = SampleArticles.all.first()
    val repository = FakeArticleRepository(
      articles = listOf(article),
      htmlById = mapOf(article.id to "<script>not readable</script>"),
    )
    val viewModel = ReaderViewModel(
      repository,
      FakeSettingsRepository(),
      article.id,
      parsingDispatcher = dispatcher,
    )
    advanceUntilIdle()

    val state = viewModel.uiState.value as ReaderUiState.Error
    assertEquals(ReaderLoadError.CONTENT_EMPTY, state.reason)
  }

  @Test
  fun repositoryFailureDoesNotEscapeAsACrash() = runTest(dispatcher) {
    val delegate = FakeArticleRepository()
    val repository = object : ArticleRepository by delegate {
      override suspend fun getArticleHtml(id: String): String = throw IOException("offline")
    }
    val viewModel = ReaderViewModel(
      repository,
      FakeSettingsRepository(),
      "sample-inbox-1",
      parsingDispatcher = dispatcher,
    )
    advanceUntilIdle()

    val state = viewModel.uiState.value as ReaderUiState.Error
    assertEquals(ReaderLoadError.LOAD_FAILED, state.reason)
  }

  @Test
  fun retryCancelsInFlightLoadBeforeStartingAnotherRequest() = runTest(dispatcher) {
    val delegate = FakeArticleRepository()
    val firstRequestStarted = CompletableDeferred<Unit>()
    val firstRequestCancelled = CompletableDeferred<Unit>()
    val finishSecondRequest = CompletableDeferred<Unit>()
    var requestCount = 0
    var activeRequests = 0
    var maxActiveRequests = 0
    val repository = object : ArticleRepository by delegate {
      override suspend fun getArticleHtml(id: String): String? {
        val request = ++requestCount
        activeRequests++
        maxActiveRequests = maxOf(maxActiveRequests, activeRequests)
        try {
          when (request) {
            1 -> {
              firstRequestStarted.complete(Unit)
              awaitCancellation()
            }

            2 -> finishSecondRequest.await()
          }
          return delegate.getArticleHtml(id)
        } finally {
          activeRequests--
          if (request == 1) {
            firstRequestCancelled.complete(Unit)
          }
        }
      }
    }
    val viewModel = ReaderViewModel(
      repository,
      FakeSettingsRepository(),
      articleId = "sample-inbox-1",
      parsingDispatcher = dispatcher,
    )

    runCurrent()
    assertTrue(firstRequestStarted.isCompleted)
    assertEquals(1, requestCount)

    viewModel.retry()
    runCurrent()

    assertTrue(firstRequestCancelled.isCompleted)
    assertEquals(2, requestCount)
    assertEquals(1, activeRequests)
    assertEquals(1, maxActiveRequests)

    finishSecondRequest.complete(Unit)
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value is ReaderUiState.Ready)
    assertEquals(0, activeRequests)
    assertEquals(1, maxActiveRequests)
  }

  @Test
  fun htmlParsingUsesInjectedDispatcher() = runTest(dispatcher) {
    val parsingDispatcher = RecordingDispatcher(StandardTestDispatcher(testScheduler))
    val viewModel = ReaderViewModel(
      FakeArticleRepository(),
      FakeSettingsRepository(),
      articleId = "sample-inbox-1",
      parsingDispatcher = parsingDispatcher,
    )

    advanceUntilIdle()

    assertTrue(viewModel.uiState.value is ReaderUiState.Ready)
    assertEquals(1, parsingDispatcher.executionCount)
  }

  private class RecordingDispatcher(private val delegate: CoroutineDispatcher) :
    CoroutineDispatcher() {
    var executionCount = 0
      private set

    override fun dispatch(context: CoroutineContext, block: Runnable) {
      delegate.dispatch(
        context,
        Runnable {
          executionCount++
          block.run()
        },
      )
    }
  }
}
