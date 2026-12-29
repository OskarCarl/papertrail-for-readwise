# ADR-0034: Contextual Quick Settings in the Main View Menu

- **Status:** accepted
- **Date:** 2026-12-29
- **Amends:** ADR-0031 (binary quick-setting controls and Main View menu grouping only)
- **Related:** ADR-0012, ADR-0031

## Context

The Main View needs occasional controls and actions without adding permanent buttons to the bottom bar or consuming article-list space. Binary settings also need a clearer checked state than the underline used for single-choice tabs. Manual refresh is infrequent and does not justify a persistent bottom-bar action.

## Decision

- Put contextual Main View quick settings and the manual Refresh action in the bottom-right overflow menu, before persistent destinations and actions.
- Place these occasional controls at the top of the menu, followed by an inset (non-full-width) horizontal separator and then the persistent menu items. Refresh is available in every location; the Feed's Unread only setting precedes it.
- Present binary quick settings as proper switches rather than tab-style selection underlines. The whole row remains a large touch target and exposes switch semantics; the switch itself is non-animated and uses the app's black-and-white e-ink palette.
- Keep single-choice location tabs and their selection underlines unchanged. This amends only ADR-0031's presentation rule for binary quick settings and adds the Main View menu grouping rule.

## Consequences

**Positive:** Occasional controls and actions do not reduce article-list space or crowd the bottom bar. Their grouping makes the distinction from persistent actions clear, and switches expose binary state unambiguously.

**Negative:** Quick settings and Refresh are less discoverable inside the overflow menu, and the additional menu grouping adds some vertical height.

## Alternatives Considered

- **Inline controls above the article list:** Rejected because they consume reading space and mix list-specific settings with status messages.
- **Additional persistent bottom-bar buttons:** Rejected because they crowd smaller screens and give occasional settings and actions the same prominence as frequent actions.
- **Selection underlines for binary settings:** Rejected because underlines communicate tab selection less clearly than a switch communicates on/off state.
