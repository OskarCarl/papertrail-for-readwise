package app.papertrail.reader.ui.main

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.paging.PagingData
import androidx.paging.cachedIn
import app.papertrail.reader.data.Article
import app.papertrail.reader.data.ArticleLocation
import app.papertrail.reader.data.ArticleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
  val selectedLocation: ArticleLocation = ArticleLocation.INBOX,
  val showViewedFeedItems: Boolean = false,
  val isRefreshing: Boolean = false,
  val refreshFailed: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
  private val articleRepository: ArticleRepository,
  private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

  private val selectedLocation = MutableStateFlow(
    savedStateHandle.get<String>(SELECTED_LOCATION_KEY)
      ?.let(ArticleLocation::fromApiValue)
      ?: ArticleLocation.INBOX,
  )
  private val showViewedFeedItems = MutableStateFlow(
    savedStateHandle.get<Boolean>(SHOW_VIEWED_FEED_ITEMS_KEY) ?: false,
  )
  private val isRefreshing = MutableStateFlow(false)
  private val refreshFailed = MutableStateFlow(false)

  val articles: Flow<PagingData<Article>> = combine(
    selectedLocation,
    showViewedFeedItems,
  ) { location, showViewed -> location to showViewed }
    .flatMapLatest { (location, showViewed) ->
      articleRepository.observeArticles(
        location = location,
        includeViewed = showViewed || location != ArticleLocation.FEED,
      )
    }
    .cachedIn(viewModelScope)

  val uiState: StateFlow<MainUiState> = combine(
    selectedLocation,
    showViewedFeedItems,
    isRefreshing,
    refreshFailed,
  ) { location, showViewed, refreshing, failed ->
    MainUiState(
      selectedLocation = location,
      showViewedFeedItems = showViewed,
      isRefreshing = refreshing,
      refreshFailed = failed,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = MainUiState(
      selectedLocation = selectedLocation.value,
      showViewedFeedItems = showViewedFeedItems.value,
    ),
  )

  fun selectLocation(location: ArticleLocation) {
    savedStateHandle[SELECTED_LOCATION_KEY] = location.apiValue
    selectedLocation.value = location
  }

  fun setShowViewedFeedItems(show: Boolean) {
    savedStateHandle[SHOW_VIEWED_FEED_ITEMS_KEY] = show
    showViewedFeedItems.value = show
  }

  fun refresh() {
    if (isRefreshing.value) return
    viewModelScope.launch {
      isRefreshing.value = true
      refreshFailed.value = false
      try {
        articleRepository.refresh()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        refreshFailed.value = true
      } finally {
        isRefreshing.value = false
      }
    }
  }

  companion object {
    internal const val SELECTED_LOCATION_KEY = "selected_location"
    internal const val SHOW_VIEWED_FEED_ITEMS_KEY = "show_viewed_feed_items"

    fun factory(articleRepository: ArticleRepository) = viewModelFactory {
      initializer {
        MainViewModel(articleRepository, createSavedStateHandle())
      }
    }
  }
}
