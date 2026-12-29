# ADR-0018: Connectivity Detection and Status Notifications

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0009 (View Definitions and System UI), ADR-0012 (E-ink Optimized Reading), ADR-0015 (WebView E-ink Optimizations), ADR-0019 (WebView Offline Info Box), ADR-0020 (Offline Save Queuing), ADR-0021 (Reader View Image Loading)
- **Amended by:** ADR-0035 (shared toast styling, placement, and minimum display duration only)

*Split from the original combined draft "ADR-0018: Offline Detection and Handling" — this ADR covers only connectivity detection and status notification.*

## Context

The app has two distinct reading surfaces — the native reader view (ADR-0012) and the internal WebView (ADR-0014, ADR-0015) — plus the article list screens. All of them need a unified way to know whether the device is online, and users need clear, e-ink-appropriate communication when connectivity changes. Surface-specific offline behavior (image placeholders, the WebView info box, save queuing) is defined in ADR-0021, ADR-0019, and ADR-0020; this ADR covers only **detection and status notification**.

Two communication challenges:

1. **Flaky connections** — connectivity can flap rapidly (weak Wi-Fi, tunnel transitions). Naive per-transition notifications would spam the user and trigger constant e-ink refreshes.
2. **Reading is a focused activity** — transient notifications during reading break concentration and add refreshes, while cached content keeps reading working regardless of connectivity (ADR-0012 distraction-free reading).

## Decision

### Key Parameters

| Parameter | Value | Scope | Notes |
|---|---|---|---|
| Stable-state debounce | 20 s | Brief state-change toast | Fires only after the new state persists this long; timer resets on any transition. Starting value, tunable |
| Toast auto-dismiss | 2–3 s | Brief toast | Disappears without user interaction |
| Flaky detection threshold | ≥3 transitions in 60 s | Persistent flaky toast | Starting threshold, tunable |
| Post-acknowledgment suppression | 5 min stable (no transitions) | Flaky notifications | After Acknowledge, no flaky toasts until this window elapses. Starting value, tunable |
| Touch target minimum | 48 dp (56 dp preferred) | Acknowledge button and all interactive elements | Per ADR-0012 |
| Reader-view return evaluation | Immediate (no debounce) | Deferred toast check on return to main view | Single evaluation, not a transition stream |

### Network Connectivity Detection

The app monitors network connectivity via Android's `ConnectivityManager` and `NetworkCallback`, exposed as a Compose `StateFlow<Boolean>`. All surfaces observe this state and react to changes in real-time (e.g., user toggles airplane mode while reading). Surface-specific consumers: image placeholders (ADR-0021), the WebView info box (ADR-0019), and save queue draining (ADR-0020).

### Persistent Status Indicator

- A **small online/offline indicator** is shown in the app top bar of the main view (inbox, later, archive, feed lists) and in the WebView app top bar (ADR-0015). These are app-level bars, not the system notification bar — which stays visible in the main view and hidden in the WebView per ADR-0009.
- **Online:** minimal glyph (e.g., small filled circle or "Online" text). **Offline:** high-contrast offline glyph (e.g., crossed-out Wi-Fi icon) plus "Offline" text.
- Static only — no pulsing, no animations, no color distinctions (e-ink is monochrome; use shape/text per ADR-0012).
- **Reader view exception:** the reader view hides chrome during reading (ADR-0009, ADR-0012 "minimal chrome"), so the indicator is not shown while actively reading. Connectivity changes during reading are also not toasted (see deferral below); both the indicator and any pending toast appear when the user returns to the main view.

### State-Change Toast

- When connectivity transitions (online→offline or offline→online), show a **brief toast**: "You are offline" / "Back online" — but only after the new state has remained **stable for 20 seconds** (debounce, see below).
- **Debounce (20s stable-state window):** the toast fires only if the new connectivity state persists for 20 seconds. If the connection flaps once (e.g., offline→online→offline within the window), the timer resets and no toast is shown. Repeated flapping is escalated to the persistent flaky-connection toast (below) rather than a stream of brief toasts.
- **Only the toast is debounced.** The persistent indicator and the surface-specific offline handling behaviors (ADR-0021 placeholders, ADR-0019 info box) react **immediately**, without debounce. Rationale: offline handling must respond to actual load failures when they happen, not to a delayed timer; the indicator is a small static element. The toast is purely informational, so delaying it costs nothing.
- **No animations** — instant appearance and disappearance per ADR-0012. Use a **custom in-app toast view** (black border, white background, large text) rather than the system `Toast`, which applies system animations and styling (rounded corners, shadows, dark background) that render poorly on e-ink.
- Shown on the main view and the WebView. **Not shown in the reader view** — see deferral below.
- Auto-dismisses after a short timeout (e.g., 2–3 seconds); no user interaction required. No toast on app launch for the initial connectivity state — only on transitions.
- **E-ink cost:** each toast triggers a partial screen refresh. The 20s debounce keeps these infrequent; repeated flapping is handled by the persistent toast below.

### Reader View Deferral

Brief state-change toasts are **not shown while the user is actively reading**. Instead:

