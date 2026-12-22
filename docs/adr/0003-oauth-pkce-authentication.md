# ADR-0003: OAuth 2.0 with PKCE for Authentication

- **Status:** accepted
- **Date:** 2026-12-22

## Context

Users need to authenticate with their Readwise account. There are two options:

1. **Personal access token** — user manually copies a token from readwise.io/access_token and pastes it into the app
2. **OAuth 2.0 with PKCE** — user logs in via a browser-based flow, the app receives tokens automatically

Manual token copying is error-prone and creates friction. The Readwise API supports a full OAuth 2.0 authorization server with dynamic client registration and PKCE.

## Decision

Use **OAuth 2.0 with PKCE** (Proof Key for Code Exchange) for authentication.

The flow:
1. App registers itself as an OAuth client (dynamic registration, one-time)
2. App opens the system browser to Readwise's authorization endpoint
3. User logs in with email/password or "Sign in with Amazon"
4. Readwise redirects back to the app with an authorization code
5. App exchanges the code for an access token + refresh token
6. App uses the refresh token to obtain new access tokens when they expire

**Critical detail:** OAuth tokens use `Authorization: Bearer <token>` header, while personal tokens use `Authorization: Token <token>`. The app must track which auth type is in use.

## Consequences

- **Better UX** — no manual token copying, familiar browser login flow
- **Secure** — PKCE prevents authorization code interception; refresh tokens avoid storing long-lived credentials
- **Token management complexity** — app must handle token refresh, store refresh token securely (Android Keystore)
- **Header format matters** — must use `Bearer` prefix for OAuth tokens, `Token` for personal tokens
- **Fallback available** — personal access token login can be offered as an alternative for advanced users
