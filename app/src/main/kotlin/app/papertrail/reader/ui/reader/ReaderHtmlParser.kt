package app.papertrail.reader.ui.reader

import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.Node
import com.fleeksoft.ksoup.nodes.TextNode

/** Converts cached article HTML into a small, native text-only rendering model. */
class ReaderHtmlParser {

  fun parse(html: String): List<ReaderBlock> {
    val document = Ksoup.parse(html)
    return parseContainer(document.body())
  }

  private fun parseContainer(container: Element, depth: Int = 0): List<ReaderBlock> {
    val blocks = mutableListOf<ReaderBlock>()
    var inline = InlineBuilder()

    fun flushInline() {
      inline.build().trimmed()?.let { text ->
        blocks += ReaderBlock(ReaderBlockKind.PARAGRAPH, text)
      }
      inline = InlineBuilder()
    }

    container.childNodes().forEach { node ->
      when (node) {
        is TextNode -> inline.appendNormalized(node.getWholeText())

        is Element -> when (node.normalName()) {
          in REMOVED_TAGS -> Unit

          "p" -> {
            flushInline()
            parseInline(node).trimmed()?.let { text ->
              blocks += ReaderBlock(ReaderBlockKind.PARAGRAPH, text)
            }
          }

          "h1", "h2", "h3", "h4", "h5", "h6" -> {
            flushInline()
            parseInline(node).trimmed()?.let { text ->
              blocks += ReaderBlock(node.normalName().headingKind(), text)
            }
          }

          "blockquote" -> {
            flushInline()
            parseInline(node).trimmed()?.let { text ->
              blocks += ReaderBlock(ReaderBlockKind.BLOCK_QUOTE, text)
            }
          }

          "pre" -> {
            flushInline()
            node.flattenedText().trim().takeIf { it.isNotEmpty() }?.let { text ->
              blocks += ReaderBlock(ReaderBlockKind.CODE, AnnotatedString(text))
            }
          }

          "ul", "ol" -> {
            flushInline()
            parseList(node, depth = 0, blocks = blocks)
          }

          "img" -> {
            flushInline()
            parseImage(node)?.let { image ->
              blocks += ReaderBlock(
                kind = ReaderBlockKind.IMAGE,
                text = AnnotatedString(image.alt),
                image = image,
              )
            }
          }

          "br" -> inline.append('\n')

          in CONTAINER_TAGS -> {
            flushInline()
            if (depth >= MAX_DEPTH) {
              // Pathologically nested markup: flatten to text instead of recursing further.
              inline.appendSpace()
              inline.appendNormalized(node.flattenedText())
              inline.appendSpace()
            } else {
              blocks += parseContainer(node, depth + 1)
            }
          }

          else -> inline.appendInline(node)
        }

        else -> Unit
      }
    }
    flushInline()
    return blocks
  }

  private fun parseList(list: Element, depth: Int, blocks: MutableList<ReaderBlock>) {
    val ordered = list.normalName() == "ol"
    var itemNumber = list.attr("start").toIntOrNull() ?: 1
    list.children().filter { it.normalName() == "li" }.forEach { item ->
      val inline = InlineBuilder()
      val nestedLists = mutableListOf<Element>()
      item.childNodes().forEach { node ->
        when {
          node is TextNode -> inline.appendNormalized(node.getWholeText())

          node is Element && node.normalName() in LIST_TAGS ->
            if (depth + 1 >= MAX_DEPTH) inline.appendInline(node) else nestedLists.add(node)

          node is Element && node.normalName() == "br" -> inline.append('\n')

          node is Element -> inline.appendInline(node)
        }
      }
      val content = inline.build().trimmed()
      if (content != null) {
        val prefix = if (ordered) "$itemNumber. " else "• "
        blocks += ReaderBlock(
          kind = ReaderBlockKind.LIST_ITEM,
          text = AnnotatedString(prefix) + content,
          depth = depth,
        )
      }
      itemNumber++
      nestedLists.forEach { nested -> parseList(nested, depth + 1, blocks) }
    }
  }

  private fun parseInline(element: Element): AnnotatedString {
    val builder = InlineBuilder()
    element.childNodes().forEach { node ->
      when (node) {
        is TextNode -> builder.appendNormalized(node.getWholeText())

        is Element -> when (node.normalName()) {
          in REMOVED_TAGS -> Unit

          "br" -> builder.append('\n')

          // Images inside inline context (e.g. <p><img/></p>) are dropped per ADR-0007's
          // ~80% coverage trade-off. Images at container level (e.g. <figure><img/></figure>)
          // are extracted as IMAGE blocks by parseContainer.
          "img" -> Unit

          else -> builder.appendInline(node)
        }

        else -> Unit
      }
    }
    return builder.build()
  }

  private fun InlineBuilder.appendInline(element: Element, depth: Int = 0) {
    if (depth >= MAX_DEPTH) {
      appendNormalized(element.flattenedText())
      return
    }
    val spanStyle = when (element.normalName()) {
      "strong", "b" -> SpanStyle(fontWeight = FontWeight.Bold)
      "em", "i", "cite", "dfn" -> SpanStyle(fontStyle = FontStyle.Italic)
      "code", "kbd", "samp", "tt" -> SpanStyle(fontFamily = FontFamily.Monospace)
      "u", "ins" -> SpanStyle(textDecoration = TextDecoration.Underline)
      "del", "s", "strike" -> SpanStyle(textDecoration = TextDecoration.LineThrough)
      else -> null
    }
    val appendChildren = {
      element.childNodes().forEach { node ->
        when (node) {
          is TextNode -> appendNormalized(node.getWholeText())

          is Element -> when (node.normalName()) {
            in REMOVED_TAGS -> Unit
            "br" -> append('\n')
            "img" -> Unit // Images are extracted as blocks at container level.
            else -> appendInline(node, depth + 1)
          }

          else -> Unit
        }
      }
    }
    val isBlock = element.normalName() in BLOCK_TAGS
    val linkUrl = if (element.normalName() == "a") element.safeLinkUrl() else null
    if (isBlock) appendSpace()
    if (linkUrl != null) {
      withLink(LinkAnnotation.Url(linkUrl), LINK_STYLE) { appendChildren() }
    } else if (spanStyle == null) {
      appendChildren()
    } else {
      withStyle(spanStyle) { appendChildren() }
    }
    if (isBlock) appendSpace()
  }

