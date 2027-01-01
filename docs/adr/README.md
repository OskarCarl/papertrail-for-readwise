# Architecture Decision Records

This directory contains Architecture Decision Records (ADRs) for the Papertrail project.

## Format

Each ADR follows the format popularized by Michael Nygard:

- **Status:** proposed | accepted | deprecated | superseded
- **Supersedes / Amended by:** optional header links to related ADRs (rules in Immutability below)
- **Context:** What is the issue we're trying to address?
- **Decision:** What did we decide?
- **Consequences:** What are the trade-offs?

### Conciseness

Keep ADRs concise — around one page when practical — without omitting the decision, material trade-offs, or required cross-references.

- Use short paragraphs and bullets, and state each rationale only once.
- Limit **Context** to why the decision is needed, **Decision** to choices and constraints, **Consequences** to material trade-offs, and **Alternatives** to realistic options with brief rationales.
- Move detailed schemas, implementation steps, and test plans to linked documents unless they are essential to understand or verify the decision.

## Acceptance Policy

New ADRs are created with status **proposed**. An ADR must only be changed to **accepted** when a **maintainer** explicitly approves it. Do not mark an ADR as accepted on your own initiative — even if the decision seems uncontroversial or well-researched. Maintainers review and accept ADRs.

**Agent workflow:** before committing a new or revised ADR, ask the maintainer whether it should be committed as `accepted` or stay `proposed` — never commit an ADR, or rewrite a commit to change its status afterwards, without asking first. If the maintainer accepts, set `accepted` in the same commit everywhere the status appears: the ADR's status line, the index table, and any `Amended by` / `Superseded by` reference headers (dropping the `(proposed)` marker). If it stays `proposed`, keep the `(proposed)` markers on references.

The current maintainers are listed in [MAINTAINERS.md](../../MAINTAINERS.md). Additional maintainers are appointed by the existing maintainers and added there; appointed maintainers have the same acceptance authority as the project owner.

## Immutability

Once an ADR is **accepted**, its **decision content** — Context, Decision, Consequences, and Alternatives — must not be changed. Accepted ADRs are a historical record of the decision at that point in time. If a decision needs to be revisited, create a new ADR that **supersedes** or **amends** the old one.

### Allowed edits to accepted ADRs

Only header-level cross-reference maintenance is permitted on an accepted ADR:

1. **Supersession references** — add or update a `**Superseded by:**` or `**Amended by:**` header line pointing to the newer ADR. Use `Superseded by` when the new ADR replaces the decision entirely (status changes to `superseded`); use `Amended by` when only part of the decision changes (status stays `accepted`, and the note names the amended portion).
2. **Status transitions** — `accepted` → `superseded` or `accepted` → `deprecated`. Status never returns to `proposed`.

References to a still-`proposed` ADR are allowed but must be marked as such (e.g., `Amended by: ADR-0022 (proposed)`) until that ADR is accepted.

Nothing else may be edited: no rewrites of the Decision text, no updated Consequences, no new Alternatives. If the decision itself changes, the change lives in the new ADR — the old ADR keeps its original wording plus the reference note.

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
| [0029](0029-hand-rolled-oauth-pkce-client.md) | Hand-Rolled OAuth 2.0 + PKCE Client (No AppAuth Dependency) | accepted |

### Platform & Architecture

