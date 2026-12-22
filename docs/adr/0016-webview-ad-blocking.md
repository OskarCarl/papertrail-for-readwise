# ADR-0016: Ad and Tracker Blocking in WebView

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0015 (WebView E-ink Optimizations), ADR-0005 (No GMS), ADR-0006 (No Analytics)

## Context

The internal WebView (ADR-0014, ADR-0015) loads arbitrary web pages. Without ad blocking, these pages will:

- Load ads, trackers, and analytics scripts — wasting bandwidth, battery, and e-ink refreshes on content the user doesn't want
- Display cookie consent banners, pop-ups, and other clutter that renders poorly on e-ink
- Track the user's browsing across sites

uBlock Origin is the industry-standard blocker, but it's a browser extension — Android WebView doesn't support extensions. We need an alternative approach.

## Decision

Implement **network-level ad and tracker blocking** in the WebView using request interception and community-maintained filter lists. This provides a subset of uBlock Origin's functionality — sufficient for our use case.

### Approach: `shouldInterceptRequest()` + EasyList

```
WebView requests resource
       │
       ▼
┌──────────────────────┐
│ shouldInterceptRequest│  ← Our custom WebViewClient
│                      │
│ Check URL against:   │
│ • EasyList (ads)     │
│ • EasyPrivacy (track)│
│ • Custom rules       │
│                      │
│ Match? → Block       │
│ No match? → Allow    │
└──────────────────────┘
       │
       ├── Blocked → return empty response
       │              (resource never loads)
       │
       └── Allowed → proceed with normal load
```

### Filter Lists

| List | Purpose | Source |
|---|---|---|
| EasyList | Ad blocking | https://easylist.to/ |
| EasyPrivacy | Tracker blocking | https://easylist.to/ |
| EasyList Cookie | Cookie banner blocking | https://easylist.to/ |
| Custom rules | App-specific blocks | Bundled with app |

Filter lists are bundled with the app and periodically updated (e.g., weekly via a background task, or manual update in settings).

### What We Block

- **Ad domains and scripts** — doubleclick.net, googlesyndication.com, etc.
- **Tracking pixels and beacons** — analytics, fingerprinting scripts
- **Cookie consent management platforms** — OneTrust, Cookiebot, etc. (via EasyList Cookie)
- **Social media widgets** — Facebook Like buttons, Twitter widgets (optional, via Fanboy's list)

### What We Cannot Block (Limitations vs. uBlock Origin)

| uBlock Feature | WebView Equivalent | Status |
|---|---|---|
| Network-level blocking | `shouldInterceptRequest()` | Supported |
| Cosmetic filtering (hide DOM elements) | CSS injection (limited) | Partial — basic selectors only |
| Scriptlet injection | JS injection (limited) | Partial — basic scripts only |
| HTML filtering | Not available | Not supported |
| Per-site switch | Per-domain toggle (like e-ink preset) | Supported |
| Dynamic filter lists | Bundled + periodic update | Supported |
| Element picker | Not available | Not supported |

### Toggle Behavior

Like the e-ink preset (ADR-0015), ad blocking is:

- **On by default** — most sites work fine with blocking enabled
- **Toggleable per-domain** — some sites break with blockers (login flows, payment pages, sites that detect ad blockers)
- **Separate toggle from e-ink preset** — user can have e-ink preset on but ad blocking off, or vice versa

### UI

The ad blocker toggle lives in the WebView's **overflow menu** (three-dot icon, top-right), alongside the e-ink preset toggle (ADR-0015). It is **not** a FAB — ad blocking is an infrequent adjustment, not a constant action. Only the Save button remains as an always-visible FAB.

```
Overflow menu (⋮):
┌──────────────────────────┐
│ ☑ E-ink preset           │
│ ☑ Ad blocker             │
│ ──────────────────────── │
│ Settings                  │
└──────────────────────────┘
```

### Performance Considerations for E-ink

- **Faster page loads** — blocked resources never download, reducing data usage and render time
- **Fewer refreshes** — no ad animations, no auto-refreshing content
- **Battery savings** — less network activity, less JS execution
- **Filter matching overhead** — rule engine runs on every request; must be optimized (trie-based matching, compiled regex)

### Reference Implementation

[Stoutner Privacy Browser](https://www.stoutner.com/privacy-browser-android/) — open source, available on F-Droid. Uses the same `shouldInterceptRequest()` + EasyList approach. Their source code is a valuable reference for our implementation.

## Consequences

**Positive:**

- **Faster, cleaner pages** — no ads, no trackers, no cookie banners cluttering the e-ink display
- **Privacy protection** — no cross-site tracking from WebView browsing
- **Battery and bandwidth savings** — blocked content never downloads
- **Aligns with project values** — privacy-respecting, no GMS, F-Droid compatible
- **Proven approach** — Stoutner Privacy Browser demonstrates this works on Android

**Negative:**

- **Not full uBlock Origin** — no cosmetic filtering, no scriptlets, no element picker; some ads may slip through
- **Sites may break** — login flows, payment pages, and anti-adblock walls may not work; per-domain toggle mitigates
- **Filter list maintenance** — lists need periodic updates; stale lists miss new ads
- **Performance overhead** — rule matching on every request adds latency, especially on low-end e-ink hardware
- **Complexity** — filter engine, list management, and per-domain toggles add significant code
- **Potential ToS concern** — some sites' terms prohibit ad blocking; this is a gray area for a personal-use app

## Alternatives Considered

### Use a full browser (Firefox with uBlock) instead of WebView

Rejected — breaks the integrated reading flow. Users would leave the app to browse, losing the save-to-Readwise FAB and e-ink optimizations. Also, Firefox with extensions is heavy on e-ink hardware.

### DNS-level blocking (AdGuard DNS, NextDNS)

Rejected as sole solution — DNS blocking is coarse (blocks entire domains) and can't handle per-page cosmetic filtering. Could be used as a complement, but not a replacement for request-level interception.

### No ad blocking

Rejected — ads and trackers on e-ink are particularly painful (slow refreshes, visual clutter, battery drain). The whole point of this app is a clean reading experience.
