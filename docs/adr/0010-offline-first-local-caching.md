# ADR-0010: Offline-First with Local Caching

- **Status:** accepted
- **Date:** 2026-12-22
- **Amended by:** ADR-0022 — per-category pre-fetch switches; `later` HTML is now pre-fetched by default instead of on-demand only

## Context

E-ink devices are often used in places with poor connectivity (bed, couch, travel). Reading should work without a network connection. Additionally, the Readwise API has rate limits (20 req/min for LIST) that make frequent fetching impractical.

## Decision

Build the app **offline-first**: all article data is stored locally, and the network is used only for syncing. Full article content is **pre-fetched in the background** for priority locations (inbox, feed) rather than downloaded on-demand. See ADR-0011 for the rate-limit-aware pre-fetch strategy.

### Architecture

```
┌─────────────┐     ┌───────────────┐     ┌─────────────────┐
│   Readwise  │────▶│  Sync Engine  │────▶│  Room Database  │
│     API     │◀────│  (background  │◀────│   (local cache) │
└─────────────┘     │   pre-fetch)  │     └─────────────────┘
                    └───────────────┘              │
                           │                       ▼
                           │              ┌───────────────┐
                           └─────────────▶│   UI Layer    │
                                          │  (Compose)    │
                                          └───────────────┘
```

### What gets cached

| Data | Storage | Sync strategy |
|---|---|---|
| Article metadata (title, author, etc.) | Room DB | Synced on refresh, paginated |
| Article HTML content | Room DB or file storage | **Pre-fetched in background** for inbox/feed via batched LIST calls with `withHtmlContent=true`; on-demand fallback for archive/later |
| Reading progress | Room DB | Synced bidirectionally |
| User preferences (font size, theme) | DataStore | Local only |
| OAuth tokens | Android Keystore | Refreshed automatically |

### Sync triggers

- **Manual:** refresh button on article list (metadata + trigger pre-fetch)
- **Automatic metadata sync:** on app foreground (if last sync > 15 min ago)
- **Background pre-fetch:** continuous background download of full content for inbox/feed, newest first, throttled to 80% of rate limit (see ADR-0011)
- **On-demand fallback:** when user opens an article not yet cached (e.g., from archive), fetch immediately

### Storage Management

- **Priority retention:** inbox and feed content is kept longest
- **LRU eviction:** archive content is evicted first when storage is low
- **User control:** settings to limit cache size or disable pre-fetch for specific locations

## Consequences

**Positive:**

- **Reading works offline** — core use case for e-ink devices; inbox and feed are always available
- **Respects rate limits** — batched pre-fetch with built-in throttling (see ADR-0011)
- **Fast UI** — local database queries are instant
- **Battery efficient** — batched downloads, no constant polling, WorkManager constraints

**Negative:**

- **Storage management** — pre-fetching full HTML consumes storage; need LRU eviction and user controls
- **Sync conflicts** — reading progress changed on another device
- **Initial sync time** — first launch requires downloading metadata and pre-fetching content (show progress)
- **Complexity** — sync engine with pre-fetch queue is the most complex part of the app
