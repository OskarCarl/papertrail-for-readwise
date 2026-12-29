# ADR-0033: Verified Account Identity and Account Page

- **Status:** accepted
- **Date:** 2026-12-29
- **Amends:** ADR-0025 (same-account re-login cache preservation only; logout and different-account wiping are unchanged)
- **Related:** ADR-0003, ADR-0012, ADR-0029, ADR-0030

## Context

Account-scoped offline data must not cross account boundaries, but wiping it on every re-login would discard useful offline content when the same user authenticates again. Email addresses and legacy profile IDs are not suitable identity keys, and ID-token claims are unsafe without full JWT validation. The app also needs a user-visible account destination without putting a destructive logout action directly in the main menu.

An authenticated probe found that OIDC UserInfo returns `sub`, while the legacy user endpoint supplies email but no verified display name. See `docs/API_KNOWLEDGE.md` for the endpoint details and limitations.

## Decision

- **Stable identity:** Discover the OIDC issuer and require an authenticated UserInfo response with a non-blank `sub` before login changes local data. Validate the OIDC issuer, UserInfo URL, and legacy profile URL as HTTPS on `readwise.io` before using them for identity/profile retrieval. Store the opaque key `issuer|sub` in the encrypted token payload. Never use email, a legacy profile ID, or an unvalidated ID token as identity.
- **Fail closed:** If identity retrieval fails, retain the previous session and account data. A returning non-blank key identical to the stored key preserves account-scoped data; a different key, or a missing/blank previous key, wipes conservatively before the new tokens are saved. Logout and different-account wiping remain as specified by ADR-0025, and app settings remain retained.
- **Session isolation:** Before a verified login enters its local commit, cancellation, logout, restore, and newer login attempts invalidate late callbacks. Once the local wipe/save begins, cancellation and newer begin requests are ignored while that short commit finishes, preventing old tokens from remaining beside newly wiped data. Logout and restore are serialized with the commit. Token refreshes may replace only the exact token snapshot from which they started, and late profile results cannot write into a replacement session.
- **Profile display:** Store the stable key, optional email, and optional display name with the encrypted tokens, preserving them across token refresh. Email is best-effort from the legacy user endpoint or verified UserInfo. Sessions from older versions recover a missing profile best-effort during restore and when the Account page opens; offline recovery retains the session and leaves manual retry available. Show email with an explicit unavailable value when absent. Retain display name only as optional profile metadata; the Account page does not present a username field.
- **Account destination:** Replace the lower-right menu's direct logout action with navigation to an Account page. Provide icon-only Back, email details, placeholder Articles (online/cached locally) and local database size (metadata/article contents) fields, refresh/retry, logout, and dismissible error controls using the e-ink high-contrast, large-touch-target style. Statistics are marked “Not available yet” until their data sources are implemented. Refresh and logout share an icon-and-text button row at the bottom, stacking full-width below 360dp of available content width. Logout runs in an application scope so leaving the page cannot cancel the local wipe, and a busy state prevents repeated logout or refresh actions.

## Consequences

**Positive:** Account switching has a verified privacy boundary, same-account re-login retains offline content, and the UI does not present unverified profile claims as fact.

**Negative:** Offline startup restores the stored session and cached data. Network access is required both to refresh an expired access token and to complete re-authentication through successful OIDC discovery and UserInfo requests. A failed login leaves the existing session and account data untouched until the new identity has been verified. Hardcoded identity fallback is not automatic because a stale issuer could miskey the account. Profile fields can remain unavailable. Verified local commits are briefly non-cancellable, and identity/session generation checks add authentication complexity that requires concurrency tests.

## Alternatives Considered

- **Email or legacy user ID as the stable key:** Rejected because email can change and the legacy endpoint is not the identity authority.
- **Trust ID-token claims directly:** Rejected until signature, issuer, audience, expiry, and nonce validation are implemented.
- **Always wipe on re-login:** Rejected because verified same-account identity makes cache preservation safe and useful.
- **Continue login when identity is unavailable:** Rejected because failing open could attach the new session to another account's local data.
- **Pinned OIDC fallback on discovery failure:** Rejected for now because a stale issuer could be combined with current UserInfo and miskey account data. Reconsider only with an explicit issuer pinning and migration strategy.
