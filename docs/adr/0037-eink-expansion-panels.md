# ADR-0037: E-ink Expansion Panels

- **Status:** accepted
- **Date:** 2026-12-30
- **Amends:** ADR-0012 (one disabled-switch grayscale exception) and ADR-0031 (expansion-panel geometry and disabled-switch styling)
- **Amended by:** ADR-0046 (general disabled-item styling only)
- **Related:** ADR-0009, ADR-0036

## Context

Settings will gain more sections, so always-visible content would make the screen unnecessarily long. ADR-0012 prefers inline expansion over dialogs, but the existing control rules do not define expansion-panel geometry, expansion state, or headers containing a category switch. Clear separation cannot rely on background shading on e-ink. A narrow disabled-state exception is also needed without weakening text contrast.

## Decision

- Use a **single-open accordion** for Settings: at most one section is expanded, all sections may be collapsed, and View Settings is initially expanded. Expansion is immediate, with no animation. Remember expansion across recreation and navigation as transient UI state, not as a persisted app setting.
- Panels have a white fill, a 1dp black outer border, an 8dp radius on every corner in both states, and no shadow. Maintain at least 8dp clearance from surrounding content and a uniform 16dp gap between panels; expanded panels do not acquire special margins or square shared edges.
- Headers are bold, at least 56dp high, and grow for wrapped text or larger fonts. Use 16dp internal horizontal padding. An outlined arrow sits at the trailing edge with 16dp clearance from the border and points down when collapsed and up when expanded.
- An optional category switch sits immediately before the arrow, right-aligned, with 16dp separation from the title, arrow, and other controls. Its own target is at least 56dp high and wide enough to avoid precision tapping. The remaining header row is one expansion target; the switch is a separate sibling target, never a nested clickable inside the expansion button.
- Expansion is independent of the category switch's checked and enabled states. Turning a category Off or disabling its switch does not collapse or lock the header. Expanded contents remain visible but become non-interactive when their category is Off or unavailable; subordinate values are retained. Collapsing or expanding never changes setting values.
- A full-width 1dp black separator inside the outer border divides an expanded header from its contents. Item dividers follow ADR-0031 and no divider follows the final item.
- Header and switch presses use immediate black/white inversion only on their own targets. Borders do not change width, and there are no ripples, hover states, or expansion/scroll animations.
- Expose the header as a button with expanded/collapsed state, the category control as a separately labelled switch with enabled state, and collapsed content as absent from accessibility traversal. Focus order follows the visible header, switch, then content. Disabled controls expose disabled semantics and have no pressed state.
- **Limited grayscale exception within expansion panels:** only the graphic of a disabled switch may use light gray, defined as 33% black on white (approximately `#AAAAAA`). Panel labels and other readable content remain pure black. Do not introduce gray text, panel fills, borders, shadows, or additional gray levels in expansion panels. Enabled switches and all other expansion-panel controls remain pure black and white under ADR-0012 and ADR-0031.

## Consequences

**Positive:** Sections are compact without hiding retained values, uniform gaps make content ownership clear, and separate header/switch targets avoid accidental toggles. The single gray level communicates unavailable controls without reducing label readability.

**Negative:** Custom expansion and accessibility semantics require testing with TalkBack, keyboard/D-pad input, large fonts, and small screens. Disabled contents still consume space when expanded, and the grayscale exception must remain narrowly scoped to avoid eroding the e-ink contrast rules.

## Alternatives Considered

- **Hide disabled contents:** Rejected because it causes layout jumps and conceals retained values.
- **Shade disabled panel labels or entire rows:** Rejected within expansion panels because readable text must retain full contrast and large gray areas increase visual noise and ghosting.
- **Nest the category switch inside the header button:** Rejected because nested interactive semantics are ambiguous and conflict with Angular Material's accessibility guidance.
- **Animated Material expansion or expanded-only margins:** Rejected because motion and changing gaps conflict with immediate, predictable e-ink interaction.
