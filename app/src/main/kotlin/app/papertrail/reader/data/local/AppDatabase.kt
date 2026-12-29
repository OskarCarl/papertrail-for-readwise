package app.papertrail.reader.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [ArticleEntity::class], version = 2, exportSchema = false)
@TypeConverters(ArticleContentStateConverter::class)
abstract class AppDatabase : RoomDatabase() {

  abstract fun articleDao(): ArticleDao

  companion object {
    @Volatile
    private var instance: AppDatabase? = null

    fun getInstance(context: Context, allowDestructiveMigration: Boolean): AppDatabase =
      instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          AppDatabase::class.java,
          "papertrail.db",
        ).apply {
          // Debug upgrades may recreate the cache; release upgrades require a real migration.
          if (allowDestructiveMigration) fallbackToDestructiveMigration()
        }.build().also { instance = it }
      }
  }
}