  private class InlineBuilder {
    private val builder = AnnotatedString.Builder()
    private var lastAppendedChar: Char? = null

    fun append(character: Char) {
      builder.append(character)
      lastAppendedChar = character
    }

    fun appendSpace() {
      val previous = lastAppendedChar
      if (previous != null && previous != ' ' && previous != '\n') append(' ')
    }

    fun appendNormalized(text: String) {
      val normalized = text.replace(WHITESPACE_REGEX, " ")
      var previous = lastAppendedChar
      normalized.forEach { character ->
        if (character == ' ' && (previous == null || previous == ' ' || previous == '\n')) {
          return@forEach
        }
        append(character)
        previous = character
      }
    }

    fun withStyle(spanStyle: SpanStyle, block: () -> Unit) {
      builder.withStyle(spanStyle) { block() }
    }

    fun withLink(link: LinkAnnotation.Url, spanStyle: SpanStyle, block: () -> Unit) {
      builder.withLink(link) { builder.withStyle(spanStyle) { block() } }
    }

    fun build(): AnnotatedString = builder.toAnnotatedString()
  }

  /** Iterative (non-recursive) text extraction that skips removed tags and keeps `<br>` breaks. */
  private fun Element.flattenedText(): String {
    val text = StringBuilder()
    val pending = ArrayDeque<Node>()
    childNodes().asReversed().forEach { pending.addLast(it) }
    while (pending.isNotEmpty()) {
      when (val node = pending.removeLast()) {
        is TextNode -> text.append(node.getWholeText())

        is Element -> when (node.normalName()) {
          in REMOVED_TAGS -> Unit
          "br" -> text.append('\n')
          "img" -> Unit // Images are blocks, not inline text.
          else -> node.childNodes().asReversed().forEach { pending.addLast(it) }
        }

        else -> Unit
      }
    }
    return text.toString()
  }

  private fun AnnotatedString.trimmed(): AnnotatedString? {
    val start = text.indexOfFirst { !it.isWhitespace() }
    if (start < 0) return null
    val end = text.indexOfLast { !it.isWhitespace() }
    return subSequence(start, end + 1)
  }

  /** Only https links with a valid host are rendered as links (ADR-0024); anything else stays plain text. */
  private fun Element.safeLinkUrl(): String? {
    val href = attr("href").trim()
    if (href.isEmpty()) return null
    val uri = runCatching { Uri.parse(href) }.getOrNull() ?: return null
    return href.takeIf {
      uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrEmpty()
    }
  }

  /** Extracts image data from an `<img>` element; returns null for invalid/non-HTTPS sources (ADR-0023). */
  private fun parseImage(element: Element): ReaderImage? {
    val url = element.safeImageUrl() ?: return null
    val alt = element.attr("alt").trim()
    val width = element.attr("width").toIntOrNull()?.takeIf { it > 0 }
    val height = element.attr("height").toIntOrNull()?.takeIf { it > 0 }
    return ReaderImage(url = url, alt = alt, widthPx = width, heightPx = height)
  }

  /** Only https image sources with a valid host are accepted (ADR-0023); anything else is rejected. */
  private fun Element.safeImageUrl(): String? {
    val src = attr("src").trim()
    if (src.isEmpty()) return null
    val uri = runCatching { Uri.parse(src) }.getOrNull() ?: return null
    return src.takeIf {
      uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrEmpty()
    }
  }

  private fun String.headingKind(): ReaderBlockKind = when (this) {
    "h1" -> ReaderBlockKind.HEADING_1
    "h2" -> ReaderBlockKind.HEADING_2
    "h3" -> ReaderBlockKind.HEADING_3
    "h4" -> ReaderBlockKind.HEADING_4
    "h5" -> ReaderBlockKind.HEADING_5
    else -> ReaderBlockKind.HEADING_6
  }

  private companion object {
    const val MAX_DEPTH = 100

    // Intentionally hardcoded black for e-ink high contrast (ADR-0012); will be themeable later.
    val LINK_STYLE = SpanStyle(color = Color.Black, textDecoration = TextDecoration.Underline)
    val WHITESPACE_REGEX = Regex("\\s+")
    val REMOVED_TAGS = setOf(
      "script", "style", "noscript", "iframe", "object", "embed", "svg", "canvas",
      "input", "button", "select", "textarea",
    )
    val CONTAINER_TAGS = setOf(
      "html", "body", "main", "article", "section", "div", "header", "footer", "center",
      "form", "table", "thead", "tbody", "tfoot", "tr", "td", "th",
      "figure", "figcaption", "dl", "dt", "dd", "aside", "nav", "details", "address", "hr",
    )
    val BLOCK_TAGS = setOf(
      "p", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "pre", "ul", "ol", "li",
    ) + CONTAINER_TAGS
    val LIST_TAGS = setOf("ul", "ol")
  }
}
