package app.papertrail.reader.data.local

import app.papertrail.reader.data.Article
import app.papertrail.reader.data.ArticleLocation
import app.papertrail.reader.data.toEpochMillis
import app.papertrail.reader.data.toIsoTimestamp
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

fun ArticleEntity.toDomain(): Article = Article(
  id = id,
  title = title,
  author = author.orEmpty(),
  readingTimeMinutes = readingTimeMinutes ?: 0,
  location = ArticleLocation.fromApiValue(location) ?: ArticleLocation.INBOX,
  url = url,
  sourceUrl = sourceUrl,
  source = source,
  category = category,
  tags = runCatching {
    json.decodeFromString<Map<String, String>>(tagsJson)
  }.getOrDefault(emptyMap()),
  siteName = siteName,
  wordCount = wordCount,
  summary = summary,
  imageUrl = imageUrl,
  notes = notes,
  publishedDate = publishedDateEpoch.toIsoTimestamp(),
  createdAt = createdAtEpoch.toIsoTimestamp(),
  updatedAt = updatedAtEpoch.toIsoTimestamp(),
  savedAt = savedAtEpoch.toIsoTimestamp(),
  lastMovedAt = lastMovedAtEpoch.toIsoTimestamp(),
  readingProgress = readingProgress,
  parentId = parentId,
)

fun ArticleListItem.toDomain(): Article = Article(
  id = id,
  title = title,
  author = author.orEmpty(),
  readingTimeMinutes = readingTimeMinutes ?: 0,
  location = ArticleLocation.fromApiValue(location) ?: ArticleLocation.INBOX,
  savedAt = savedAtEpoch.toIsoTimestamp(),
  readingProgress = readingProgress,
)

fun Article.toEntity(
  cachedAtEpoch: Long = System.currentTimeMillis(),
  existing: ArticleEntity? = null,
): ArticleEntity = ArticleEntity(
  id = id,
  url = url,
  sourceUrl = sourceUrl,
  title = title,
  author = author.ifBlank { null },
  source = source,
  category = category,
  location = location.apiValue,
  tagsJson = json.encodeToString(tags),
  siteName = siteName,
  wordCount = wordCount,
  readingTimeMinutes = readingTimeMinutes,
  summary = summary,
  imageUrl = imageUrl,
  notes = notes,
  publishedDateEpoch = publishedDate.toEpochMillis(),
  createdAtEpoch = createdAt.toEpochMillis(),
  updatedAtEpoch = updatedAt.toEpochMillis(),
  savedAtEpoch = savedAt.toEpochMillis(),
  lastMovedAtEpoch = lastMovedAt.toEpochMillis(),
  readingProgress = readingProgress,
  parentId = parentId,
  contentState = existing?.contentState ?: ArticleContentState.NOT_CACHED,
  contentSizeBytes = existing?.contentSizeBytes,
  contentCachedAtEpoch = existing?.contentCachedAtEpoch,
  contentLastOpenedAtEpoch = existing?.contentLastOpenedAtEpoch,
  cachedAtEpoch = cachedAtEpoch,
)