| # | Title | Status |
|---|---|---|
| [0008](0008-minimum-sdk-android-compat.md) | Minimum SDK and Android Version Compatibility | accepted |
| [0009](0009-view-definitions-system-ui.md) | View Definitions and System UI Behavior | accepted |
| [0010](0010-offline-first-local-caching.md) | Offline-First with Local Caching | accepted |
| [0011](0011-rate-limit-handling.md) | Rate Limit Handling Strategy | accepted |
| [0022](0022-per-category-pre-fetch-switches.md) | Per-Category Pre-fetch Switches (Including Later) | accepted |
| [0026](0026-checked-in-debug-keystore.md) | Checked-In Debug Keystore for Signature-Compatible Dev Builds | accepted |
| [0027](0027-target-sdk-35-android-15-device.md) | Target SDK 35 — Boox Go 10.3 Gen2 Runs Android 15 | accepted |
| [0028](0028-gradle-build-root-at-repository-root.md) | Gradle Build Root at Repository Root | accepted |
| [0030](0030-ktor-http-client-and-navigation-3.md) | Ktor HTTP Client and Navigation 3 for Screen Navigation | accepted |
| [0032](0032-article-cache-storage-and-paging.md) | Article Cache Storage Layout and Paging | accepted |
| [0036](0036-settings-prefetch-controls.md) | Settings and Prefetch Controls | accepted |

### Reading Experience

| # | Title | Status |
|---|---|---|
| [0012](0012-eink-optimized-reading.md) | E-ink Optimized Reading Experience | accepted |
| [0013](0013-image-processing-settings.md) | Image Processing Settings Page | accepted |
| [0021](0021-reader-view-image-loading.md) | Reader View Image Pre-fetching and Placeholders | accepted |
| [0024](0024-reader-view-rendering.md) | Reader View Rendering | accepted |
| [0034](0034-contextual-quick-settings-main-view.md) | Contextual Quick Settings in the Main View Menu | accepted |
| [0040](0040-reader-view-typography-settings.md) | Reader View Typography and Layout Settings | accepted |
| [0041](0041-reader-view-tap-regions-and-quick-settings.md) | Reader View Tap Regions and Quick Settings | accepted |
| [0042](0042-reader-view-typeface-families.md) | Reader View Typeface Families | accepted |
| [0045](0045-reader-view-form-text-preservation.md) | Reader View Form Text Preservation | accepted |
| [0047](0047-reader-view-page-frame-and-header.md) | Reader View Page Frame and Header | accepted |
| [0048](0048-reader-view-pagination-refinements.md) | Reader View Pagination Refinements | accepted |
| [0049](0049-reader-view-image-sizing-limits.md) | Reader View Image Sizing Limits | accepted |

### WebView

| # | Title | Status |
|---|---|---|
| [0014](0014-save-and-open-articles.md) | Save and Open Articles from Reader Links | accepted |
| [0015](0015-webview-eink-optimizations.md) | WebView E-ink Optimizations | accepted |
| [0016](0016-webview-ad-blocking.md) | Ad and Tracker Blocking in WebView | accepted |
| [0019](0019-webview-offline-info-box.md) | WebView Offline Info Box and Navigation Interception | accepted |

### Cross-Cutting

| # | Title | Status |
|---|---|---|
| [0017](0017-tag-editing.md) | Tag Editing | accepted |
| [0018](0018-connectivity-status-notifications.md) | Connectivity Detection and Status Notifications | accepted |
| [0020](0020-offline-save-queuing.md) | Offline Save Queuing | accepted |
| [0023](0023-secure-pre-fetching.md) | Secure Pre-fetching of Untrusted Web Content | accepted |
| [0025](0025-logout-account-data-lifecycle.md) | Logout and Account Data Lifecycle | accepted |
| [0031](0031-eink-control-styling.md) | E-ink Control Styling and Persistent Indicators | accepted |
| [0033](0033-verified-account-identity-and-account-page.md) | Verified Account Identity and Account Page | accepted |
| [0035](0035-eink-toast-messages.md) | E-ink Toast Messages | accepted |
| [0037](0037-eink-expansion-panels.md) | E-ink Expansion Panels | accepted |
| [0038](0038-eink-segmented-buttons.md) | E-ink Segmented Buttons | accepted |
| [0039](0039-debug-only-local-sample-authentication.md) | Debug-Only Local Sample Authentication | proposed |
| [0043](0043-about-page-and-license-notices.md) | About Page and Third-Party License Notices | accepted |
| [0044](0044-app-versioning.md) | App Versioning | accepted |
| [0046](0046-general-disabled-state-grayscale.md) | General Disabled-State Grayscale | accepted |
