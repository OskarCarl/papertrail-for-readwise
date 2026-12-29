package app.papertrail.reader.data.local

/** Blocking article HTML storage. Repository callers must invoke it on an IO dispatcher. */
interface ArticleContentStore {
  fun read(articleId: String): String?

  /** Atomically replaces the article's file and returns its UTF-8 size in bytes. */
  fun write(articleId: String, html: String): Long

  fun exists(articleId: String): Boolean

  fun delete(articleId: String)

  /** Deletes temporary, orphaned, and non-READY files, retaining only these article IDs. */
  fun retainOnly(readyArticleIds: Set<String>)

  fun clear()
}
