# ADR-0040: Reader View Typography and Layout Settings

- **Status:** accepted
- **Date:** 2026-12-30
- **Related:** ADR-0010, ADR-0012, ADR-0024, ADR-0025, ADR-0031, ADR-0037, ADR-0038, ADR-0042

## Context

ADR-0012 requires adjustable Reader View typography but does not define ranges, defaults, paging preferences, or persistence. Mock and real articles must share one settings model while ADR-0024 keeps rendering under app control.

## Decision

Add a **Reader View** expansion panel to Settings using ADR-0037, ADR-0031, and ADR-0038. Keep **View Settings** initially expanded. A deterministic local sample previews changes immediately; mock and real readers consume the same settings.

| Setting | Control and choices | Default |
|---|---|---|
| **Typeface** | Single-choice among the families in ADR-0042 | Literata (ADR-0042) |
| **Font size** | 16–32 sp, 1 sp steps, with **−/+** and current value | 20 sp |
| **Line spacing** | 1.2–2.0×, 0.1× steps, with **−/+** and current value | 1.5× |
| **Left/right margins** | 16–64 dp per side, 8 dp steps, with **−/+** and current value | 32 dp per side |
| **Justify text** | Switch; Off uses start alignment | Off |
| **Text direction** | **Left-to-right** or **Right-to-left**, with menu fallback | Left-to-right |
| **Paging buttons** | Show/hide on-screen previous/next buttons | On |
| **Page-turn tap regions** | Enable/disable paging regions | On |
| **Page-turn layout** | **Standard** or **Switched**; Switched mirrors the paging L-shapes and visible buttons under ADR-0041 | Standard |

- Headings scale from the body size and use the selected family; code remains monospace. Line spacing does not change letter spacing. Margins are equal on the physical left and right.
- Start alignment follows text direction. Direction affects only the article body, not app UI or paging layout.
- Persist one device-level DataStore model across logout and account switches; invalid values use these defaults. Changes apply immediately except slider drags, which commit on release. Layout changes repaginate around the current block/offset anchor.

## Consequences

**Positive:** Accessible controls, useful defaults, immediate preview, and anchor restoration provide predictable reading without separate mock/real preferences.

**Negative:** Typography changes require repagination. Justification, RTL, large font scales, extreme values, and paging combinations need testing on small and large e-ink screens.

## Alternatives Considered

- **Unbounded or button-free sliders:** Precise dragging and excessive refreshes are unreliable on e-ink.
- **Couple paging layout to text direction:** Script direction does not determine physical tapping preference.
- **Store preferences per account:** These device-comfort settings persist across account changes under ADR-0025.
