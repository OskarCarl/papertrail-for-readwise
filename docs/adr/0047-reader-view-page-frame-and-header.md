# ADR-0047: Reader View Page Frame and Header

- **Status:** proposed
- **Date:** 2026-12-31
- **Amends:** ADR-0009 (Reader View contents and system-UI placement only), ADR-0024 (link styling and article header only), ADR-0041 (Reader UI dismissal only)
- **Related:** ADR-0012, ADR-0031, ADR-0048

## Context

Readwise `html_content` is a body fragment: no `<html>`/`<body>` wrapper and no title heading (see `docs/API_KNOWLEDGE.md`). ADR-0009 lists title and author as Reader View contents but nothing defines how they are built. System bars and Reader UI overlay the text, their sizes vary per device, and bars toggling after the Reader UI changed insets caused visible layout jumps on Boox.

## Decision

### Header
- Every article starts with a header built from metadata, not from `html_content`: **title** (1.6× body size, bold), then an **author** line (0.85×, regular).
- The author row carries the **reading time** right-aligned, prefixed by a center dot (`· 5 min`). If the authors wrap, the time sits right-aligned on the last row, or on its own row if it does not fit.
- Author and time are each omitted when absent. **No de-duplication** against a title heading inside the HTML until a real case requires it.

### Page frame
- The page area has a text-free band at the top and bottom, each as tall as the system bar on that edge **plus 8dp**. Bar sizes come from the "ignoring visibility" insets, so the band is identical whether bars are shown or hidden and toggling never repaginates.
- The band only clears **system bars**, not the Reader UI. Temporary Reader UI (top bar, back button, page-count pill) is **overlaid** and may cover the first or last text line; text never reflows when it toggles, since shifting text would cause e-ink ghosting. Only the permanent paging buttons get text flowed around them (ADR-0048).
- All floating chrome (top bar, back button, page count, paging buttons, loading/error screens) is positioned with the same ignoring-visibility insets, so it never moves when the bars appear. Back and paging buttons keep a 16dp edge distance.

### Interaction and text
- Any interaction with a page-turn control (tap region, button, or key) **dismisses the Reader UI**, even when the page does not change (e.g. pressing "previous" on the first page). The dismissal signals that the user is actively reading and wants an unobstructed view; the UI otherwise stays until explicitly toggled (ADR-0041).
- Links are **underlined black** (no accent color, per ADR-0012 high contrast) and clickable. Only `https://` links are rendered as links (ADR-0024).

## Consequences

**Positive:** Stable layout with no flashes or jumps; consistent frame across devices; header always present regardless of HTML shape.

**Negative:** Reader UI can cover text until dismissed; a duplicated title appears if the HTML repeats it; the band wastes a little space when bars are hidden; link taps open outside the app until ADR-0014's dialog exists.

## Alternatives Considered

- **Measure bar sizes once at app start and store them:** Ignoring-visibility insets provide the same values without persistence; revisit if a device reports them incorrectly.
- **Wait for system bars before showing app UI:** Adds latency and a timeout path; fixed placement removes the need.
- **Reserve the whole Reader UI height as margin:** Wastes page space on every page.
- **Strip the leading heading from HTML automatically:** Fragile heuristic against ADR-0007; deferred.
