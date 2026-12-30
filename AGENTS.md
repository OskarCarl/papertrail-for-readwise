# AGENTS.md

Instructions for AI agents working on this project.

## Project Overview

**Papertrail** — a native Android app for reading Readwise Reader articles on e-ink devices (Boox). The app authenticates via OAuth 2.0, fetches articles from the Readwise Reader API v3, and presents them in an e-ink-optimized reading view.

**Current phase:** Prototyping. A Python proof of concept in `poc/` demonstrates the API integration. The Android app module exists at `app/` (minimal Compose placeholder with the e-ink theme), with the Gradle build root at the repository root (ADR-0028); feature implementation has not started.

## Repository Structure

```
papertrail/
├── README.md              # Project overview
├── AGENTS.md              # This file
├── AI_POLICY.md           # AI contribution policy
├── LICENSE                # MIT license
├── .gitignore             # Excludes credentials
├── .github/
│   └── pull_request_template.md  # PR template with mandatory checkboxes
├── settings.gradle.kts     # Gradle build root (ADR-0028)
├── build.gradle.kts        # Top-level Gradle plugins
├── gradle.properties       # Gradle JVM/build settings
├── gradlew, gradlew.bat    # Gradle wrapper (builds use this, never system Gradle)
├── gradle/                 # Wrapper jar + version catalog (libs.versions.toml)
├── app/                    # Android app module (Kotlin + Compose)
│   └── src/main/           # Manifest, Kotlin sources, res (launcher icons, values)
├── assets/
│   └── play-store/        # Play Store listing icon (512px)
├── docs/                  # GitHub Pages source + project docs
│   ├── API_KNOWLEDGE.md   # Readwise API reference (read this first!)
│   ├── logo/
│   │   └── logo.svg       # SVG master icon
│   ├── adr/               # Architecture Decision Records
│   ├── favicon.ico        # Web favicons (for GitHub Pages)
│   ├── site.webmanifest   # Web app manifest
│   ├── logo-description.md # Logo generation prompt
│   └── assets/            # Additional web assets
├── poc/                   # Python proof of concept (reference only)
│   ├── auth.py            # OAuth 2.0 + PKCE login flow
│   ├── reader.py          # CLI for browsing and reading articles
│   └── .papertrail.json   # Credentials (gitignored, never commit)
```

## Before Writing Any Code

1. **Read `docs/API_KNOWLEDGE.md`** — contains everything learned about the Readwise API: endpoints, field names, auth header formats, rate limits, and gotchas. Do not re-discover this.
2. **Read the ADRs in `docs/adr/`** — these define the architectural decisions. Don't contradict accepted ADRs without discussing first. ADRs are ordered so later ones build on earlier ones; start with ADR-0001 for the overview. **When working on any ADR (creating, proposing, or revising), first read `docs/adr/README.md`** — it contains the ADR index, format rules, acceptance policy, and immutability constraints.
3. **Reference `poc/` for implementation patterns** — the Python PoC demonstrates the OAuth flow, API client, and content retrieval. Use it as a reference when implementing the same logic in Kotlin. Do not modify the PoC unless fixing a bug.

## Key Constraints

### API Constraints (from docs/API_KNOWLEDGE.md)

- **Auth headers differ by token type:** Personal tokens use `Authorization: Token <token>`, OAuth tokens use `Authorization: Bearer <token>`
- **Content field is `html_content`** (not `html`) — requires `withHtmlContent=true` parameter
- **Rate limits are per-token:** 20 req/min for LIST, 50 req/min for CREATE. Each user has their own bucket.
- **Always handle `429` responses** — check `Retry-After` header, use exponential backoff
- **S3 URLs (`raw_source_url`) expire after ~1 hour** — don't cache them

### Legal Constraints (from docs/API_KNOWLEDGE.md)

- App must be **free** — no charging for access to Readwise content
- **No Readwise branding** — distinct name, no logos, no implied endorsement
- **Native app** — do not wrap Readwise web pages in a WebView
- **F-Droid compatible** — all dependencies must be FOSS, buildable without proprietary SDKs

### Platform Constraints (ADR-0005)

- **No Google Play Services (GMS)** — do not use Firebase, FCM, Play Billing, Play Integrity, or any `com.google.android.gms` dependency
- **Android Jetpack (AndroidX) is fine** — Room, WorkManager, Compose, DataStore are FOSS and don't require GMS
- **Must work on GMS-free devices** — some Boox/e-ink devices ship without Google Play Services

### Privacy Constraints (ADR-0006)

- **Zero analytics** — no Firebase, Mixpanel, Matomo, Plausible, or any telemetry SDK
- **No automatic crash reporting** — nothing phones home without explicit user action
- **Only feedback mechanism:** user-initiated "Report" button that opens the user's email client with pre-filled anonymized debug info
- **Debug logs must be anonymized** — no tokens, no personal data, no article content, no device identifiers

### Maintenance Philosophy (ADR-0007)

- **Per-domain toggles are the pressure valve** — when a site breaks, users toggle features off; we don't chase individual site fixes
- **Use existing FOSS libraries** — don't write custom parsers or extraction logic
- **Accept imperfection** — ~80% coverage is the goal, not 100%

### E-ink Constraints (ADR-0012)

- Minimize full screen refreshes (expensive on e-ink)
- High contrast only — no subtle grays or animations
- Large touch targets (48dp minimum, 56dp+ preferred)
- Sliders must have +/- buttons alongside the track
- No pull-to-refresh, no precision gestures, no hover states
- Page turn overlap is configurable (separate settings for reader view and WebView)

## Development

### Android App

The Gradle build root is the repository root; the app module lives in `app/` (Kotlin, Jetpack Compose; ADR-0004, ADR-0028). The SDK resolves from `ANDROID_HOME` in each plane — do **not** create `local.properties` (the workspace is shared between host and devcontainer, so no single `sdk.dir` is valid in both).

```bash
./gradlew assembleDebug                                        # build
./gradlew ktlintCheck                                          # lint Kotlin + Kotlin scripts
./gradlew ktlintFormat                                         # format using .editorconfig
adb install -r app/build/outputs/apk/debug/app-debug.apk      # install
adb shell am start -n app.papertrail.reader/.MainActivity   # launch
```

Run `pre-commit install --overwrite` once after cloning to install the staged-file pre-commit check (new devcontainers do this automatically). See DEVELOPMENT.md for the Zed formatter setup.

In the devcontainer these steps are Zed tasks (`.zed/tasks.json`); see DEVELOPMENT.md for the host/devcontainer split. Debug builds sign with the checked-in keystore `app/debug.keystore` (ADR-0026), so APKs from any plane are update-compatible — never use that key for release builds.

### Git Commits

Always include yourself as a co-author on git commits you create. Append a `Co-Authored-By` trailer with your name and email to the commit message, for example:

```
Co-Authored-By: Your Agent Name <your-agent@email>
```

### Python PoC (reference only)

The `poc/` directory contains a working Python implementation of the OAuth flow and API client. It exists as a reference for the Kotlin implementation — not as a tool to be maintained or extended. Credentials are stored in `poc/.papertrail.json` (gitignored).

## When Adding New Features

1. Read `docs/MVP_PROGRESS.md` to identify the relevant MVP requirements and current implementation status. Update the tracker when feature work changes that status, using git commits as evidence.
2. Check if an ADR covers this area — if not, propose one. **Read `docs/adr/README.md` first** for the index, format, acceptance policy, and immutability rules before creating or modifying any ADR.
3. Update `docs/API_KNOWLEDGE.md` if you discover new API behavior
4. Reference `poc/` for implementation patterns when building equivalent Kotlin code
