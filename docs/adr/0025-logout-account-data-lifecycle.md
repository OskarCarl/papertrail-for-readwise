# ADR-0025: Logout and Account Data Lifecycle

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0003 (OAuth 2.0 with PKCE), ADR-0006 (No Analytics — Email Feedback Only), ADR-0009 (View Definitions and System UI), ADR-0010 (Offline-First Local Caching), ADR-0020 (Offline Save Queuing), ADR-0021 (Reader View Image Loading), ADR-0024 (Reader View Rendering)
- **Amended by:** ADR-0032 — cached article HTML storage location only
- **Amended by:** ADR-0033 — verified identity and same-account re-login cache preservation only

## Context

The Settings view offers login/logout (ADR-0009), and the app is offline-first: personal reading content is stored locally — cached article HTML (ADR-0010), cached images (ADR-0021), reading positions (ADR-0024), and the offline save queue (ADR-0020). No existing ADR defines what happens to this data on **logout** or **account switch**.

Without a rule:

- **Privacy:** the next user of the device sees the previous user's articles, images, and reading positions (ADR-0006).
- **Correctness:** the save queue would submit the previous user's saves to the new account (its restart-on-login trigger, ADR-0020, makes this concrete), and reading progress could sync to the wrong account.

## Decision

### Key Parameters

| Data | Location | On logout / account switch |
|---|---|---|
| Cached article HTML | `filesDir/articles` + Room (ADR-0010) | Delete |
| Cached images + metadata | `filesDir/images` + `image_cache` (ADR-0021) | Delete |
| Offline save queue | Room (ADR-0020) | Delete — never submit across accounts |
| Reading positions | Room (ADR-0024) | Delete locally; remote progress untouched |
| OAuth tokens | Android Keystore (ADR-0003/0010) | Delete locally; server revocation best-effort |
| App-level settings | DataStore | **Retain** (see below) |

### Wipe on Logout and Account Switch

- Logging out — or logging in as a **different** account — wipes all account-scoped local data per the table, **before** the new account's first sync. Background work belonging to the previous account (pre-fetch, queue draining) is cancelled.
- The wipe is **local and unconditional**: it proceeds even offline. Server-side token revocation (ADR-0003 revocation endpoint) is best-effort; failure does not block logout.
- The save queue is **never** carried across accounts — queued saves belong to the account that created them.

### App-Level Settings Are Retained

Device preferences are not account data and survive logout/switch: typography and image processing (ADR-0012/0013), per-category pre-fetch switches (ADR-0022), the image pre-fetch master toggle (ADR-0021), and per-domain WebView preset/ad-block toggles (ADR-0015/0016). After the wipe, sync and pre-fetch simply start fresh for the new account under these preferences.

## Consequences

**Positive:**

- **Privacy across accounts** — no personal reading content survives logout
- **No cross-account writes** — saves and progress can never land on the wrong account
- **Clean sync state** — each account starts with a consistent local cache

**Negative:**

- **Cache is rebuilt after re-login** — offline content must be re-downloaded (mitigated by per-category pre-fetch, ADR-0022)
- **Offline logout skips server revocation** — the token remains valid server-side until expiry; local tokens are still destroyed

## Alternatives Considered

### Keep the cache across logout for convenience

Rejected — privacy leak on shared devices and wrong-account queue submissions outweigh the convenience; re-sync is automatic.

### Wipe only on account switch, not on plain logout

Rejected — logout on a shared device would leave personal content accessible; logout always wipes.

### Encrypt the cache instead of wiping

Rejected — key management and complexity for little gain; wiping matches the offline-first re-sync model.
