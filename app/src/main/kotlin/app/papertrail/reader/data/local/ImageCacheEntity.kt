package app.papertrail.reader.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room metadata for a cached reader-view image (ADR-0021).
 *
 * Image bytes live as files in `filesDir/images/<sha256(url)>.<ext>`; this table tracks
 * metadata for LRU eviction, cache-size budgeting, and cascade deletion. The URL hash
 * dedupes identical images across articles. `article_ids` is a JSON array of article IDs
 * referencing this image, used for reference-counted cascade eviction.
 */
@Entity(tableName = "image_cache")
data class ImageCacheEntity(
  /** SHA-256 hex of the image URL; primary key. */
  @PrimaryKey val urlHash: String,
  /** Original HTTPS URL of the image. */
  val url: String,
  /** Absolute path to the image file in filesDir/images. */
  val filePath: String,
  /** Validated MIME type (ADR-0023 allowlist). */
  val mimeType: String,
  /** File size in bytes. */
  val sizeBytes: Long,
  /** Epoch millis of last access, for LRU eviction. */
  val lastAccessedEpoch: Long,
  /** JSON array of article IDs referencing this image. */
  val articleIdsJson: String,
)
