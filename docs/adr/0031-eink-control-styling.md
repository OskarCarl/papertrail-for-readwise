# ADR-0031: E-ink Control Styling and Persistent Indicators

- **Status:** accepted
- **Date:** 2026-12-29
- **Related:** ADR-0009 (View Definitions and System UI), ADR-0012 (E-ink Optimized Reading Experience)
- **Amended by:** ADR-0034 (binary quick-setting controls and Main View menu grouping only)
- **Amended by:** ADR-0037 (expansion-panel geometry and disabled-switch styling only)
- **Amended by:** ADR-0038 (segmented-button geometry, selection indicators, and disabled styling only)
- **Amended by:** ADR-0046 (general disabled-item styling only)

## Context

ADR-0012 defines high contrast, large targets, immediate feedback, and minimal animation, but not a consistent visual language for controls and selection. The Main View work exposed choices that should apply across all views. Large fills and animated overlays should be avoided because they increase visible refreshes and ghosting.

## Decision

Apply these rules throughout the app, without changing ADR-0012's view-specific behavior.

### Controls and selection

- Controls are borderless by default, pure black on white, with no gray fills, shadows, hover states, or ripples. Targets are at least 48dp, preferably 56dp for frequent actions.
- Material icons use the outlined style to minimize filled dark areas.
- Buttons flash **white content on a black background while pressed**, using the control's corner shape; animation is not required and border width does not change.
- Black backgrounds should be avoided for idle or persistent states. Primary text buttons use a white fill, black content, a 2dp black outline, and 100% rounding; pressing inverts them to a black fill with white content.
- Persistent selected or active states use a **2dp underline below the label text, with a 4dp gap and 1dp extension beyond each side of the text**, in the current content color.
- Icons remain centered on the text, excluding the underline from alignment. Unselected controls reserve the same space so selection does not change layout; collapsed single-choice triggers need no indicator.

### Bars and lists

- List-oriented browsing views group primary controls in a bottom action bar with 8dp leading padding, with compact secondary actions at the trailing edge.
- When full tabs no longer fit, collapse them into a non-animated dropdown. Its borderless trigger shows the current selection and an expand indicator; open menu items use the standard text underline for selection.
- A fixed bar has one full-width, 1dp divider on its content-facing edge. Content dividers are inset 16dp per side and appear only between items.
- Primary content, such as article titles, takes the full available width; trailing metadata must not reduce its width. Article titles ellipsize after two lines.
- Secondary text and trailing metadata share a separate row. Secondary text is single-line and ellipsized with a 16dp gap before metadata; metadata aligns to the secondary text's bottom edge and the row's trailing edge, using compact labels such as `x min`.

### Navigation

- App-controlled screen and activity transitions are immediate. Custom Tabs receive zero-duration start/exit animations; Android 11+ may still apply system animations to cross-task browser returns.
- Login progress remains visible during callback handling and clears on completion, failure, or an abandoned-browser return.

### Menus

- Menus have no opening or closing transition and appear immediately at their final size and position.
- Vertical positioning uses a normalized 56dp anchor height so same-bar popups align; horizontal positioning remains specific to each trigger.
- They are compact, anchored to their trigger, and content-sized, with a white surface, thin black outline when needed, the shared corner radius, and no shadow. Content is clipped to the same rounded shape.
- Menu items use the standard targets and feedback. Outside-tap dismissal, predictable Back behavior, and accessibility semantics are preserved.

## Consequences

**Positive:** Consistent styling across views, clearer hierarchy, and fewer dark regions and animated overlays, reducing refreshes and ghosting.

**Negative:** Outlines may be less conspicuous than fills and need validation on physical e-ink hardware. Custom menus need careful positioning and accessibility handling, and the dimensions may need device-specific adjustment.

## Alternatives Considered

- **Filled persistent selection:** Rejected because large dark regions are visually heavy and increase ghosting. Filled inversion remains suitable for transient presses.
- **Default Material menus, universal control borders, and full-width content dividers:** Rejected because their motion, elevation, and visual noise conflict with the e-ink style.
