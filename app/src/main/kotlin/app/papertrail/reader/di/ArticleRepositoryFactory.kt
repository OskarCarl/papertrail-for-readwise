package app.papertrail.reader.di

import app.papertrail.reader.data.ArticleRepository
import app.papertrail.reader.data.local.ArticleContentStore
import app.papertrail.reader.data.local.ArticleDao

/** Creates the article repository with the app's database and content store. */
fun interface ArticleRepositoryFactory {
  fun create(articleDao: ArticleDao, contentStore: ArticleContentStore): ArticleRepository
}
