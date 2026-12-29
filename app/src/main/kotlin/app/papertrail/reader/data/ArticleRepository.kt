package app.papertrail.reader.data

import kotlinx.coroutines.flow.Flow

/** Local article data source; the Room/API implementation will replace the fake. */
interface ArticleRepository {
  fun observeArticles(location: ArticleLocation): Flow<List<Article>>

  suspend fun refresh()
}
