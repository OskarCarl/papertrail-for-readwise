# ADR-0043: About Page and Third-Party License Notices

- **Status:** accepted
- **Date:** 2026-12-30
- **Related:** ADR-0005, ADR-0009, ADR-0012, ADR-0030, ADR-0031, ADR-0037, ADR-0042

## Context

Settings needs offline app/developer/repository information and required notices for distributed libraries and fonts. Manual maintenance is error-prone for transitive dependencies, while fonts and other non-Gradle assets need explicit attribution. License UI must also satisfy Papertrail's e-ink requirements and remain GMS-free.

## Decision

- Add a full-width **About** button below the Settings panels with 16dp separation. Match the expansion-header styling, but use a trailing outlined right/forward arrow (RTL-mirrored), immediate press inversion, no animation, and button semantics. It navigates rather than joining the single-open accordion.
- Add a Navigation 3 `AboutRoute`; Back returns to Settings, system bars remain visible, and transitions have no animation. Show the app name, package-provided version name/code, description, developer Oskar Carl, repository link, and Papertrail's MIT license. Open external links only on explicit user action via `ACTION_VIEW`; use no WebView, automatic requests, or personal data.
- Add an initially collapsed **Third-party licenses** item using the shared expansion pattern and `rememberSaveable`. Bundle offline notices with name/version, copyright, license, full required text, and source URL where required. Use one scrolling container without nested scrolling.
- Use the **AboutLibraries Android plugin and core**, with custom Compose UI rather than its Material 3 UI. Generate variant-aware release runtime metadata into a packaged resource. Maintain checked-in additions/overrides for ADR-0042 fonts, native assets, and missing/incorrect POM metadata. Preserve the resource during AGP 9 shrinking and generate offline without remote fetches.
- Choose a stable AboutLibraries version compatible with the existing platform; avoid incidental upgrades. Review notices whenever dependencies or assets change—automation does not guarantee completeness.

## Consequences

**Positive:** Less manual transitive-dependency maintenance, explicit font/asset attribution, and offline FOSS/GMS-free notices with accessible e-ink rendering.

**Negative:** Added build/runtime dependencies, custom UI testing, manual asset curation, release compliance review, and platform-version compatibility constraints.

## Alternatives

- **Stock AboutLibraries Material UI:** Does not guarantee e-ink styling and interaction.
- **Google OSS licenses:** Requires prohibited proprietary GMS (ADR-0005).
- **Manual-only notices:** Transitive dependency drift makes them unreliable.
- **Cash App Licensee:** Useful optional license validation, but not an offline notices UI; it cannot replace AboutLibraries.
