# ADR-0046: General Disabled-State Grayscale

- **Status:** accepted
- **Date:** 2026-12-31
- **Amends:** ADR-0012 (disabled-item grayscale only), ADR-0031 (disabled-item styling only), ADR-0037 (disabled-item styling only), ADR-0038 (generalizes its disabled grayscale exception)

## Context

ADR-0037 and ADR-0038 allow a light disabled shade only for switches and segmented buttons. Other controls therefore lack a consistent disabled treatment. Hatching avoids grayscale but is visually noisy and is not the established Settings style. A general exception is needed without weakening the monochrome rules for enabled content or making reduced-contrast text the default.

## Decision

- Use one shared disabled shade, approximately **#AAAAAA** (the existing 33% black `EinkDisabledContent` on white), for disabled icons, control graphics, strokes, and fills across the app. Do not introduce additional gray levels.
- Usually apply the disabled shade to the item's border as well as its content, rather than recoloring only the content inside a strong black border.
- Prefer icons and control graphics for disabled styling. Changing text to this shade is permitted only in rare cases where no graphic or fill can communicate the unavailable state; never apply it to article/body text or ordinary enabled labels. Disabled semantics must remain present and grayscale must not be the sole accessibility indicator.
- Keep enabled content pure black/white. Do not use grayscale for decoration, shadows, animations, or large background areas. Avoid disabled fills where a smaller graphic treatment is sufficient because fills increase visible refresh and ghosting.

## Consequences

**Positive:** Disabled items have a consistent Settings-style appearance across views, and unavailable actions no longer need control-specific ADR exceptions or visually noisy hatching.

**Negative:** The shade has lower contrast than pure black and fills can increase e-ink ghosting. Grey text can reduce readability, so its exceptional use and accessibility semantics require review and testing.

## Alternatives

- **Black/white hatching:** Preserves the original monochrome rule but is visually noisy and inconsistent with the requested Settings disabled style.
- **Control-specific exceptions:** Rejected because each new disabled control would require another amendment and produce inconsistent styling.
- **Gray text by default:** Rejected because icons and graphics should carry the disabled state whenever possible.
