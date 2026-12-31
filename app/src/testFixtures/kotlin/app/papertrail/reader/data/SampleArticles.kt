package app.papertrail.reader.data

private data class SampleArticleFixture(val article: Article, val htmlContent: String?)

/**
 * Deterministic metadata and HTML shared by debug fixtures, previews, and tests. Keeping HTML
 * in a separate map ensures list consumers cannot accidentally receive article bodies.
 */
object SampleArticles {

  private val fixtures = listOf(
    SampleArticleFixture(
      article = Article(
        id = "sample-inbox-1",
        title = "A field guide to slower mornings and more intentional reading habits",
        author = "Alexandra Morgan-Worthington-Smythe, PhD",
        readingTimeMinutes = 6,
        location = ArticleLocation.INBOX,
        url = "https://readwise.io/feed/read/sample-inbox-1",
        sourceUrl = "https://example.com/slower-mornings",
        siteName = "Example Site",
        wordCount = 1200,
        readingProgress = 0.25,
        summary = "A practical guide to building a calmer morning routine around reading.",
        savedAt = "2026-12-20T08:00:00Z",
      ),
      htmlContent = sampleHtml(
        "A field guide to slower mornings",
        "There is a particular quality of attention that only arrives when the morning " +
          "is allowed to be slow. This guide explores how intentional reading habits can " +
          "transform the start of your day.",
      ),
    ),
    SampleArticleFixture(
      article = Article(
        id = "sample-inbox-2",
        title = "How e-ink displays refresh",
        author = "Riley Chen",
        readingTimeMinutes = 8,
        location = ArticleLocation.INBOX,
        url = "https://readwise.io/feed/read/sample-inbox-2",
        sourceUrl = "https://example.com/eink-refresh",
        siteName = "Display Weekly",
        wordCount = 1600,
        savedAt = "2026-12-21T09:30:00Z",
      ),
      htmlContent = sampleHtml(
        "How e-ink displays refresh",
        "E-ink displays use electrophoretic particles suspended in a fluid. " +
          "Understanding the refresh cycle is key to designing comfortable reading experiences.",
      ),
    ),
    SampleArticleFixture(
      article = Article(
        id = "sample-later-1",
        title = "Designing for one-handed reading",
        author = "Sam Rivera",
        readingTimeMinutes = 5,
        location = ArticleLocation.LATER,
        url = "https://readwise.io/feed/read/sample-later-1",
        sourceUrl = "https://example.com/one-handed-reading",
        siteName = "UX Collective",
        wordCount = 1000,
        savedAt = "2026-12-18T14:00:00Z",
      ),
      htmlContent = sampleHtml(
        "Designing for one-handed reading",
        "One-handed usage is the default for many readers on trains, in bed, and on the couch. " +
          "This article covers reachability, target sizes, and gesture design.",
      ),
    ),
    SampleArticleFixture(
      article = Article(
        id = "sample-later-2",
        title = "The quiet craft of personal archives",
        author = "Jordan Ellis",
        readingTimeMinutes = 11,
        location = ArticleLocation.LATER,
        url = "https://readwise.io/feed/read/sample-later-2",
        sourceUrl = "https://example.com/personal-archives",
        siteName = "The Long Now",
        wordCount = 2200,
        savedAt = "2026-12-15T10:00:00Z",
      ),
      htmlContent = null, // Simulates an article whose content is not available.
    ),
    SampleArticleFixture(
      article = Article(
        id = "sample-archive-1",
        title = "Notes on building durable tools",
        author = "Casey Kim",
        readingTimeMinutes = 9,
        location = ArticleLocation.ARCHIVE,
        url = "https://readwise.io/feed/read/sample-archive-1",
        sourceUrl = "https://example.com/durable-tools",
        siteName = "Craft & Code",
        wordCount = 1800,
        savedAt = "2026-11-02T16:00:00Z",
      ),
      htmlContent = sampleHtml(
        "Notes on building durable tools",
        "Durable tools share a handful of traits: simple interfaces, honest failure modes, " +
          "and a respect for the people who maintain them years later.",
      ),
    ),
    SampleArticleFixture(
      article = Article(
        id = "sample-archive-2",
        title = "A short history of the bookmark",
        author = "Taylor Brooks",
        readingTimeMinutes = 4,
        location = ArticleLocation.ARCHIVE,
        url = "https://readwise.io/feed/read/sample-archive-2",
        sourceUrl = "https://example.com/bookmark-history",
        siteName = "Paper Trails",
        wordCount = 800,
        savedAt = "2026-10-12T11:00:00Z",
      ),
      htmlContent = sampleHtml(
        "A short history of the bookmark",
        "From parchment markers to browser sync, the bookmark has always been a promise " +
          "to our future selves.",
      ),
    ),
    SampleArticleFixture(
      article = Article(
        id = "sample-feed-1",
        title = "What makes a useful reading list",
        author = "Morgan Lee",
        readingTimeMinutes = 7,
        location = ArticleLocation.FEED,
        url = "https://readwise.io/feed/read/sample-feed-1",
        sourceUrl = "https://example.com/useful-reading-list",
        siteName = "Feed Frontier",
        wordCount = 1400,
        savedAt = "2026-12-27T07:00:00Z",
      ),
      htmlContent = sampleHtml(
        "What makes a useful reading list",
        "A reading list is not a warehouse. It is a conversation with your future attention span.",
      ),
    ),
    SampleArticleFixture(
      article = Article(
        id = "sample-feed-2",
        title = "Small screens, long-form ideas",
        author = "Jamie Patel",
        readingTimeMinutes = 10,
        location = ArticleLocation.FEED,
        url = "https://readwise.io/feed/read/sample-feed-2",
        sourceUrl = "https://example.com/small-screens",
        siteName = "Feed Frontier",
        wordCount = 2000,
        readingProgress = 0.4,
        savedAt = "2026-12-26T07:00:00Z",
      ),
      htmlContent = sampleHtml(
        "Small screens, long-form ideas",
        "Constraint breeds clarity. Writing and reading long-form on small screens " +
          "forces both author and reader to prioritize what matters.",
      ),
    ),
  )

