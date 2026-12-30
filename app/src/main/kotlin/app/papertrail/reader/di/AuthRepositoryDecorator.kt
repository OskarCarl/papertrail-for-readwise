package app.papertrail.reader.di

import app.papertrail.reader.auth.AuthRepository
import app.papertrail.reader.data.ArticleRepository

/** Allows build variants to decorate authentication without changing feature code. */
fun interface AuthRepositoryDecorator {
  fun decorate(delegate: AuthRepository, articleRepository: ArticleRepository): AuthRepository
}
