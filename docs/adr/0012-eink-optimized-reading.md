# ADR-0012: E-ink Optimized Reading Experience

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0009 (View Definitions and System UI), ADR-0015 (WebView E-ink Optimizations), ADR-0013 (Image Processing), ADR-0008 (Minimum SDK)
- **Amended by:** ADR-0037 (disabled-switch grayscale exception only)
- **Amended by:** ADR-0038 (disabled segmented-content and stroke grayscale exception only)
- **Amended by:** ADR-0041 (Reader View page-turn regions and controls only)
- **Amended by:** ADR-0042 (Reader View body-typeface family choices only)
- **Amended by:** ADR-0046 (general disabled-item grayscale only)
- **Amended by:** ADR-0048 (proposed; Reader View overlap default only)

## Context

E-ink displays (like those on Boox devices) have fundamentally different characteristics from LCD/OLED screens:

- **Slow refresh rate** — full page refreshes take 300-500ms and cause visible flashing
- **Ghosting** — residual images from previous pages
- **No backlight** (on some models) — relies on ambient light
- **Grayscale only** (on most models) — no color
- **Battery sipping** — only uses power when the display changes

A standard Android app optimized for LCD will feel sluggish and draining on e-ink. Existing Readwise clients are designed for fast, colorful, feature-rich screens — they do too much for a device that's meant for focused, distraction-free reading. This app takes an opinionated approach: it does only the absolute basics, aligned with the philosophy that e-ink devices are for reading, not for everything else.

## Decision

Design the reading experience specifically for e-ink:

### Display Optimizations

1. **High contrast only** — pure black on pure white, no grays, no subtle shadows
2. **Minimal animations** — no transitions, no ripple effects, no scrolling animations
3. **Page-based navigation** — tap or swipe to turn pages (not continuous scroll)
4. **Page turn overlap (configurable, reader view)** — when turning pages, the top of the new page can overlap the bottom of the previous page by a user-configurable amount (default: 2-3 lines, ~60-80dp; option to disable). This provides context continuity so users don't lose their reading position. Standard e-reader behavior (Kindle, Kobo). Configurable in settings **independently from the WebView overlap setting** (ADR-0015) — users may want different overlap behavior for curated reader content vs. arbitrary web pages.
5. **Partial refresh awareness** — use Android's e-ink refresh modes when available. Boox vendor APIs for refresh control are treated as **optional progressive enhancement** (not a hard dependency) — see ADR-0008 for Android version compatibility.
6. **Large touch targets** — page turn areas are easy to hit

### Typography

1. **Serif font for body text** — better readability on e-ink (e.g., Noto Serif, Literata)
2. **Adjustable font size** — range from small to extra large
3. **Adjustable line spacing and margins** — user comfort preferences
4. **Justified or left-aligned text** — user choice

### Images

1. **Images included by default** — they add visual richness and render fine on e-ink
2. **No software grayscale conversion** — the device (e.g., Boox Go 10.3 Gen2) handles color-to-grayscale conversion at the driver level. Don't double-process.
3. **Image-aware page breaks** — when an image would be cut off by a page boundary, the entire image is pushed to the next page. The next page turn always starts with the full image visible, never a partial/cut-off image at the top.
4. **Optional image toggle** — users can disable images entirely in settings for maximum refresh speed and battery life

### UI Principles

1. **Monochrome theme** — black, white, and one accent color (for links/buttons)
2. **No dark mode** — e-ink doesn't benefit from it and it can cause ghosting
3. **Minimal chrome** — hide status bars and navigation during reading (system UI behavior defined in ADR-0009)
4. **Physical button support** — Boox devices have page turn buttons; map them to page navigation

### Interaction & UX Guidelines

E-ink touchscreens are slow and imprecise compared to LCD. All interactive elements must account for this:

1. **Sliders must have +/- buttons** — precise drag on a slow-refresh screen is frustrating. Every slider (font size, brightness, image processing parameters in ADR-0013, etc.) must include decrement/increment buttons alongside the slider track. Buttons should be large (minimum 48dp) and provide immediate visual feedback on tap.

2. **Large touch targets everywhere** — minimum 48dp for all buttons, checkboxes, and tappable elements. Prefer 56dp+ for frequently used controls. No small close buttons, no tiny checkboxes.

3. **Immediate visual feedback on every tap** — since animations are minimal, every interactive element must provide instant confirmation (brief background inversion, border flash, or similar). The user must never wonder "did that register?"

4. **No precision gestures** — avoid swipe gestures that require accuracy, long-press actions, and double-tap. Single tap only. If a gesture is needed, provide a button alternative.

5. **Large page turn zones** — the left and right thirds of the screen (or larger) should be tappable for previous/next page. No small arrow buttons hidden in corners.

6. **No pull-to-refresh** — conflicts with page turning gestures and is imprecise on e-ink. Use an explicit refresh button in the toolbar instead.

7. **Confirmation for destructive actions** — misclicks are more likely on e-ink. Always confirm before deleting, archiving, or moving articles. Dialog buttons must be large and clearly labeled.

8. **Minimize text input** — the on-screen keyboard is painful on e-ink (slow refresh, laggy). Avoid requiring text input during reading flows. Search and login are acceptable exceptions.

9. **No hover states** — e-ink has no hover. All interactive states must be binary: idle or pressed.

10. **Predictable back button** — the hardware back button should always do the obvious thing (close dialog, go back one screen, exit reader). Never override it unexpectedly.

11. **Refresh state indicator** — when a full screen refresh occurs (ghosting cleanup), show a brief visual indicator so the user understands the flash is intentional.

12. **Avoid modal dialogs when possible** — prefer inline expansion or full-screen views over dialogs. When dialogs are necessary, use large buttons and allow tapping outside to dismiss.

13. **Adapt to screen size** — e-ink devices range from 6" phones to 13"+ tablets. Layouts must be responsive: test on small (6-7"), medium (10"), and large (13"+) screens. Use flexible layouts (not fixed-position elements) that reflow cleanly.

14. **Overflow menu for crowded toolbars** — when buttons would fill too much of a toolbar or action bar on smaller screens, collapse them into an overflow menu (three-dot icon), reducing the visible set to one menu item. In the WebView (ADR-0015), only the **Save FAB** stays always visible — e-ink preset and ad-block toggles live in the overflow menu since they're infrequent adjustments, not constant actions.

## Consequences

**Positive:**
- **Comfortable reading** — reduces eye strain, feels like paper
- **Battery life** — minimal refreshes means days of reading per charge
- **Opinionated simplicity** — does only the essentials, matching what e-ink devices are meant for
- **Visual richness** — images included by default; articles feel complete, not stripped down
- **Clean page breaks** — images never split across pages; each page turn shows complete content

**Negative:**
- **Limited visual feedback** — no smooth animations means instant page changes can feel jarring initially
- **Device-specific APIs** — Boox refresh mode APIs may require vendor SDK (investigate F-Droid compatibility)
- **Typography tuning** — requires real-world testing on actual e-ink hardware
- **Image rendering cost** — images increase refresh time and battery usage compared to text-only; mitigated by optional toggle
- **Page break computation** — image-aware pagination requires measuring image dimensions before layout; adds complexity to the rendering engine
