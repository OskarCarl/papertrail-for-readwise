# ADR-0032: Article Cache Storage Layout and Paging

- **Status:** accepted
- **Date:** 2026-12-29
- **Amends:** ADR-0025 (cached article HTML location only; logout/account-switch wiping is unchanged)
- **Related:** ADR-0010, ADR-0011, ADR-0022, ADR-0024

## Context

The prototype stores `htmlContent` in `articles` and exposes unpaged `SELECT *` list queries. This reads entire sections and their HTML, although real libraries contain thousands of articles and the Main View shows only a small portion. Large HTML also increases database, cursor-window, and memory pressure.

Reader documents have one `location` and ISO-8601 timestamps. Metadata and reading state are worth backing up; reproducible HTML is not. ADR-0025 currently specifies `filesDir/articles`, so changing that directory requires a narrow amendment.

## Decision

- **Metadata:** Keep one Room `articles` table keyed by Readwise document ID. `location` is the sole section-membership source; do not create per-location tables. Filter top-level rows with `parentId IS NULL`, index `(location, parentId, savedAtEpoch)`, and select explicit list projections rather than `SELECT *`.
- **Timestamps:** Persist timestamps as epoch-millisecond SQLite `INTEGER` values, converting ISO-8601 at the data-source boundary and preserving nulls. Order lists by `savedAtEpoch DESC, id DESC` for deterministic paging.
- **HTML:** Remove HTML from Room. Store files under `noBackupFilesDir/article-html/`, named from the article ID rather than location. Room retains only availability, size, cache-time, and last-opened bookkeeping. Back up the metadata database but not HTML.
- **Writes and restore:** Write a temporary file, atomically rename it, then mark content `READY`. Offline availability requires the file to exist. Reconcile missing/orphaned files during startup/sync. After restore, retain metadata, treat missing HTML as uncached, and re-fetch on demand or in the background when that location's pre-fetch switch allows it.
- **Lifecycle:** Logout/account switches still wipe metadata and HTML. Moving locations updates metadata without moving the HTML file. The reader loads HTML only for the detail flow and uses ADR-0024's rendering pipeline.
- **Paging:** Main View lists use Room `PagingSource`, Paging 3, and `collectAsLazyPagingItems()` from the initial real repository. Pages contain metadata only, never HTML. API cursor synchronization and existing sync triggers remain unchanged; `RemoteMediator` is not mandated.

**Verification:** Use the large library for manual testing. Automated tests use only a small dataset just large enough to require multiple pages; cover paging without HTML reads, restore/re-fetch behavior, single-row location moves, and logout wiping metadata and files.

## Consequences

**Positive:** Bounded list memory/disk reads, small Room rows, independent HTML eviction, consistent section membership, reliable ordering, and useful backups without bulk HTML.

**Negative:** Files and Room are not atomic, requiring reconciliation plus I/O/free-space handling. Restored content state can be stale, and offline HTML requires network re-fetching. Paging adds dependencies and state/testing complexity. The prototype schema and repository require migration.

## Alternatives Considered

- **HTML in `articles` or a separate `article_contents` table:** Rejected. The former risks list reads; both retain unbounded SQLite rows and database growth.
- **Per-location tables:** Rejected because they duplicate Reader's single `location` and complicate moves and sync. A junction table is deferred until many-to-many membership is actually needed.
- **ISO timestamp strings or unpaged lists with lazy Compose UI:** Rejected because string ordering is unreliable and lazy composition does not bound database reads.
- **`cacheDir` or backed-up `filesDir` HTML:** Rejected because the system may evict the former and the latter backs up reproducible bulk content.
- **Mandatory `RemoteMediator`:** Not required; local paging does not change the existing network-sync triggers.
