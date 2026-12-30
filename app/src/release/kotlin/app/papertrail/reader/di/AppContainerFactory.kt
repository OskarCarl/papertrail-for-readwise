package app.papertrail.reader.di

import android.content.Context
import app.papertrail.reader.data.ArticleHtmlProvider
import app.papertrail.reader.data.RoomArticleRepository

fun createAppContainer(context: Context): AppContainer = AppContainer(
  context = context,
  articleRepositoryFactory = ArticleRepositoryFactory { articleDao, contentStore ->
    RoomArticleRepository(
      articleDao = articleDao,
      contentStore = contentStore,
      htmlProvider = ArticleHtmlProvider { null },
    )
  },
  authRepositoryDecorator = AuthRepositoryDecorator { delegate, _ -> delegate },
)
