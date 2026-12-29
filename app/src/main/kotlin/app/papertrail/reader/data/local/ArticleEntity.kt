package app.papertrail.reader.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room metadata for a Reader document (ADR-0010, ADR-0032).
 *
 * HTML is stored separately in app-private files. Timestamps are epoch milliseconds so
 * SQLite ordering matches chronological ordering. `raw_source_url` is deliberately not
 * cached because its S3 pre-signed URL expires after about one hour.
 */
@Entity(
  tableName = "articles",
  indices = [
    Index(
      value = ["location", "parentId", "savedAtEpoch"],
      name = "index_articles_location_parentId_savedAtEpoch",
    ),
  ],
)
data class ArticleEntity(
  @PrimaryKey val id: String,
  val url: String,
  val sourceUrl: String?,
  val title: String,
  val author: String?,
  val source: String?,
  val category: String,
  val location: String,
  /** Tag key-value pairs serialized as JSON. */
  val tagsJson: String,
  val siteName: String?,
  val wordCount: Int?,
  val readingTimeMinutes: Int?,
  val summary: String?,
  val imageUrl: String?,
  val notes: String?,
  val publishedDateEpoch: Long?,
  val createdAtEpoch: Long?,
  val updatedAtEpoch: Long?,
  val savedAtEpoch: Long?,
  val lastMovedAtEpoch: Long?,
  val readingProgress: Double?,
  val parentId: String?,
  val contentState: ArticleContentState,
  val contentSizeBytes: Long?,
  val contentCachedAtEpoch: Long?,
  val contentLastOpenedAtEpoch: Long?,
  /** Epoch millis of the last successful metadata write. */
  val cachedAtEpoch: Long,
)
