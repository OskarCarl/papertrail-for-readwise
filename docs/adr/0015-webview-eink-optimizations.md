# ADR-0015: WebView E-ink Optimizations

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0014 (Save and Open Articles), ADR-0012 (E-ink Optimized Reading), ADR-0009 (View Definitions and System UI), ADR-0016 (Ad Blocking)

## Context

ADR-0014 introduced an internal WebView for opening links from the reader, primarily to access paywalled content where the user has legitimate access. A standard WebView experience is poor on e-ink: sites are designed for fast, colorful LCD screens with animations, fixed headers, dark backgrounds, and continuous scrolling.

We need e-ink-specific optimizations for the WebView that make web content readable on slow-refresh, ghosting-prone displays.

**Reference implementation:** [InkPage](https://github.com/wyh0626/inkpage) — a MIT-licensed browser extension that transforms web pages for e-ink reading. It provides proven CSS/JS techniques we can adapt for injection into our Android WebView.

## Decision

The internal WebView includes three e-ink-specific UI elements and an injectable e-ink rendering preset:

### UI Elements

```
┌─────────────────────────────────────┐
│  ← Back                    ⋮ Menu   │  ← Minimal top bar
├─────────────────────────────────────┤
│                                     │
│                                     │
│         WebView Content             │
│                                     │
│                                     │
│  ┌──┐                    ┌──┐       │
│  │▲ │                    │💾│       │  ← Save FAB (always visible)
│  └──┘                    └──┘       │
│  ┌──┐                               │
│  │▼ │                               │
│  └──┘                               │
├─────────────────────────────────────┤
│  Page 3/12                          │  ← Page indicator
└─────────────────────────────────────┘

▲▼ = Scroll buttons (page up/down)
💾 = Save FAB (save current page to Readwise) — only always-visible action
⋮  = Overflow menu contains: E-ink preset toggle, Ad blocker toggle (ADR-0016)
```

### 1. Scroll Buttons

- **Page up / page down buttons** overlaid on the WebView (left edge, vertically centered)
- Large touch targets (minimum 48dp) for easy tapping
- Trigger JavaScript scroll by exactly one viewport height
- Alternative: map to Boox hardware page-turn buttons when available
- Hidden during active text input (keyboard visible)

#### Overscroll for FAB Clearance

The scroll buttons can **overscroll past the normal page boundary** by a fixed amount (e.g., 120dp — roughly the height of the FAB area). This serves two purposes:

1. **FAB obstruction relief** — when the Save FAB or scroll buttons cover site content (buttons, links, text), the user can scroll down past the end of the page, creating blank space that moves the obscured content out from under the FABs.
2. **End-of-page feedback** — overscroll provides tactile confirmation that the user has reached the bottom, since e-ink lacks the visual bounce effect of LCD screens.

Implementation: inject JavaScript that allows `window.scrollTo()` to exceed the normal maximum scroll position by the overscroll amount. The overscroll region renders as blank white space. No additional buttons or gestures are needed — the existing ▲▼ buttons handle this naturally.

**Gradient step option:** Instead of (or in addition to) full viewport-height scrolls, a short tap on the scroll buttons could scroll by a smaller increment (e.g., 200dp) for fine-grained positioning. This is optional and can be added if users find full-page jumps too coarse for navigating past FABs.

#### Page Turn Overlap (Configurable)

When turning to the next page, the top of the new page can **overlap the bottom of the previous page** by a user-configurable amount. This provides context continuity — the user sees the last few lines from the previous page at the top of the new page, so they don't lose their reading position during the page turn.

- **Setting:** Configurable in app settings, **separate from the reader view overlap setting** (ADR-0012) — options include off, 1 line, 2-3 lines (default), 4-5 lines. Users may want overlap in the WebView for specific sites but not in the reader view, or vice versa.
- **Default:** 2-3 lines of text (approximately 60-80dp depending on font size)
- **Applies to:** Both scroll button page turns and hardware button page turns
- **Implementation:** Scroll by `viewportHeight - overlapAmount` instead of `viewportHeight`
- **Visual indicator:** The overlapped lines could be slightly dimmed or separated by a subtle divider to distinguish them from new content (optional, test on hardware)
- **First page:** No overlap (nothing to overlap from)
- **Last page:** Normal overscroll behavior applies (see above)

This mirrors standard e-reader behavior (Kindle, Kobo, etc.) and is especially important on e-ink where page turns are discrete and context loss is jarring. Making it configurable — and separate from the reader view setting — accommodates different preferences for curated reader content vs. arbitrary web pages.

### 2. Save FAB

- **Floating action button** (bottom-right) to save the current page to Readwise
- Extracts the canonical URL from the WebView
- Calls `POST /api/v3/save/` with the URL
- Shows confirmation toast ("Saved to Readwise Inbox")
- Disabled during page load
- **Only always-visible action button** — all other toggles are in the overflow menu

### 3. E-ink Preset Toggle (Overflow Menu)

- Located in the **overflow menu** (three-dot icon, top-right), not as a FAB
- **On by default** — most pages benefit from the transformation
- **Must be toggleable** — some sites break under the preset, especially login forms, interactive widgets, and JS-heavy apps
- State persists per-domain (remember user's choice for each site)
- Visual indicator in menu: checkmark when on, no checkmark when off
- Infrequent adjustment — users don't need instant access during browsing

### E-ink Preset: What It Does

Based on techniques from [InkPage](https://github.com/wyh0626/inkpage) (MIT licensed), the preset injects CSS and JavaScript into the WebView:

#### CSS Injections

| Transformation | Purpose |
|---|---|
| `* { background: white !important; color: black !important; }` | Force black-on-white, override dark themes |
| `position: fixed/sticky → static` | Stop headers, cookie bars, sidebars from following scroll |
| `animation: none !important; transition: none !important;` | Eliminate animations that cause ghosting |
| `box-shadow: none !important;` | Remove shadows (render poorly on e-ink) |
| `border-radius: 0 !important;` | Flatten rounded corners (unnecessary on e-ink) |
| `filter: none !important;` | Remove CSS filters |
| `image-rendering: auto;` | Optimize image rendering |

#### JavaScript Injections

| Transformation | Purpose |
|---|---|
| Pause `requestAnimationFrame` loops | Stop JS animations |
| Pause muted autoplay videos | Prevent battery drain and ghosting |
| Freeze GIFs until clicked | Static first frame only |
| Scroll snap to viewport height | Page-based navigation instead of smooth scroll |
| Detect and expand lazy-loaded content | Ensure all content is visible before page turn |

#### What the Preset Does NOT Do

- **Does not use Readability** — the WebView shows the full page as-is (with CSS overrides), not an extracted article view. Readability-style extraction is for the main reader, not the WebView.
- **Does not modify forms** — login forms, search boxes, and interactive elements retain their structure (though colors are overridden)
- **Does not block JavaScript** — sites that require JS continue to function

### Toggle Behavior

```
User opens WebView → preset applied by default (if not previously disabled for this domain)
       │
       ├── Site renders correctly → user continues browsing
       │
       └── Site is broken (login form, interactive widget)
              │
              ▼
       User opens ⋮ menu → taps preset toggle → preset disabled for this domain
              │
              ▼
       Page reloads without preset → site works normally
              │
              ▼
       Choice remembered: this domain always loads without preset
```

### Per-Domain Memory

- Store preset preference per-domain in DataStore
- Default: preset ON for all domains
- User can toggle per-domain; choice persists across sessions
- Settings screen shows list of domains with overridden preferences, allows reset

### Maintenance Expectations

**The per-domain toggle is the pressure valve, not maintainer updates.**

- The preset aims for **~80% of sites working well**, not 100%. The long tail of broken sites is accepted.
- When a site breaks, the user toggles the preset off for that domain. **We do not chase individual site fixes.**
- Injection scripts are adapted from [InkPage](https://github.com/wyh0626/inkpage), which is community-maintained. We track their improvements rather than maintaining our own fork.
- No site-specific CSS selectors or JS patches are added for individual domains. Generic overrides only.
- If the preset's effectiveness degrades significantly over time (e.g., below 50% of sites), the scripts may be updated — but this is expected to be infrequent (yearly, not monthly).

## Consequences

**Positive:**

- **Readable web content on e-ink** — most pages become black-on-white, static, page-navigable
- **Proven techniques** — based on InkPage's MIT-licensed, real-world-tested approach
- **Graceful degradation** — toggleable per-domain for sites that break
- **Paywalled content access** — login forms work when preset is toggled off
- **Save from anywhere** — save FAB captures interesting pages directly to Readwise

**Negative:**

- **CSS injection is fragile** — `!important` overrides can break sites in unexpected ways; per-domain toggle is the mitigation, not maintainer fixes (see Maintenance Expectations above)
- **InkPage attribution** — must include MIT license attribution in the app (README, about screen, and source code comments)
- **Performance** — JS injection adds overhead to page load; minimal on modern devices but noticeable on low-end e-ink hardware
- **Testing complexity** — need to test across many site types (news, blogs, docs, login pages, web apps)

## Alternatives Considered

### Bundle InkPage as a WebView extension

Rejected — InkPage is a browser extension (Manifest V3), not designed for Android WebView injection. We adapt its techniques rather than bundling the extension directly.

### Use Readability extraction in WebView

Rejected for the WebView — the WebView is for interactive browsing (logging in, navigating). Readability extraction is for the main reader view. The WebView shows the full page with CSS overrides only.

### No preset, just high-contrast force dark

Rejected — Android's force-dark algorithm produces poor results on e-ink (inverted images, unreadable text). Explicit CSS overrides give more control.
