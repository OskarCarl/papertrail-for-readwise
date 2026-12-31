# ADR-0038: E-ink Segmented Buttons

- **Status:** accepted
- **Date:** 2026-12-30
- **Amends:** ADR-0012 (disabled segmented-content and stroke grayscale exception only) and ADR-0031 (segmented-button geometry, selection indicators, and disabled styling only)
- **Amended by:** ADR-0046 (generalizes disabled grayscale beyond segmented buttons)
- **Related:** ADR-0036, ADR-0037

## Context

Material 3 segmented buttons can make a small set of related choices more direct than a menu. The Feed prefetch choice between None, Unread, and All is one example, but the control should be reusable. Existing control rules do not define segmented-button geometry or checkmark selection, and selected checkmarks increase the width that must fit on smaller screens and at larger font sizes.

## Decision

- Use Material 3-style segmented buttons for related choices when their worst-case layout fits. Each instance is explicitly single-select or multi-select: single-select allows one chosen segment, while multi-select allows several to be chosen simultaneously. The setting defines whether an empty selection is valid.
- Use a white fill and pure black content while enabled, with a 1dp black outer border and 100% corner rounding (a pill at the control's height), matching fully rounded buttons such as Back. Straight, full-height 1dp black dividers of the same width as the outer border appear between adjacent segments while enabled. Clip contents to the outer shape; use no shadow. Disabled strokes follow the limited exception below.
- Show an outlined checkmark next to the label of every chosen segment. Selected segments do not use a persistent filled background. The checkmark is decorative and does not replace the accessible label. These checkmarks replace ADR-0031's underline indicator inside segmented buttons only.
- **Limited disabled grayscale exception:** when a category switch disables the whole segmented button, render its segment labels, selected checkmarks, outer pill border, and internal dividers in the shared disabled-content shade of 33% black on white (approximately `#AAAAAA`). The separate setting label remains pure black. All segments remain non-interactive and expose disabled semantics. This deliberately overrides the no-shaded-text and pure-black-control/stroke rules for disabled segmented content and strokes only; do not extend it to other text, fills, strokes outside this control, or additional gray levels.
- Measure the widest allowed selection combination at the current font and display sizes, including every visible checkmark, label, padding, divider, and border. The control must fit its available on-screen width in that state, not merely in its current state. Reserve checkmark space or otherwise prevent selection changes from causing clipping or overflow. For a labeled setting, keep the label at the leading edge and the segmented control at the trailing edge on the same row; include the visible label and its spacing in the fit measurement. The menu fallback uses the same leading-label/trailing-control alignment.
- Segment targets are at least 48dp high and wide enough for their worst-case content without precision tapping. Compact presentations such as Settings use 48dp rather than 56dp; larger text may increase the height. A segment press immediately inverts only that segment to white content on black. Borders do not change width; there are no ripples, hover states, or selection animations.
- If the widest allowed state does not fit, use the existing tap-activated menu under ADR-0031 as the usual fallback. Do not clip or truncate labels, introduce horizontal scrolling, or shrink text or targets below their minima to preserve a segmented button. Another presentation is allowed when all choices remain readable, accessible, and large enough to tap.
- Give the group an accessible label and expose each segment separately with its label, selected state, and enabled state, using single-choice or multi-choice semantics as appropriate. Focus order follows the visible segments; the decorative checkmark adds no separate accessibility item.

## Consequences

**Positive:** Choices and their selected states are visible directly, often with fewer taps than a menu, while the control retains a familiar Material interaction model and the app's e-ink contrast and feedback rules.

**Negative:** Worst-case measurement can force the menu fallback on small screens or at large font sizes. Custom layout and single-/multi-select semantics require testing with TalkBack, keyboard/D-pad input, display-size changes, and every allowed selection combination.

## Alternatives Considered

- **Always use a menu:** Rejected when a segmented button fits because it hides available choices and adds an extra tap.
- **Persistent selected fills or underlines alone:** Rejected for this control because checkmarks make every selected segment explicit, including multiple selections, without large dark regions.
- **Horizontal scrolling, clipping, or smaller targets:** Rejected because they conceal choices or make e-ink interaction less reliable.
