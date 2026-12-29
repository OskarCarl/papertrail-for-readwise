package app.papertrail.reader.data

import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow

/** Offline-first article data source; Reader API synchronization is not wired yet. */
interface ArticleRepository {
  fun observeArticles(
    location: ArticleLocation,
    includeViewed: Boolean = true,
  ): Flow<PagingData<Article>>

  fun observeArticle(id: String): Flow<Article?>

  suspend fun getArticle(id: String): Article?

  /** Detail-only HTML read; list paging never calls this method. */
  suspend fun getArticleHtml(id: String): String?

  suspend fun refresh()

  /** Wipes account-scoped metadata and HTML before logout or a potential account switch. */
  suspend fun clearCache()
}