- Connectivity transitions during reading are tracked silently. Offline handling (ADR-0021 placeholders, cached content) still reacts immediately — only notifications are deferred.
- User-initiated actions still get **immediate** responses: choosing "Open in Reader" on a link while offline shows the info box (ADR-0019), and placeholder tap-to-retry works as specified (ADR-0021). The deferral applies only to passive state-change notifications.
- When the user returns to the **main view**, the app evaluates once:
  - If the current connectivity state **differs from the last state the user was notified about**, show the brief toast once ("You are offline" / "Back online") — the change is still relevant.
  - If the state **reverted** to the last notified state while reading (e.g., a brief dropout that recovered), show nothing — the change is no longer relevant.
  - If the connection is **currently flaky**, the persistent flaky toast below takes precedence (if not suppressed by a prior acknowledgment).
- No additional 20s wait on return: this is a single evaluation, not a stream of transitions, so the debounce's spam concern does not apply.
- Rationale: reading is the app's core focused activity (ADR-0012). Transient notifications during reading add e-ink refreshes and break concentration, while cached content keeps reading working regardless of connectivity.

### Flaky Connection: Persistent Acknowledgeable Toast

When the connection flaps repeatedly, brief toasts are not enough — the user needs a clear, persistent signal that the connection itself is the problem:

- **Flaky detection:** 3 or more connectivity transitions within a 60-second window → the connection is considered **flaky**. (Starting threshold; can be tuned during implementation.)
- **Persistent toast:** instead of further brief toasts, show a **continuous toast** that does not auto-dismiss: "Connection is unstable — content may fail to load." with an **Acknowledge button** (large touch target, min 48dp per ADR-0012). Same custom no-animation view as the brief toast; appears and disappears instantly.
- **Brief toasts are suppressed while flaky** — the persistent toast replaces them; no additional "You are offline"/"Back online" toasts fire until the flaky episode ends.
- **Acknowledgment:** tapping Acknowledge dismisses the toast. After acknowledgment, **no further flaky notifications** are shown until the connection has been **stable (no transitions) for 5 minutes**. Once 5 stable minutes have elapsed, the app returns to normal operation and a future flaky episode can trigger the persistent toast again. (Starting value; can be tuned.)
- **Offline handling is unaffected** — ADR-0021 placeholders, the ADR-0019 info box, and the status indicator continue to react immediately to actual state and load failures; only notifications are suppressed.
- **Reader view deferral applies here too:** the persistent flaky toast is not shown while actively reading. Flaky detection and suppression windows keep running during reading; on return to the main view, the toast is shown if the connection is still flaky and not within a post-acknowledgment suppression window.
- **E-ink cost:** the persistent toast causes one partial refresh when shown and one when dismissed — acceptable, and far cheaper than a stream of brief toasts on a flapping connection.

## Consequences

**Positive:**

- **Unified connectivity model** — single `StateFlow<Boolean>` serves all surfaces
- **Connectivity awareness** — persistent indicator and state-change toasts mean users never wonder why content isn't loading
- **Flaky connections communicated clearly** — a persistent, acknowledgeable toast replaces toast spam when the connection is unstable; suppression until 5 stable minutes respects the user's acknowledgment
- **Uninterrupted reading** — connectivity notifications never interrupt the reader view; pending changes are surfaced once on return to the main view
- **No silent failures** — connection loss is always surfaced to the user (immediately on main view/WebView screens, on return from the reader view)
- **E-ink friendly** — indicator and toasts use high-contrast styling, large touch targets, and no animations per ADR-0012

**Negative:**

- **Connectivity detection edge cases** — captive portals, VPNs, and validated-but-no-internet networks can report misleading states
- **Chrome and refresh cost** — the status indicator adds an element to top bars; each toast triggers a partial e-ink refresh (mitigated by the 20s stable-state debounce and flaky escalation)
- **Custom toast required** — system `Toast` applies animations and styling that render poorly on e-ink; a custom in-app view is needed
- **Notification state machine complexity** — flaky detection, acknowledgment, stable-period suppression, and reader-view deferral add state that must be tracked across surfaces
- **Delayed awareness while reading** — a user reading offline for a long time is not notified until returning to the main view (mitigated: cached content keeps reading working, and the indicator plus any pending toast appear immediately on return)

## Alternatives Considered

### Use the system Android Toast for state-change notifications

Rejected — system toasts apply animations and default styling (rounded corners, shadows, dark background) that render poorly on e-ink and violate ADR-0012's no-animation, high-contrast rules. A custom in-app toast view gives full control over appearance and timing.

### Show the persistent indicator in the reader view too

Rejected for now — the reader view intentionally hides chrome during reading (ADR-0009, ADR-0012) and defers all connectivity notifications to the main view. The user is informed on return to the list; the indicator is visible on all screens that have a top bar.

### Debounce all offline UI (indicator, placeholders, info box), not just the toast

Rejected — offline handling must respond to actual load failures immediately; delaying placeholders (ADR-0021) or the WebView info box (ADR-0019) by 20s would show broken content or failed page loads with no explanation. Only the toast is purely informational and spam-prone on flaky connections, so only it gets the stable-state debounce.

### Suppress all notifications on flaky connections (no persistent toast)

Rejected — silent suppression leaves the user with no explanation for why content keeps failing; they may blame the app or the article source instead of the connection. The persistent acknowledgeable toast informs the user once, then respects their acknowledgment with a stable-period suppression window.

### Split connectivity notifications by surface (separate ADRs for reader view and WebView)

Rejected — both surfaces share the same detection infrastructure and notification philosophy (debounce, explicit acknowledgment, e-ink-optimized UI). This ADR keeps notifications unified; surface-specific offline *behavior* lives in ADR-0021 (reader view images) and ADR-0019 (WebView info box).
