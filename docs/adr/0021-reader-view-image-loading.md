# ADR-0021: Reader View Image Pre-fetching and Placeholders

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0006 (No Analytics — Email Feedback Only), ADR-0010 (Offline-First Local Caching), ADR-0011 (Rate Limit Handling), ADR-0012 (E-ink Optimized Reading), ADR-0013 (Image Processing Settings), ADR-0016 (Ad and Tracker Blocking), ADR-0018 (Connectivity Detection and Status Notifications), ADR-0019 (WebView Offline Info Box), ADR-0022 (Per-Category Pre-fetch Switches), ADR-0023 (Secure Pre-fetching)

*Split from the original combined draft "ADR-0018: Offline Detection and Handling" — this ADR covers only reader view image loading.*

## Context

The `html_content` field returned by the Readwise API contains `<img>` tags with **external URLs**. These images are not included when article HTML is cached for offline reading (ADR-0010). When offline, images fail to load, leaving broken image icons or empty spaces. Even when online, images can fail (404, timeout, hotlink protection). There is no pre-fetching strategy for images and no fallback behavior.

Image URLs in `html_content` point to arbitrary external hosts — they are not served by the Readwise API and are not subject to Readwise rate limits (ADR-0011).

Connectivity detection and notification behavior (offline state, toasts, deferral) are defined in ADR-0018. **Scope: reader view only** — the WebView uses standard image loading (see ADR-0019).

## Decision

### Key Parameters

| Parameter | Value | Scope | Notes |
|---|---|---|---|
| Pre-fetch toggle default | Off (opt-in) | Settings | User enables per-device |
| Pre-fetch scope | Articles with cached HTML in categories enabled for pre-fetch (ADR-0022) | Background pre-fetch | Follows content availability; no separate location list |
| Network constraint | WiFi only | Pre-fetch downloads | Default; user can override to allow metered connections |
| Concurrent downloads | 4 parallel | Pre-fetch engine | Politeness limit for external hosts; plus per-host delays |
| Placeholder touch target | 48 dp min | Tap-to-retry | Per ADR-0012 |
| Default placeholder aspect ratio | 16:9 | Placeholders | Used when HTML lacks width/height attributes |
| Storage | `filesDir/images` files + Room metadata | Bytes as files, not Room BLOBs; Coil disk cache disabled |
| Cache backup | Excluded from Android auto-backup | Privacy (ADR-0006); avoids multi-MB restores |

### Image Pre-fetching (Opt-In)

Add a **settings toggle** to enable background pre-fetching of images for articles in priority locations.

**Default: disabled.** Users opt in. Rationale: images consume significant storage and mobile data; users on metered connections or with limited storage should not have images downloaded without explicit consent.

When enabled:

| Setting | Behavior |
|---|---|
| **Pre-fetch images** | Toggle (default: off) |
| **Scope** | Articles whose HTML is cached and whose category has pre-fetch enabled (ADR-0022) — no separate location list |
| **Network constraint** | WiFi only by default; user can override to allow metered connections |
| **Storage management** | Images cached alongside article HTML; subject to same LRU eviction (ADR-0010) |

**How it works:**

1. After article HTML is pre-fetched (ADR-0010/0011; per-category switches in ADR-0022), parse the HTML with an existing FOSS HTML parser (e.g., jsoup — per ADR-0007, no custom parsing code) to extract all `<img src="...">` URLs.
2. **Check each URL against the adblock filter lists** (EasyList, EasyPrivacy — the same lists used by the WebView blocker in ADR-0016). URLs that match are **blocked**: they are not downloaded, and the corresponding `<img>` tag is removed from the cached HTML. This prevents tracking pixels and ad images from consuming storage and bandwidth, and keeps the reader view consistent with WebView blocking behavior.
3. Download each remaining image in the background via WorkManager, respecting network constraints.
4. Store images in app-private file storage, keyed by URL hash.
5. Rewrite the cached HTML (same parser library) to replace external URLs with local `file://` paths.
6. On LRU eviction of an article, evict its images too.

All downloads must comply with **ADR-0023** (image-only fetching, MIME allowlist + header/magic-byte verification, size and dimension limits, HTTPS-only, redirect caps). Downloads that fail validation are treated as failed loads — placeholder with tap-to-retry, which applies the same checks.

**Content dependency:** Image pre-fetch only runs for articles whose `html_content` is already cached — images follow content availability, never precede it. Which categories are pre-fetched is controlled by the per-category switches in ADR-0022; there is no separate image location list. On-demand HTML fetches (e.g., opening an archive article) also trigger image pre-fetch for that article when the master toggle is on.

**Filter list sharing:** The reader view uses the same filter lists and rule engine as the WebView ad blocker (ADR-0016) — an existing FOSS engine per ADR-0007, not a custom EasyList parser. List updates (bundled + periodic, ADR-0016) apply to both surfaces simultaneously. Reader-view filtering is **always on** when pre-fetching is enabled — there is no per-domain toggle in the reader view (articles come from arbitrary hosts; the user already chose to pre-fetch images, and blocked content is ads/trackers, not article content). If a legitimate content image is incorrectly blocked, the user can disable pre-fetching or report the false positive.

**Rate limits:** Image pre-fetching does not consume Readwise API rate limit (ADR-0011) — images are fetched from their original hosts. However, the pre-fetch engine should still be polite: limit concurrent downloads (e.g., 4 parallel), add delay between requests to the same host, and respect `Retry-After` if a host returns 429.

### Storage Layout

Image bytes live as **files in app-private internal storage**; metadata lives in **Room**. Coil decodes from these files and holds only a memory cache.

