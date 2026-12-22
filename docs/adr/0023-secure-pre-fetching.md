# ADR-0023: Secure Pre-fetching of Untrusted Web Content

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0007 (Maintenance Philosophy), ADR-0008 (Minimum SDK), ADR-0010 (Offline-First Local Caching), ADR-0016 (Ad and Tracker Blocking), ADR-0021 (Reader View Image Loading), ADR-0022 (Per-Category Pre-fetch Switches)

## Context

The pre-fetch pipeline (ADR-0021, ADR-0022) downloads resources from **arbitrary external hosts** found in article HTML. Readwise feeds can contain **emails from external entities** (category `email` in the Reader API), so attackers can craft newsletters/articles with malicious resource URLs. Everything the pre-fetcher downloads must be treated as **untrusted input**.

Risks if pre-fetching is done naively:

- **Active content smuggling** — fetching HTML/JS or other non-image resources instead of just images
- **MIME confusion** — malicious files served with an image `Content-Type` header (or no header), persisted on device and later fed into the reader view
- **Decompression bombs** — small files that expand to enormous dimensions, exhausting memory or storage
- **Cleartext interception** — `http://` image URLs can be tampered with in transit
- **Redirect abuse** — image URLs redirecting to malicious endpoints

**Scope:** This ADR governs the **reader view** pre-fetch pipeline only. The WebView (ADR-0014/0015) loads content live through the system WebView with its built-in protections plus ad blocking (ADR-0016); no additional measures are needed there. Everything in the reader view runs as native Kotlin/Compose code (ADR-0004) — no WebView is involved.

## Decision

### Key Parameters

| Parameter | Value | Notes |
|---|---|---|
| Pre-fetchable resource types | `<img>` resources only | No scripts, stylesheets, iframes, fonts, or other subresources |
| URL schemes | `https://` only | `http://` and other schemes are skipped (treated as failed loads) |
| Allowed MIME types | `image/png`, `image/jpeg`, `image/gif`, `image/webp`, `image/svg+xml` | Raster formats plus SVG under the safeguards in §2; other active/scriptable formats rejected |
| SVG renderer | AndroidSVG ≥ 1.3 (via Coil `coil-svg`) | Apache-2.0 FOSS; no JS engine; XXE fixed in 1.3 (CVE-2017-1000498) |
| SVG sanitization | Kotlin + platform `XmlPullParser` (DTDs disabled); strip `<script>`, `on*` attributes, `<foreignObject>`, external `href`/`xlink:href` | Defense in depth before rendering; only same-document `url(#…)` fragments allowed |
| MIME verification | `Content-Type` header **and** magic bytes must both match the allowlist | Mismatch → reject, never cache |
| Max download size | 10 MB per image | Abort beyond; starting value, tunable |
| Max image dimensions | 4096 × 4096 px | Checked via bounds-only decode **before** full decode; starting value, tunable |
| Max redirects | 5 | Every hop re-checked (filter lists + HTTPS-only); final response must pass MIME verification |
| Connect / read timeout | 15 s / 30 s | Worker aborts beyond; starting values, tunable |

### 1. Only Images Are Pre-fetched

- The pre-fetcher downloads **only** resources referenced by `<img>` tags in cached `html_content` (ADR-0021). It never fetches scripts, stylesheets, iframes, fonts, or other subresources.
- Article HTML itself is only ever obtained via the Readwise API (ADR-0010) — the pre-fetcher never crawls `source_url` or other links in the background.

### 2. MIME Allowlist and Verification

- Only the allowlisted formats above are accepted. **SVG (`image/svg+xml`) is allowed with the safeguards below**; other active/scriptable formats remain rejected.
- A download is accepted only if **both** the `Content-Type` response header **and** the file's magic bytes match an allowlisted type. The header alone is never trusted — external hosts are untrusted and can lie or be misconfigured.
- Rejected downloads are not cached and are treated as failed loads: the existing placeholder + tap-to-retry flow (ADR-0021) applies. **Tap-to-retry applies the same validation** — retrying never bypasses these rules.

### SVG Safeguards

SVG is active XML markup, so it gets additional defenses beyond the raster pipeline:

