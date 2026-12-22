# ADR-0004: Native Android with Kotlin and Jetpack Compose

- **Status:** proposed
- **Date:** 2026-12-22

## Context

We need to choose a technology stack for the Android app. Options include:

1. **Native Kotlin + Jetpack Compose** — Google's recommended modern Android stack
2. **Flutter** — cross-platform, single codebase
3. **React Native** — JavaScript-based cross-platform
4. **Python (Kivy/BeeWare)** — reuse existing Python prototype code

Constraints:
- Must be **F-Droid compatible** (fully FOSS, no proprietary dependencies)
- Must work well on **e-ink devices** (Boox runs customized Android)
- Target is **Android only** (Boox devices are Android-based)

## Decision

Use **native Android with Kotlin and Jetpack Compose**.

- **Language:** Kotlin
- **UI:** Jetpack Compose with Material Design 3 (customized for e-ink)
- **Architecture:** MVVM with Repository pattern
- **Local storage:** Room database + DataStore for preferences
- **Networking:** Ktor or Retrofit + kotlinx.serialization
- **Async:** Coroutines + Flow
- **Auth:** Android Keystore for token storage, Custom Tabs for OAuth flow

## Consequences

**Positive:**
- **F-Droid compatible** — Kotlin, Compose, and all Jetpack libraries are FOSS
- **Best e-ink support** — native Android gives full control over rendering, refresh modes, and hardware features specific to Boox devices
- **Performance** — native performance matters for page turning on e-ink
- **Platform integration** — proper Android features (share sheet, back button, lifecycle)
- **Long-term support** — Google's recommended stack, well-documented

**Negative:**
- **No code reuse from Python prototype** — must rewrite API client and auth in Kotlin
- **Android-only** — no iOS version (acceptable, target is Boox/e-ink Android devices)
- **Compose learning curve** — if unfamiliar with declarative UI
