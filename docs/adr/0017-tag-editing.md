# ADR-0017: Tag Editing

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0001 (MVP Scope, P2), ADR-0009 (View Definitions), ADR-0002 (REST API)

## Context

Readwise Reader supports tags for organizing articles. Users need to add, remove, and manage tags on articles from within the app. The API supports tag operations via the Document UPDATE endpoint and provides a Tag LIST endpoint for discovering available tags.

Currently, ADR-0001 lists "Tags — filter by tags" as P2 item 12. This ADR expands that to include **editing** tags, not just filtering.

## Decision

Add tag editing as a **P2 feature** with a lightweight dialog UI accessible from two entry points.

### Entry Points

#### a) Main View — Item Menu

Each article item in the main view (Inbox/Later/Archive/Feed lists) has a menu button (three-dot icon). Tapping it opens a context menu with options including "Edit tags."

```
main view article item:
┌─────────────────────────────────────┐
│ Article Title                     ⋮ │  ← Menu button
│ Author Name · 5 min read            │
└─────────────────────────────────────┘
         │
         ▼ (tap ⋮)
┌──────────────────┐
│ Edit tags        │
│ Move to...       │
│ Mark as read     │
└──────────────────┘
```

#### b) Reader View — Bottom Bar Menu

The reader view has a bottom bar with a menu button. Tapping it opens the same "Edit tags" dialog.

```
reader view bottom bar:
┌─────────────────────────────────────┐
│  ← Back    Page 3/12    ⋮ Menu      │
└─────────────────────────────────────┘
         │
         ▼ (tap ⋮)
┌──────────────────┐
│ Edit tags        │
│ Adjust text      │
│ Move to...       │
└──────────────────┘
```

### Tag Editing Dialog

A small dialog (not a full-screen view) that opens from either entry point:

```
┌─────────────────────────────────────┐
│  Edit Tags                          │
├─────────────────────────────────────┤
│                                     │
│  Current tags:                      │
│  ┌────────┐ ┌──────────┐            │
│  │  ai  ✕ │ │ reading ✕│            │  ← Tap ✕ to remove
│  └────────┘ └──────────┘            │
│                                     │
│  Add tag:                           │
│  ┌─────────────────────────┐        │
│  │ Type or select...     ▼ │        │  ← Autocomplete from
│  └─────────────────────────┘        │    existing tags
│                                     │
│  Suggestions:                       │
│  ┌──────┐ ┌───────┐ ┌───────┐       │
│  │ + ai │ │ + tech│ │ + news│       │  ← Tap to add
│  └──────┘ └───────┘ └───────┘       │
│                                     │
├─────────────────────────────────────┤
│         [ Cancel ]  [ Save ]        │
└─────────────────────────────────────┘
```

### Behavior

1. **Open dialog:** Fetches current tags for the article and available tags from the API
2. **Remove tag:** Tap the ✕ on any current tag chip
3. **Add tag:** Type in the input field (autocomplete from existing tags) or tap a suggestion chip
4. **Save:** Calls `PATCH /api/v3/update/<document_id>/` with the updated tags
5. **Cancel:** Dismisses without changes
6. **Rate limit:** Tag LIST is 20/min, Document UPDATE is 20/min — well within budget for occasional edits

### API Integration

```
# Get available tags (cached, refreshed periodically)
GET /api/v3/tags/

# Update article tags
PATCH /api/v3/update/<document_id>/
{
  "tags": ["ai", "reading", "tech"]
}
```

### UI Guidelines (from ADR-0012)

- Large touch targets for tag chips and buttons (minimum 48dp)
- Immediate visual feedback on tap
- No precision gestures — single tap only
- Confirmation not needed (tag edits are easily reversible)

## Consequences

**Positive:**

- **Organization** — users can categorize articles without leaving the app
- **Quick access** — available from both main view and reader view
- **Lightweight UI** — dialog, not a full screen; doesn't disrupt reading flow
- **API support** — clean endpoints for tag operations

**Negative:**

- **Dialog complexity** — autocomplete and chip management add UI code
- **Network dependency** — requires connection to fetch/save tags (mitigated by caching available tags)
- **Rate limit consideration** — frequent tag editing could approach limits (unlikely for individual use)
- **P2 priority** — not in MVP; adds to post-MVP backlog

## Alternatives Considered

### Full-screen tag management view

Rejected — too heavy for a quick tag edit. Dialog is sufficient and less disruptive.

### Swipe gesture for tag editing

Rejected — conflicts with ADR-0012 guideline 4 (no precision gestures). Menu button is more reliable on e-ink.

### Tags only in main view (not reader view)

Rejected — users often decide to tag while reading. Both entry points are necessary.
