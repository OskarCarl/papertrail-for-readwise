package app.papertrail.reader.data.local

import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Stores one UTF-8 HTML file per article below [directory]. */
class FileArticleContentStore(private val directory: File) : ArticleContentStore {

  override fun read(articleId: String): String? {
    val file = fileFor(articleId)
    if (!file.isFile) return null
    return try {
      file.readText(Charsets.UTF_8)
    } catch (_: FileNotFoundException) {
      null
    }
  }

  override fun write(articleId: String, html: String): Long {
    ensureDirectory()
    val bytes = html.toByteArray(Charsets.UTF_8)
    val temporary = File.createTempFile(".article-", ".tmp", directory)
    try {
      FileOutputStream(temporary).use { output ->
        output.write(bytes)
        output.fd.sync()
      }
      Files.move(
        temporary.toPath(),
        fileFor(articleId).toPath(),
        StandardCopyOption.ATOMIC_MOVE,
        StandardCopyOption.REPLACE_EXISTING,
      )
      return bytes.size.toLong()
    } finally {
      // A failed delete is cleaned up by the next reconciliation pass.
      if (temporary.exists()) temporary.delete()
    }
  }

  override fun exists(articleId: String): Boolean = fileFor(articleId).isFile

  override fun delete(articleId: String) {
    val file = fileFor(articleId)
    if (file.exists() && !file.delete()) {
      throw IOException("Could not delete article HTML: $file")
    }
  }

  override fun retainOnly(readyArticleIds: Set<String>) {
    if (!directory.exists()) return
    ensureDirectory()
    val retainedNames = readyArticleIds.mapTo(mutableSetOf()) { fileFor(it).name }
    val files =
      directory.listFiles() ?: throw IOException("Could not list article HTML: $directory")
    files.forEach { file ->
      if (file.name !in retainedNames && !file.deleteRecursively()) {
        throw IOException("Could not delete orphaned article HTML: $file")
      }
    }
  }

  override fun clear() {
    retainOnly(emptySet())
  }

  private fun ensureDirectory() {
    if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
      throw IOException("Could not create article HTML directory: $directory")
    }
  }

  private fun fileFor(articleId: String): File = File(directory, "${sha256(articleId)}.html")

  private fun sha256(value: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    return buildString(digest.size * 2) {
      digest.forEach { byte ->
        val unsigned = byte.toInt() and 0xff
        append(HEX_DIGITS[unsigned ushr 4])
        append(HEX_DIGITS[unsigned and 0x0f])
      }
    }
  }

  private companion object {
    const val HEX_DIGITS = "0123456789abcdef"
  }
}
