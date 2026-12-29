package app.papertrail.reader.data.local

import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FileArticleContentStoreTest {

  @Test
  fun writeCreatesAMissingDirectory() {
    val root = Files.createTempDirectory("article-store-test").toFile()
    try {
      val directory = File(root, "nested/article-html")
      val store = FileArticleContentStore(directory)
      val html = "<p>cached</p>"
      assertFalse(directory.exists())

      val size = store.write("article", html)

      assertTrue(directory.isDirectory)
      assertEquals(html, store.read("article"))
      assertEquals(html.toByteArray().size.toLong(), size)
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun constructionDefersDirectoryFailuresUntilIo() {
    val root = Files.createTempDirectory("article-store-test").toFile()
    try {
      val regularFile = File(root, "not-a-directory").apply { writeText("file") }
      val store = FileArticleContentStore(File(regularFile, "article-html"))

      assertNull(store.read("article"))
      assertFalse(store.exists("article"))
      assertThrows(IOException::class.java) {
        store.write("article", "<p>cached</p>")
      }
    } finally {
      root.deleteRecursively()
    }
  }
}
