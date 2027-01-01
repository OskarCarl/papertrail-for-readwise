# MVP Progress

Track implementation progress against [ADR-0001](adr/0001-mvp-scope.md) and the ADRs that refine it. Last reviewed **2027-01-01** against `main` at `61ebe47`.

**Status meanings:**

- [x] **Done** — implemented and usable in the relevant build variant.
- [~] **Partial** — some infrastructure or UI exists, but the feature is not complete end to end.
- [ ] **Not implemented** — no user-facing implementation yet.

Commit hashes are evidence, not proof by themselves. Current source was also checked so that sample-data UI, tests, and stubs are not mistaken for completed release features. ADR-0001 says the **P0 features are sufficient for the initial release**; P1 and P2 are follow-ups, not release blockers.

## P0 — Must have for the MVP

### 1. OAuth login

- [x] **Browser-based OAuth 2.0 + PKCE login**, dynamic client registration, secure token storage, and token refresh (ADR-0003, ADR-0029, ADR-0030).
- [x] **Verified account identity and session isolation**, including same-account cache preservation and different-account wiping (ADR-0033).

Evidence: `407bef3` (OAuth flow), `39df1da` (verified identity), `a019f0c` (Account page), `5dfbce8` (wipe lifecycle tests).

### 2. Browse articles

- [~] **List articles by Inbox, Later, Archive, and Feed with title, author, and reading time** (ADR-0001, ADR-0002, ADR-0009).
  - [x] Adaptive Main View, location selection, article metadata rows, and Feed unread filtering.
  - [x] Local Room metadata queries with Paging 3 and deterministic ordering (ADR-0032).
  - [ ] Reader REST API v3 list synchronization, cursor pagination, and release repository wiring (ADR-0002, ADR-0010, ADR-0032).

Evidence: `50bc5bd` (Main View), `444fe2d` (cache and paging), `9f516fe` (unread filtering and progress display). `ArticleRepository.kt` currently states that Reader API synchronization is not wired; the debug build uses sample articles.

### 3. Read articles

- [~] **Open an article and display its full content in a clean, e-ink-optimized Reader View** (ADR-0001, ADR-0009, ADR-0012, ADR-0024, ADR-0045, ADR-0047, ADR-0048).
  - [x] Add basic Reader View navigation and connect Main View article clicks.
  - [~] Implement the Ksoup allowlist sanitizer and native Compose block renderer; do not use a WebView for curated articles. The text-only parser/renderer supports headings, paragraphs, inline styles, quotes, code, lists, structural container separation, readable legacy form text, and validated clickable HTTPS links that open externally; images, the Open/Save dialog, internal WebView, and full block coverage remain.
  - [x] Add the metadata-built title/author header with right-aligned reading time and the stable page frame: system-bar-sized text-free bands and ignoring-visibility insets keep text and floating chrome from moving when system UI toggles (ADR-0047).
  - [~] Implement page-based navigation, line/image-aware page breaks, configurable overlap, large page-turn zones, and physical button support. Line/heading-aware text pagination, heading keep-with-next, leading-blank-line pruning, an overlap engine fixed to the ADR-0048 default of off, ADR-0041 paging regions and layouts, text re-wrapping around permanent paging buttons, ADR-0046 disabled-button grayscale, a page-count pill, physical keys, and image-aware page breaks (images never split across pages, ADR-0012/0024) exist; user-configurable overlap, continuation indicators, and mid-paragraph last-line justification remain.
  - [ ] Preserve reading position with block/offset anchors, including repagination around an existing anchor.
  - [~] Add baseline secure image loading, aspect-ratio-aware placeholders, and tap-to-retry (ADR-0021, ADR-0023, ADR-0024). HTTPS-only `<img>` parsing with width/height aspect-ratio extraction, e-ink-optimized placeholders (black border, centered icon, alt-text caption), image-aware pagination, Coil-based image loading from validated local cache, ADR-0023 download validation (MIME header + magic bytes must match allowlist, 10 MB size cap (Content-Length pre-check plus streaming byte budget), 4096×4096 dimension cap (bounds-only decode; SVG declared dimensions checked during validation), HTTPS-only, max 5 redirects, 15s/30s timeouts, non-public host blocking (loopback/private/link-local/IPv6 ULA) on every hop), SVG sanitization (strip script/style/on*/foreignObject/external hrefs and external url() refs in any case or mix, CDATA re-emitted as escaped text, DTD-bearing documents rejected), file-backed image cache (`noBackupFilesDir/images/<sha256(url)>.<ext>` + Room `image_cache` table, Coil disk cache disabled) with 50 MB LRU eviction (starting value, tunable; ADR-0021 intends a user setting), tap-to-retry with offline connectivity check that evicts corrupt cached files before re-downloading, repagination on image load with real dimensions, placeholder minimum height (112dp) enforced at both measurement and render, and image display sizing caps (images must fit on a single page; upscaling limited to 1.5× intrinsic width; unknown-size placeholders constrained to 10% of page height with a 112dp content minimum; loaded images render borderless, ADR-0049) are implemented. The image cache is wiped on logout/account switch (ADR-0025). Background pre-fetch pipeline, ad/tracker filter integration, and anchor-based reading position preservation across repagination remain.
  - [~] Hide system UI while reading and support the specified persistent reveal and predictable Back behavior (ADR-0009, ADR-0041, ADR-0047). Immersive mode, a center toggle with no timeout, Back actions on loading/error and revealed Reader UI, stable control placement, and Reader UI dismissal on every page-turn interaction exist; hardware Back behavior remains.

