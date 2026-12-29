# Feature Specification: Cinema-Grade Android TV Player

**Feature Branch**: `002-tv-player-ux`  
**Created**: 2026-12-29  
**Status**: Active

## Goal
Transform `PlayerScreen` into a beautiful, cinema-grade, 10-foot Android TV video player strictly aligned with `DESIGN.md` (slate-950/800 canvas, `#F59E0B` amber focus ring and progress accent, bundled `Vazirmatn-FD`, full Persian RTL, LTR timeline direction, zero emojis, zero new backend/dependencies).

## User Stories
1. **US1 — Immersive Cinema Controls & Scrubber (P1)**: User sees smooth top/bottom gradient scrims with title, season/episode subtitle, detected resolution badge (`4K`/`1080p`/`720p`), live buffering indicator, interactive LTR seek bar with buffered track and remaining time, and icon-led transport buttons.
2. **US2 — Full D-pad Ergonomics & Instant Seek HUD (P1)**: Pressing Left/Right seeks immediately with a crisp floating HUD even when controls are hidden; Up/Down/Center wakes the OSD and restores focus cleanly; Back closes any open panel before hiding the OSD or exiting.
3. **US3 — In-Player Settings Panel (P1)**: User can pick subtitle tracks (or off), audio tracks, playback speed (`0.75x`–`2x`), and video aspect/resize mode (`FIT`, `ZOOM`, `FILL`) via a sleek RTL side panel reachable strictly by D-pad.
4. **US4 — Resume, Preferences & Resilience (P1)**: Player respects `UserPreferences.subtitleEnabled`, keeps the TV screen awake (`keepScreenOn`), offers a clean Resume / Start Over prompt when saved progress exists, displays actionable Persian error classification with Retry + External Player, and handles Playback Ended with Replay + Back.

## Non-Functional Constraints
- Maintain `minSdk 23`, `targetSdk 34`, `compileSdk 36`.
- Zero new Gradle dependencies (custom lightweight Compose vector icons).
- Zero upstream provider names anywhere in UI/strings/logs (`SC-006`).
- All visible Persian strings defined in `app/src/main/res/values/strings.xml`.
- Existing unit tests and `./gradlew assembleDebug` must pass.
