# ADR-0030: Ktor HTTP Client and Navigation 3 for Screen Navigation

- **Status:** accepted
- **Date:** 2026-12-27
- **Relates to:** ADR-0004 (networking left open), ADR-0005 (no GMS), ADR-0008 (min SDK 29), ADR-0009 (four views), ADR-0029 (hand-rolled OAuth)

## Context

The login flow — the app's first feature — needs two choices earlier ADRs left open:

1. **HTTP client:** ADR-0004 says "Ktor or Retrofit" without choosing. OAuth (ADR-0029) and later Reader API v3 share one stack.
2. **Navigation:** no ADR covers routing between the four views of ADR-0009, the back stack, or process-death restoration. Navigation 3 is already declared in `gradle/libs.versions.toml`.

Token storage needs no decision here: ADR-0029 already mandates hand-rolled Android Keystore encryption; the `security-crypto` library's deprecation (1.1.0) confirms it.

## Decision

- **Ktor** (`ktor-client-android` + kotlinx.serialization) for all Readwise HTTP — OAuth now, API v3 next.
- **Navigation 3** (`navigation3-runtime`, `navigation3-ui`, `lifecycle-viewmodel-navigation3`) for all routing. Back stack as Compose state; the library owns back handling, per-entry ViewModels, and process-death restoration. Successful login clears the back stack so Back never returns to Login.

Both sit behind stable interfaces (`AuthRepository`, per-screen ViewModels) and remain swappable.

## Consequences

**Positive:** coroutine-native networking; back button, ViewModel cleanup, and state restoration are library behavior, not code we test; both FOSS, GMS-free, min-SDK-29 compatible.

**Negative:** Ktor adds its dependency tree; Navigation 3 is young (smaller knowledge base, API may evolve; upgrades need back-stack regression tests); routing correctness depends on the library.

## Alternatives Considered

- **Retrofit** — rejected: less coroutine-native; team has Ktor experience. Swappable behind repository interfaces.
- **Hand-rolled navigation (sealed class + `when`)** — rejected: back handling, restoration, and ViewModel scoping would be ours to implement and test, growing with each added view; migrating later means rewriting routing.
