package app.papertrail.reader.data.local

import androidx.room.TypeConverter

/** Local availability bookkeeping; actual offline reads also require the file to exist. */
enum class ArticleContentState(val storageValue: String) {
  NOT_CACHED("not_cached"),
  READY("ready"),
  ;

  companion object {
    fun fromStorageValue(value: String): ArticleContentState =
      entries.firstOrNull { it.storageValue == value } ?: NOT_CACHED
  }
}

class ArticleContentStateConverter {

  @TypeConverter
  fun toStorageValue(state: ArticleContentState): String = state.storageValue

  @TypeConverter
  fun toState(value: String): ArticleContentState = ArticleContentState.fromStorageValue(value)
}
