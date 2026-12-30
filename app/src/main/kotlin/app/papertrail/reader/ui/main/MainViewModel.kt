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
import app.papertrail.reader.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
  val selectedLocation: ArticleLocation = ArticleLocation.INBOX,
  val showViewedFeedItems: Boolean = false,
  val isRefreshing: Boolean = false,
  val refreshFailed: Boolean = false,
)

enum class MainToastType {
  REFRESH_COMPLETE,
  REFRESH_FAILED,
}

data class MainToastMessage(val id: Long, val type: MainToastType)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
  private val articleRepository: ArticleRepository,
  private val settingsRepository: SettingsRepository,
  private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

  private val selectedLocation = MutableStateFlow(
    savedStateHandle.get<String>(SELECTED_LOCATION_KEY)
      ?.let(ArticleLocation::fromApiValue)
      ?: ArticleLocation.INBOX,
  )
  private val settings = settingsRepository.settings.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = null,
  )
  private val unreadOnlyFeed = settings
    .filterNotNull()
    .map { it.unreadOnlyFeed }
    .distinctUntilChanged()
  private val isRefreshing = MutableStateFlow(false)
  private val refreshFailed = MutableStateFlow(false)
  private val _toastMessage = MutableStateFlow<MainToastMessage?>(null)
  private val pendingToastTypes = ArrayDeque<MainToastType>()
  private var toastDismissJob: Job? = null
  private var nextToastId = 0L

  val toastMessage: StateFlow<MainToastMessage?> = _toastMessage.asStateFlow()

  val articles: Flow<PagingData<Article>> = combine(
    selectedLocation,
    unreadOnlyFeed,
  ) { location, unreadOnly -> location to unreadOnly }
    .flatMapLatest { (location, unreadOnly) ->
      articleRepository.observeArticles(
        location = location,
        includeViewed = !unreadOnly || location != ArticleLocation.FEED,
      )
    }
    .cachedIn(viewModelScope)

  val uiState: StateFlow<MainUiState?> = combine(
    selectedLocation,
    unreadOnlyFeed,
    isRefreshing,
    refreshFailed,
  ) { location, unreadOnly, refreshing, failed ->
    MainUiState(
      selectedLocation = location,
      showViewedFeedItems = !unreadOnly,
      isRefreshing = refreshing,
      refreshFailed = failed,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = null,
  )

  fun selectLocation(location: ArticleLocation) {
    savedStateHandle[SELECTED_LOCATION_KEY] = location.apiValue
    selectedLocation.value = location
  }

  fun setShowViewedFeedItems(show: Boolean) {
    viewModelScope.launch {
      settingsRepository.setUnreadOnlyFeed(!show)
    }
  }

  fun refresh() {
    if (isRefreshing.value) return
    viewModelScope.launch {
      isRefreshing.value = true
      refreshFailed.value = false
      val toastType = try {
        articleRepository.refresh()
        MainToastType.REFRESH_COMPLETE
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        refreshFailed.value = true
        MainToastType.REFRESH_FAILED
      } finally {
        isRefreshing.value = false
      }
      enqueueToast(toastType)
    }
  }

  private fun enqueueToast(type: MainToastType) {
    pendingToastTypes.addLast(type)
    if (toastDismissJob == null) showNextToast()
  }

  private fun showNextToast() {
    val type = pendingToastTypes.removeFirstOrNull()
    if (type == null) {
      _toastMessage.value = null
      toastDismissJob = null
      return
    }

    _toastMessage.value = MainToastMessage(
      id = ++nextToastId,
      type = type,
    )
    toastDismissJob = viewModelScope.launch {
      delay(TOAST_MIN_DURATION_MS)
      toastDismissJob = null
      showNextToast()
    }
  }

  companion object {
    internal const val SELECTED_LOCATION_KEY = "selected_location"
    internal const val TOAST_MIN_DURATION_MS = 2_000L

    fun factory(articleRepository: ArticleRepository, settingsRepository: SettingsRepository) =
      viewModelFactory {
        initializer {
          MainViewModel(articleRepository, settingsRepository, createSavedStateHandle())
        }
      }
  }
}
