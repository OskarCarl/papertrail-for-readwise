# ADR-0048: Reader View Pagination Refinements

- **Status:** accepted
- **Date:** 2026-12-31
- **Amends:** ADR-0012 (Reader View page-turn overlap default only), ADR-0024 (pagination engine rules only)
- **Related:** ADR-0041, ADR-0047

## Context

ADR-0012 sets page-turn overlap to 2–3 lines by default and ADR-0024 delegates overlap to pagination, but neither defines how overlap interacts with heading keep-with-next, blank lines, or floating paging buttons that cover text near a page edge.

## Decision

- **Overlap default is 0 (off).** When enabled, the last N lines of a page repeat at the top of the next, capped at half the viewport. Overlap never produces a page of only repeated lines, and is dropped if it leaves no room for new text. It is not yet user-configurable; ADR-0012's separate Reader/WebView settings remain the target.
- **Pushed headings carry no overlap.** When a heading moves to the next page to stay with its following text, that page starts at the heading.
- **Blank lines at the start of a page are dropped**, except in the header's author row, which can be empty but carry the reading time.
- **Blocks with trailing text are skipped during overlap collection** (e.g. the author row with reading time). Overlap collection continues from earlier blocks rather than stopping entirely, so a page ending just after the header can still carry overlap lines from the title or preceding content.
- **Text flows around the permanent paging buttons only.** The previous/next buttons (when enabled in settings) occupy a fixed spot on every page, in every Reader UI state, so text is laid out around them: lines overlapping their vertical band (bottom for Standard, top for Switched) are re-wrapped from their start offset with extra end inset to clear the button column plus 8dp; lines outside the band return to full width. Rendering uses the same inset, so measured and drawn wrapping match. The header's author row is excluded.
- **Temporary Reader UI never reflows text.** The back button, top bar, and page-count pill appear and disappear on toggle; they are overlaid on the text (ADR-0047), because reflowing would shift text on every toggle and cause e-ink ghosting and extra refreshes.
- Pagination runs off the main thread because re-wrapping measures text.

## Consequences

**Positive:** No hidden text under buttons; predictable page starts; default reading matches the simplest page model.

**Negative:** Pagination depends on button layout and settings and repaginates when they change; re-wrapping adds measurement cost; the header's reading time can still sit under Switched buttons on page 1; overlap lines keep their previous width.

## Alternatives Considered

- **Also flow text around temporary Reader UI:** Rejected; every toggle would repaginate and move text.
- **Reserve the button height as bottom margin:** Wastes roughly 15% of each page.
- **Narrow all text beside the button column:** Loses too much width on every line.
- **Overlap default of 2–3 lines (ADR-0012):** Superseded here by the maintainer's preference for none by default.
