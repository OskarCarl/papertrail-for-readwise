package app.papertrail.reader.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface ImageCacheDao {

  @Query("SELECT * FROM image_cache WHERE urlHash = :urlHash")
  suspend fun getByUrlHash(urlHash: String): ImageCacheEntity?

  @Upsert
  suspend fun upsert(entity: ImageCacheEntity)

  @Query("UPDATE image_cache SET lastAccessedEpoch = :epoch WHERE urlHash = :urlHash")
  suspend fun markAccessed(urlHash: String, epoch: Long)

  @Query("DELETE FROM image_cache WHERE urlHash = :urlHash")
  suspend fun deleteByUrlHash(urlHash: String)

  @Query("DELETE FROM image_cache")
  suspend fun deleteAll()

  @Query("SELECT * FROM image_cache ORDER BY lastAccessedEpoch ASC")
  suspend fun getAllByLeastRecentlyUsed(): List<ImageCacheEntity>

  @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM image_cache")
  suspend fun totalSizeBytes(): Long

  @Query("SELECT urlHash FROM image_cache")
  suspend fun getAllUrlHashes(): List<String>
}
