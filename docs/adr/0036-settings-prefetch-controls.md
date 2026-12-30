# ADR-0036: Settings and Prefetch Controls

- **Status:** accepted
- **Date:** 2026-12-29
- **Amends:** ADR-0022 (adds a master prefetch switch and replaces the Feed binary switch with None/Unread/All)
- **Related:** ADR-0009, ADR-0012, ADR-0022, ADR-0025, ADR-0031, ADR-0034

## Context

The Main View needs a full Settings destination while retaining its contextual Feed unread quick switch. ADR-0022 defines binary per-location prefetch switches but does not define a master switch or a way to prefetch only unread Feed articles. These controls must have persistent, unambiguous behavior before a background synchronization engine consumes them.

Feed view filtering and Feed prefetching are separate decisions: the former controls which articles appear in the list, while the latter controls which articles a future background engine may download.

## Decision

- Add a scrollable Settings View, linked from the Main View menu above Account. Its View Settings section contains the Feed **Unread only** switch. This switch and the Main View quick switch read and write the same device-level DataStore preference, which defaults to On and is retained across logout and account switches under ADR-0025.
- Add a **Prefetch articles** section with a master **Enable prefetch** switch, defaulting to On. This supplements rather than replaces ADR-0022's per-location controls. When Off, all subordinate controls are disabled but retain their values; turning the master switch back On restores the previous policy.
- Retain binary Inbox, Later, and Archive switches with defaults On, On, and Off respectively.
- Replace the Feed binary prefetch switch with **None**, **Unread**, and **All** choices, defaulting to **Unread**. None excludes all Feed articles, Unread excludes articles already marked viewed, and All includes both viewed and unviewed articles. The viewed threshold remains the Main View's shared `readingProgress > 0.01` definition.
- The master switch and location policies govern only future background prefetch. They do not block on-demand article reads or delete already-cached content. Other ADR-0022 batching, rate-limit, storage, and eviction rules remain unchanged.
- The current prototype persists these policies for a future background sync consumer; it does not imply that background synchronization is already implemented.

## Consequences

**Positive:** Users have one persistent place for view and prefetch behavior, while the Feed quick switch remains convenient. The master switch provides a single pressure valve, and Feed Unread avoids downloading Feed articles the user has already read.

**Negative:** Two Feed unread controls must remain synchronized, and users must distinguish list filtering from background downloading. Disabled subordinate controls retain hidden effective state until the master switch is re-enabled. A future sync engine must implement the persisted policy correctly.

## Alternatives Considered

- **Replace per-location switches with only a master switch:** Rejected because it would remove ADR-0022's per-location control and could cause unnecessary network use.
- **Keep Feed as a binary switch:** Rejected because it cannot express the requested Unread-only prefetch policy.
- **Reset subordinate values when the master switch is Off:** Rejected because temporarily disabling all prefetch should not destroy the user's chosen per-location policy.
- **Store the Feed filter only in MainViewModel state:** Rejected because Settings and the quick switch would diverge and the preference would not survive recreation reliably.
