package app.papertrail.reader.data

/** A top-level document shown in one of the Main View article lists. */
data class Article(
  val id: String,
  val title: String,
  val author: String,
  val readingTimeMinutes: Int,
  val location: ArticleLocation,
)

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
