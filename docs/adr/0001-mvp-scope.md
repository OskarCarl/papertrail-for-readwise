# ADR-0001: MVP Scope and Core Functionality

- **Status:** proposed
- **Date:** 2026-12-22

## Context

We need to define what the minimum viable product (MVP) looks like for Papertrail. The goal is a focused app that does one thing well: reading Readwise Reader articles comfortably on e-ink devices.

## Decision

The MVP includes:

### Must Have (P0)

1. **OAuth login** — user authenticates with their Readwise account via browser-based OAuth 2.0 + PKCE flow
2. **Browse articles** — list articles by location (Inbox, Later, Archive, Feed) with title, author, and reading time
3. **Read articles** — display full article content in a clean, e-ink-optimized reading view
4. **Offline reading** — downloaded articles are available without network
5. **Manual refresh** — explicit refresh button to sync latest articles from the API

### Should Have (P1)

6. **Move articles** — archive, move to later, move to inbox from the reading view
7. **Reading progress** — track and sync reading progress position
8. **Adjustable typography** — font size, line spacing, margin width
9. **Save and open links** — tap a link in the reader to save it to Readwise or open in an internal WebView for paywalled content access

### Could Have (P2)

10. **Highlights** — view and create highlights
11. **Search** — search across downloaded articles
12. **Tags** — filter by tags and edit tags on articles via dialog from main view or reader view

### Won't Have (for MVP)

- Daily review / spaced repetition (that's Readwise Highlights, not Reader)
- PDF/EPUB rendering (future consideration)
- Social features
- AI features (summaries, chat)
- Writing/notes editing

## Consequences

- **Focused scope** — the app does reading well rather than trying to replicate all of Readwise
- **Clear MVP boundary** — P0 features are sufficient for initial release
- **Future expansion path** — P1/P2 features can be added without architectural changes
- **Not a Readwise replacement** — this is a reading client, not a full Readwise competitor (important for ToS compliance)
