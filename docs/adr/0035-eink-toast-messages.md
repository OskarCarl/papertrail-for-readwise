# ADR-0035: E-ink Toast Messages

- **Status:** accepted
- **Date:** 2026-12-29
- **Amends:** ADR-0018 (shared toast styling, placement, and minimum display duration only)
- **Related:** ADR-0012, ADR-0031

## Context

ADR-0018 requires a custom in-app toast instead of the system Android Toast, but does not fully define its shape, position, or minimum display time. Toast feedback needs to be legible without covering navigation or causing rapid successive e-ink refreshes. Material's default multi-line shape is suitable, but its other defaults are not necessarily appropriate for e-ink.

## Decision

- Use a shared custom in-app toast wherever toasts are allowed. It has a white background, black text, and a 2dp black outline, with no shadow or animation; appearance and disappearance are immediate.
- A toast whose text renders on one line uses 100% corner rounding (a pill shape). A multi-line toast uses Material's default small rounded corner shape. Determine the shape from the actual rendered line count, including at larger font sizes, rather than from character count.
- Anchor the toast near the bottom of the current content area, above any persistent bottom app or menu bar and applicable system navigation inset. Leave a bottom gap equal to the **single-line pill radius** (half the rendered one-line toast height), using that same radius as the gap for multi-line toasts. This keeps the toast clear of menu items without making the gap grow with message length.
- An auto-dismissing toast remains visible for at least **2 seconds** after appearing. Brief messages normally remain for 2–3 seconds, while longer messages remain visible longer as needed for readability. A new toast must not replace one before its minimum display time has elapsed; queue pending notifications instead.
- Persistent, acknowledgeable toasts do not auto-dismiss and retain their existing interaction rules. Connectivity debounce, surface visibility, reader-view deferral, and notification suppression remain governed by ADR-0018.

## Consequences

**Positive:** Toast feedback is consistent and high-contrast, remains readable, and does not obscure navigation. The minimum display time and replacement queue reduce rapid e-ink refreshes and prevent messages from disappearing before they can be read.

**Negative:** Rendered-line-dependent shapes, radius-based bar-aware placement, and replacement queuing require custom layout and state handling. The 2-second minimum is a starting value that needs validation on physical e-ink hardware, and queued feedback may be delayed.

## Alternatives Considered

- **Use the system Toast or unmodified Material Snackbar:** Rejected because their styling, motion, and placement are not sufficiently controlled for e-ink. Only Material's multi-line corner shape is retained.
- **Use pill rounding for every toast:** Rejected because fully rounded ends are unsuitable for taller, multi-line messages and reduce usable text area.
- **Allow immediate replacement or use only a short fixed timeout:** Rejected because rapid replacement and dismissal can cause repeated refreshes and make feedback difficult to read.
