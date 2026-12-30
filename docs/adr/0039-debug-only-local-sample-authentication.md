# ADR-0039: Debug-Only Local Sample Authentication

- **Status:** proposed
- **Date:** 2026-12-30
- **Related:** ADR-0003, ADR-0025, ADR-0026, ADR-0029, ADR-0032, ADR-0035

## Context

Debug builds need a repeatable offline account and a small deterministic article cache for UI development without consuming Readwise rate limits or synchronizing a developer's library. This must not become an authentication bypass or include fixture code in release builds. Account switching must also preserve the account-boundary wiping and fail-closed behavior required by ADR-0025 and ADR-0033.

## Decision

- Debug variant factories may decorate the production `AuthRepository` with a local-sample implementation and install the sample article repository. Release uses the undecorated OAuth repository and supplies no alternative login action.
- In debug builds only, long-pressing **Sign in with Readwise** for **2 seconds** creates a persistent local-only profile. An ordinary press still starts real OAuth. The local profile uses no tokens or network profile requests.
- Creating or restoring the sample account serializes authentication mutations, wipes the previous account and article cache, then seeds only the deterministic sample fixtures. A persisted local-account marker blocks real token access while restoration is pending. Logout wipes the sample account and cache.
- The debug implementation and fixtures live in `testFixtures`, which is included only in the `debug` and `test` source sets. Debug and release variant factories provide the authentication decoration and long-press action; release must not package the fixture implementation, sample data, or debug feedback strings.
- Success and failure are reported through the shared app-level `EinkToast`, which remains visible across destinations, defers to higher-priority screen toasts, and follows ADR-0035 timing and placement rules. Debug-only feedback strings need not be localized release resources.

## Consequences

**Positive:** UI work can use a reproducible offline session and cache while real OAuth remains available in debug builds. Source-set wiring keeps the bypass out of release, and explicit account wiping prevents sample data from being attributed to a real account.

**Negative:** Triggering sample login in a debug build deliberately destroys the current debug account's local session and cache. Release isolation depends on variant source-set wiring and should be checked when that wiring changes. The custom long-press path is intended for this debug gesture and does not add keyboard/D-pad long-press activation.

## Alternatives Considered

- **Use a runtime debug flag in the shared implementation:** Rejected because fixture and bypass code could remain packaged in release even when disabled.
- **Synchronize the developer's full library for the sample account:** Rejected because it is slow, consumes rate limits, and is unnecessary for deterministic UI development.
- **Use a system Toast for setup feedback:** Rejected because feedback must follow the shared e-ink toast rules in ADR-0035.
