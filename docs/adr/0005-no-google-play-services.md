# ADR-0005: No Dependency on Google Play Services

- **Status:** accepted
- **Date:** 2026-12-22

## Context

Google Play Services (GMS) is a proprietary background service on most Android devices that provides APIs for push notifications (FCM), location, analytics, billing, and device attestation. Many apps depend on it implicitly through Firebase or Google Play Services libraries.

Three concerns drive this decision:

1. **E-ink device compatibility** — Some Boox and other e-ink Android devices ship without GMS, especially non-Google-certified variants. Apps depending on GMS simply won't work on these devices.

2. **F-Droid compatibility** — F-Droid requires all dependencies to be FOSS. GMS and Firebase are proprietary and cannot be included in F-Droid builds.

3. **Ethical stance** — GMS is a vector for Google's ecosystem lock-in, background data collection, and surveillance capitalism. Avoiding it unless absolutely necessary is a deliberate ethical choice.

## Decision

**Do not depend on Google Play Services or any proprietary Google libraries.**

Specifically avoid:

| Google Service | What it does | Our alternative |
|---|---|---|
| Firebase Cloud Messaging (FCM) | Push notifications | Not needed — sync on app foreground (ADR-0010) |
| Firebase Analytics | Usage tracking | None — no analytics, privacy-respecting |
| Firebase Crashlytics | Crash reporting | ACRA (FOSS) or manual error logging |
| Google Play Billing | In-app purchases | Not needed — free app (ADR-0001) |
| Google Maps / Location | Maps, geolocation | Not needed |
| Play Integrity API | Device attestation | Not needed |
| Google Sign-In | OAuth via Google | Use Readwise OAuth directly (ADR-0003) |

### What we use instead

- **Networking:** Ktor or Retrofit (FOSS, no GMS dependency)
- **Local storage:** Room, DataStore (FOSS, part of Android Jetpack but not GMS)
- **Background work:** WorkManager (FOSS, part of Android Jetpack but not GMS)
- **OAuth flow:** Android Custom Tabs (part of AndroidX, not GMS) — opens the system browser for Readwise login

### Important distinction

**Android Jetpack (AndroidX) libraries are NOT Google Play Services.** Room, WorkManager, Compose, DataStore, etc. are FOSS libraries that ship as part of the app APK. They don't require GMS to be present on the device. GMS is the proprietary background service (`com.google.android.gms`) that includes FCM, location, games, etc.

## Consequences

**Positive:**

- **Works on all Android devices** — including de-Googled phones, custom ROMs (LineageOS, GrapheneOS), and GMS-free e-ink devices
- **F-Droid compatible** — can be distributed on F-Droid without issues
- **Privacy-respecting** — no background data collection, no tracking
- **Smaller APK** — no Firebase/Play Services SDK bloat
- **Ethical alignment** — doesn't reinforce Google's ecosystem lock-in
- **Simpler dependency tree** — fewer proprietary SDKs to manage

**Negative:**

- **No push notifications** — can't notify users of new articles in real-time (mitigated by sync-on-foreground; users open the app to read anyway)
- **Manual crash reporting** — need to implement or integrate a FOSS alternative (ACRA)
- **No Play Store billing** — can't charge for the app through Google Play (not needed — free app)
- **Potential future limitations** — if we later want features that typically use GMS (maps, push, etc.), we'll need FOSS alternatives or to reconsider

## Alternatives Considered

### Use GMS but provide a GMS-free variant

Rejected — maintains two codebases, doubles testing burden, and still legitimizes GMS dependency for the majority of users.

### Use Firebase for convenience

Rejected — Firebase is proprietary, requires GMS, and conflicts with the ethical stance. FOSS alternatives exist for every Firebase feature we might need.