  /**
   * Scrambled copies of real article HTML (see `scripts/anonymize_html_fixture.py`): real markup,
   * gibberish text, all URLs pointing at `example.invalid`. Used to exercise the parser and the
   * reader on realistic structure (figures, `srcset`, embeds, captions, nested inline tags).
   */
  private val scrambledFixtures = listOf(
    scrambledFixture(
      id = "sample-later-3",
      title = "Scrambled interview: bold speaker labels, links, and an embedded card",
      author = "Sample Interviewer",
      location = ArticleLocation.LATER,
      resource = "interview-bold-speakers.html",
      wordCount = 1840,
      savedAt = "2026-12-17T12:00:00Z",
    ),
    scrambledFixture(
      id = "sample-archive-3",
      title = "Scrambled long-form article: figures, srcset images, lists, and headings",
      author = "Sample Columnist",
      location = ArticleLocation.ARCHIVE,
      resource = "longform-figures-lists.html",
      wordCount = 2320,
      savedAt = "2026-10-01T12:00:00Z",
    ),
    scrambledFixture(
      id = "sample-feed-3",
      title = "Scrambled essay: blockquotes, captions, and many inline links",
      author = "Sample Essayist",
      location = ArticleLocation.FEED,
      resource = "essay-blockquotes-captions.html",
      wordCount = 1960,
      savedAt = "2026-12-25T07:00:00Z",
    ),
  )

  val all: List<Article> = (fixtures + scrambledFixtures).map { it.article }

  val htmlById: Map<String, String> = (fixtures + scrambledFixtures).mapNotNull { fixture ->
    fixture.htmlContent?.let { html -> fixture.article.id to html }
  }.toMap()

  private fun scrambledFixture(
    id: String,
    title: String,
    author: String,
    location: ArticleLocation,
    resource: String,
    wordCount: Int,
    savedAt: String,
  ) = SampleArticleFixture(
    article = Article(
      id = id,
      title = title,
      author = author,
      readingTimeMinutes = wordCount / WORDS_PER_MINUTE,
      location = location,
      url = "https://example.invalid/read/$id",
      sourceUrl = "https://example.invalid/source/$id",
      siteName = "Example Site",
      wordCount = wordCount,
      savedAt = savedAt,
    ),
    htmlContent = loadHtml(resource),
  )

  /** Reads an HTML fixture from `src/testFixtures/resources/articles` (classpath resource). */
  fun loadHtml(resource: String): String {
    val path = "articles/$resource"
    val stream = checkNotNull(SampleArticles::class.java.classLoader?.getResourceAsStream(path)) {
      "Missing fixture resource: $path"
    }
    return stream.use { it.readBytes().toString(Charsets.UTF_8) }
  }

  private const val WORDS_PER_MINUTE = 230

  private fun sampleHtml(heading: String, body: String) =
    "<html><body><h1>$heading</h1><p>$body</p>" +
      "<p>Lorem ipsum dolor sit amet, consectetur adipiscing elit. " +
      "Sed do eiusmod tempor incididunt ut labore et dolore magna aliqua.</p>" +
      "<h2>Key takeaways</h2><ul><li>First principle</li><li>Second principle</li></ul>" +
      "</body></html>"
}
