package app.papertrail.reader.data.image

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Sanitizes SVG content before rendering (ADR-0023 defense in depth).
 *
 * Strips `<script>`, `<style>`, all `on*` event attributes, `<foreignObject>`, and external
 * `href`/`xlink:href` references (only same-document `url(#…)` fragments allowed).
 * DTD-bearing documents are rejected outright via a byte-level pre-scan: the parser runs
 * with docdecl processing disabled, which makes it silently skip a DOCTYPE rather than
 * report it, so rejection cannot rely on parser events.
 * CDATA sections are re-emitted as escaped text, never raw, so stylesheet or script
 * content cannot smuggle external references past the attribute filters. Processing
 * instructions are never re-emitted (xml-stylesheet can reference external CSS).
 *
 * The parser runs NON-namespace-aware: xmlns declarations and qualified names
 * (`xlink:href`, `svg:path`) are ordinary attributes/elements and are re-emitted
 * verbatim, so the sanitized document keeps its original namespaces. Security matching
 * uses the local name (after the `:` prefix).
 *
 * Uses the platform `XmlPullParser` — no additional dependency.
 */
object SvgSanitizer {

  /** Elements stripped entirely (with their contents). Lowercase for case-insensitive matching. */
  private val STRIPPED_ELEMENTS = setOf("script", "style", "foreignobject")

  /** Matches one `url(...)` reference; group 1 is the target. Case-insensitive (finding: mixed-case bypass). */
  private val URL_REF_REGEX = Regex("""url\(\s*['"]?([^'")\s]*)""", RegexOption.IGNORE_CASE)

  /**
   * Returns true if [value] contains any `url(...)` reference that is not a same-document
   * fragment. Every reference must be checked — a value mixing `url(#ok)` with
   * `url(https://evil)` must be rejected, and matching is case-insensitive.
   */
  private fun hasExternalUrlRef(value: String): Boolean {
    if (!value.contains("url(", ignoreCase = true)) return false
    val targets = URL_REF_REGEX.findAll(value).map { it.groupValues[1] }.toList()
    // Unparseable `url(` or any non-fragment target counts as external.
    return targets.isEmpty() || targets.any { !it.startsWith("#") }
  }

  /**
   * Byte-level pre-scan for a DOCTYPE declaration. The parser runs with docdecl processing
   * disabled, which makes it silently skip DTDs instead of reporting them — so rejection
   * must happen before parsing. Decoded as ISO-8859-1 (1:1 byte→char) so the scan works
   * for any ASCII-compatible encoding. Fails closed: a "<!DOCTYPE" string inside a
   * comment also rejects the document.
   */
  private fun containsDoctype(svgBytes: ByteArray): Boolean =
    String(svgBytes, Charsets.ISO_8859_1).contains("<!doctype", ignoreCase = true)

  /**
   * Sanitizes SVG bytes. Returns sanitized SVG bytes, or null if the document is
   * rejected (e.g., contains a DTD, is malformed, or exceeds size limits).
   */
  fun sanitize(svgBytes: ByteArray): ByteArray? {
    if (svgBytes.size > ImageValidator.MAX_SIZE_BYTES) return null
    // Reject DTDs up front: with docdecl processing disabled the parser silently skips
    // a DOCTYPE instead of reporting it, so the DOCDECL branch below never fires.
    if (containsDoctype(svgBytes)) return null

    val factory = XmlPullParserFactory.newInstance().apply {
      // Non-namespace-aware: xmlns declarations and qualified names are preserved
      // verbatim in the output; matching below uses local names (after ':').
      isNamespaceAware = false
      // Disable DTD processing — reject DTD-bearing documents outright (XXE prevention).
      setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
    }

    val parser = factory.newPullParser()
    val output = StringBuilder()
    val stripDepth = intArrayOf(0) // Track nesting depth of stripped elements

    try {
      parser.setInput(svgBytes.inputStream(), "UTF-8")
      var eventType = parser.eventType
      while (eventType != XmlPullParser.END_DOCUMENT) {
        when (eventType) {
          XmlPullParser.START_DOCUMENT -> {
            output.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
          }

          XmlPullParser.DOCDECL -> {
            // Defense in depth: the pre-scan above already rejects DTDs; reject here too
            // if a parser implementation reports DOCDECL despite docdecl processing
            // being disabled.
            return null
          }

          XmlPullParser.START_TAG -> {
            val name = parser.name
            // Local name (after any ':' prefix) for security matching; the qualified
            // name is re-emitted verbatim so namespaces survive sanitization.
            val localName = name.substringAfter(':').lowercase()
            if (stripDepth[0] > 0) {
              // Inside a stripped element — skip everything.
              stripDepth[0]++
            } else if (localName in STRIPPED_ELEMENTS) {
              stripDepth[0] = 1
            } else {
              output.append('<').append(name)
              for (i in 0 until parser.attributeCount) {
                val attrName = parser.getAttributeName(i)
                val attrValue = parser.getAttributeValue(i)
                val attrLocalName = attrName.substringAfter(':').lowercase()
                // Strip all on* event handler attributes.
                if (attrLocalName.startsWith("on")) continue
                // Strip external href/xlink:href (any prefix) — only same-document
                // url(#…) fragments allowed.
                if (attrLocalName == "href") {
                  if (!attrValue.trim().startsWith("#")) continue
                }
                // Strip attributes with external url() references (any case, any mix).
                if (hasExternalUrlRef(attrValue)) continue
                output.append(' ')
                  .append(attrName)
                  .append("=\"")
                  .append(escapeAttr(attrValue))
                  .append('"')
              }
              // Always emit '>' rather than '/>': XmlPullParser reports an END_TAG for
              // self-closing elements too, and the END_TAG branch below emits the
              // matching close tag. Emitting '/>' here would produce '<x/></x>' —
              // malformed XML that strict SVG parsers reject.
              output.append('>')
            }
          }

          XmlPullParser.END_TAG -> {
            if (stripDepth[0] > 0) {
              stripDepth[0]--
            } else {
              output.append("</").append(parser.name).append('>')
            }
          }

          XmlPullParser.TEXT, XmlPullParser.IGNORABLE_WHITESPACE -> {
            if (stripDepth[0] == 0) {
              output.append(escapeText(parser.text))
            }
          }

          XmlPullParser.PROCESSING_INSTRUCTION -> {
            // Never re-emit PIs: xml-stylesheet can reference external CSS. nextToken()
            // surfaces them; next() used to skip them silently.
          }

          XmlPullParser.CDSECT -> {
            // Re-emit as escaped text, never raw CDATA: stylesheet/script content must not
            // bypass the attribute filters (e.g. @import url(https://evil) inside <style>).
            // nextToken() surfaces CDSECT; next() reported CDATA as TEXT (also escaped).
            if (stripDepth[0] == 0) {
              output.append(escapeText(parser.text))
            }
          }

          XmlPullParser.COMMENT -> {
            // Strip comments — they can hide conditional scripts in some renderers.
          }
        }
        eventType = parser.nextToken()
      }
    } catch (_: Exception) {
      // Malformed XML or parser error — reject.
      return null
    }

    if (stripDepth[0] > 0) return null // Unclosed stripped element

    val result = output.toString()
    if (result.isBlank()) return null
    return result.toByteArray(Charsets.UTF_8)
  }

