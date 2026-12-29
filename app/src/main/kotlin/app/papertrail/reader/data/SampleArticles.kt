package app.papertrail.reader.data

/**
 * Deterministic articles shared by the fake repository, Compose previews, and JVM unit tests.
 * This fixture keeps UI work independent from the API until local sync is implemented.
 */
object SampleArticles {

  val all: List<Article> = listOf(
    Article(
      id = "sample-inbox-1",
      title = "A field guide to slower mornings and more intentional reading habits",
      author = "Alexandra Morgan-Worthington-Smythe, PhD",
      readingTimeMinutes = 6,
      location = ArticleLocation.INBOX,
    ),
    Article(
      id = "sample-inbox-2",
      title = "How e-ink displays refresh",
      author = "Riley Chen",
      readingTimeMinutes = 8,
      location = ArticleLocation.INBOX,
    ),
    Article(
      id = "sample-later-1",
      title = "Designing for one-handed reading",
      author = "Sam Rivera",
      readingTimeMinutes = 5,
      location = ArticleLocation.LATER,
    ),
    Article(
      id = "sample-later-2",
      title = "The quiet craft of personal archives",
      author = "Jordan Ellis",
      readingTimeMinutes = 11,
      location = ArticleLocation.LATER,
    ),
    Article(
      id = "sample-archive-1",
      title = "Notes on building durable tools",
      author = "Casey Kim",
      readingTimeMinutes = 9,
      location = ArticleLocation.ARCHIVE,
    ),
    Article(
      id = "sample-archive-2",
      title = "A short history of the bookmark",
      author = "Taylor Brooks",
      readingTimeMinutes = 4,
      location = ArticleLocation.ARCHIVE,
    ),
    Article(
      id = "sample-feed-1",
      title = "What makes a useful reading list",
      author = "Morgan Lee",
      readingTimeMinutes = 7,
      location = ArticleLocation.FEED,
    ),
    Article(
      id = "sample-feed-2",
      title = "Small screens, long-form ideas",
      author = "Jamie Patel",
      readingTimeMinutes = 10,
      location = ArticleLocation.FEED,
    ),
  )
}
