package app.papertrail.reader.data

/** Detail/on-demand HTML source. The production Reader API implementation comes later. */
fun interface ArticleHtmlProvider {
  suspend fun fetchHtml(articleId: String): String?
}

/** Mock-only source used until Reader API synchronization is implemented. */
class SampleArticleHtmlProvider : ArticleHtmlProvider {
  override suspend fun fetchHtml(articleId: String): String? = SampleArticles.htmlById[articleId]
}
