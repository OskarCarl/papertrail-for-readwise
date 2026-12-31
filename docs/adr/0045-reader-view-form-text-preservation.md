# ADR-0045: Reader View Form Text Preservation

- **Status:** accepted
- **Date:** 2026-12-31
- **Amends:** ADR-0024 (Reader View form sanitization only)
- **Related:** ADR-0007

## Context

ADR-0024 requires `<form>` elements to be removed with their contents. Some legacy CMS and ASP.NET pages wrap the entire article in a form even though the reader only needs its text. Removing that wrapper can therefore erase the whole article rather than merely removing an interactive control.

## Decision

Preserve readable article text inside `<form>` by treating the form as an unwrapped container. Never render or submit the form, and do not preserve its action, method, data, or control values. Inputs, buttons, selects, textareas, scripts, embedded content, and other dangerous elements remain removed with their contents as applicable. All other ADR-0024 sanitization and rendering rules remain unchanged.

## Consequences

**Positive:** Articles wrapped accidentally in legacy forms remain readable instead of becoming blank.

**Negative:** Boilerplate text inside a form may now appear in the article. Nested dangerous/content controls need regression tests to ensure unwrapping does not weaken sanitization.

## Alternatives

- **Keep removing forms with contents:** Rejected because an accidental page-wide wrapper can remove the entire article.
- **Render or submit forms:** Rejected because Reader View is a native reading surface, not a web-form host.