Evidence: `1d608aa` (Reader settings and font assets), `04a850b` (native Reader View), `28338a1` (scrambled real-world HTML fixtures), `57a0e56` (header, page frame, links, and pagination refinements), `eaa2e8f` (ADR-0047/ADR-0048 acceptance), `fadae33` (image placeholders and image-aware page breaks), `9bf57cc` (ADR-0049 acceptance), and `61ebe47` (Reader View image loading: validated downloads, file-backed cache, SVG sanitization, sizing caps). Focused unit tests cover parser structure and HTTPS links, image parsing (HTTPS-only, aspect ratio, alt text), heading pagination, image-aware page breaks (no split, no overlap, no blank-line pruning), overlap and button-aware wrapping, measured/rendered text consistency, retry cancellation, center toggling, page-turn settings and UI dismissal, loading/error Back actions, ADR-0023 MIME/magic-byte validation, and SVG sanitization. Device verification of review passes 1-4 done by the maintainer on a debug build; image loading confirmed correct after the pass-3/4 fixes. The debug build reads deterministic and scrambled real-world sample HTML; the release HTML provider still returns `null`. It also seeds bundled PNG fixtures into the image cache (`SampleImageFixtures`, generated by `scripts/generate_image_fixtures.py`) so the `sample-inbox-images` article demonstrates cache-backed image loading, placeholders, and load-time repagination with no network requests. Background image pre-fetch, the in-app link dialog/WebView, reading-progress sync, and production Reader API synchronization are not implemented.

### 4. Offline reading

- [~] **Make downloaded articles available without network** (ADR-0001, ADR-0010, ADR-0032).
  - [x] Room metadata plus file-backed HTML storage, atomic content writes, startup reconciliation, local paging, and account-data wiping.
  - [x] Persistent master/per-location HTML prefetch policy controls (ADR-0022, ADR-0036).
  - [ ] Connect real Readwise HTML responses to the cache; the release HTML provider currently returns `null`.
  - [ ] Implement on-demand HTML fetching when an uncached article is opened.
  - [ ] Implement background, newest-first, batched prefetch (`withHtmlContent=true`, `limit=100`) that honors the saved policy and location priority (ADR-0010, ADR-0011, ADR-0022, ADR-0036).
  - [ ] Add rate-limit budgeting, `Retry-After`/backoff, persistent retry state, sync progress, and offline availability indicators (ADR-0011, ADR-0018).
  - [~] Add storage limits and priority/LRU eviction for article content and images (ADR-0010, ADR-0021). Images now have a 50 MB LRU byte budget enforced on every cache write; article-content eviction and a user-facing cache-size setting remain.

Evidence: `444fe2d` (offline cache and paging), `fdf0222` (cache tests), `a51e65f` and `2802a7e` (prefetch preferences and Settings UI). ADR-0036 explicitly describes these preferences as input to a future background sync consumer.

### 5. Manual refresh

- [~] **Provide an explicit refresh action that syncs the latest articles** (ADR-0001, ADR-0009, ADR-0010, ADR-0034).
  - [x] Refresh action in the Main View overflow menu, busy/error state, and e-ink success/failure toasts.
  - [ ] Connect refresh to Reader API metadata synchronization and trigger the enabled prefetch work.
  - [ ] Add automatic foreground metadata sync when the last sync is more than 15 minutes old (ADR-0010, ADR-0011).

Evidence: `50bc5bd`, `444fe2d`, and `7ce08d0`. At present, release refresh reconciles local cache state rather than fetching latest articles; debug refresh uses the sample repository.

## P1 — Should have after P0

- [ ] **Move articles** between Inbox, Later, and Archive from the Reader View, with API updates and e-ink-appropriate confirmation (ADR-0001, ADR-0009, ADR-0012).
- [~] **Track and sync reading progress** (ADR-0001, ADR-0010, ADR-0024).
  - [x] Display article reading-progress indicators and use progress for the Feed viewed/unread filter.
  - [ ] Capture Reader View anchor positions locally and synchronize progress bidirectionally.

  Evidence: `9f516fe` implements list display/filtering only.
