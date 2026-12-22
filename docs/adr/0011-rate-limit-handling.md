# ADR-0011: Rate Limit Handling Strategy

- **Status:** accepted
- **Date:** 2026-12-22
- **Amended by:** ADR-0022 — pre-fetch locations are now controlled by per-category switches (inbox/feed/later/archive)

## Context

The Readwise API enforces rate limits per access token:

| Endpoint | Limit |
|---|---|
| Document LIST | 20/minute |
| Document CREATE | 50/minute |
| Document DELETE | 20/minute |
| Tag LIST | 20/minute |

When exceeded, the API returns `429 Too Many Requests` with a `Retry-After` header.

Since each user authenticates with their own token, rate limits are per-user — but a single user could still hit limits during aggressive syncing or if they have many articles.

**Key efficiency insight:** The LIST endpoint accepts `withHtmlContent=true` and returns up to 100 documents per page (configurable via `limit`). This means a **single request can fetch full HTML content for up to 100 articles**. Pre-fetching is therefore far cheaper than one-request-per-article — 20 requests/minute can theoretically deliver 2,000 full articles/minute.

## Decision

Implement a **background pre-fetch** strategy combined with multi-layered rate limit handling. This aligns with offline-first (ADR-0010): articles should be downloaded before the user tries to read them, not fetched on-demand.

### Pre-fetch Strategy

**Priority locations for pre-fetching:**

| Priority | Location | Rationale |
|---|---|---|
| High | Inbox (`new`) | Where new articles land; user expects to read these soon |
| High | Feed (`feed`) | RSS items accumulate; user browses frequently |
| Medium | Later (`later`) | User explicitly saved for later; likely to read soon |
| Low | Archive (`archive`) | User explicitly filed away; lower urgency |

**Pre-fetch behavior:**

1. **On app foreground** (if last sync > 15 min ago): fetch latest metadata for all locations
2. **Background pre-fetch:** download full `html_content` for inbox and feed articles, newest first
3. **Batch requests:** use `withHtmlContent=true` on LIST calls with `limit=100` to maximize articles per request
4. **Stop at 80% of rate limit:** pause pre-fetching when ~16/20 requests used in the current minute window
5. **Resume automatically:** continue pre-fetching on next app foreground or after rate limit window resets
6. **User-initiated reads always win:** if user opens an article not yet cached, fetch it immediately (even if it means briefly exceeding the pre-fetch budget)

### 1. Prevention (avoid hitting limits)

- **Cache aggressively** — serve from local DB, not the API (see ADR-0010)
- **Batch content fetches** — use `withHtmlContent=true` on LIST with `limit=100` instead of individual article fetches
- **Batched operations** — use `bulk_update` for moving multiple articles
- **Reasonable sync intervals** — minimum 15 minutes between automatic metadata syncs
- **Pagination awareness** — fetch pages sequentially, not all at once
- **Pre-fetch budget** — cap background pre-fetch at 80% of rate limit (16/20 requests/min)

### 2. Detection (know when we're close)

- Track request counts per endpoint in a sliding 60-second window
- Pause pre-fetch at 80% threshold (16/20 requests)
- Reserve remaining 20% for user-initiated actions (opening an uncached article, moving articles)
- Defer non-critical requests when near the limit

### 3. Response (handle 429 gracefully)

```
On 429 response:
  1. Read Retry-After header (seconds to wait)
  2. If header absent, use exponential backoff: 1s, 2s, 4s, 8s...
  3. Wait the specified time
  4. Retry the request (max 3 retries)
  5. If still failing, show user-friendly error
  6. Re-queue the failed pre-fetch batch for next sync window
```

### 4. User Experience

- **Non-blocking** — pre-fetch and rate limit delays happen in the background, UI remains responsive
- **Clear feedback** — show sync status ("Downloading articles for offline reading... 23/47") and pause reason ("Sync paused — rate limit reached, resuming shortly")
- **Queue persistence** — failed requests are persisted and retried on next app foreground
- **Offline indicator** — show which articles are available offline vs. need download

## Consequences

**Positive:**

- **True offline-first** — inbox and feed articles are pre-downloaded, readable without network
- **Efficient use of rate limit** — batching via `withHtmlContent=true` means 20 req/min can deliver thousands of articles
- **Reliable syncing** — graceful degradation instead of errors
- **Good citizenship** — respects Readwise's infrastructure with built-in throttling
- **Better UX** — users see progress, not error messages; articles are ready when they want to read

**Negative:**

- **Storage usage** — pre-fetching full HTML for many articles consumes device storage (mitigate with LRU eviction for archive)
- **Added complexity** — rate limit tracking, pre-fetch queue management, and retry logic
- **Initial sync time** — first launch may take several minutes to pre-fetch inbox/feed (show progress)
- **Testing difficulty** — hard to test rate limit scenarios without hitting real limits
- **Battery impact** — background downloads use radio; mitigate by batching and using WorkManager constraints (only on WiFi, charging, etc.)
