# ADR-0008: Minimum SDK and Android Version Compatibility

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0004 (Native Android), ADR-0012 (E-ink Reading), ADR-0013 (Image Processing)
- **Amended by:** ADR-0027

## Context

E-ink devices frequently run older Android versions than mainstream phones. Boox/Onyx devices specifically:

| Device era | Android version | API level |
|---|---|---|
| Older Boox (Max Lumi, etc.) | Android 10 | 29 |
| Mid-range Boox (Note Air2, etc.) | Android 11 | 30 |
| Current Boox (Go 10.3 Gen2, Go 7 BW, etc.) | Android 13 | 33 |

Our target device (Boox Go 10.3 Gen2) runs **Android 13 (API 33)**. We set minimum SDK to **API 29 (Android 10)** to support the widest range of e-ink hardware, including older Boox devices still in use.

## Decision

Set **minimum SDK to API 29 (Android 10)** and audit all planned dependencies for compatibility.

### Compatibility Audit

| Feature / Library | Min API | Status on API 29+ | Notes |
|---|---|---|---|
| Jetpack Compose | 21 | OK | Material 3 works on API 21+ |
| Room Database | 14 | OK | — |
| WorkManager | 14 | OK | — |
| DataStore | 14 | OK | — |
| WebView `shouldInterceptRequest` | 11 | OK | — |
| WebView `evaluateJavascript` | 19 | OK | — |
| Custom Tabs (OAuth) | 14 | OK | Via AndroidX Browser |
| Ktor / Retrofit | 21 | OK | — |
| Kotlin Coroutines | 21 | OK | — |

### Known Concerns

#### 1. Boox Vendor APIs (ADR-0012)

ADR-0012 mentions "Boox exposes refresh modes via system APIs." These are **proprietary vendor APIs** that:
- Vary by device model and Android version
- May require the Onyx/Boox SDK (potentially proprietary, F-Droid concern per ADR-0005)
- Are not guaranteed to be consistent across Android 10/11/13

**Mitigation:** Use standard Android APIs wherever possible. Treat Boox refresh mode control as a progressive enhancement — if the vendor API is available, use it; otherwise fall back to standard full refreshes. Do not make vendor APIs a hard dependency.

#### 2. RenderScript Deprecation (ADR-0013)

RenderScript was **deprecated in API 31 (Android 12)** and may be removed in future versions. ADR-0013 specifies **GLES shaders or CPU-based processing** for image processing, avoiding RenderScript entirely. GLES 2.0 is available on API 8+, so this works on all target devices.

#### 3. Edge-to-Edge and Window Insets

Newer Android versions (14+) changed edge-to-edge behavior. On older versions (10/11), the status bar and navigation bar handling is different.

**Mitigation:** Use AndroidX WindowInsetsCompat for consistent inset handling across versions. Test on both Android 10 and Android 13+ devices.

### What We Avoid

- No APIs introduced after API 29 (Android 10)
- No RenderScript (deprecated)
- No hard dependency on Boox/Onyx vendor SDKs
- No Google Play Services APIs (per ADR-0005)

## Consequences

**Positive:**

- **Wide device support** — works on Android 10 through 13+, covering virtually all Boox devices
- **Future-proof** — avoiding deprecated APIs (RenderScript) means less migration work later
- **F-Droid compatible** — no vendor SDK dependencies

**Negative:**

- **No latest Android features** — can't use APIs introduced in Android 12+ (e.g., Material You dynamic colors, some newer privacy features)
- **Boox refresh modes may be limited** — without vendor SDK, we rely on standard Android refresh behavior
- **Testing burden** — must test on both older (Android 10/11) and newer (Android 13+) devices

## Alternatives Considered

### Minimum SDK 30 (Android 11)

Rejected — would exclude older Boox devices still in use. API 29 covers significantly more hardware.

### Minimum SDK 21 (Android 5)

Rejected — unnecessarily broad. Very few e-ink devices run Android 5-9. API 29 is the practical floor for e-ink hardware.

### Use Boox vendor SDK for refresh modes

Rejected as a hard dependency — conflicts with ADR-0005 (no proprietary dependencies) and ADR-0007 (maintenance philosophy). Use as optional enhancement only.
