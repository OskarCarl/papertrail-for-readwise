package app.papertrail.reader.data.image

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SvgSanitizerTest {

  /** Re-parses [output] strictly; fails the test if the sanitized SVG is malformed XML. */
  private fun assertWellFormed(output: String) {
    val parser = XmlPullParserFactory.newInstance().newPullParser()
    parser.setInput(output.byteInputStream(), "UTF-8")
    while (parser.eventType != XmlPullParser.END_DOCUMENT) parser.next()
  }

  @Test
  fun emitsWellFormedOutputForSelfClosingElements() {
    // Regression: self-closing elements previously produced '<x/></x>' (malformed XML),
    // which strict SVG parsers reject — SVGs never rendered.
    val svg = """<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100">
        |  <defs><linearGradient id="g"><stop offset="0"/></linearGradient></defs>
        |  <rect width="100" height="100" fill="url(#g)"/>
        |  <circle cx="50" cy="50" r="40"/>
        |  <path d="M0 0L10 10"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertWellFormed(output)
    assertTrue(output.contains("<rect"))
    assertTrue(output.contains("</svg>"))
  }

  @Test
  fun preservesNamespaceDeclarationsAndQualifiedNames() {
    // Regression: namespace-aware parsing dropped xmlns declarations and rewrote
    // xlink:href to href in the sanitized output.
    val svg = """<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink">
        |  <defs><rect id="r" width="4" height="4"/></defs>
        |  <use xlink:href="#r"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertWellFormed(output)
    assertTrue(output.contains("xmlns=\"http://www.w3.org/2000/svg\""))
    assertTrue(output.contains("xmlns:xlink=\"http://www.w3.org/1999/xlink\""))
    assertTrue(output.contains("xlink:href=\"#r\""))
  }

  @Test
  fun stripsPrefixedScriptElements() {
    val svg = """<svg:svg xmlns:svg="http://www.w3.org/2000/svg">
        |  <svg:script>alert('xss')</svg:script>
        |  <svg:rect width="100" height="100"/>
        |</svg:svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertWellFormed(output)
    assertTrue(!output.contains("script"))
    assertTrue(!output.contains("alert"))
    assertTrue(output.contains("<svg:rect"))
  }

  @Test
  fun passesCleanSvgThrough() {
    val svg = """<?xml version="1.0" encoding="UTF-8"?>
        |<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100">
        |  <rect x="10" y="10" width="80" height="80" fill="black"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(output.contains("<svg"))
    assertTrue(output.contains("<rect"))
    assertTrue(output.contains("fill=\"black\""))
  }

  @Test
  fun stripsScriptElements() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg">
        |  <script>alert('xss')</script>
        |  <rect width="100" height="100"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(!output.contains("script"))
    assertTrue(!output.contains("alert"))
    assertTrue(output.contains("<rect"))
  }

  @Test
  fun stripsEventHandlerAttributes() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg">
        |  <rect width="100" height="100" onclick="alert(1)" onload="evil()" fill="black"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(!output.contains("onclick"))
    assertTrue(!output.contains("onload"))
    assertTrue(!output.contains("alert"))
    assertTrue(output.contains("fill=\"black\""))
  }

  @Test
  fun stripsForeignObject() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg">
        |  <foreignObject width="100" height="100">
        |    <body xmlns="http://www.w3.org/1999/xhtml"><script>evil()</script></body>
        |  </foreignObject>
        |  <rect width="100" height="100"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(!output.contains("foreignObject"))
    assertTrue(!output.contains("evil"))
    assertTrue(output.contains("<rect"))
  }

  @Test
  fun stripsExternalHref() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink">
        |  <image xlink:href="https://evil.com/track.png" width="100" height="100"/>
        |  <image href="https://evil.com/track2.png" width="50" height="50"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(!output.contains("evil.com"))
  }

  @Test
  fun keepsSameDocumentFragmentReferences() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink">
        |  <defs><linearGradient id="grad1"/></defs>
        |  <rect width="100" height="100" fill="url(#grad1)"/>
        |  <use xlink:href="#someId"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(output.contains("url(#grad1)"))
    assertTrue(output.contains("#someId"))
  }

  @Test
  fun stripsExternalUrlReferences() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg">
        |  <rect width="100" height="100" fill="url(https://evil.com/grad)"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(!output.contains("evil.com"))
  }

  @Test
  fun stripsStyleElementsWithCdataImports() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg">
        |  <style><![CDATA[@import url(https://evil.com/x.css);]]></style>
        |  <rect width="100" height="100"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(!output.contains("style"))
    assertTrue(!output.contains("evil.com"))
    assertTrue(!output.contains("@import"))
    assertTrue(output.contains("<rect"))
  }

  @Test
  fun reemitsCdataAsEscapedText() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg">
        |  <text><![CDATA[a < b & c]]></text>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(!output.contains("<![CDATA["))
    assertTrue(output.contains("a &lt; b &amp; c"))
  }

  @Test
  fun stripsMixedCaseUrlReferences() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg">
        |  <rect width="100" height="100" fill="URL(https://evil.com/grad)"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(!output.contains("evil.com"))
    assertTrue(!output.contains("URL("))
  }

  @Test
  fun stripsAttributeMixingFragmentAndExternalUrlRefs() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg">
        |  <rect width="100" height="100" fill="url(#ok);stroke:url(https://evil.com/g)"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(!output.contains("evil.com"))
    assertTrue(!output.contains("url(#ok)"))
  }

  @Test
  fun rejectsDtoctypeDeclaration() {
    val svg = """<?xml version="1.0"?>
        |<!DOCTYPE svg [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
        |<svg xmlns="http://www.w3.org/2000/svg">&xxe;</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNull(result)
  }

  @Test
  fun rejectsPlainDoctypeWithoutEntityReferences() {
    // Regression (review pass 4): with FEATURE_PROCESS_DOCDECL disabled the parser
    // silently skips a DOCTYPE instead of reporting it, so a DTD-bearing document
    // without entity references previously sanitized fine — the DOCDECL rejection
    // branch never fired (next() never reports DOCDECL). Rejection must not depend
    // on an unresolvable entity reference failing the parse.
    val svg = """<?xml version="1.0"?>
        |<!DOCTYPE svg PUBLIC "-//W3C//DTD SVG 1.1//EN" "http://www.w3.org/Graphics/SVG/1.1/DTD/svg11.dtd">
        |<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100"></svg>
    """.trimMargin()
    assertNull(SvgSanitizer.sanitize(svg.toByteArray()))
    assertNull(SvgSanitizer.extractDimensions(svg.toByteArray()))
  }

  @Test
  fun stripsProcessingInstructions() {
    // Guard for the nextToken() parse loop: PIs must never be re-emitted —
    // xml-stylesheet can reference external CSS.
    val svg = """<svg xmlns="http://www.w3.org/2000/svg">
        |<?xml-stylesheet href="https://evil.com/x.css" type="text/css"?>
        |<rect width="100" height="100"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(!output.contains("xml-stylesheet"))
    assertTrue(!output.contains("evil.com"))
    assertTrue(output.contains("<rect"))
  }

  @Test
  fun rejectsMalformedXml() {
    // Mismatched tags — the parser detects this as malformed.
    val svg = "<svg><rect></svg>".toByteArray()
    val result = SvgSanitizer.sanitize(svg)
    assertNull(result)
  }

  @Test
  fun stripsComments() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg">
        |  <!-- [if IE]><script>evil()</script><![endif] -->
        |  <rect width="100" height="100"/>
        |</svg>
    """.trimMargin()
    val result = SvgSanitizer.sanitize(svg.toByteArray())
    assertNotNull(result)
    val output = String(result!!)
    assertTrue(!output.contains("<!--"))
    assertTrue(!output.contains("evil"))
  }

  @Test
  fun rejectsOversizedSvg() {
    val huge = ByteArray(ImageValidator.MAX_SIZE_BYTES + 1)
    assertNull(SvgSanitizer.sanitize(huge))
  }

  // --- Dimension extraction ---

  @Test
  fun extractsDimensionsFromWidthHeight() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg" width="200" height="150"></svg>"""
      .toByteArray()
    val dims = SvgSanitizer.extractDimensions(svg)
    assertNotNull(dims)
    assertEquals(Pair(200, 150), dims)
  }

  @Test
  fun extractsDimensionsFromWidthHeightWithPx() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg" width="200px" height="150px"></svg>"""
      .toByteArray()
    val dims = SvgSanitizer.extractDimensions(svg)
    assertNotNull(dims)
    assertEquals(Pair(200, 150), dims)
  }

  @Test
  fun extractsDimensionsFromViewBox() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 300"></svg>"""
      .toByteArray()
    val dims = SvgSanitizer.extractDimensions(svg)
    assertNotNull(dims)
    assertEquals(Pair(400, 300), dims)
  }

  @Test
  fun returnsNullWhenNoDimensions() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg"></svg>""".toByteArray()
    assertNull(SvgSanitizer.extractDimensions(svg))
  }

  @Test
  fun returnsNullForPercentageDimensions() {
    val svg = """<svg xmlns="http://www.w3.org/2000/svg" width="100%" height="100%"></svg>"""
      .toByteArray()
    assertNull(SvgSanitizer.extractDimensions(svg))
  }

  @Test
  fun extractsDimensionsFromUppercaseSvgRoot() {
    // sanitize() matches local names case-insensitively; extractDimensions must too,
    // or a `<SVG>`-rooted document sanitizes fine but is rejected by checkDimensions.
    val svg = """<SVG xmlns="http://www.w3.org/2000/svg" width="200" height="150"></SVG>"""
      .toByteArray()
    val dims = SvgSanitizer.extractDimensions(svg)
    assertNotNull(dims)
    assertEquals(Pair(200, 150), dims)
  }
}
