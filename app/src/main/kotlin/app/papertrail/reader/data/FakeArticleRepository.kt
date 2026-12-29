package app.papertrail.reader.data

import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** In-memory fixture repository for previews and ViewModel tests. */
class FakeArticleRepository(
  private val articles: List<Article> = SampleArticles.all,
  private val htmlById: Map<String, String> = SampleArticles.htmlById,
) : ArticleRepository {

  override fun observeArticles(
    location: ArticleLocation,
    includeViewed: Boolean,
  ): Flow<PagingData<Article>> = flowOf(
    PagingData.from(
      articles.filter { article ->
        article.location == location &&
          (includeViewed || location != ArticleLocation.FEED || !article.isViewed)
      }.sortedWith(ARTICLE_ORDER),
    ),
  )

  override fun observeArticle(id: String): Flow<Article?> =
    flowOf(articles.firstOrNull { it.id == id })

  override suspend fun getArticle(id: String): Article? = articles.firstOrNull { it.id == id }

  override suspend fun getArticleHtml(id: String): String? = htmlById[id]

  override suspend fun refresh() {
    // Deterministic fixtures do not change; the real repository will sync here.
  }

  override suspend fun clearCache() {
    // Preview fixtures are immutable and contain no account data.
  }

  private companion object {
    val ARTICLE_ORDER = compareByDescending<Article> { article ->
      article.savedAt.toEpochMillis() ?: Long.MIN_VALUE
    }.thenByDescending { article -> article.id }
  }
}