  /**
   * Extracts the intrinsic dimensions from an SVG's root element.
   * Returns null if dimensions cannot be determined.
   */
  fun extractDimensions(svgBytes: ByteArray): Pair<Int, Int>? {
    // Same DTD rejection as sanitize() so dimension checks agree with sanitization.
    if (containsDoctype(svgBytes)) return null
    val factory = XmlPullParserFactory.newInstance().apply {
      isNamespaceAware = false
      setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
    }
    val parser = factory.newPullParser()
    try {
      parser.setInput(svgBytes.inputStream(), "UTF-8")
      var eventType = parser.eventType
      while (eventType != XmlPullParser.END_DOCUMENT) {
        // Case-insensitive, matching sanitize()'s local-name matching: a `<SVG>`-rooted
        // document sanitizes fine and must also yield dimensions here.
        if (eventType == XmlPullParser.START_TAG &&
          parser.name.substringAfter(':').equals("svg", ignoreCase = true)
        ) {
          val width = parseSvgLength(parser.getAttributeValue(null, "width"))
          val height = parseSvgLength(parser.getAttributeValue(null, "height"))
          val viewBox = parser.getAttributeValue(null, "viewBox")
          if (width != null && height != null) {
            return Pair(width, height)
          }
          if (viewBox != null) {
            val parts = viewBox.trim().split(Regex("[\\s,]+"))
            if (parts.size == 4) {
              val vbWidth = parts[2].toFloatOrNull()
              val vbHeight = parts[3].toFloatOrNull()
              if (vbWidth != null && vbHeight != null && vbWidth > 0 && vbHeight > 0) {
                return Pair(vbWidth.toInt(), vbHeight.toInt())
              }
            }
          }
          return null
        }
        eventType = parser.next()
      }
    } catch (_: Exception) {
      return null
    }
    return null
  }

  /** Parses an SVG length attribute (e.g., "100", "100px", "50%"). Returns pixels or null. */
  private fun parseSvgLength(value: String?): Int? {
    if (value == null) return null
    val trimmed = value.trim()
    if (trimmed.endsWith("%")) return null // Percentage — cannot resolve without viewport
    val numeric = trimmed.removeSuffix("px").trim()
    return numeric.toFloatOrNull()?.takeIf { it > 0 }?.toInt()
  }

  private fun escapeAttr(value: String): String = buildString {
    value.forEach { char ->
      when (char) {
        '&' -> append("&amp;")
        '<' -> append("&lt;")
        '>' -> append("&gt;")
        '"' -> append("&quot;")
        else -> append(char)
      }
    }
  }

  private fun escapeText(value: String): String = buildString {
    value.forEach { char ->
      when (char) {
        '&' -> append("&amp;")
        '<' -> append("&lt;")
        '>' -> append("&gt;")
        else -> append(char)
      }
    }
  }
}
