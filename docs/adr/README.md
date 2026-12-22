# Architecture Decision Records

This directory contains Architecture Decision Records (ADRs) for the Papertrail project.

## Format

Each ADR follows the format popularized by Michael Nygard:

- **Status:** proposed | accepted | deprecated | superseded
- **Context:** What is the issue we're trying to address?
- **Decision:** What did we decide?
- **Consequences:** What are the trade-offs?

## Index

ADRs are ordered so that later ADRs reference earlier ones. ADR-0001 is a pure overview with no dependencies.

### Foundation

| # | Title | Status |
|---|---|---|
| [0001](0001-mvp-scope.md) | MVP Scope and Core Functionality | accepted |
| [0002](0002-rest-api-over-mcp.md) | REST API v3 over MCP | accepted |
| [0003](0003-oauth-pkce-authentication.md) | OAuth 2.0 with PKCE for Authentication | accepted |
| [0004](0004-native-android-kotlin-compose.md) | Native Android with Kotlin and Jetpack Compose | accepted |
| [0005](0005-no-google-play-services.md) | No Dependency on Google Play Services | accepted |
| [0006](0006-no-analytics-email-feedback.md) | No Analytics — User-Initiated Email Feedback Only | accepted |
| [0007](0007-maintenance-philosophy.md) | Maintenance Philosophy | accepted |

### Platform & Architecture

| # | Title | Status |
|---|---|---|
| [0008](0008-minimum-sdk-android-compat.md) | Minimum SDK and Android Version Compatibility | accepted |
| [0009](0009-view-definitions-system-ui.md) | View Definitions and System UI Behavior | accepted |
| [0010](0010-offline-first-local-caching.md) | Offline-First with Local Caching | accepted |
| [0011](0011-rate-limit-handling.md) | Rate Limit Handling Strategy | accepted |

### Reading Experience

| # | Title | Status |
|---|---|---|
| [0012](0012-eink-optimized-reading.md) | E-ink Optimized Reading Experience | accepted |
| [0013](0013-image-processing-settings.md) | Image Processing Settings Page | accepted |

### WebView

| # | Title | Status |
|---|---|---|
| [0014](0014-save-and-open-articles.md) | Save and Open Articles from Reader Links | accepted |
| [0015](0015-webview-eink-optimizations.md) | WebView E-ink Optimizations | accepted |
| [0016](0016-webview-ad-blocking.md) | Ad and Tracker Blocking in WebView | accepted |

### Cross-Cutting

| # | Title | Status |
|---|---|---|
| [0017](0017-tag-editing.md) | Tag Editing | accepted |