- [~] **Adjustable typography**: serif body text, font size, line spacing, margins, alignment, and independent Reader/WebView page-turn overlap settings (ADR-0001, ADR-0012, ADR-0015). The shared settings model/defaults, field-by-field persistence validation, seven offline OFL font families, and shared native text styling are implemented. The Settings and quick-settings UIs, deterministic sample preview, and page-turn overlap controls are not implemented; the current Settings page still contains Feed and prefetch controls only. Evidence: `1d608aa`, `04a850b`, and `57a0e56`.
- [~] **Save and open links** from the Reader View (ADR-0001, ADR-0014, ADR-0047).
  - [x] Render valid HTTPS links as underlined black, clickable text and open them in an external app; invalid, non-HTTPS, malformed, and unhandled links do not crash the Reader. Evidence: `57a0e56`.
  - [ ] Add the Open/Save dialog and Readwise save API integration.
  - [ ] Add the internal WebView with its e-ink, ad-blocking, offline, and navigation behavior (ADR-0015, ADR-0016, ADR-0019).
  - [ ] Add the persistent offline save queue and connectivity/login/foreground draining (ADR-0020).

## P2 — Could have after P1

- [ ] **Highlights** — view and create highlights (ADR-0001).
- [ ] **Search** — search across downloaded articles (ADR-0001).
- [ ] **Tags** — filter by tags and add/remove tags from Main View and Reader View dialogs, including autocomplete and API updates (ADR-0001, ADR-0017).

## Cross-cutting progress

- [x] **Native Android foundation**: Kotlin/Compose, repository-root Gradle build, SDK 35 target, Ktor, and Navigation 3 (ADR-0004, ADR-0027, ADR-0028, ADR-0030). Evidence: `84d6fa2`, `0c7c6e1`, `defc252`, `407bef3`.
- [x] **No Google Play Services, analytics, or automatic crash reporting dependencies** (ADR-0005, ADR-0006). Preserve these constraints as features are added.
- [x] **Adaptive e-ink Main/Settings UI and shared controls**: high contrast, large touch targets, pressed feedback, overflow menus, switches, expansion panels, segmented buttons, and toast styling (ADR-0012, ADR-0031, ADR-0034, ADR-0035, ADR-0037, ADR-0038). Evidence: `50bc5bd`, `7ce08d0`, `1eca08d`, `2802a7e`, `e6ff353`, `51bfcd4`.
- [~] **Account destination and account-scoped cache lifecycle** (ADR-0025, ADR-0033). The Account page, verified identity, local logout/account-switch wiping, and settings retention are implemented; best-effort server-side token revocation remains a TODO. Evidence: `39df1da`, `a019f0c`, `5dfbce8`. Account statistics remain intentionally marked “Not available yet” until their data sources exist.
- [x] **Debug-only local sample login and sample article fixtures** (proposed ADR-0039). Evidence: `8eca712`, `f2f3801`, and `28338a1` (scrambled real-world HTML fixtures and anonymization script). This is development support, not a release MVP requirement.
- [ ] **Connectivity detection and status notifications**: shared network state, persistent online/offline indicator, debounced/flaky-connection notifications, and Reader View deferral (ADR-0018). Only the shared toast presentation is currently implemented.
- [x] **About and license notices**: Settings About page with offline app/developer/repository information and generated third-party notices, with manual font/asset overrides (ADR-0009, ADR-0042, ADR-0043). Evidence: `822f593`.
- [x] **App versioning**: root `version.properties`, derived Android version codes, commit-suffixed debug version names with a source-archive fallback, and documented release tagging (ADR-0044). Evidence: `070b9cc`, `af3db6f`.
- [ ] **Remaining Settings destination content**: The user-initiated Report action that previews anonymized debug information before opening the user's email client (ADR-0006, ADR-0009).
- [ ] **Optional reader-only image processing**: off by default, with live previews, contrast/brightness/sharpening/dithering controls, +/- buttons, reset, and persistence (ADR-0013). This is not a P0 release blocker.
- [~] **Optional secure image prefetch**: default off, WiFi-only by default, scoped to cached HTML in enabled categories, with validated downloads and shared ad/tracker filtering (ADR-0016, ADR-0021, ADR-0022, ADR-0023). On-demand image loading with full ADR-0023 validation, file-backed caching, SVG sanitization, and tap-to-retry is implemented; the background pre-fetch pipeline (WorkManager, filter lists, LRU eviction) remains.

## MVP verification

Before calling the P0 release complete, verify the finished features on a physical API-35 Boox and representative older supported devices (ADR-0008, ADR-0027):

- [ ] Large-library paging without loading HTML into list rows (ADR-0032).
- [ ] Airplane-mode reading of downloaded articles and online on-demand fetching of uncached articles (ADR-0010).
- [ ] Process death/restoration and reading-position preservation (ADR-0024, ADR-0032).
- [ ] Simulated `429` responses, retry/backoff, and persistent re-queueing (ADR-0011).
- [ ] Same-account re-login cache preservation and different-account data wiping (ADR-0025, ADR-0033).
- [ ] Small, medium, and large screen layouts with large-font and keyboard/D-pad accessibility checks (ADR-0012).

## Explicitly out of MVP scope

Per ADR-0001: daily review/spaced repetition, PDF/EPUB rendering, social features, AI features, and writing/notes editing.
