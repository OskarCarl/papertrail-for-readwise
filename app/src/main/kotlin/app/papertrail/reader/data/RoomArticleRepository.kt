package app.papertrail.reader.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import app.papertrail.reader.data.local.ArticleContentState
import app.papertrail.reader.data.local.ArticleContentStore
import app.papertrail.reader.data.local.ArticleDao
import app.papertrail.reader.data.local.toDomain
import app.papertrail.reader.data.local.toEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Offline-first repository backed by Room metadata and file-backed HTML (ADR-0032).
 * Reader API sync will replace the mock provider without changing the caching structure.
 */
class RoomArticleRepository(
  private val articleDao: ArticleDao,
  private val contentStore: ArticleContentStore,
  private val htmlProvider: ArticleHtmlProvider,
  private val seedMockContent: Boolean = false,
  private val pagingConfig: PagingConfig = PagingConfig(
    pageSize = DEFAULT_PAGE_SIZE,
    prefetchDistance = DEFAULT_PREFETCH_DISTANCE,
    initialLoadSize = DEFAULT_PAGE_SIZE,
    enablePlaceholders = false,
  ),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val clock: () -> Long = { System.currentTimeMillis() },
) : ArticleRepository {

  private val mutationMutex = Mutex()

  override fun observeArticles(
    location: ArticleLocation,
    includeViewed: Boolean,
  ): Flow<PagingData<Article>> = Pager(config = pagingConfig) {
    articleDao.pagingByLocation(location.apiValue, includeViewed)
  }.flow.map { pagingData -> pagingData.map { item -> item.toDomain() } }

  override fun observeArticle(id: String): Flow<Article?> =
    articleDao.observeById(id).map { entity -> entity?.toDomain() }

  override suspend fun getArticle(id: String): Article? = articleDao.getById(id)?.toDomain()

  override suspend fun getArticleHtml(id: String): String? {
    mutationMutex.withLock {
      val entity = articleDao.getById(id) ?: return null
      if (entity.contentState == ArticleContentState.READY) {
        val cached = withContext(ioDispatcher) { contentStore.read(id) }
        if (cached != null) {
          articleDao.markContentOpened(id, clock())
          return cached
        }
        articleDao.markContentMissing(id, ArticleContentState.NOT_CACHED)
      }
    }

    // Never hold the cache/logout mutex across a potentially slow network request.
    val fetched = htmlProvider.fetchHtml(id) ?: return null
    return mutationMutex.withLock {
      val entity = articleDao.getById(id) ?: return@withLock null
      if (entity.contentState == ArticleContentState.READY) {
        // Another reader may have populated the cache while this fetch was running.
        val cached = withContext(ioDispatcher) { contentStore.read(id) }
        if (cached != null) {
          articleDao.markContentOpened(id, clock())
          return@withLock cached
        }
        articleDao.markContentMissing(id, ArticleContentState.NOT_CACHED)
      }
      cacheHtmlLocked(id, fetched)
    }
  }

  override suspend fun refresh() = mutationMutex.withLock {
    reconcileLocked()
    seedIfEmptyLocked()
  }

  /** Reconciles restored/stale READY flags and removes orphaned or uncommitted files. */
  suspend fun reconcileContent() = mutationMutex.withLock {
    reconcileLocked()
  }

  override suspend fun clearCache() = mutationMutex.withLock {
    articleDao.deleteAll()
    withContext(ioDispatcher) { contentStore.clear() }
  }

  private suspend fun reconcileLocked() {
    val readyIds = articleDao.getContentRecords()
      .filter { it.contentState == ArticleContentState.READY }
      .mapTo(mutableSetOf()) { it.id }
    val missingIds = withContext(ioDispatcher) {
      readyIds.filterNot { id -> contentStore.exists(id) }
    }
    missingIds.forEach { id ->
      articleDao.markContentMissing(id, ArticleContentState.NOT_CACHED)
    }
    val survivingReadyIds = readyIds - missingIds.toSet()
    withContext(ioDispatcher) { contentStore.retainOnly(survivingReadyIds) }
  }

  private suspend fun seedIfEmptyLocked() {
    // TODO(sync): Remove mock seeding when the Reader API repository sync is implemented.
    if (!seedMockContent || articleDao.count() != 0) return
    val now = clock()
    articleDao.upsertAll(
      SampleArticles.all.map { article -> article.toEntity(cachedAtEpoch = now) },
    )
    SampleArticles.htmlById.forEach { (id, html) -> cacheHtmlLocked(id, html) }
  }

  private suspend fun cacheHtmlLocked(id: String, html: String): String {
    val sizeBytes = withContext(ioDispatcher) { contentStore.write(id, html) }
    val now = clock()
    articleDao.markContentReady(
      id = id,
      state = ArticleContentState.READY,
      sizeBytes = sizeBytes,
      cachedAtEpoch = now,
    )
    articleDao.markContentOpened(id, now)
    return html
  }

  private companion object {
    const val DEFAULT_PAGE_SIZE = 30
    const val DEFAULT_PREFETCH_DISTANCE = 10
  }
}
