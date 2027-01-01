package app.papertrail.reader.data

import app.papertrail.reader.data.local.ArticleDao
import app.papertrail.reader.data.local.toEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Debug/test repository that seeds deterministic content into an empty Room cache. */
class SampleArticleRepository(
  private val articleDao: ArticleDao,
  private val delegate: RoomArticleRepository,
  private val clock: () -> Long = { System.currentTimeMillis() },
  /** Extra one-time seeding (e.g. image cache fixtures) run when the empty cache is populated. */
  private val seedExtras: (suspend () -> Unit)? = null,
) : ArticleRepository by delegate {

  private val mutationMutex = Mutex()

  override suspend fun refresh() = mutationMutex.withLock {
    delegate.refresh()
    if (articleDao.count() == 0) {
      val now = clock()
      articleDao.upsertAll(
        SampleArticles.all.map { article -> article.toEntity(cachedAtEpoch = now) },
      )
      SampleArticles.htmlById.keys.forEach { id -> delegate.getArticleHtml(id) }
      seedExtras?.invoke()
    }
  }

  override suspend fun clearCache() = mutationMutex.withLock {
    delegate.clearCache()
  }
}
