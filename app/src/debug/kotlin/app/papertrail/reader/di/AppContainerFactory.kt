package app.papertrail.reader.di

import android.content.Context
import app.papertrail.reader.auth.DebugAuthRepository
import app.papertrail.reader.data.RoomArticleRepository
import app.papertrail.reader.data.SampleArticleHtmlProvider
import app.papertrail.reader.data.SampleArticleRepository
import app.papertrail.reader.data.image.SampleImageFixtures

/** Debug-only fixture wiring; none of these classes are packaged in release builds. */
fun createAppContainer(context: Context): AppContainer = AppContainer(
  context = context,
  articleRepositoryFactory = ArticleRepositoryFactory { articleDao, contentStore ->
    val repository = RoomArticleRepository(
      articleDao = articleDao,
      contentStore = contentStore,
      htmlProvider = SampleArticleHtmlProvider(),
    )
    // Seeds the bundled images into the image cache alongside the sample articles so the
    // image-loading sample article renders without network requests.
    SampleArticleRepository(articleDao, repository) { SampleImageFixtures.seed(context) }
  },
  authRepositoryDecorator = AuthRepositoryDecorator { delegate, articleRepository ->
    DebugAuthRepository(context, delegate, articleRepository)
  },
)
