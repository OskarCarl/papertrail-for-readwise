# ADR-0024: Reader View Rendering

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0004 (Native Android Kotlin Compose), ADR-0007 (Maintenance Philosophy), ADR-0012 (E-ink Optimized Reading), ADR-0013 (Image Processing Settings), ADR-0014 (Save and Open Articles), ADR-0021 (Reader View Image Loading), ADR-0023 (Secure Pre-fetching)
- **Amended by:** ADR-0041 (Reader View page-turn interactions only)
- **Amended by:** ADR-0042 (Reader View body-typeface family choices only)
- **Amended by:** ADR-0045 (Reader View form sanitization only)
- **Amended by:** ADR-0047 (link styling and article header only)
- **Amended by:** ADR-0048 (pagination engine rules only)
- **Amended by:** ADR-0049 (image display sizing only)

## Context

The Readwise API returns `html_content` — Reader's **server-side parsed and cleaned** version of each article (docs/API_KNOWLEDGE.md). Feeds can include emails from external entities, so this HTML must still be treated as **untrusted input** despite the server-side cleaning.

The accepted ADRs define the reader view's *behavior* — page-based navigation, image-aware page breaks, adjustable typography (ADR-0012), native image processing (ADR-0013) — but not the **HTML→pixels mechanism**. The legal constraints require a native app (no wrapping Readwise pages in a WebView), and no mature off-the-shelf full HTML→Compose renderer exists.

## Decision

### Key Parameters

| Parameter | Value | Notes |
|---|---|---|
| Rendering approach | Native Compose block renderer | No WebView in the reader view |
| HTML parser + sanitizer | Ksoup (pure Kotlin Multiplatform jsoup port) | Allowlist cleaning; defense in depth on top of Readwise server-side cleaning |
| Supported tag subset | `p`, `br`, `hr`, `h1`–`h6`, `blockquote`, `pre`, `code`, `ul`, `ol`, `li`, `strong`/`b`, `em`/`i`, `u`, `s`, `a`, `img` | Curated subset of Readwise sanitized HTML |
| Styling | App typography only (ADR-0012) | All article CSS (`style`, `class`, `id`) stripped |
| Link / image URL schemes | `https://` only | Consistent with ADR-0023 HTTPS-only rule |
| Images | Coil per ADR-0021/0023 | Placeholders, tap-to-retry, processing per ADR-0013 |
| Pagination | Measure-and-place, block/line aware | Image-aware breaks per ADR-0012 |
| Reading position | Anchor: block ID + offset within block | Page index derived only; anchor preserved across repagination (image loads, font changes) |
| Page count indicator | Always visible, e.g., `3 / 12` | Small static text at page bottom; updates only on page turns (no extra refreshes) |
| Gap indicator threshold | Trailing blank space > 10% of page height | Shows continuation marker when content moved to the next page; starting value, tunable |

### Pipeline

```
html_content (Readwise, server-cleaned)
  → Ksoup parse + allowlist sanitizer   (Kotlin-native, defense in depth)
  → curated block DOM
  → Compose block composables           (typography per ADR-0012)
  → images via Coil                     (ADR-0021/0023 pipeline)
  → links → save/open dialog            (ADR-0014)
  → pagination engine                   (page turns, image-aware breaks)
```

### 1. Sanitization (Allowlist, Kotlin-Native)

Ksoup parses `html_content` and applies an **allowlist** cleaner — defense in depth on top of Readwise's server-side cleaning:

- **Allowed:** the tag subset in Key Parameters. Links (`a`) keep only `href` with `https://`; images (`img`) keep `src` (`https://`), `alt`, `width`, `height`.
- **Stripped with contents:** `script`, `style`, `iframe`, `object`, `embed`, `form`, `input`, `button`, `textarea`, `select`, `link`, `meta`, `base`, inline `svg`, `math`.
- **Stripped attributes:** all `on*` event handlers and all styling attributes (`style`, `class`, `id`) — the app renders with its own typography (ADR-0012), never article CSS.
- **URL attributes:** `href`/`src` must be `https://`; `javascript:`, `data:`, and `http:` values are rejected.
- **Unknown tags:** unwrapped — text content is preserved, formatting dropped. Dangerous tags are removed *with* their contents.

### 2. Block Renderer (Compose)

The sanitized block DOM maps to Compose composables:

- **Text blocks:** headings, paragraphs, quotes, code blocks, and lists render with the ADR-0012 typography settings (serif body font, adjustable size/line spacing/margins/justification). Inline formatting (bold/italic/underline/strikethrough/code) uses `AnnotatedString` spans.
- **Links:** clickable, shown in the app's one accent color (ADR-0012 monochrome theme); tapping opens the ADR-0014 save/open dialog.
- **Images:** rendered via Coil through the ADR-0021 pipeline (pre-fetch cache, placeholders, tap-to-retry) with ADR-0023 validation; ADR-0013 image processing settings apply here.
- **Tables and figures** are not in the initial subset: table content is preserved as plain text blocks. Rich table layout can be added later without changing the pipeline.

