# ADR-0007: Maintenance Philosophy

- **Status:** proposed
- **Date:** 2026-12-22
- **Related:** All ADRs, especially ADR-0015 (WebView E-ink), ADR-0016 (Ad Blocking)

## Context

This app integrates with the evolving web — websites change constantly, APIs evolve, and filter lists update. Without clear principles, we risk signing up for an infinite maintenance treadmill: chasing broken sites, writing site-specific parsers, and patching CSS overrides for every domain that changes its layout.

The project is a personal/small-scale open-source effort. Maintenance burden directly impacts sustainability.

## Decision

Adopt a **low-maintenance philosophy** with the following principles:

### 1. Per-Domain Toggles Are the Pressure Valve

When a site breaks (e-ink preset, ad blocker), the user toggles the feature off for that domain. **We do not chase individual site fixes.**

- No site-specific CSS selectors
- No domain-specific JS patches
- No "fix requests" for individual websites
- The toggle IS the fix

### 2. Use Existing Libraries, Not Custom Implementations

For anything that interacts with the evolving web, prefer well-maintained FOSS libraries over custom code:

| Need | Use | Avoid |
|---|---|---|
| Ad block filter parsing | Existing FOSS engine (e.g., from Privacy Browser) | Writing our own EasyList parser |
| E-ink CSS/JS techniques | Adapt from InkPage (community-maintained) | Maintaining our own fork |
| Article extraction | Readwise server-side (for saves) | Building our own scraper |
| HTML body capture | `document.body.innerHTML` | Readability integration, site-specific parsers |

### 3. Auto-Update Where Possible

| What | How |
|---|---|
| Ad block filter lists | Auto-download from EasyList on a schedule |
| App dependencies | Standard Gradle dependency updates |
| OAuth endpoints | Discovered via `/.well-known/oauth-authorization-server` |

### 4. Accept Imperfection for the Long Tail

- The e-ink preset aims for **~80% of sites**, not 100%
- Ad blocking catches **most ads**, not all (no cosmetic filtering)
- Some sites will always be broken — that's fine
- "Works on most sites" is the goal, not "works on all sites"

### 5. External Dependencies Are Monitored, Not Chased

| Dependency | Monitoring approach |
|---|---|
| Readwise API | Watch their changelog; update client when they announce changes |
| Android WebView | Standard OS component; test on OS updates |
| Boox-specific APIs | Use standard Android APIs where possible; vendor APIs only when necessary |

### 6. What We Explicitly Won't Maintain

- Site-specific extraction rules for any domain
- Custom CSS fixes for individual websites
- A fork of InkPage or any other upstream project
- Custom ad-block filter lists (we use community lists)
- Workarounds for anti-adblock walls
- Support for sites that actively detect and block our WebView

## Consequences

**Positive:**

- **Sustainable** — the project doesn't become a second job
- **Predictable** — maintenance is limited to dependency updates and occasional API changes
- **User empowerment** — per-domain toggles give users control without requiring maintainer intervention
- **Community leverage** — we benefit from InkPage, EasyList, and other community-maintained resources

**Negative:**

- **Some sites won't work optimally** — users may need to toggle features off for certain domains
- **No white-glove support** — we won't fix individual site issues on request
- **Potential user frustration** — users expecting perfection may be disappointed
- **Reputation risk** — "it doesn't work on my favorite site" reviews are possible

## Alternatives Considered

### High-touch maintenance (fix every reported issue)

Rejected — unsustainable for a personal project. Leads to burnout and an ever-growing backlog of site-specific fixes.

### No WebView at all (external browser only)

Rejected — loses the integrated reading flow, save-to-Readwise FAB, and e-ink optimizations that make this app valuable.

### Strict allowlist (only support known-good sites)

Rejected — too restrictive; users should be able to open any link. Per-domain toggles provide the right balance.
