package app.papertrail.reader.ui.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.papertrail.reader.data.Article
import app.papertrail.reader.data.ArticleRepository
import app.papertrail.reader.data.image.ReaderImageStore
import app.papertrail.reader.settings.ReaderSettings
import app.papertrail.reader.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ReaderUiState {
  data object Loading : ReaderUiState

  data class Ready(val article: Article, val blocks: List<ReaderBlock>) : ReaderUiState

  data class Error(val article: Article?, val reason: ReaderLoadError) : ReaderUiState
}

enum class ReaderLoadError {
  ARTICLE_NOT_FOUND,
  CONTENT_UNAVAILABLE,
  CONTENT_EMPTY,
  LOAD_FAILED,
}

class ReaderViewModel(
  private val articleRepository: ArticleRepository,
  settingsRepository: SettingsRepository,
  private val articleId: String,
  val imageStore: ReaderImageStore? = null,
  private val htmlParser: ReaderHtmlParser = ReaderHtmlParser(),
  private val parsingDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

  private var loadJob: Job? = null
  private val _uiState = MutableStateFlow<ReaderUiState>(ReaderUiState.Loading)
  val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

  val settings: StateFlow<ReaderSettings?> = settingsRepository.settings
    .map { it.reader }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = null,
    )

  init {
    loadArticle()
  }

  fun retry() {
    loadArticle()
  }

  private fun loadArticle() {
    loadJob?.cancel()
    loadJob = viewModelScope.launch {
      _uiState.value = ReaderUiState.Loading
      try {
        val article = articleRepository.getArticle(articleId)
        if (article == null) {
          _uiState.value = ReaderUiState.Error(null, ReaderLoadError.ARTICLE_NOT_FOUND)
          return@launch
        }
        val html = articleRepository.getArticleHtml(articleId)
        if (html == null) {
          _uiState.value = ReaderUiState.Error(article, ReaderLoadError.CONTENT_UNAVAILABLE)
          return@launch
        }
        val blocks = withContext(parsingDispatcher) {
          htmlParser.parse(html)
        }
        if (blocks.isEmpty()) {
          _uiState.value = ReaderUiState.Error(article, ReaderLoadError.CONTENT_EMPTY)
          return@launch
        }
        _uiState.value = ReaderUiState.Ready(article, article.headerBlocks() + blocks)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Deliberately do not log URLs, article content, account data, or tokens (ADR-0006).
        _uiState.value = ReaderUiState.Error(null, ReaderLoadError.LOAD_FAILED)
      } catch (_: StackOverflowError) {
        // Safety net for pathologically nested HTML that slips past the parser's depth cap.
        _uiState.value = ReaderUiState.Error(null, ReaderLoadError.LOAD_FAILED)
      }
    }
  }

  private fun Article.headerBlocks(): List<ReaderBlock> = listOfNotNull(
    title.trim().takeIf { it.isNotEmpty() }
      ?.let { ReaderBlock(ReaderBlockKind.TITLE, AnnotatedString(it)) },
    ReaderBlock(ReaderBlockKind.AUTHOR, AnnotatedString(author.trim()))
      .takeIf { author.isNotBlank() || readingTimeMinutes > 0 },
  )

  companion object {
    fun factory(
      articleRepository: ArticleRepository,
      settingsRepository: SettingsRepository,
      articleId: String,
      imageStore: ReaderImageStore? = null,
    ) = viewModelFactory {
      initializer {
        ReaderViewModel(articleRepository, settingsRepository, articleId, imageStore)
      }
    }
  }
}