- **Renderer:** AndroidSVG ≥ 1.3 (Apache-2.0) via Coil's `coil-svg` decoder. AndroidSVG has **no JavaScript engine** — `<script>` elements are never executed. The XXE vulnerability CVE-2017-1000498 was fixed in 1.3 (external entities and DTD loading disabled); parser hardening must be **verified with tests**, not assumed from defaults. There is no mature pure-Kotlin SVG renderer for Android: Coil provides the Kotlin-first API while AndroidSVG (Java) does the parsing/rendering underneath.
- **Sanitization pass before rendering** (defense in depth), implemented in **Kotlin against the platform `XmlPullParser`** — no additional dependency: strip `<script>`, all `on*` event attributes, `<foreignObject>`, and external `href`/`xlink:href` references (only same-document `url(#…)` fragments allowed). DTDs are disabled at the parser level (`FEATURE_PROCESS_DOCDECL = false` / `disallow-doctype-decl`, per Android's official XXE guidance), so DTD-bearing documents are rejected outright.
- **No network during decode:** SVGs must not fetch external resources (images, stylesheets, fonts) while being parsed or rendered.
- The existing size cap bounds SVG complexity; dimension caps apply at render time.

### 3. Size and Dimension Limits

- Downloads abort beyond the max size; images are dimension-checked with a bounds-only decode before full decoding to prevent decompression bombs.
- Decoding uses standard platform or existing FOSS decoder libraries (ADR-0007) — never a WebView.

### 4. Redirects, Filtering, and Timeouts

- Redirects are capped; every redirect target is re-checked against the adblock filter lists (ADR-0016/0019) and the HTTPS-only rule. The final response must pass MIME verification.
- Connect/read timeouts ensure pre-fetch workers cannot hang indefinitely on hostile or broken hosts.

## Consequences

**Positive:**

- **No active content** — only validated raster images ever reach local storage or the reader view
- **No MIME confusion** — header + magic-byte verification stops disguised malicious files
- **Resource exhaustion prevented** — size/dimension caps and timeouts bound what hostile hosts can cost the device
- **Graceful degradation** — rejected images use the existing placeholder flow (ADR-0021); reading never breaks

**Negative:**

- **Some legitimate images won't load** — HTTP-only hosts, very large images, and non-allowlisted formats (AVIF, TIFF) fail validation and show placeholders
- **Residual SVG risk** — no renderer makes untrusted SVG risk-free; mitigated by the no-JS renderer, sanitization, and network isolation, but SVG remains the highest-risk allowed format
- **Retry cannot rescue rejected images** — tap-to-retry applies the same rules, so policy-rejected images stay placeholders unless the rules change
- **Validation overhead** — magic-byte checks and bounds-only decodes add modest processing per image

## Alternatives Considered

### Trust the Content-Type header alone

Rejected — external hosts are untrusted; headers can lie or be misconfigured. Magic-byte verification is required.

### Render SVGs in a WebView instead of a native renderer

Rejected — WebView rendering of untrusted SVG reintroduces script/DOM risks and conflicts with the native reader view (ADR-0012). AndroidSVG renders natively with no JS engine.

### Use resvg (coil-resvg) instead of AndroidSVG

Deferred — accurate and browser-free, but adds Rust FFI and a less-established dependency (ADR-0007). AndroidSVG via Coil is the mainstream FOSS choice; revisit if rendering quality ever requires it.

### Use a Kotlin-first renderer (KSVG, Vekt)

Deferred — KSVG (Kotlin core + native SIMD kernels) is only at v1.0.0-beta and supports declarative animations that would need disabling for e-ink (ADR-0012); Vekt is pure Kotlin but path-only, not full SVG. Both fail ADR-0007's maintenance constraints today; revisit KSVG when it matures.

### Allow HTTP as a fallback for images

Rejected — cleartext allows interception and tampering; HTTPS-only keeps the pipeline trustworthy.

### Scan downloads with an antivirus engine

Rejected — adds heavy/proprietary dependencies (ADR-0005) and maintenance burden (ADR-0007). Prevention via allowlist + validation is simpler and sufficient for the image-only pipeline.
