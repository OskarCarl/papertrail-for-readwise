package app.papertrail.reader.data

/** Detail/on-demand HTML source. The production Reader API implementation comes later. */
fun interface ArticleHtmlProvider {
  suspend fun fetchHtml(articleId: String): String?
}
