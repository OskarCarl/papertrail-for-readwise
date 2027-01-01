# ADR-0049: Reader View Image Sizing Limits

- **Status:** accepted
- **Date:** 2026-12-31
- **Amends:** ADR-0024 (pagination engine rules only: image display sizing)
- **Related:** ADR-0012, ADR-0021, ADR-0048

## Context

ADR-0024 requires that images never split across pages, but does not bound an image's
display size. Two problems appeared once real images loaded in Reader View:

- An image whose aspect ratio makes it taller than the viewport overflows the page: it
  cannot split (ADR-0024), so it is drawn past the page edges and content is unreachable.
- Small images — often decorative rather than content — are upscaled to the full text
  column width, which looks blurry on e-ink.
- Images with no known size (neither loaded nor HTML-declared dimensions) show a
  full-width placeholder box, wasting most of a page on an empty frame.

## Decision

- **Images must fit on a single page.** The display width is capped so that the image
  height, plus its caption and block chrome (space before/after), does not exceed the page
  height. The width derives from the aspect ratio and the remaining height; very tall
  images render narrower instead of overflowing.
- **Upscaling is capped at 1.5× the intrinsic pixel width.** When the intrinsic width is
  known (real pixels after load, otherwise the HTML-declared `width`), the display width
  never exceeds 1.5× it. Downscaling below intrinsic width is unrestricted. Images with no
  known intrinsic width are not upscale-capped until they load, which triggers
  repagination per ADR-0024.
- **The display width is computed once during measurement** and carried to rendering, so
  measured and drawn sizes always match. The binding constraint is the smallest of: text
  column width, page-height cap, upscale cap.
- **Unknown-size placeholders stay small.** When an image has neither loaded dimensions
  nor HTML-declared width/height, the placeholder's height budget is 10% of the page
  height instead of the full page, but never smaller than the placeholder content
  (icon + tap-to-retry text, 112dp) plus chrome and caption, and never larger than the
  page. An empty frame never dominates a page, and the retry affordance is never clipped.
  Once the image loads, real dimensions replace the placeholder and repagination applies
  the normal caps.
- **Loaded images render without a border.** The solid e-ink border is a placeholder
  affordance only; a successfully loaded image is drawn borderless.

## Consequences

**Positive:** No image ever overflows a page or clips content; decorative images keep a
reasonable size instead of being blown up; measured and rendered layouts stay consistent.

**Negative:** Tall images render narrower than the text column (centered, with whitespace
at the sides); images without declared dimensions may visibly resize when they load and
the upscale cap first applies; the 1.5× factor is a starting value and may need tuning.

## Alternatives Considered

- **Let oversized images clip at the page edge:** Rejected; content becomes unreachable
  and the clip looks like a rendering bug.
- **Allow images to split across pages:** Rejected; contradicts ADR-0024's image-aware
  page-break rule.
- **No upscale cap (always fill the text width):** Rejected; small decorative images
  upscale until blurry on e-ink.
- **Cap upscale at exactly 1× (never upscale):** Rejected; modest upscaling up to 1.5×
  is acceptable when space allows and avoids tiny images on high-density screens.
