package app.papertrail.reader.data

/** Debug/test HTML source backed by deterministic fixtures. */
class SampleArticleHtmlProvider : ArticleHtmlProvider {
  override suspend fun fetchHtml(articleId: String): String? = SampleArticles.htmlById[articleId]
}
