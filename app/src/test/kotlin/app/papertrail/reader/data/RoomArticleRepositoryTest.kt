package app.papertrail.reader.data

import android.app.Application
import android.content.Context
import androidx.paging.PagingConfig
import androidx.paging.testing.asSnapshot
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.papertrail.reader.data.local.AppDatabase
import app.papertrail.reader.data.local.ArticleContentState
import app.papertrail.reader.data.local.ArticleContentStore
import app.papertrail.reader.data.local.ArticleDao
import app.papertrail.reader.data.local.FileArticleContentStore
import app.papertrail.reader.data.local.toEntity
import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class RoomArticleRepositoryTest {

  private lateinit var database: AppDatabase
  private lateinit var articleDao: ArticleDao
  private lateinit var directory: File
  private lateinit var contentStore: RecordingContentStore
  private var now = 1_000L

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    articleDao = database.articleDao()
    directory = Files.createTempDirectory("article-cache-test").toFile()
    contentStore = RecordingContentStore(FileArticleContentStore(directory))
  }

  @After
  fun tearDown() {
    database.close()
    directory.deleteRecursively()
  }

  @Test
  fun pagingLoadsMultipleMetadataOnlyPagesInDeterministicOrder() = runTest {
    val articles = listOf(
      article("a", savedAtEpoch = 1_000),
      article("b", savedAtEpoch = 3_000),
      article("c", savedAtEpoch = 3_000),
      article("d", savedAtEpoch = 2_000),
      article("e", savedAtEpoch = null),
      article("child", savedAtEpoch = 9_000, parentId = "a"),
      article("later", location = ArticleLocation.LATER, savedAtEpoch = 9_000),
    )
    articleDao.upsertAll(
      articles.map {
        it.toEntity(cachedAtEpoch = now).copy(
          contentState = ArticleContentState.READY,
          contentSizeBytes = 100,
        )
      },
    )

    val result = repository().observeArticles(ArticleLocation.INBOX)
      .take(1)
      .asSnapshot { appendScrollWhile { true } }

    assertEquals(listOf("c", "b", "d", "a", "e"), result.map { it.id })
    assertEquals(0, contentStore.readCount)
    assertEquals(0, contentStore.writeCount)
    assertEquals(0, contentStore.existsCount)
  }

  @Test
  fun feedPagingCanExcludeViewedItemsAndRetainsReadingProgress() = runTest {
    val articles = listOf(
      article("unread", location = ArticleLocation.FEED, readingProgress = null),
      article("threshold", location = ArticleLocation.FEED, readingProgress = 0.01),
      article("viewed", location = ArticleLocation.FEED, readingProgress = 0.010_001),
      article("inbox", location = ArticleLocation.INBOX, readingProgress = 0.5),
    )
    articleDao.upsertAll(articles.map { it.toEntity(cachedAtEpoch = now) })
    val repository = repository()

    val visibleFeed = repository.observeArticles(
      ArticleLocation.FEED,
      includeViewed = false,
    ).take(1).asSnapshot { appendScrollWhile { true } }
    val completeFeed = repository.observeArticles(ArticleLocation.FEED)
      .take(1)
      .asSnapshot { appendScrollWhile { true } }
    val inbox = repository.observeArticles(
      ArticleLocation.INBOX,
      includeViewed = false,
    ).take(1).asSnapshot { appendScrollWhile { true } }

    assertEquals(setOf("unread", "threshold"), visibleFeed.map { it.id }.toSet())
    assertEquals(articles.count { it.location == ArticleLocation.FEED }, completeFeed.size)
    assertEquals(0.010_001, completeFeed.first { it.id == "viewed" }.readingProgress)
    assertEquals(listOf("inbox"), inbox.map { it.id })
  }

  @Test
  fun missingRestoredHtmlIsMarkedUncachedAndFetchedOnDemand() = runTest {
    val id = "restored"
    articleDao.upsert(
      article(id).toEntity(cachedAtEpoch = now).copy(
        contentState = ArticleContentState.READY,
        contentSizeBytes = 50,
        contentCachedAtEpoch = now,
      ),
    )
    var fetchCount = 0
    val repository = repository(
      ArticleHtmlProvider { requestedId ->
        fetchCount++
        "<p>$requestedId</p>"
      },
    )

    repository.reconcileContent()

    val missing = articleDao.getById(id)!!
    assertEquals(ArticleContentState.NOT_CACHED, missing.contentState)
    assertNull(missing.contentSizeBytes)
    assertNull(missing.contentCachedAtEpoch)

    now = 2_000
    val expectedHtml = "<p>$id</p>"
    assertEquals(expectedHtml, repository.getArticleHtml(id))
    val ready = articleDao.getById(id)!!
    assertEquals(ArticleContentState.READY, ready.contentState)
    assertEquals(expectedHtml.toByteArray().size.toLong(), ready.contentSizeBytes)
    assertEquals(now, ready.contentCachedAtEpoch)
    assertEquals(now, ready.contentLastOpenedAtEpoch)

    now = 3_000
    assertEquals(expectedHtml, repository.getArticleHtml(id))
    assertEquals(1, fetchCount)
    assertEquals(now, articleDao.getById(id)!!.contentLastOpenedAtEpoch)
  }

  @Test
  fun reconciliationRetainsReadyFilesAndDeletesOrphansAndTemporaryFiles() = runTest {
    val id = "kept"
    articleDao.upsert(
      article(id).toEntity(cachedAtEpoch = now).copy(
        contentState = ArticleContentState.READY,
      ),
    )
    contentStore.write(id, "<p>kept</p>")
    contentStore.write("orphan", "<p>orphan</p>")
    val temporary = File(directory, ".article-test.tmp").apply { writeText("partial") }

    repository().reconcileContent()

    assertEquals("<p>kept</p>", contentStore.read(id))
    assertNull(contentStore.read("orphan"))
    assertFalse(temporary.exists())
  }

  @Test
  fun locationMoveChangesOneRowWithoutMovingHtml() = runTest {
    val id = "moving"
    val html = "<p>same file</p>"
    articleDao.upsert(article(id).toEntity(cachedAtEpoch = now))
    val size = contentStore.write(id, html)
    articleDao.markContentReady(
      id = id,
      state = ArticleContentState.READY,
      sizeBytes = size,
      cachedAtEpoch = now,
    )

    articleDao.updateLocation(id, ArticleLocation.LATER.apiValue, lastMovedAtEpoch = 2_000)

    val moved = articleDao.getById(id)!!
    assertEquals(1, articleDao.count())
    assertEquals(ArticleLocation.LATER.apiValue, moved.location)
    assertEquals(2_000L, moved.lastMovedAtEpoch)
    assertEquals(ArticleContentState.READY, moved.contentState)
    assertEquals(now, moved.contentCachedAtEpoch)
    assertEquals(html, contentStore.read(id))
    assertEquals(1, contentStore.writeCount)
  }

  @Test
  fun clearCacheDeletesMetadataAndFiles() = runTest {
    articleDao.upsert(article("cached").toEntity(cachedAtEpoch = now))
    contentStore.write("cached", "<p>cached</p>")
    val repository = repository()
    assertTrue(articleDao.count() > 0)
    assertTrue(directory.listFiles().orEmpty().isNotEmpty())

    repository.clearCache()

    assertEquals(0, articleDao.count())
    assertTrue(directory.listFiles().orEmpty().isEmpty())
  }

  @Test
  fun sampleRepositorySeedsEmptyCacheOnlyOnce() = runTest {
    val repository = SampleArticleRepository(
      articleDao = articleDao,
      delegate = repository(htmlProvider = SampleArticleHtmlProvider()),
      clock = { now },
    )

    repository.refresh()

    assertEquals(SampleArticles.all.size, articleDao.count())
    assertEquals(SampleArticles.htmlById.size, contentStore.writeCount)

    now = 2_000
    repository.refresh()

    assertEquals(SampleArticles.all.size, articleDao.count())
    assertEquals(SampleArticles.htmlById.size, contentStore.writeCount)
  }

  @Test
  fun clearCacheDuringFetchWinsAndLateResultIsDiscarded() = runTest {
    val id = "slow-fetch"
    articleDao.upsert(article(id).toEntity(cachedAtEpoch = now))
    val fetchStarted = CompletableDeferred<Unit>()
    val finishFetch = CompletableDeferred<String>()
    val repository = repository(
      ArticleHtmlProvider {
        fetchStarted.complete(Unit)
        finishFetch.await()
      },
    )
    val htmlRequest = async { repository.getArticleHtml(id) }
    fetchStarted.await()

    withContext(Dispatchers.Default) {
      withTimeout(5_000) { repository.clearCache() }
    }
    finishFetch.complete("<p>late</p>")

    assertNull(htmlRequest.await())
    assertEquals(0, articleDao.count())
    assertNull(contentStore.read(id))
    assertTrue(directory.listFiles().orEmpty().isEmpty())
  }

  private fun repository(htmlProvider: ArticleHtmlProvider = ArticleHtmlProvider { null }) =
    RoomArticleRepository(
      articleDao = articleDao,
      contentStore = contentStore,
      htmlProvider = htmlProvider,
      pagingConfig = PagingConfig(
        pageSize = 2,
        prefetchDistance = 1,
        initialLoadSize = 2,
        enablePlaceholders = false,
      ),
      ioDispatcher = Dispatchers.IO,
      clock = { now },
    )

  private fun article(
    id: String,
    location: ArticleLocation = ArticleLocation.INBOX,
    savedAtEpoch: Long? = 1_000,
    parentId: String? = null,
    readingProgress: Double? = null,
  ) = SampleArticles.all.first().copy(
    id = id,
    title = "Title $id",
    location = location,
    savedAt = savedAtEpoch?.let { Instant.ofEpochMilli(it).toString() },
    parentId = parentId,
    readingProgress = readingProgress,
  )

  private class RecordingContentStore(private val delegate: ArticleContentStore) :
    ArticleContentStore {
    var readCount = 0
      private set
    var writeCount = 0
      private set
    var existsCount = 0
      private set

    override fun read(articleId: String): String? {
      readCount++
      return delegate.read(articleId)
    }

    override fun write(articleId: String, html: String): Long {
      writeCount++
      return delegate.write(articleId, html)
    }

    override fun exists(articleId: String): Boolean {
      existsCount++
      return delegate.exists(articleId)
    }

    override fun delete(articleId: String) = delegate.delete(articleId)

    override fun retainOnly(readyArticleIds: Set<String>) = delegate.retainOnly(readyArticleIds)

    override fun clear() = delegate.clear()
  }
}
