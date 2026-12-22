# ADR-0014: Save and Open Articles from Reader Links

- **Status:** accepted
- **Date:** 2026-12-22
- **Supersedes:** N/A
- **Related:** ADR-0001 (MVP Scope, P1), ADR-0002 (REST API), ADR-0015 (WebView E-ink Optimizations)

## Context

While reading an article, users encounter links to other articles they want to read later or save to their Readwise account. Currently there's no way to act on these links within the app — tapping them would either do nothing or open an external browser, breaking the reading flow.

Additionally, some articles in the user's Readwise library may have incomplete content (paywalled, partially scraped). Users who have legitimate access to the original source (paid subscription, free registration) should be able to access the full content.

## Decision

When a user taps a link within the article reader, show a dialog with two actions:

### Dialog: "Open or Save?"

```
┌─────────────────────────────────┐
│  example.com/article-title      │
│                                 │
│  [ Save to Readwise ]           │
│  [ Open in Reader ]             │
│                                 │
│  [ Cancel ]                     │
└─────────────────────────────────┘
```

### Action 1: Save to Readwise

Sends the URL to the Readwise API to save it to the user's account:

```
POST https://readwise.io/api/v3/save/
Authorization: Bearer <token>
Content-Type: application/json

{
  "url": "https://example.com/article-title"
}
```

- **Readwise handles all content extraction server-side** — we send only the URL; Readwise scrapes, parses, and stores the article
- The article appears in the user's inbox (`location: "new"`) and in the app on next sync
- User gets a brief confirmation ("Saved to Readwise Inbox")
- Rate limit: 50 req/min for CREATE endpoint — well within budget for occasional saves
- **Zero maintenance** — no extraction logic on our side; if Readwise's scraper improves, we benefit automatically

### Action 2: Open in Reader (Internal WebView)

Opens the URL in an **internal WebView** within the app. This serves two purposes:

1. **Paywalled content access** — if the user has a legitimate subscription or account on the original site, they can log in through the WebView. Once authenticated, the full content is accessible.

2. **Body extraction for local caching** — after the user has accessed the page (and potentially logged in), the app can extract just the `<body>` element's HTML via `document.body.innerHTML` and cache it locally for offline reading. This is a single JavaScript call — **no Readability, no site-specific parsers, no content cleaning**. The raw body HTML is stored as-is and rendered by our e-ink-optimized reader view.

**WebView details** (session management, e-ink optimizations, JavaScript injection, cookie handling) are specified in [ADR-0015](0015-webview-eink-optimizations.md).

### User Flow

```
Reading article → taps link → dialog appears
                                    │
                    ┌───────────────┼───────────────┐
                    ▼               ▼               ▼
              [Save to RW]    [Open in Reader]   [Cancel]
                    │               │
                    ▼               ▼
             POST /save/      Internal WebView
             (Readwise        → login if needed
              extracts)       → grab document.body.innerHTML
                             → cache locally
```

## Consequences

**Positive:**

- **Seamless reading flow** — save interesting links without leaving the reader
- **Paywalled content access** — users with legitimate subscriptions can read full content within the app
- **Grows the Readwise library** — saving links directly feeds the user's Readwise inbox
- **Offline-friendly** — saved articles sync on next connection; opened articles can be cached
- **Zero extraction maintenance** — Readwise handles server-side extraction for saves; WebView body capture is a single `document.body.innerHTML` call. No site-specific parsers, no Readability integration, no extraction treadmill.

**Negative:**

- **WebView complexity** — internal WebView requires careful session management and security considerations (e-ink optimizations in ADR-0015)
- **Potential ToS concerns** — caching paywalled content, even for users with legitimate access, may be a gray area. The user must authenticate themselves; we don't bypass paywalls.
- **Raw body HTML may include clutter** — `document.body.innerHTML` captures everything on the page (nav, footer, ads). Our e-ink reader view (ADR-0012) handles rendering, but the cached HTML is not pre-cleaned.
- **Storage** — cached body HTML from WebView increases local storage usage
- **Rate limit impact** — save operations count against the CREATE limit (50/min), though this is rarely a concern for individual user actions

## Alternatives Considered

### Open links in external browser only

Rejected — breaks the reading flow, no way to save to Readwise, no paywalled content extraction.

### Save without dialog (one-tap save)

Rejected — users may want to either save OR open, not always one or the other. The dialog makes the choice explicit.

### Long-press context menu instead of tap dialog

Rejected — tap dialog is more discoverable. Long-press can be added as a power-user shortcut later.
