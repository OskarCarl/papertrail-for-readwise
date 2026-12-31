package app.papertrail.reader.ui.reader

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import app.papertrail.reader.data.SampleArticles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ReaderHtmlParserTest {

  private val parser = ReaderHtmlParser()

  @Test
  fun httpsLinksAreUnderlinedBlackAndClickable() {
    val text = ReaderHtmlParser().parse(
      "<p>See <a href=\"https://example.com/x\">this</a> and <a href=\"http://example.com\">that</a></p>",
    ).single().text

    val link = text.getLinkAnnotations(0, text.length).single()
    assertEquals("https://example.com/x", (link.item as LinkAnnotation.Url).url)
    assertEquals("this", text.text.substring(link.start, link.end))
    assertTrue(
      text.spanStyles.any {
        it.item.textDecoration == TextDecoration.Underline && it.item.color == Color.Black &&
          it.start == link.start && it.end == link.end
      },
    )
  }

  @Test
  fun parsesSupportedBlocksAndInlineStyles() {
    val blocks = parser.parse(
      """
      <h2>Heading</h2>
        <p>Hello <strong>bold</strong> and <em>italic</em> and <u>underlined</u>.<br>Next line</p>
        <blockquote>Quoted text</blockquote>
        <pre>  code&#10;    next line  </pre>
        <ol start="3"><li>Third</li><li>Fourth<ul><li>Nested</li></ul></li></ol>
      """.trimIndent(),
    )

    assertEquals(
      listOf(
        ReaderBlockKind.HEADING_2,
        ReaderBlockKind.PARAGRAPH,
        ReaderBlockKind.BLOCK_QUOTE,
        ReaderBlockKind.CODE,
        ReaderBlockKind.LIST_ITEM,
        ReaderBlockKind.LIST_ITEM,
        ReaderBlockKind.LIST_ITEM,
      ),
      blocks.map { it.kind },
    )
    assertEquals("Heading", blocks[0].text.text)
    assertEquals("Hello bold and italic and underlined.\nNext line", blocks[1].text.text)
    assertTrue(blocks[1].text.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
    assertTrue(blocks[1].text.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
    assertTrue(
      blocks[1].text.spanStyles.any { it.item.textDecoration == TextDecoration.Underline },
    )
    assertEquals("code\n    next line", blocks[3].text.text)
    assertEquals(listOf("3. Third", "4. Fourth", "• Nested"), blocks.drop(4).map { it.text.text })
    assertEquals(1, blocks.last().depth)
  }

  @Test
  fun preservesFormTextButRemovesControlsAndDangerousContent() {
    val blocks = parser.parse(
      """
      <html><head><style>hidden style</style><script>hidden script</script></head>
      <body><main>Before<script>alert(1)</script><iframe>frame text</iframe>
      <span>after</span><form>Readable form text<input value="control value">
      <button>button text</button><select>select text</select><textarea>textarea text</textarea>
      <script>form script</script><iframe>form frame</iframe></form></main></body></html>
      """.trimIndent(),
    )

    val text = blocks.joinToString(" ") { it.text.text }
    assertEquals("Before after Readable form text", text)
    assertFalse(text.contains("hidden"))
    assertFalse(text.contains("alert"))
    assertFalse(text.contains("frame"))
    assertFalse(text.contains("control value"))
    assertFalse(text.contains("button"))
    assertFalse(text.contains("select"))
    assertFalse(text.contains("textarea"))
    assertFalse(text.contains("form script"))
  }

  @Test
  fun unknownMarkupPreservesReadableText() {
    val blocks =
      parser.parse("<article><section><custom>Readable <b>text</b></custom></section></article>")

    assertEquals(1, blocks.size)
    assertEquals("Readable text", blocks.single().text.text)
  }

  @Test
  fun separatesStructuralBlockText() {
    val blocks = parser.parse(
      """
      <article>
        <table>
          <tr><td>First cell</td><td>Second cell</td></tr>
          <tr><th>First heading</th><th>Second heading</th></tr>
        </table>
        <figure>Figure text<figcaption>Caption text</figcaption></figure>
        <dl><dt>Term text</dt><dd>Definition text</dd></dl>
        <aside>Aside text</aside>
        <nav>Navigation text</nav>
        <details>Details text</details>
        <address>Address text</address>
        Before divider<hr>After divider
      </article>
      """.trimIndent(),
    )

    assertEquals(
      listOf(
        "First cell",
        "Second cell",
        "First heading",
        "Second heading",
        "Figure text",
        "Caption text",
        "Term text",
        "Definition text",
        "Aside text",
        "Navigation text",
        "Details text",
        "Address text",
        "Before divider",
        "After divider",
      ),
      blocks.map { it.text.text },
    )
  }

  @Test
  fun normalizesWhitespaceAcrossManyInlineNodes() {
    val count = 2_000
    val html = buildString {
      append("<p>")
      repeat(count) { index ->
        append("<span> word")
        append(index)
        append(" </span>")
      }
      append("</p>")
    }
    val expected = (0 until count).joinToString(" ") { "word$it" }

    assertEquals(expected, parser.parse(html).single().text.text)
  }

  @Test
  fun preservesFormTextInPreformattedTextButRemovesNestedContent() {
    val blocks = parser.parse(
      "<pre>before<form>form text<input value=\"control value\"><button>button</button>" +
        "<select>select</select><textarea>textarea</textarea><script>script</script>" +
        "<iframe>frame</iframe></form>after</pre>",
    )

    assertEquals("beforeform textafter", blocks.single().text.text)
  }

  @Test
  fun deeplyNestedContainersAreFlattenedWithoutOverflowingTheStack() {
    val depth = 3_000
    val html = "<div>".repeat(depth) + "Deep <b>text</b>" + "</div>".repeat(depth)

    val text = parser.parse(html).joinToString(" ") { it.text.text }

    assertEquals("Deep text", text.trim())
  }

  @Test
  fun deeplyNestedInlineElementsAreFlattenedWithoutOverflowingTheStack() {
    val depth = 3_000
    val html = "<p>" + "<span>".repeat(depth) + "Deep text" + "</span>".repeat(depth) + "</p>"

    assertEquals("Deep text", parser.parse(html).single().text.text)
  }

  @Test
  fun doesNotAddLeadingSpaceAfterLineBreak() {
    assertEquals("a\nb", parser.parse("<p>a<br> b</p>").single().text.text)
  }

  @Test
  fun emptyOrNonTextContentProducesNoBlocks() {
    assertTrue(
      parser.parse("<html><body><script>bad()</script><img src=\"x\"></body></html>").isEmpty(),
    )
  }

  @Test
  fun parsesScrambledRealWorldFixtures() {
    val expectedKinds = mapOf(
      "interview-bold-speakers.html" to setOf(ReaderBlockKind.PARAGRAPH, ReaderBlockKind.HEADING_2),
      "longform-figures-lists.html" to
        setOf(ReaderBlockKind.PARAGRAPH, ReaderBlockKind.HEADING_2, ReaderBlockKind.LIST_ITEM),
      "essay-blockquotes-captions.html" to
        setOf(ReaderBlockKind.PARAGRAPH, ReaderBlockKind.HEADING_4, ReaderBlockKind.BLOCK_QUOTE),
    )
    expectedKinds.forEach { (resource, kinds) ->
      val blocks = parser.parse(SampleArticles.loadHtml(resource))
      assertTrue("$resource produced too few blocks", blocks.size > 10)
      assertTrue("$resource missing kinds", blocks.map { it.kind }.toSet().containsAll(kinds))
      assertTrue(blocks.all { it.text.text.isNotBlank() })
      assertFalse(blocks.any { "example.invalid" in it.text.text })
    }
  }
}