```
filesDir/
├── articles/          # cached HTML (ADR-0010)
└── images/
    ├── <sha256(url)>.png     # bytes; filename = SHA-256 of URL + validated MIME extension
    └── ...
Room: image_cache table
    url_hash (PK), url, file_path, mime_type, size_bytes, last_accessed, article_ids
```

- **Location:** `filesDir/images`, not `cacheDir` — offline-first (ADR-0010) means images must survive system storage pressure, and the OS can reclaim `cacheDir`. No external storage (SD-card ejection, scoped-storage complexity, privacy).
- **Why files, not Room BLOBs:** large binaries stream and decode directly from files; SQLite cursor windows and DB bloat make BLOBs painful; eviction is a file delete + row delete with no DB fragmentation; Coil decodes from `File`/`file://` directly, matching the HTML rewrite to local paths (step 5 above).
- **Naming:** SHA-256 of the URL plus an extension from the *validated* MIME type (ADR-0023), never from the URL. Dedupes identical images across articles; no path-traversal or illegal-character issues.
- **Eviction:** Room metadata drives LRU (`last_accessed`), the user's cache-size budget (`size_bytes`, ADR-0010 settings), and cascade deletion via `article_ids` when an article is evicted (step 6 above). Because the URL hash dedupes images across articles, cascade deletion removes an image only when its **last** referencing article is evicted (reference count over `article_ids`). A periodic WorkManager pass enforces limits and pauses pre-fetch when `StatFs` reports low storage.
- **Coil's role:** decoder + memory cache only. Coil's **disk cache is disabled** for these requests — two independent disk caches with separate eviction policies would fight each other. This store owns persistence; Coil owns pixels.
- **Backup/privacy:** `filesDir/images` (and the article cache) are excluded from Android auto-backup (`fullBackupContent` / `dataExtractionRules`) — avoids multi-MB restores and keeps reading habits out of cloud backups (ADR-0006).

### Placeholder Images with Tap-to-Retry

When an image cannot be displayed — whether because the device is **offline** (ADR-0018 connectivity state), the image **failed to load** (404, timeout, etc.), or the image **hasn't been pre-fetched** yet — a **placeholder** is shown instead. Images **blocked by the adblock filter lists are not given placeholders** — their `<img>` tags are removed from the cached HTML entirely (see pre-fetching above). Placeholders are only for content images that failed or are unavailable, not for blocked ads/trackers.

**Placeholder design (e-ink optimized per ADR-0012):**

- Solid black border rectangle with a centered image icon (e.g., a simple mountain/landscape glyph)
- Optional caption below: "Image unavailable — tap to retry" (only shown on first occurrence per article, not repeated for every image)
- Sized to match the original image's aspect ratio when known (from HTML width/height attributes), otherwise a sensible default (e.g., 16:9)
- Minimum touch target 48dp per ADR-0012 interaction guidelines

**Tap-to-retry behavior:**

| State | Tap action |
|---|---|
| Offline | Show brief toast: "No internet connection" — do not attempt download |
| Online, image not cached | Check URL against adblock filter lists first; if blocked, remove the placeholder and show toast "Blocked by ad blocker". Otherwise attempt to download the image now; show placeholder with progress indicator; replace with image on success, revert to placeholder on failure |
| Online, image previously failed | Re-attempt download; same flow as above (filter check applies) |

Tap-to-retry is a user-initiated action, so its toast responses appear immediately even in the reader view (the ADR-0018 notification deferral applies only to passive state-change notifications).

**No automatic retry loops.** The app does not repeatedly retry failed images in the background. The user explicitly triggers each retry by tapping the placeholder. This respects battery and data constraints and avoids annoying failing hosts.

## Consequences

**Positive:**

- **True offline reading** — when pre-fetch is enabled, articles are fully readable offline including images
- **Graceful degradation** — placeholders clearly communicate unavailability instead of showing broken image icons
- **User control** — opt-in pre-fetch respects storage and data constraints; explicit retry gives users agency
- **Consistent ad/tracker blocking** — reader view and WebView share the same filter lists (ADR-0016); tracking pixels and ad images are never pre-fetched, saving storage and bandwidth
- **E-ink friendly** — placeholders use high-contrast borders, large touch targets, and no animations per ADR-0012

**Negative:**

- **Storage usage** — pre-fetched images can consume significant storage (mitigated by LRU eviction and opt-in default)
- **HTML rewriting complexity** — parsing and rewriting `html_content` to use local file paths adds processing overhead
- **External host dependency** — images may be unavailable due to hotlink protection, host downtime, or URL rot
- **Aspect ratio guessing** — when HTML lacks width/height attributes, placeholder sizing requires guessing or a default
- **Filter false positives** — legitimate content images may occasionally match filter lists; mitigated by the ability to disable pre-fetching, but there is no per-domain override in the reader view
- **Shared filter engine dependency** — reader view image filtering depends on the ADR-0016 rule engine being available outside the WebView context; the engine must be usable as a standalone component
- **File/DB consistency** — image files and Room metadata can drift (e.g., crash mid-write); startup orphan cleanup is required

## Alternatives Considered

### Always pre-fetch images (opt-out instead of opt-in)

Rejected — images can consume hundreds of MB for a large inbox. Users on metered connections or devices with limited storage would be surprised by the data usage. Opt-in is the respectful default.

### Automatic background retry of failed images

Rejected — drains battery, annoys failing hosts, and provides no user value. Explicit tap-to-retry is simpler and more respectful of resources.

### Extend image placeholders to the WebView

Rejected — the WebView loads arbitrary, interactive web pages. Injecting placeholder behavior into arbitrary page content would be fragile and complex. The info box approach (ADR-0019) solves the offline communication problem without interfering with page content.

### Pre-fetch images for all locations regardless of switches

Rejected — image pre-fetch follows the per-category HTML pre-fetch switches (ADR-0022); archive is off by default and images are only pre-fetched where content is cached.
