# ADR-0009: View Definitions and System UI Behavior

- **Status:** accepted
- **Date:** 2026-12-22
- **Related:** ADR-0001 (MVP Scope), ADR-0012 (E-ink Reading), ADR-0015 (WebView)
- **Amended by:** ADR-0041 (Reader View center-tap and system-UI behavior only)
- **Amended by:** ADR-0047 (proposed; Reader View header and system-UI placement only)

## Context

The app has four distinct views, each with different purposes and system UI requirements. Clear definitions ensure consistent behavior across the app and provide a shared vocabulary for design discussions.

**Naming convention:** View names are capitalized in section headers (e.g., "Reader View") and lowercase in body text (e.g., "reader view"). "WebView" is always camelCase as it refers to the Android WebView component.

## Decision

### View Definitions

#### 1. Main View

The app's home screen and primary navigation hub.

- **Purpose:** Browse and select articles from Readwise library
- **Contents:** Tab or section-based lists for Inbox, Later, Archive, and Feed
- **Actions:** Tap article to open reader view; refresh button; settings access
- **System UI:** **Visible** — notification bar and navigation buttons shown
- **Rationale:** Users need system UI access for multitasking, checking notifications, and navigating away from the app during browsing

#### 2. Reader View

The primary reading interface for article content.

- **Purpose:** Read article content in an e-ink-optimized, distraction-free view
- **Contents:** Article title, author, body text, images (per ADR-0012)
- **Actions:** Page turns, typography adjustments, move article (archive/later), back to main view
- **System UI:** **Hidden** — notification bar and navigation buttons hidden (immersive mode)
- **Rationale:** Maximum screen real estate for reading; eliminates distractions; aligns with e-ink philosophy of focused reading (ADR-0012). Users can tap the center of the screen to temporarily reveal system UI if needed.

#### 3. WebView

Internal browser for opening arbitrary web links from articles.

- **Purpose:** Access paywalled content (user logs in), browse linked pages, save pages to Readwise
- **Contents:** Arbitrary web content with e-ink preset (ADR-0015), ad blocking (ADR-0016)
- **Actions:** Scroll buttons, Save FAB, overflow menu (preset/ad-block toggles), back
- **System UI:** **Hidden** — same immersive mode as reader view
- **Rationale:** WebView is a reading/browsing activity, not a browsing hub. System UI would obstruct content and break the reading flow. Consistent with reader view behavior.

#### 4. Settings View

Configuration and preferences screen.

- **Purpose:** App configuration — typography, image processing (ADR-0013), page turn overlap, account management, about
- **Contents:** Scrollable list of setting categories and individual settings
- **Actions:** Adjust settings, login/logout, view licenses, report feedback (ADR-0006)
- **System UI:** **Visible** — notification bar and navigation buttons shown
- **Rationale:** Settings is a utility screen, not a reading activity. Users may need to reference other apps while configuring (e.g., checking email for login). Standard system UI behavior is expected.

### System UI Behavior Summary

| View | Notification Bar | Navigation Buttons | Rationale |
|---|---|---|---|
| Main View | Visible | Visible | Browsing hub; multitasking expected |
| Reader View | Hidden | Hidden | Immersive reading; tap center to temporarily reveal |
| WebView | Hidden | Hidden | Immersive browsing; consistent with reader view |
| Settings View | Visible | Visible | Utility screen; standard behavior expected |

### Implementation Notes

- **Immersive mode:** Use Android's `WindowInsetsControllerCompat` to hide/show system bars (per ADR-0008 for version compatibility)
- **Temporary reveal:** In reader view and WebView, a single tap on the center of the screen toggles system UI visibility temporarily; it auto-hides after 3 seconds of inactivity
- **Back button behavior:** Hardware back button always works regardless of system UI visibility (per ADR-0012 guideline 10)
- **Edge swipes:** System gesture areas (edge swipes for back/home) remain functional even when system UI is hidden

## Consequences

**Positive:**

- **Immersive reading** — maximum screen space for content in reader view and WebView
- **Clear mental model** — four distinct views with well-defined purposes
- **Consistent behavior** — system UI visibility follows a predictable pattern
- **E-ink aligned** — hiding system UI reduces visual clutter and refresh areas

**Negative:**

- **Discoverability** — users may not know system UI can be revealed with a center tap
- **Accidental hides** — center tap to reveal might conflict with other center-tap actions (mitigate: center tap only reveals system UI, doesn't perform other actions)
- **Testing complexity** — must test immersive mode across Android 10-13 (per ADR-0008)

## Alternatives Considered

### Always show system UI

Rejected — wastes screen real estate on e-ink devices where every pixel matters. System UI elements cause additional refresh regions.

### Always hide system UI (including main view and settings)

Rejected — users need system UI access during browsing and configuration. Full immersive mode everywhere would be hostile.

### Per-view system UI preference in settings

Rejected for MVP — adds configuration complexity. The default behavior (hidden in reading views, visible in utility views) matches user expectations. Could be added later if users request it.
