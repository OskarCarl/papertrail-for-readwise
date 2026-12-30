package app.papertrail.reader.di

import android.content.Context
import app.papertrail.reader.auth.DebugAuthRepository
import app.papertrail.reader.data.RoomArticleRepository
import app.papertrail.reader.data.SampleArticleHtmlProvider
import app.papertrail.reader.data.SampleArticleRepository

/** Debug-only fixture wiring; none of these classes are packaged in release builds. */
fun createAppContainer(context: Context): AppContainer = AppContainer(
  context = context,
  articleRepositoryFactory = ArticleRepositoryFactory { articleDao, contentStore ->
    val repository = RoomArticleRepository(
      articleDao = articleDao,
      contentStore = contentStore,
      htmlProvider = SampleArticleHtmlProvider(),
    )
    SampleArticleRepository(articleDao, repository)
  },
  authRepositoryDecorator = AuthRepositoryDecorator { delegate, articleRepository ->
    DebugAuthRepository(context, delegate, articleRepository)
  },
)
