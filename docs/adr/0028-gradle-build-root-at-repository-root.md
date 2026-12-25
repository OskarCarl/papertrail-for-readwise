# ADR-0028: Gradle Build Root at Repository Root

- **Status:** accepted
- **Date:** 2026-12-25
- **Amends:** ADR-0026 (Checked-In Debug Keystore) — keystore location only

## Context

The Android Gradle build originally lived in `android/` (build root) with the app module at `android/app/`, while the editor workspace root — and the devcontainer workspace — is the repository root. Tooling that assumes the build root equals the workspace root could not import the build: JetBrains' kotlin-lsp reported "no supported build system found in the project root" and skipped the import entirely. Workarounds exist (e.g. kotlin-lsp `initializationOptions` pointing at `android/`, verified working), but each tool needs its own non-standard configuration.

The nesting had no technical justification: the repository root already contains non-Android content (`docs/`, `poc/`, `assets/`) that coexists without conflict with a Gradle build, and the flat layout is the convention Android tooling (kotlin-lsp default discovery, Android Studio, F-Droid) expects.

## Decision

- Move the Gradle build root from `android/` to the **repository root**: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradlew`/`gradlew.bat`, and `gradle/` (wrapper jar + version catalog) now live at the root.
- Move the app module from `android/app/` to **`app/`**; `include(":app")` in `settings.gradle.kts` is unchanged.
- Build and install commands run from the repository root: `./gradlew assembleDebug`; the debug APK is at `app/build/outputs/apk/debug/app-debug.apk`.
- **Amends ADR-0026 only in the keystore location**: `android/app/debug.keystore` → `app/debug.keystore`. The checked-in-keystore decision, the well-known debug credentials, and the debug-build-type-only wiring are unchanged.
- SDK resolution is unchanged: `ANDROID_HOME`/`ANDROID_SDK_ROOT` per plane, no `local.properties` (the rule now applies at the repository root).

## Consequences

**Positive:**
- Standard Android repository layout; kotlin-lsp imports the build with default discovery — no per-tool configuration.
- Simpler Zed tasks and documentation: no `cd android` prefix anywhere.
- One obvious place to run builds from, in every plane (host, devcontainer, CI).

**Negative:**
- All paths referencing `android/` in docs and ADRs had to be updated; ADR-0026 required a header-level amendment.
- Existing build outputs under the old paths are stale (gitignored; removed during the move) — the first build after pulling recreates them.

## Alternatives Considered

- **Keep the nesting and configure each tool** (e.g. kotlin-lsp `initializationOptions` with a project entry pointing at `android/`) — rejected: verified to work, but every tool needs its own fragile, non-standard configuration, and new tools will keep hitting the same wall.
- **Move the build root up but keep the module at `android/app/`** via a `projectDir` mapping — rejected: leaves a vestigial `android/` directory containing only `app/` and keeps a non-standard layout.
