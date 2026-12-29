package app.papertrail.reader.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Temporary in-memory repository used until Room and Reader API sync are added. */
class FakeArticleRepository(private val articles: List<Article> = SampleArticles.all) :
  ArticleRepository {

  override fun observeArticles(location: ArticleLocation): Flow<List<Article>> =
    flowOf(articles.filter { it.location == location })

  override suspend fun refresh() {
    // Deterministic fixtures do not change; the real repository will sync here.
  }
}
