package app.papertrail.reader.data

/**
 * A top-level document shown in one of the Main View article lists.
 *
 * Mirrors the Readwise Reader API v3 metadata fields (docs/API_KNOWLEDGE.md).
 * HTML is loaded separately through [ArticleRepository.getArticleHtml] (ADR-0032).
 */
data class Article(
  val id: String,
  val title: String,
  val author: String,
  val readingTimeMinutes: Int,
  val location: ArticleLocation,
  val url: String = "",
  val sourceUrl: String? = null,
  val source: String? = null,
  val category: String = "article",
  val tags: Map<String, String> = emptyMap(),
  val siteName: String? = null,
  val wordCount: Int? = null,
  val summary: String? = null,
  val imageUrl: String? = null,
  val notes: String? = null,
  val publishedDate: String? = null,
  val createdAt: String? = null,
  val updatedAt: String? = null,
  val savedAt: String? = null,
  val lastMovedAt: String? = null,
  val readingProgress: Double? = null,
  val parentId: String? = null,
)

/** Feed items are treated as viewed once reading progress exceeds 1%. */
val Article.isViewed: Boolean
  get() = readingProgress?.let { it > 0.01 } == true

/** Reader locations represented in the Main View (ADR-0001 and ADR-0009). */
enum class ArticleLocation(val apiValue: String) {
  INBOX("new"),
  LATER("later"),
  ARCHIVE("archive"),
  FEED("feed"),
  ;

  companion object {
    fun fromApiValue(value: String): ArticleLocation? = entries.firstOrNull { it.apiValue == value }
  }
}
