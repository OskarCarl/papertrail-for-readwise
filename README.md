# Papertrail

<img src="docs/logo/logo-readme.png" alt="Papertrail logo" width="128" height="128" align="right" />

A native Android app for reading [Readwise Reader](https://readwise.io/read) articles on e-ink devices (Boox, reMarkable, etc.). Designed for a comfortable, distraction-free reading experience optimized for e-ink displays.

## Goals

- **Comfortable reading on e-ink** — optimized typography, contrast, and page turning for e-ink displays
- **Offline-first** — download articles for reading without a network connection
- **Full Readwise Reader integration** — browse inbox, later, archive, and feed; read full article content
- **Free and open source** — available on F-Droid and Google Play at no cost
- **Privacy-respecting** — no ads, no analytics, no tracking

## Current State

This project is in the **prototyping phase**. A Python proof of concept in [`poc/`](poc/) demonstrates the core API integration (OAuth login, article fetching, content retrieval). It serves as a reference for the upcoming Kotlin implementation.

The Android app module exists at [`app/`](app/) with the Gradle build root at the repository root (ADR-0028) — a minimal Jetpack Compose placeholder with the e-ink theme (ADR-0012) and a checked-in debug keystore (ADR-0026). Feature implementation (OAuth, article list, reader view) has not started; see [docs/adr/](docs/adr/) for the architectural decisions that guide it.

## Documentation

| Document | Description |
|---|---|
| [docs/API_KNOWLEDGE.md](docs/API_KNOWLEDGE.md) | Everything learned about the Readwise Reader API — endpoints, fields, auth, rate limits, gotchas |
| [docs/adr/](docs/adr/) | Architecture Decision Records — core functionality and technical choices |
| [AGENTS.md](AGENTS.md) | Instructions for AI agents working on this project |
| [AI_POLICY.md](AI_POLICY.md) | Policy for AI-assisted contributions |

## Proof of Concept

The [`poc/`](poc/) directory contains a Python reference implementation:

| File | Description |
|---|---|
| `poc/auth.py` | OAuth 2.0 login with PKCE — browser-based authentication |
| `poc/reader.py` | CLI for browsing and reading articles |

Credentials are stored in `poc/.papertrail.json` (gitignored).

## License

[MIT License](LICENSE) — Copyright 2026 Oskar Carl.

## Contributing

Contributions are welcome. Please read the [AI Policy](AI_POLICY.md) before submitting — AI tools are welcome for code generation, but all communication (issues, PRs, comments) must be in your own voice, and you must fully understand what you submit.

## Testing

This app is tested in the **Android emulator** (API 33) and on a physical **Boox Go 10.3 Gen2** (Android 15, API 35). Other e-ink devices are not available for testing.

**Found an issue on a different device?** Please provide an expressive bug report — I can't reproduce problems on hardware I don't have. Include:

- Device model and Android version
- Steps to reproduce
- Expected vs. actual behavior
- Screenshots or screen recordings if possible
- Any relevant log output

The more detail you provide, the better the chance of fixing it without access to your device.

## Branding

The Papertrail icon is pure black on pure white — designed for e-ink displays.

| Asset | Location |
|---|---|
| SVG master | [`docs/logo/logo.svg`](docs/logo/logo.svg) |
| README icon (light/dark themes) | [`docs/logo/logo-readme.png`](docs/logo/logo-readme.png) |
| Android launcher icons | [`app/src/main/res/`](app/src/main/res/) |
| Play Store icon (512px) | [`assets/play-store/icon-512.png`](assets/play-store/icon-512.png) |
| Web favicons & manifest | [`docs/`](docs/) (for GitHub Pages) |

**App names:** "Papertrail" on the launcher, "Papertrail for Readwise" on the Play Store listing.

## Acknowledgments

- **[InkPage](https://github.com/wyh0626/inkpage)** (MIT licensed) — reference for e-ink web rendering techniques used in the WebView preset (ADR-0015). InkPage transforms web pages into calm black-on-white for e-ink displays.
