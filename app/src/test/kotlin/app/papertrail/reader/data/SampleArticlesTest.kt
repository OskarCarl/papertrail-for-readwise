package app.papertrail.reader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleArticlesTest {

  @Test
  fun sampleArticlesHaveUniqueIds() {
    assertEquals(SampleArticles.all.size, SampleArticles.all.map { it.id }.toSet().size)
  }

  @Test
  fun sampleArticlesCoverEveryMainViewLocation() {
    ArticleLocation.entries.forEach { location ->
      assertTrue(
        "Missing samples for $location",
        SampleArticles.all.any { it.location == location },
      )
    }
  }

  @Test
  fun sampleArticlesHaveValidListMetadata() {
    SampleArticles.all.forEach { article ->
      assertTrue(article.title.isNotBlank())
      assertTrue(article.author.isNotBlank())
      assertTrue(article.readingTimeMinutes > 0)
    }
  }
}