### 3. Pagination Engine

- **Page-based navigation** per ADR-0012 — no continuous scroll.
- **Measure-and-place:** blocks are measured with Compose layout APIs and placed onto pages. Text blocks split at **line boundaries** when longer than one page; **images never split** — an image that would cross a page boundary moves entirely to the next page (ADR-0012 image-aware rule).
- **Page turn overlap** (ADR-0012, configurable) is implemented at the pagination level.
- **Reading position is anchor-based, not page-index-based:** the stored position is a **block ID + offset within the block** (e.g., paragraph index + character offset). Page index is derived display information only. Rationale: pagination is dynamic — images load after first layout with real dimensions replacing placeholder defaults (ADR-0021), and typography changes (ADR-0012) repaginate — so a raw page index would silently point at different text. When repagination occurs (image load, font change, window resize), the engine re-derives pages and **restores the viewer to the anchor**, keeping the reader's place stable. Anchor positions are stored locally and synced per ADR-0010/ADR-0001 reading progress.
- **Continuation indicators** (section 4) are driven by pagination metadata: the engine flags pages where content moved to the next page, leaving a trailing gap.

### 4. Continuation Indicators

Image-aware page breaks can leave trailing blank space on the current page (the image moved to the next page). Two indicators make it clear that more content follows:

- **Page count (always visible):** a small, static "current / total" indicator (e.g., `3 / 12`) at the bottom of the reader view — high contrast, no animations. It updates only on page turns, so it adds **no extra e-ink refreshes** beyond the page turn itself. If repagination occurs mid-read (e.g., an image loads at its real size), the total updates while the reader's anchor position is preserved (section 3). This mirrors the WebView page indicator (ADR-0015). It is app-level chrome; system UI stays hidden per ADR-0009.
- **Gap indicator (conditional):** when the pagination engine moves an image or block to the next page and the trailing blank space exceeds the threshold (Key Parameters), the gap displays a centered continuation marker — e.g., `▾ continued on next page` — black on white, no animation. Purely informational: it is **not a button**; page turn zones remain the only interaction (ADR-0012). Shown only on non-final pages.

### 5. What This Does NOT Change

- The WebView (ADR-0014/0015) remains a separate surface for arbitrary web pages; nothing about it changes.
- Article CSS is never honored — app-controlled typography only, for e-ink consistency (high contrast, no colors, no animations).

## Consequences

**Positive:**

- **Full native control** — pagination, typography, and image processing (ADR-0012/0013) work exactly as specified, without WebView workarounds
- **Kotlin-native sanitization** — Ksoup allowlist cleaning is defense in depth for untrusted content (external emails)
- **No WebView attack surface in the reading flow**; legal native-app constraint respected
- **Bounded maintenance** — Readwise's stable, server-sanitized tag subset means the app-owned renderer is not the evolving-web treadmill ADR-0007 warns about; parsing/sanitizing/images still use libraries
- **No blank-space confusion** — the always-visible page count and conditional gap indicator make it clear when content continues on the next page

**Negative:**

- **Pagination engine is the most complex app-owned component** — measurement, line breaking, and image-aware rules; ADR-0012 already accepted this complexity
- **Formatting loss** — the curated subset drops some article formatting (tables render as plain text initially)
- **Renderer bugs affect all articles** — no per-site fixes (ADR-0007); accept imperfection for the long tail
- **Significant initial effort** before the first article renders correctly
- **Small chrome exception** — the persistent page count is a small always-visible app element in an otherwise immersive view; system UI remains hidden (ADR-0009)

## Alternatives Considered

### WebView-based reader view

Rejected — contradicts ADR-0012/0013 (native pagination and image processing), brushed against the legal native-app constraint, and ADR-0015 shows how much JS injection a WebView needs just for page-based scrolling.

### Span-based HTML text libraries (compose-html, Accompanist HtmlText, HtmlConverterCompose)

Rejected — inline text spans only; no images, no block layout, no pagination control. Insufficient for a reader view.

### Off-the-shelf full HTML→Compose renderer (NativeHTML and similar)

Rejected — no mature, maintained option exists; adopting one would create an ADR-0007 maintenance risk.

### Honor article CSS and inline styles

Rejected — e-ink consistency requires app-controlled typography (ADR-0012: high contrast, no colors, minimal refreshes). Article CSS is a ghosting and refresh hazard.

### No continuation indicator (leave blank space unexplained)

Rejected — users can mistake an image-pushed gap for the end of the article or a rendering bug. The page count plus gap indicator make continuation explicit.

### Show the page count only on demand (center-tap reveal)

Rejected — orientation should be persistent; ADR-0009's temporary system UI reveal is for system controls, not reading position. The page count is small, static, and adds no extra refreshes.
