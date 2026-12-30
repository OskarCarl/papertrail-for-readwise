# ADR-0042: Reader View Typeface Families

- **Status:** accepted
- **Date:** 2026-12-30
- **Amends:** ADR-0012 (Reader View body-typeface family choices only), ADR-0024 (Reader View body-typeface family choices only)
- **Related:** ADR-0005, ADR-0010, ADR-0040, ADR-0041

## Context

ADR-0040 defines Reader View settings and references this decision for typeface families and the default. This decision covers native Reader View article text only, not app UI or WebView. Literata preserves the serif default; optional sans-serif and accessibility families narrowly amend the existing serif-only wording.

## Decision

Offer these **SIL Open Font License 1.1** families. **Literata is the only default** because it was designed for extended screen reading and provides optical sizing.

| Category | Family | Reason |
|---|---|---|
| Serif | **[Literata](https://github.com/google/fonts/tree/4e5f06dbb274a27ebe71ed54ea706b3ee40eabd9/ofl/literata)** — default | Long-form screen reading and optical sizing |
| Serif | **[Piazzolla](https://github.com/huertatipografica/Piazzolla)** | Distinctive editorial character; test long-form e-ink rendering |
| Serif | **[Source Serif 4](https://github.com/adobe-fonts/source-serif)** | Sturdy, readable text face with optical sizing |
| Sans-serif | **[Inter](https://github.com/rsms/inter)** | Screen-oriented design, tall x-height, and broad language coverage |
| Sans-serif | **[Source Sans 3](https://github.com/adobe-fonts/source-sans)** | Humanist letterforms suitable for articles and interfaces |
| Sans-serif | **[Atkinson Hyperlegible](https://github.com/google/fonts/tree/5e5a3e04a1af8effa6e5708e4e963a49faff93ab/ofl/atkinsonhyperlegible)** | Low-vision-oriented letterforms; narrower script coverage |
| Accessibility | **[OpenDyslexic](https://opendyslexic.org)** | Dyslexia-oriented letterforms and spacing; use the standard four-style family |

- Source Literata binaries from the pinned Google Fonts distribution above: version 3.103, upstream commit `0c2761b`. [Upstream](https://github.com/googlefonts/literata) was archived read-only on 2026-11-28; future fixes require accepting limitations or maintaining an OFL-compliant fork.
- Source Atkinson Hyperlegible binaries from the pinned Google Fonts distribution above: upstream commit `1cb311`. [Upstream](https://github.com/googlefonts/atkinson-hyperlegible) was archived read-only on 2026-04-19; future fixes require accepting limitations or maintaining an OFL-compliant fork.
- All other families are options only, never the default. Headings use the selected family and code remains monospace. Inline bold and italic use real font styles where supplied.
- Bundle fonts locally with pinned versions, source URLs, copyright notices, and OFL texts; never use runtime downloads or a downloadable provider. Prefer static Regular/Bold/Italic/Bold Italic instances. Use variable fonts only after rendering and APK-size verification.
- Missing glyphs use Android fallback, so test RTL shaping and script coverage. Family changes repaginate around the existing block/offset anchor.

## Consequences

**Positive:** A reading-oriented serif default and serif, sans, and accessibility alternatives remain offline, GMS-free, and F-Droid-compatible.

**Negative:** Seven families increase APK size and testing across packaging, bold/italic rendering, fallback, RTL shaping, and e-ink comfort. Every family change requires repagination.

## Alternatives Considered

- **Only Literata:** ADR-0040 requires multiple choices.
- **Make a sans-serif family the default:** Literata retains the reading-oriented serif default.
- **Reduce the family set for APK size:** The estimated increase is acceptable; keep all seven families.
- **System fonts or on-demand downloads:** Device-dependent appearance or offline/provider dependencies are unacceptable.
- **App-wide typography changes:** Out of scope.
