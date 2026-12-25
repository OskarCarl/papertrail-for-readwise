# ADR-0026: Checked-In Debug Keystore for Signature-Compatible Dev Builds

- **Status:** accepted
- **Date:** 2026-12-25
- **Amended by:** ADR-0028 (keystore location only: `android/app/debug.keystore` → `app/debug.keystore`)

## Context

The hybrid setup (DEVELOPMENT.md) builds the same workspace on different planes — host and devcontainer. Each plane generated its own debug keystore (`~/.android/debug.keystore`), so APKs from different planes were signed with different certificates and `adb install -r` failed with `INSTALL_FAILED_UPDATE_INCOMPATIBLE` when switching planes or recreating the container. Workarounds (per-plane keystore syncing, uninstall-before-install) add friction to the daily build-install-launch loop.

## Decision

Check the Android debug keystore into the repository at `android/app/debug.keystore` and wire it into the `debug` build type only, using the well-known Android debug credentials (store/key password `android`, alias `androiddebugkey`). Release builds are unaffected: no release signing config lives in the repo, and this key must never be used for release signing.

## Consequences

**Positive:**
- Any clone, host, devcontainer, or CI produces signature-compatible debug APKs; `adb install -r` works across planes with no keystore syncing or uninstall workarounds.
- New contributors and fresh containers work immediately.

**Negative:**
- Anyone can produce APKs signed as Papertrail debug builds. Accepted: debug builds are not a trust boundary, and the AOSP default debug key is public knowledge anyway. Release signing stays private and out of the repo.

## Alternatives Considered

- **Per-plane keystores with uninstall workarounds** — rejected: recurring friction, easy to hit accidentally.
- **Volume-mounted shared keystore** — rejected: extra setup per environment, not portable to CI or fresh clones.
