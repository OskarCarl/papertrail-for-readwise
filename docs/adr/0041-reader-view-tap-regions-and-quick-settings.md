# ADR-0041: Reader View Tap Regions and Quick Settings

- **Status:** accepted
- **Date:** 2026-12-30
- **Amends:** ADR-0009 (Reader View center-tap and system UI only), ADR-0012 (Reader View page-turn regions and controls only), ADR-0024 (Reader View page-turn interactions only)
- **Related:** ADR-0031, ADR-0040
- **Amended by:** ADR-0047 (proposed; Reader UI dismissal on page turn only)

## Context

Replace the Reader View-specific interaction rules in ADR-0009, ADR-0012, and ADR-0024; WebView behavior is unchanged. Quick settings must adjust the visible mock or real article without navigation.

## Decision

### Tap regions and paging controls

Top and bottom bands each occupy 25% of the height. The middle row occupies 50% and has left/center/right widths of 25%/50%/25%. The center therefore covers **50% of each axis** and toggles the Reader UI. Paging uses complementary L-shapes:

| Layout | Previous region | Next region |
|---|---|---|
| **Standard** | Top band + middle-left | Bottom band + middle-right |
| **Switched** | Bottom band + middle-left | Top band + middle-right |

Switched mirrors both L-shapes across the horizontal axis, exchanging the top and bottom bands while leaving the middle-cell actions unchanged. Visible paging buttons mirror likewise; the center is unchanged. Layout is independent of text direction and never changes article text.

- **Page-turn tap regions** disables only paging; the center remains active. **Paging buttons** independently shows/hides visible buttons. Regions and buttons share logical actions, do not wrap at article ends, and leave physical buttons unchanged.
- Targets are at least 48dp, preferably 56dp, with immediate feedback and no animation or precision gesture.

### Reader UI and quick settings

- A center tap opens or closes the Reader UI and Android system UI together. They remain visible until explicitly dismissed; the three-second Reader View timeout is removed.
- **Quick settings** opens a non-full-screen popup over the article. It replicates ADR-0040's rows, order, controls, and values except the preview, using the same persisted model.
- Changes update the article live and repaginate around its anchor. The popup stays open while underlying paging input is disabled.
- **Close**, outside tap, or Back dismisses the popup and returns focus to **Quick settings**. Back then closes the Reader UI; a subsequent Back exits Reader View. The popup uses monochrome e-ink styling, scrolls when needed, and exposes dialog semantics while underlying controls are inaccessible.

## Consequences

**Positive:** Large predictable regions, independent paging controls, and live quick settings preserve reading context.

**Negative:** Mirrored hit-testing, live repagination, popup sizing, and explicit system-UI dismissal need accessibility and physical-device testing.

## Alternatives Considered

- **Keep the three-second timeout:** It can dismiss system UI while settings are being adjusted.
- **Open full Settings:** This loses article context and live preview.
- **Use separate popup state:** Both surfaces must share one persisted model.
- **Derive layout from text direction:** Script direction and physical tapping preference are independent.
