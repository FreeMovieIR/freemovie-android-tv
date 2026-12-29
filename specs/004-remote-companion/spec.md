# Feature Specification: Remote Companion Server (`004-remote-companion`)

**Feature Branch**: `004-remote-companion`  
**Created**: 2026-12-29  
**Status**: Active

## Goal
Add a lightweight, LAN-only, zero-dependency remote control server to **FreeMovie TV** so the companion phone app (`FreeMovieIR/freemovie-android-tv-remote`) can discover the TV automatically, pair with a 6-digit PIN, navigate the TV UI smoothly, type Persian/English search queries from the phone, browse/cast movies & episodes straight to the TV, and control playback & volume in real time.

Strictly aligned with the FreeMovie TV Constitution:
- Zero new Gradle dependencies.
- Zero external backend / cloud / accounts / analytics.
- LAN-only with 6-digit PIN pairing token.
- Zero upstream provider names (`SC-006`).
- `minSdk 23`, `targetSdk 34`, `compileSdk 36`, JDK 17.

## User Stories
1. **US1 — Auto-Discovery & PIN Pairing (P1)**:
   - TV advertises `_freemovie._tcp.` via Android `NsdManager` with the local server port (default `8765`, automatic fallback to any available port).
   - TV generates and persists a 6-digit pairing PIN shown in `SettingsScreen` alongside the TV's LAN IP and port.
   - Phone pairs via `POST /api/v1/pair` with `{"pin": "...", "deviceName": "..."}` and receives a session token required via `X-FM-Token` header on all protected endpoints.
   - User can toggle the remote server on/off or regenerate the PIN/token from `SettingsScreen`.

2. **US2 — Smooth D-Pad, Touchpad & Keyboard Navigation (P1)**:
   - `POST /api/v1/dpad` dispatches real `KeyEvent` actions (`up`, `down`, `left`, `right`, `ok`, `back`, `home`, `menu`) to the active `MainActivity`.
   - `POST /api/v1/navigate` jumps directly to `home`, `search`, `library`, `downloads`, or `settings`.
   - `POST /api/v1/text` pushes Persian/English text straight into the search screen and optionally triggers search.

3. **US3 — Full Playback & Volume Control (P1)**:
   - `GET /api/v1/state` returns the live snapshot: current route, `nowPlaying` (title, position, duration, playing state, speed, subtitle enabled/delay, season/episode, aspect mode), volume/maxVolume/muted.
   - `POST /api/v1/playback` executes `play`, `pause`, `toggle`, `stop`, `seek_by`, `seek_to`, `skip_intro`, `speed`, `subtitle_toggle`, `subtitle_delay`, `aspect_next`, `bookmark_add`, `volume_up`, `volume_down`, `volume_set`, `mute_toggle`, `xray_toggle`, `next_episode`, `prev_episode`.

4. **US4 — Pick Movie on Phone & Play on TV (P1)**:
   - `GET /api/v1/catalog/trending` exposes cached/live trending titles from the TV's `CatalogRepository` (no API key needed on the phone).
   - `GET /api/v1/catalog/search?q=...` proxies search through the TV's `CatalogRepository`.
   - `GET /api/v1/catalog/links?type=movie|tv&tmdbId=...` returns direct links (`label`, `quality`, `size`, `url`) with `SC-006` anonymity.
   - `POST /api/v1/cast` opens a title's detail screen OR directly starts playback of a selected URL on the TV.

5. **US5 — Built-in Web Remote Fallback (P2)**:
   - `GET /` serves a minimal self-contained dark RTL Persian HTML remote controller so users can also control the TV from any phone browser if the APK is not yet installed.

## Success Criteria
- All protocol parsing, routing, auth/PIN verification, and JSON serialization have JUnit unit tests.
- `./gradlew assembleDebug` and unit tests pass cleanly in `freemovie-tv`.
- `scripts/check-apk-sources.sh` passes with zero leaks.
- Companion phone app (`freemovie-android-tv-remote`) compiles cleanly with `./gradlew assembleDebug` and passing unit tests.
