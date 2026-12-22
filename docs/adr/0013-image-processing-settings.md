# ADR-0013: Image Processing Settings Page

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0012 (E-ink Optimized Reading), ADR-0015 (WebView E-ink Optimizations)

## Context

ADR-0012 established that images are included by default and the device handles grayscale conversion at the driver level. However, users may want additional image processing control — contrast adjustment, brightness, dithering, sharpening — to optimize how images appear on their specific e-ink display.

Different e-ink devices have different display characteristics. What looks good on a Boox Go 10.3 Gen2 may look washed out or too dark on a reMarkable or Kindle Scribe. A one-size-fits-all approach won't work.

**Scope: reader view only.** Image processing applies exclusively to the app's native reader view (ADR-0012). It does **not** apply to the internal WebView (ADR-0014, ADR-0015). The WebView stays close to InkPage's CSS/JS layout transformation approach without per-image processing — see Alternatives Considered below for rationale.

## Decision

Add a **settings page for image processing** with the following design:

### Default State: Disabled

Image processing is **off by default**. The device's native rendering is used as-is. This aligns with ADR-0012's principle of not double-processing what the device already handles well.

### Settings Page Layout

```
┌─────────────────────────────────────┐
│  Image Processing                   │
├─────────────────────────────────────┤
│                                     │
│  [ ] Enable image processing        │  ← Toggle (default: off)
│                                     │
│  ─────────────────────────────────  │
│                                     │
│  Live Preview                       │
│  ┌─────────────────────────────┐    │
│  │                             │    │
│  │    [Example Image 1]        │    │  ← Updates in real-time
│  │                             │    │    as sliders move
│  └─────────────────────────────┘    │
│  ┌─────────────────────────────┐    │
│  │    [Example Image 2]        │    │
│  └─────────────────────────────┘    │
│  ┌─────────────────────────────┐    │
│  │    [Example Image 3]        │    │
│  └─────────────────────────────┘    │
│                                     │
│  ─────────────────────────────────  │
│                                     │
│  Contrast      ──[-]────●──[+]──    │  ← Sliders with +/- buttons
│  Brightness    ──[-]─●─────[+]──    │    (per ADR-0012 UX guidelines)
│  Sharpening    ──[-]─────●─[+]──    │
│  Dithering     [ None ▼ ]           │
│                                     │
│  [ Reset to Defaults ]              │
│                                     │
└─────────────────────────────────────┘
```

### Behavior

1. **Toggle off (default):** No image processing. Images render exactly as the device handles them. Sliders and preview are hidden or disabled.

2. **Toggle on:** Image processing pipeline activates. Sliders become interactive. Example images update **live** as the user adjusts each slider — immediate visual feedback without needing to apply and navigate back to an article.

3. **Live preview:** A set of bundled example images (selected to represent common article image types — photos, diagrams, screenshots, charts) are displayed on the settings page. Each slider adjustment re-renders the examples in real-time.

4. **Slider +/- buttons:** All sliders include decrement/increment buttons alongside the track, per ADR-0012 interaction guidelines. Precise dragging on e-ink is frustrating; buttons provide reliable fine-grained control.

5. **Persistence:** Settings are saved per-device. Once tuned, the processing applies to all images in the **reader view only** (not the WebView).

### Tunable Parameters (Initial Set)

| Parameter | Range | Description |
|---|---|---|
| Contrast | 0.5x – 2.0x | Adjust image contrast; e-ink often benefits from higher contrast |
| Brightness | 0.5x – 1.5x | Adjust overall brightness |
| Sharpening | 0 – 100% | Edge sharpening; helps text in screenshots and diagrams |
| Dithering | None / Floyd-Steinberg / Atkinson | Dithering algorithm for grayscale conversion (if device output needs help) |

*Note: The exact parameters and ranges may be refined when example images are selected. This ADR establishes the framework; specific tuning options will be finalized during implementation.*

### Example Images

A set of example images will be bundled with the app for the live preview. These will be selected at implementation time to represent:

- A photograph (tests tonal range and contrast)
- A diagram or chart (tests line clarity and sharpening)
- A screenshot with text (tests readability of embedded text)
- A detailed illustration (tests dithering and fine detail)

**Image selection is deferred** — this ADR establishes the settings page framework. Example images will be chosen and added during implementation.

## Consequences

**Positive:**

- **Device-specific tuning** — users can optimize for their specific e-ink hardware
- **Live feedback** — immediate visual confirmation of setting changes, no guesswork
- **Off by default** — respects ADR-0012's principle of not double-processing; users opt in only if needed
- **Future-proof** — framework allows adding new processing parameters without redesigning the settings page

**Negative:**

- **Processing overhead** — when enabled, image processing adds CPU cost and may slow page rendering on low-end devices
- **Battery impact** — additional processing drains battery faster
- **Complexity** — image processing pipeline (using GLES shaders or CPU-based processing, per ADR-0008) adds significant code
- **Example image maintenance** — bundled images add to APK size; may need updating if they don't represent content well
- **Parameter tuning** — finding the right default ranges for sliders requires testing on real hardware

## Alternatives Considered

### Apply image processing in the WebView too

Rejected — three reasons:

1. **Technical cost is high** — the WebView loads arbitrary sites. Processing would require intercepting every image request, processing it, and re-injecting the result. This compounds WebView's existing overhead on e-ink hardware.
2. **Deviates from InkPage** — InkPage's approach is CSS/JS layout transformations (black-on-white, remove fixed elements, pause animations), not per-image processing. Adding image processing to the WebView would break the "stay close to InkPage" principle (ADR-0015, ADR-0007).
3. **Clear user expectation** — the WebView is for raw web access (logging in, navigating, saving links). The reader view is the optimized reading experience. Users who want processed images from the WebView can save the article to Readwise and read it in the reader view — that's the intended flow.

### Per-image processing controls

Rejected — too granular. Users shouldn't need to adjust settings for each image. Global settings with live preview is the right balance.

### Automatic device detection and presets

Rejected for now — could be added later (e.g., "Optimize for Boox Go 10.3" preset), but manual tuning with live preview is simpler to implement first and gives users full control.

### No image processing settings at all

Rejected — some users will want finer control than the device driver provides. The framework is lightweight when disabled (default) and valuable when needed.
