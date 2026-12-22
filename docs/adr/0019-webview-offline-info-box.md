# ADR-0019: WebView Offline Info Box and Navigation Interception

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0012 (E-ink Optimized Reading), ADR-0014 (Save and Open Articles), ADR-0015 (WebView E-ink Optimizations), ADR-0016 (Ad and Tracker Blocking), ADR-0018 (Connectivity Detection and Status Notifications), ADR-0021 (Reader View Image Loading)

*Split from the original combined draft "ADR-0018: Offline Detection and Handling" — this ADR covers only WebView offline behavior and the shared no-internet info box.*

## Context

When the user opens the WebView (ADR-0014, ADR-0015) without a network connection, the page fails to load with a generic WebView error (e.g., `ERR_INTERNET_DISCONNECTED`). On e-ink, this error page is jarring — it breaks the e-ink preset's black-on-white aesthetic, provides no app-consistent messaging, and has small touch targets for the reload button.

Naive offline handling creates two further problems:

1. **Loaded content loss** — if a link click while offline is allowed to navigate, the WebView replaces the loaded page with an error page, losing content and scroll position.
2. **Reading interruption** — overlaying an info box when the connection drops would interrupt reading of already-loaded content, which is a core e-ink use case.

Connectivity detection and status notifications are defined in ADR-0018; reader view image placeholders in ADR-0021 (reader-view only).

## Decision

### Key Parameters

| Parameter | Value | Scope | Notes |
|---|---|---|---|
| Button touch target | 48 dp min, 56 dp preferred | Retry / OK buttons | Per ADR-0012 |
| Info box animation | None | Appearance and dismissal | Instant per ADR-0012 |
| Retry on connectivity restore | Manual only | Info box shown when connection returns | No auto-dismiss, no auto-reload |

When the user attempts to load **new** content while offline — opening the WebView, clicking a link inside it, or reloading — display an **info box** instead of the failed page load. Content that was **already loaded** remains fully readable offline; the info box never interrupts reading of a loaded page. Link-click navigations are **intercepted before they commit** (Android `shouldOverrideUrlLoading`), so the WebView never navigates away from the loaded page — no content, scroll position, or page state is lost.

### Info Box Design (E-ink Optimized)

```
┌─────────────────────────────────────┐
│  ← Back                    ⋮ Menu   |
├─────────────────────────────────────┤
│                                     │
│   ┌─────────────────────────────┐   │
│   │                             │   │
│   │      ⚠  No Internet         │   │
│   │                             │   │
│   │  This page requires an      │   │
│   │  internet connection.       │   │
│   │                             │   │
│   │  Retry loads the page once  │   │
│   │  online; OK returns to the  │   │
│   │  current page.              │   │
│   │                             │   │
│   │   [  Retry  ]   [  OK  ]    │   │
│   │                             │   │
│   └─────────────────────────────┘   │
│                                     │
└─────────────────────────────────────┘
```

| Property | Specification |
|---|---|
| **Style** | Black border on white background, consistent with e-ink preset (ADR-0015) |
| **Icon** | Simple warning triangle (⚠) or offline glyph — high contrast |
| **Message** | "No Internet" heading + brief explanation |
| **Buttons** | **Retry** (load the requested page once online) and **OK** (dismiss, return to the current page) — both large touch targets (min 48dp, prefer 56dp per ADR-0012) |
| **Position** | Centered in the WebView content area |
| **Animations** | None — instant appearance per ADR-0012 |

### Behavior

| Scenario | Behavior |
|---|---|
| **Open WebView while offline** (e.g., choosing "Open in Reader" on a link) | Show info box immediately instead of attempting page load |
| **Connection lost while browsing** | **Nothing changes** — the already-loaded page remains fully readable and scrollable offline; no overlay |
| **User clicks a link or reloads while offline** | Navigation is **intercepted before it commits** (`shouldOverrideUrlLoading`) — the loaded page is never replaced, so no content or scroll position is lost. Show info box with **Retry** + **OK** |
| **Tap OK** | Dismiss info box, return to the still-loaded page exactly as it was; the requested navigation is abandoned (the link can be tapped again later) |
| **Connection restored** | Info box does **not** auto-dismiss — user taps **Retry** to load the requested page |
| **Tap Retry while still offline** | Brief toast: "Still no connection" — info box remains |
| **Tap Retry while online** | Dismiss info box, load the requested URL |
| **User navigates back** | Dismisses the info box back to the loaded page, or exits the WebView as normal (ADR-0012 predictable back button) |

### Opening Links from the Reader View While Offline

- Choosing **Open in Reader** (ADR-0014) while offline shows the same **no-internet info box** instead of opening the WebView.
- **Retry** opens the link in the WebView once online; **OK** dismisses the info box and returns to the article.
- This is a response to a user action, not a passive state-change notification, so it appears immediately even in the reader view (the ADR-0018 toast deferral does not apply).

### What This Does NOT Change

- **No image placeholders in WebView** — the placeholder system is reader-view only (ADR-0021). The WebView still uses standard WebView image loading.
- **No pre-fetching in WebView** — the WebView is for live browsing, not offline consumption.
- **No caching changes** — body extraction for local caching (ADR-0014) still requires a successful page load.
- **E-ink preset unaffected** — the preset toggle, ad blocking (ADR-0016), and scroll buttons (ADR-0015) work as before when online.

## Consequences

**Positive:**

- **Loaded WebView pages stay readable offline** — connection loss never interrupts reading of already-loaded content; the info box appears only on navigation attempts
- **No content loss on offline navigation** — link clicks are intercepted before commit, preserving the loaded page and scroll position; OK returns to it directly
- **Graceful degradation** — the info box clearly communicates unavailability instead of a generic WebView error
- **E-ink friendly** — high-contrast styling, large touch targets, no animations per ADR-0012

**Negative:**

- **UI state management** — info box overlay on top of WebView content adds complexity
- **Interception complexity** — `shouldOverrideUrlLoading` behavior differs across Android versions and navigation types (redirects, POST requests); implementation must verify link clicks are reliably intercepted without breaking normal online navigation

## Alternatives Considered

### Let the WebView show its default error page

Rejected — the default `ERR_INTERNET_DISCONNECTED` page breaks the e-ink aesthetic, provides no app-consistent messaging, and has small touch targets for the reload button.

### Show a persistent offline banner instead of a blocking info box

Rejected — a banner is easier to miss on e-ink's slow refresh. A centered info box with clear Retry/OK buttons is unambiguous and matches the app's large-touch-target guidelines (ADR-0012).

### Show the info box overlay when the connection drops during WebView browsing

Rejected — reading already-loaded content offline is a core e-ink use case; an overlay would interrupt reading. The info box appears only when the user attempts to load new content (opening the WebView, clicking a link, reloading).

### Let offline link clicks navigate to the WebView error page

Rejected — navigation would replace the loaded page with an error page, losing content and scroll position. Intercepting via `shouldOverrideUrlLoading` before commit preserves the page; the info box offers Retry (load later) and OK (stay on the current page).

### Auto-reload the requested page when connectivity returns

Rejected — inconsistent with the explicit-retry philosophy (ADR-0018). Auto-reload could reload pages at unexpected times, consuming data and battery. The user taps Retry when ready.
