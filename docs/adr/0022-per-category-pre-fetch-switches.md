# ADR-0022: Per-Category Pre-fetch Switches (Including Later)

- **Status:** accepted
- **Date:** 2026-12-22
- **Supersedes:** Portions of ADR-0010 (Offline-First Local Caching) and ADR-0011 (Rate Limit Handling) regarding *which locations are pre-fetched*
- **Related:** ADR-0010 (Offline-First Local Caching), ADR-0011 (Rate Limit Handling), ADR-0021 (Reader View Image Loading)
- **Amended by:** ADR-0036 (master prefetch switch and Feed None/Unread/All policy only)

## Context

ADR-0010/0011 established background HTML pre-fetch for **inbox and feed only**; `later` and `archive` are on-demand fallbacks. Two changes are now desired:

1. **Later should be pre-fetched too** — saved-for-later articles should be available offline like inbox/feed.
2. **Per-category switches** — pre-fetch should be toggleable per location category rather than fixed behavior. The official Readwise app offers pre-fetch control per category as well.

Because ADR-0010 and ADR-0011 are accepted and immutable, this ADR supersedes their location-specific pre-fetch decisions. All other mechanics (batching, rate-limit budget, LRU eviction, sync triggers) remain unchanged.

## Decision

### Per-Category HTML Pre-fetch Switches

Settings contains a **pre-fetch switch per location category**:

| Category | Default | Notes |
|---|---|---|
| Inbox (`new`) | On | Unchanged from ADR-0010/0011 |
| Feed (`feed`) | On | Unchanged from ADR-0010/0011 |
| Later (`later`) | On | **Changed**: previously on-demand only (ADR-0010); now pre-fetched by default |
| Archive (`archive`) | Off | Unchanged: on-demand by default; user can opt in |

- Switching a category **off** excludes it from background pre-fetch. On-demand fetching still works when the user opens an article (user-initiated reads always win, ADR-0011).
- Switching **off** stops future pre-fetch; already-cached content remains until normal LRU eviction (ADR-0010).
- All other ADR-0010/0011 mechanics are unchanged: batched LIST calls with `withHtmlContent=true` and `limit=100`, the 80% rate-limit budget, newest-first ordering, and WorkManager network constraints.

### Priority Under Rate-Limit Pressure

When the 80% budget (ADR-0011) forces prioritization across enabled categories, the existing priority order applies: **inbox > feed > later > archive**.

### Image Pre-fetch Follows Content

Image pre-fetch (ADR-0021) has **no separate location list**: it runs only for articles whose HTML is cached in a category enabled above. Enabling/disabling a category therefore controls both HTML and image pre-fetch for that category (images additionally require the ADR-0021 master toggle, default off).

## Consequences

**Positive:**

- **Later available offline** — saved-for-later articles are pre-fetched like inbox/feed
- **User control per category** — matches the official Readwise app's model; users on tight storage/data can disable categories
- **Single control point** — category switches govern both HTML and image pre-fetch

**Negative:**

- **More storage and rate-limit usage** — enabling `later` increases pre-fetch volume (mitigated by batching, the 80% budget, and LRU eviction)
- **Longer initial sync** — more content to download on first launch
- **Settings complexity** — four additional toggles

## Alternatives Considered

### Keep HTML pre-fetch limited to inbox/feed

Rejected — owner wants `later` pre-fetched; per-category switches let users disable it if undesired.

### Single global pre-fetch switch

Rejected — per-category control is the requested model (and matches the official Readwise app).

### Default all categories on (including archive)

Rejected — archive is low priority (ADR-0011) and first in LRU eviction (ADR-0010); default off preserves existing behavior unless the user opts in.

### Edit ADR-0010/0011 directly

Rejected — accepted ADRs are immutable (see ADR README immutability rule); changes are made via this superseding ADR.
