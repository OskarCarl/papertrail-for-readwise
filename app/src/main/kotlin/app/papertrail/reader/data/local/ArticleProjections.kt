package app.papertrail.reader.data.local

/** Explicit Main View list projection; article HTML and content bookkeeping are excluded. */
data class ArticleListItem(
  val id: String,
  val title: String,
  val author: String?,
  val readingTimeMinutes: Int?,
  val location: String,
  val savedAtEpoch: Long?,
  val readingProgress: Double?,
)

/** Minimal rows needed to reconcile Room bookkeeping with files on disk. */
data class ArticleContentRecord(val id: String, val contentState: ArticleContentState)
