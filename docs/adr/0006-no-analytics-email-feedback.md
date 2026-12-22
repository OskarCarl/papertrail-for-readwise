# ADR-0006: No Analytics — User-Initiated Email Feedback Only

- **Status:** accepted
- **Date:** 2026-12-22

## Context

Most apps collect analytics (usage patterns, screen views, feature adoption) and automatic crash reports to guide development. This creates privacy concerns and requires SDK dependencies (Firebase, Mixpanel, etc.).

We want zero automatic data collection. The only feedback channel should be explicit, user-initiated, and transparent about what is sent.

## Decision

**No analytics SDKs of any kind.** No Firebase Analytics, no Mixpanel, no Matomo, no Plausible, no custom telemetry. No automatic crash reporting that phones home.

The **only** feedback mechanism is a user-initiated "Report" button that:

1. Opens the user's email client via an `Intent` (we never send email directly from the app)
2. Pre-fills the email with:
   - **User text** — the user writes their bug report or feedback freely
   - **Anonymized debug logs** — automatically attached technical context
3. The user reviews everything before pressing send — nothing leaves the device without explicit action

### What the debug logs include

| Included | Example |
|---|---|
| App version | `1.0.0 (build 42)` |
| Android version | `Android 14 (SDK 34)` |
| Device model | `Onyx Boox Note Air 3` (model number only, no serial) |
| App state | `ReaderActivity, article list, 23 articles cached` |
| Recent actions | `Last 10 navigation events (screen names only)` |
| Error state | `Last error: HTTP 429 on /list/ endpoint` |
| Sync status | `Last sync: 5 min ago, 47 articles pre-fetched` |

### What the debug logs MUST NOT include

- **No personal data** — no name, email, account ID
- **No auth tokens** — no access tokens, refresh tokens, cookies
- **No article content** — no titles, no HTML, no highlights, no notes
- **No reading history** — no list of articles read, no reading positions
- **No device identifiers** — no IMEI, no Android ID, no advertising ID
- **No location data** — no GPS, no IP address logs
- **No other apps** — no list of installed apps

### Implementation approach

```
User taps "Report"
       │
       ▼
┌──────────────────┐
│ Collect debug    │  ← Runs locally, nothing sent yet
│ info snippet     │
└──────────────────┘
       │
       ▼
┌──────────────────┐
│ Show preview     │  ← User sees EXACTLY what will be sent
│ dialog with      │
│ editable text    │
└──────────────────┘
       │
       ▼
┌──────────────────┐
│ User edits text  │  ← User writes their report
│ and confirms     │
└──────────────────┘
       │
       ▼
┌──────────────────┐
│ Fire email       │  ← Opens user's email app via Intent
│ Intent (mailto:) │    User presses send in THEIR email app
└──────────────────┘
```

### Email format

```
To: support@yourdomain.org
Subject: [Feedback] Papertrail v1.0.0

--- User message ---
(user-written text goes here)

--- Debug info (auto-generated, anonymized) ---
App version: 1.0.0 (42)
Android: 14 (SDK 34)
Device: Onyx Boox Note Air 3
Screen: ReaderActivity
Cached articles: 23
Last sync: 5 min ago
Last error: none
Recent navigation: ArticleList → ReaderActivity → ArticleList
```

## Consequences

**Positive:**

- **Zero privacy risk** — no data leaves the device unless the user explicitly sends it
- **No SDK dependencies** — no analytics or crash reporting libraries to integrate, maintain, or audit
- **Full transparency** — user sees exactly what is sent before it leaves the device
- **F-Droid friendly** — no proprietary SDKs, no privacy policy concerns about third-party data collection
- **Ethical alignment** — respects user autonomy and privacy by default
- **Simpler codebase** — no analytics initialization, no consent flows, no data retention policies

**Negative:**

- **Less quantitative data** — won't know how many users use which features, where they drop off, etc.
- **Bug reports are manual** — crashes won't be automatically reported; rely on users to report issues
- **Harder to prioritize** — without usage data, feature prioritization relies on direct user feedback and intuition
- **User effort required** — users must take action to report issues (though the pre-filled debug info reduces friction)

## Alternatives Considered

### FOSS analytics (Matomo, Plausible, PostHog self-hosted)

Rejected — still collects usage data without explicit per-event consent. Even self-hosted analytics creates a privacy burden and requires a privacy policy. The ethical stance is zero collection, not responsible collection.

### Automatic crash reporting via ACRA

Rejected as default — ACRA can be configured to show a dialog before sending, but the default behavior varies. The report button approach is simpler and more transparent. ACRA could be added later as an opt-in setting if crash reporting proves insufficient.

### In-app feedback form that sends to a server

Rejected — requires running a backend, handling user data on a server, and writing a privacy policy. Email via the user's own client avoids all of this.
