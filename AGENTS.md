# AGENTS.md

Instructions for AI agents working on this project.

## Project Overview

**Papertrail** is a native Android app for reading Readwise Reader articles on e-ink devices (Boox). It uses OAuth 2.0 and the Readwise Reader API v3.

**Current phase:** Prototyping. OAuth login is implemented; browsing, offline reading, reading progress, and account lifecycle are partial. Reader View and production Reader API synchronization are not implemented. See `docs/MVP_PROGRESS.md` for current status and remaining MVP work.

## Project Map

- `app/` — Android app module (Kotlin + Jetpack Compose); Gradle build root is the repository root.
- `docs/API_KNOWLEDGE.md` — Readwise API endpoints, fields, authentication, rate limits, and gotchas.
- `docs/adr/` — Architecture Decision Records; start with ADR-0001 for the overview.
- `docs/MVP_PROGRESS.md` — MVP requirements, implementation status, and commit evidence.
- `poc/` — Python OAuth/API reference implementation; do not modify except to fix bugs. Credentials in `poc/.papertrail.json` are gitignored: never commit them.
- `docs/DEVELOPMENT_QUICKREF.md` — routine build, lint, install, launch, and adb commands.
- `DEVELOPMENT.md` — full contributor setup, devcontainer internals, and troubleshooting.

## Feature Workflow

1. Read `docs/MVP_PROGRESS.md` for the relevant requirements and current status. Update it when feature work changes that status, using git commits as evidence.
2. Before writing code, read `docs/API_KNOWLEDGE.md` and the ADRs relevant to the area being changed. Do not re-discover documented API behavior or contradict accepted ADRs without discussing it first; update the API document when new behavior is discovered.
3. Before creating, proposing, or revising an ADR, read `docs/adr/README.md` for the index, format, acceptance policy, and immutability rules. Propose an ADR if no existing one covers the area.
4. Use `poc/` as the reference for equivalent Kotlin OAuth, API client, and content-retrieval patterns.

## Non-Negotiable Constraints

### API

- Personal tokens use `Authorization: Token <token>`; OAuth tokens use `Authorization: Bearer <token>`.
- Article HTML is `html_content`, requested with `withHtmlContent=true`.
- Rate limits are per-token: 20 req/min for LIST and 50 req/min for CREATE. Always handle `429` using `Retry-After` and exponential backoff.
- S3 URLs in `raw_source_url` expire after about one hour; do not cache them.

### Legal, Platform, and Privacy

- **Legal:** The app must be free, use distinct naming without Readwise branding or implied endorsement, remain native (no Readwise WebView), and be F-Droid compatible with FOSS dependencies buildable without proprietary SDKs.
- **Platform (ADR-0005):** No Google Play Services or `com.google.android.gms` dependencies, including Firebase, FCM, Play Billing, and Play Integrity. AndroidX/Jetpack is allowed. The app must work on GMS-free devices.
- **Privacy (ADR-0006):** Zero analytics/telemetry and no automatic crash reporting. The only feedback mechanism is a user-initiated Report button opening the user's email client with pre-filled anonymized debug info. Debug logs must exclude tokens, personal data, article content, and device identifiers.

### Maintenance and E-ink

- **Maintenance (ADR-0007):** Use per-domain toggles rather than chasing individual site fixes, prefer existing FOSS libraries over custom parsers or extraction logic, and accept roughly 80% coverage rather than pursuing perfection.
- **E-ink (ADR-0012):** Minimize full refreshes; use high contrast without subtle grays or animations; provide 48dp minimum (56dp preferred) touch targets and +/- buttons beside sliders; avoid pull-to-refresh, precision gestures, and hover states; make page-turn overlap configurable separately for Reader View and WebView.

## Development

- Use the checked-in `./gradlew`, never system Gradle. The SDK resolves from `ANDROID_HOME` in each plane; do **not** create `local.properties` because the workspace is shared between host and devcontainer.
- See `docs/DEVELOPMENT_QUICKREF.md` for routine build, lint, formatting, install, launch, pre-commit, and adb commands. Use `DEVELOPMENT.md` only for initial setup, environment changes, and troubleshooting.
- Debug builds use the checked-in `app/debug.keystore` (ADR-0026) so APKs from either plane are update-compatible. **Never use that key for release builds.**

## Git Commits

Always append a `Co-Authored-By` trailer with your name and email to commits you create, for example: `Co-Authored-By: Your Agent Name <your-agent@email>`.
