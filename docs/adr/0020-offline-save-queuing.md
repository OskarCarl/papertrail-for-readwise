# ADR-0020: Offline Save Queuing

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0010 (Offline-First Local Caching), ADR-0011 (Rate Limit Handling), ADR-0014 (Save and Open Articles), ADR-0015 (WebView E-ink Optimizations), ADR-0018 (Connectivity Detection and Status Notifications)

*Split from the original combined draft "ADR-0018: Offline Detection and Handling" — this ADR covers only offline save queuing.*

## Context

ADR-0014 defines **Save to Readwise** — `POST /api/v3/save/` with the URL; Readwise handles all content extraction server-side. The same action exists as the WebView Save FAB (ADR-0015). Both require network. When offline, a save attempt would fail and lose user intent — the user would have to remember and retry later, or the action is simply lost. The app is offline-first (ADR-0010); write actions should degrade gracefully too, not just reads.

## Decision

### Key Parameters

| Parameter | Value | Scope | Notes |
|---|---|---|---|
| CREATE rate limit | 50 req/min | Queue submission | Readwise API limit per user token (ADR-0011) |
| Retry backoff | Exponential (1 s, 2 s, 4 s), max 3 retries per drain attempt; honors `Retry-After` on 429 | Within a drain attempt | Same pattern as ADR-0011; afterwards items are re-queued, never abandoned |
| Queue retention | Until successfully submitted — never abandoned | Queue storage | Room database (ADR-0004); persistent across app restarts |
| Queue restart triggers | Back online, login/token refresh, app foreground | Drain scheduling | Event-driven; schedules the next drain attempt after re-queue |

- Choosing **Save to Readwise** while offline — in the reader view dialog (ADR-0014) or via the WebView Save FAB (ADR-0015) — **enqueues the save** instead of failing.
- Confirmation toast: "Queued — will save to Readwise when back online." (Custom no-animation toast view per ADR-0018.)
- The queue is **persistent** (stored in Room per ADR-0004/0010; survives app restarts) and drained automatically when connectivity returns (ADR-0018 `StateFlow<Boolean>`), via WorkManager.
- Submission respects the CREATE rate limit (50/min, ADR-0011) and honors `Retry-After` on 429. Within a drain attempt, retries follow **ADR-0011's pattern** (exponential backoff, max 3 retries per item). **As in ADR-0011, failed items are then re-queued — never abandoned** — and draining restarts on events:
  - **Back online** — connectivity returns (ADR-0018 `StateFlow<Boolean>`)
  - **Login / token refresh** — a valid token becomes available (e.g., after re-authentication; covers 401/auth failures)
  - **App foreground** — consistent with the sync triggers in ADR-0010
- If a drain attempt fails (network error, 429, auth failure), remaining items are re-queued and the next trigger tries again.
- Online saves behave exactly as before — immediate submission, no queue involvement.

## Consequences

**Positive:**

- **Offline saves are preserved** — save actions are queued and submitted automatically on connectivity restore, so no user intent is lost
- **No submission is ever abandoned** — as in ADR-0011, failed items are re-queued; event-driven restarts (back online, login, app foreground) schedule the next attempt
- **Consistent with offline-first** — writes degrade gracefully just like reads (ADR-0010)
- **No user effort on restore** — the queue drains automatically; the user does not need to remember or retry

**Negative:**

- **Save queue complexity** — persistent queue, connectivity-triggered draining, and rate-limit-aware submission add background work and state
- **Limited queue visibility** — beyond the confirmation toast, the user has no view of queue contents; a queue management UI can be added later if needed

## Alternatives Considered

### Fail offline saves with an error message

Rejected — loses user intent and forces the user to remember and retry later. Queueing preserves the action and submits automatically when connectivity returns.

### Abandon failed submissions after max retries (no re-queue)

Rejected — loses user content and intent. Note that ADR-0011 does **not** abandon either: after max 3 retries it re-queues the failed batch for the next sync window. ADR-0020 follows the same no-abandonment principle — bounded retries per drain attempt, then re-queue, with event-driven restarts (back online, login/token refresh, app foreground) scheduling the next attempt.
