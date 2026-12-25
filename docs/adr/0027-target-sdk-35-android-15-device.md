# ADR-0027: Target SDK 35 — Boox Go 10.3 Gen2 Runs Android 15

- **Status:** accepted
- **Date:** 2026-12-25
- **Amends:** ADR-0008 (Minimum SDK and Android Version Compatibility)

## Context

ADR-0008 recorded the target device (Boox Go 10.3 Gen2) as running Android 13 (API 33), including a device-table row listing the Go 10.3 Gen2 under Android 13. That figure was a mix-up between the Go 10.3 Gen 1 and Gen 2: the Gen 2 device (model `Go103_2Lumi`) runs **Android 15 (API 35)** natively, verified over adb (`ro.build.version.sdk=35`). No firmware update occurred — ADR-0008's device data was simply wrong for the Gen 2.

Two consequences:

1. Sideloading an app whose `targetSdk` is well below the device's OS version triggers an "app built for an older version" warning on the device. With `targetSdk 33` on an API 35 device, that warning applies.
2. Apps targeting SDK 35+ get **enforced edge-to-edge** on Android 15: content draws behind the system bars and the opt-out is ignored, so layouts must handle window insets correctly.

## Decision

- Raise `targetSdk` from 33 to **35** (the device's API level). `minSdk` stays **29** per ADR-0008 — wide e-ink hardware support is unchanged; this decision deliberately does not raise the minimum.
- `compileSdk` stays **36** (required by current AndroidX dependencies).
- The app already calls `enableEdgeToEdge()` and applies insets via `Scaffold`/`innerPadding`, so enforced edge-to-edge requires no layout changes; verify visually on the API 35 device and the API 33 emulator after the bump.

## Consequences

**Positive:**
- No "built for an older version" warning when installing on the Boox.
- The app opts into the behavior of the OS it actually runs on.

**Negative:**
- Android 15 behavior changes apply (notably enforced edge-to-edge); each future targetSdk bump needs a visual pass on real hardware.
- The testing matrix now spans API 29 (min) to 35 (target); the API 33 emulator remains useful as an intermediate data point.

## Alternatives Considered

- **Keep targetSdk 33** — rejected: the sideload warning on the device is exactly the friction this change removes.
- **Raise minSdk toward 35** — rejected: would exclude older Boox hardware still in use, contradicting ADR-0008's wide-support goal. Raising the target does not require raising the minimum.
