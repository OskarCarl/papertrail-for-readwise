# ADR-0029: Hand-Rolled OAuth 2.0 + PKCE Client (No AppAuth Dependency)

- **Status:** accepted
- **Date:** 2026-12-25
- **Relates to:** ADR-0003 (OAuth 2.0 with PKCE for Authentication) — implements its flow; does not amend it

## Context

ADR-0003 decided **what** to use for authentication (OAuth 2.0 with PKCE) but left **how** open — specifically, whether to use an OAuth client library. The common, popular choice on Android is AppAuth-Android (`net.openid:appauth`, OpenID Foundation), the reference implementation of RFC 8252 (OAuth 2.0 for native apps). It provides PKCE, dynamic client registration, and `AuthState`-based automatic token refresh.

Fact-check of AppAuth-Android's current state:

- Last tagged release is **0.11.1 (December 2021)** — over four years before this ADR. The repository is not archived and receives sporadic merges, but the release cadence is effectively dormant.
- The API is Java-era and callback-based; coroutine integration requires wrapper code.

The target authorization server (Readwise) is conventional: a discovery document, dynamic client registration, S256-only PKCE, `authorization_code` and `refresh_token` grants, and access tokens that expire after ~1 hour (see `docs/API_KNOWLEDGE.md`). The complete flow is already proven in `poc/auth.py` (~280 lines of plain HTTP): discover → register → PKCE → system browser → code exchange → refresh.

Token encryption at rest (Android Keystore) must be implemented by hand regardless of which client library is chosen — AppAuth's `AuthState` serializes to plain JSON.

## Decision

- **Implement the OAuth 2.0 + PKCE client in-app**, using the app's HTTP client (networking stack per ADR-0004) and the system browser (Custom Tab) for the authorization step. **No AppAuth dependency.**
- Follow the flow documented in `docs/API_KNOWLEDGE.md` exactly as demonstrated in `poc/auth.py`: discovery → dynamic client registration → PKCE (S256) → authorization via system browser → redirect capture via an app-owned redirect URI → code exchange → refresh when expired.
- Keep all authentication code behind a small, stable interface (e.g. an `AuthRepository`) so the implementation can be swapped — including to AppAuth later — without touching feature code.
- The hand-rolled client **must** implement these security requirements:
  - PKCE with **S256 only** (the server rejects `plain`)
  - Cryptographically random `state` parameter, validated on the redirect callback
  - Tokens stored encrypted via **Android Keystore**; never in logs or debug reports (ADR-0006)
  - Authorization only via the **system browser / Custom Tab** — never an embedded WebView (ADR-0003, and the no-WebView-wrapping constraint)

## Consequences

**Positive:**
- No dependency with a dormant release cadence (last AppAuth release: December 2021).
- Coroutine-native API that fits the Kotlin/Compose stack without callback wrappers.
- Full control over the flow; the flow is simple, standard, and already proven in the PoC.
- The sensitive part (token encryption at rest) is hand-written either way, so the library would only have covered the comparatively standard parts.

**Negative:**
- We own the security-sensitive details: PKCE generation, state validation, redirect capture, refresh scheduling. Mistakes here are possible and must be covered by tests.
- Refresh scheduling, retry-on-401, and token-expiry handling are our code to maintain (interacts with ADR-0011 rate-limit handling).

## Alternatives Considered

- **AppAuth-Android** — rejected: last release 0.11.1 (December 2021) with an effectively dormant release cadence; callback-based API requiring coroutine wrappers; its benefits (battletested PKCE/state handling, `AuthState` auto-refresh) do not justify the dependency for a single-provider, conventional flow. Remains a viable swap-in later behind the same interface if the flow grows (e.g. additional providers).
- **Personal access token as the only login method** — already rejected in ADR-0003; it remains available as a fallback for advanced users.
