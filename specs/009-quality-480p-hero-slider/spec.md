# Spec 009 — 480p Default Quality Setting & Professional Hero Slider

## Problem Statement
1. In **Settings** (shared by both Android TV and Mobile flavors), users cannot select **480p** as their default preferred quality. The existing control only cycles `1080p -> 720p -> auto -> 1080p` using a button mislabeled `تازه‌سازی`.
2. On **Home**, `FmHeroSlider` is visually basic: hard image cuts with no transition, single-side flat scrim, squished 62%-width text on mobile, plain static indicator dots with no progress feedback, no touch swipe on mobile, and minimal metadata/CTA styling.

## Functional Requirements
- **FR-001 (Quality Options)**: `UserPreferencesRepository` exposes canonical preferred quality options: `["1080p", "720p", "480p", "auto"]` and preserves backward compatibility with existing stored values (default remains `"1080p"`).
- **FR-002 (Settings UI)**: The `کیفیت ترجیحی` row in `SettingsScreen` displays direct selectable options (`1080p`, `720p`, `480p`, `خودکار`) suitable for both TV D-pad navigation and mobile touch, with a clear amber active state and clean responsive wrapping on compact screens.
- **FR-003 (Localized Strings)**: Persian labels for quality options (`خودکار`) and slider accessibility/hint labels belong in `strings.xml`. Zero emojis, zero upstream provider names (`SC-006`).
- **FR-004 (Hero Slider Transitions & Visual Polish)**: `FmHeroSlider` uses:
  - Smooth `Crossfade` backdrop transitions plus subtle Ken Burns motion while idle (paused on TV focus or touch interaction).
  - Multi-layer cinematic scrim (vertical bottom vignette + directional RTL gradient) so text maintains high contrast without flattening the artwork.
  - Refined translucent glass metadata pills (media type, year, rating with crisp vector star icon) and polished primary CTA button with play icon.
  - Subtle ambient radial backdrop glow derived from the active artwork.
- **FR-005 (Hero Slider Responsive Layout)**:
  - TV (`!isCompact`): cinematic tall frame (`320.dp`), editorial left/start-aligned column (`0.58f` max width) keeping rows below peeking.
  - Mobile (`isCompact`): `268.dp` full-width cinematic frame, bottom-anchored full-width content with soft vertical vignette so titles and overviews never feel cramped.
- **FR-006 (Hero Slider Navigation & Indicators)**:
  - TV D-pad Left/Right switches slides cleanly (paused auto-advance while focused).
  - Mobile touch horizontal swipe switches slides smoothly (respecting RTL direction).
  - Sleek animated pill indicators at bottom edge where the active pill expands and shows an animated 6s progress sweep; tapping any indicator jumps to that slide.
  - Subtle chevron prev/next buttons accessible on touch and visually balanced.
- **FR-007 (Unit Tests)**: Add unit tests covering `PreferredQuality` options/normalization in `core:datastore`, hero slider index wrap helper, and download quality/size helpers.
- **FR-008 (Downloads Clarity)**: Each item in `DownloadsScreen` displays the cached poster thumbnail, movie/series title, season/episode chips (for series), resolved quality badge (with URL fallback or `نامشخص`), status label with semantic color, Persian percentage, and readable downloaded/total file size (`KB`/`MB`/`GB`). Responsive layout for both TV and Mobile.

## Out of Scope
- Changing backend/network contracts or link-matching server logic.
- Adding third-party slider/animation dependencies.
