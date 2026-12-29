package app.papertrail.reader.data.local

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ArticleDao {

  @Query(
    """
      SELECT id, title, author, readingTimeMinutes, location, savedAtEpoch, readingProgress
      FROM articles
      WHERE location = :location AND parentId IS NULL
        AND (
          :includeViewed
          OR location != 'feed'
          OR COALESCE(readingProgress, 0.0) <= 0.01
        )
      ORDER BY savedAtEpoch DESC, id DESC
    """,
  )
  fun pagingByLocation(
    location: String,
    includeViewed: Boolean,
  ): PagingSource<Int, ArticleListItem>

  @Query("SELECT * FROM articles WHERE id = :id")
  fun observeById(id: String): Flow<ArticleEntity?>

  @Query("SELECT * FROM articles WHERE id = :id")
  suspend fun getById(id: String): ArticleEntity?

  @Query("SELECT id, contentState FROM articles")
  suspend fun getContentRecords(): List<ArticleContentRecord>

  @Query("SELECT COUNT(*) FROM articles")
  suspend fun count(): Int

  @Upsert
  suspend fun upsertAll(articles: List<ArticleEntity>)

  @Upsert
  suspend fun upsert(article: ArticleEntity)

  @Query(
    """
      UPDATE articles
      SET contentState = :state,
          contentSizeBytes = :sizeBytes,
          contentCachedAtEpoch = :cachedAtEpoch
      WHERE id = :id
    """,
  )
  suspend fun markContentReady(
    id: String,
    state: ArticleContentState,
    sizeBytes: Long,
    cachedAtEpoch: Long,
  )

  @Query(
    """
      UPDATE articles
      SET contentState = :state,
          contentSizeBytes = NULL,
          contentCachedAtEpoch = NULL
      WHERE id = :id
    """,
  )
  suspend fun markContentMissing(id: String, state: ArticleContentState)

  @Query(
    "UPDATE articles SET contentLastOpenedAtEpoch = :openedAtEpoch WHERE id = :id",
  )
  suspend fun markContentOpened(id: String, openedAtEpoch: Long)

  @Query(
    """
      UPDATE articles
      SET location = :location, lastMovedAtEpoch = :lastMovedAtEpoch
      WHERE id = :id
    """,
  )
  suspend fun updateLocation(id: String, location: String, lastMovedAtEpoch: Long?)

  @Query("UPDATE articles SET readingProgress = :progress WHERE id = :id")
  suspend fun updateReadingProgress(id: String, progress: Double)

  @Query("DELETE FROM articles WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM articles")
  suspend fun deleteAll()
}
