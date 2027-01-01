package app.papertrail.reader.data

import app.papertrail.reader.data.image.SampleImageFixtures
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

  @Test
  fun scrambledFixturesLoadAndOnlyReferenceExampleInvalid() {
    val scrambledIds =
      SampleArticles.all.filter { it.id.matches(Regex("sample-\\w+-3")) }.map { it.id }
    assertEquals(3, scrambledIds.size)
    val hostPattern = Regex("(?:https?:)?//([^/\"' ,>]+)")
    scrambledIds.forEach { id ->
      val html = checkNotNull(SampleArticles.htmlById[id]) { "No HTML for $id" }
      assertTrue(html.isNotBlank())
      val hosts = hostPattern.findAll(html).map { it.groupValues[1] }.toSet()
      assertEquals("Unexpected hosts in $id: $hosts", setOf("example.invalid"), hosts)
    }
  }

  @Test
  fun imageSampleArticleReferencesExactlyTheSeededImageUrls() {
    val html = checkNotNull(SampleArticles.htmlById[SampleImageFixtures.SAMPLE_ARTICLE_ID]) {
      "No HTML for ${SampleImageFixtures.SAMPLE_ARTICLE_ID}"
    }
    val srcs = Regex("src=\"([^\"]+)\"").findAll(html).map { it.groupValues[1] }.toSet()
    assertEquals(SampleImageFixtures.images.map { it.url }.toSet(), srcs)
  }
}
