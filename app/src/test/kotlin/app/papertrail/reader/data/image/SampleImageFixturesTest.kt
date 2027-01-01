package app.papertrail.reader.data.image

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.papertrail.reader.data.local.AppDatabase
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies the debug image fixtures end to end: [SampleImageFixtures.seed] writes files and
 * metadata where [ReaderImageStore] looks for them, so cached images load with no network.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SampleImageFixturesTest {

  private lateinit var context: Context
  private lateinit var imagesDir: File

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    imagesDir = File(context.noBackupFilesDir, "images")
  }

  @After
  fun tearDown() {
    imagesDir.deleteRecursively()
  }

  @Test
  fun seededImagesAreServedFromCacheWithoutNetwork() = runTest {
    SampleImageFixtures.seed(context)
    val store = newStore()

    SampleImageFixtures.images.forEach { image ->
      val cached = store.getCached(image.url)
      assertNotNull("Expected cache hit for ${image.url}", cached)
      assertArrayEquals(readFixture(image.resourcePath), cached!!.readBytes())
    }
  }

  @Test
  fun unseededUrlIsACacheMiss() = runTest {
    SampleImageFixtures.seed(context)
    val store = newStore()

    assertNull(store.getCached("https://example.invalid/images/never-seeded.png"))
  }

  @Test
  fun seedIsIdempotent() = runTest {
    SampleImageFixtures.seed(context)
    SampleImageFixtures.seed(context)
    val store = newStore()

    SampleImageFixtures.images.forEach { image ->
      assertNotNull("Expected cache hit for ${image.url}", store.getCached(image.url))
    }
  }

  private fun newStore(): ReaderImageStore {
    val dao = AppDatabase.getInstance(
      context,
      allowDestructiveMigration = true,
    ).imageCacheDao()
    return ReaderImageStore(imagesDir = imagesDir, imageCacheDao = dao)
  }

  private fun readFixture(path: String): ByteArray {
    val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream(path)) {
      "Missing fixture resource: $path"
    }
    return stream.use { it.readBytes() }
  }
}
