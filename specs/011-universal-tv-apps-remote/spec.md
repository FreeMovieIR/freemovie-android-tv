# Feature Specification: Universal TV Apps Remote (`011-universal-tv-apps-remote`)

**Feature ID**: `011-universal-tv-apps-remote`  
**Created**: 2026-12-30  
**Status**: In Progress

## Goal
Allow users of **FreeMovie Remote** (`ir.freemovie.remote`) to launch and control **all installed video, movie, series, and TV apps** on their Android TV box (such as Aparat, Filimo, Namava, Filmnet, GapFilm, Lenz, AslMoviez, Telewebion, YouTube, VLC, and Mi Video Player) — not just FreeMovie TV itself.

## Architecture
1. **FreeMovie TV (`ir.freemovie.tv`) — LAN Apps API (Zero New Deps)**
   - `GET /api/v1/apps` (protected by `X-FM-Token`): lists installed Leanback TV apps (excluding system noise unless media/player), including `packageName`, `label`, and `category` (`media` | `other`).
   - `POST /api/v1/apps/launch` (protected by `X-FM-Token`): accepts `{ "packageName": "...", "deepLink": "..." }` and launches either a validated deep link (`aparat://`, `filimo://`, `namava://`, `https://aparat.com/...`, `https://www.youtube.com/...`, etc.) or the app's Leanback/standard launcher activity.
   - `<queries>` entry for `android.intent.category.LEANBACK_LAUNCHER` in `AndroidManifest.xml` (required on Android 11+ / `targetSdk 34`).

2. **FreeMovie Remote (`ir.freemovie.remote`) — Direct System Control via Android TV Remote v2**
   - Pure Kotlin + JDK `SSLSocket` + Android KeyStore self-signed RSA client cert + minimal protobuf wire codec (zero new Gradle dependencies).
   - Auto-discovers `_androidtvremote2._tcp.` via `NsdManager` (fallback to paired FreeMovie TV IP on ports `6466` / `6467`).
   - One-time pairing (`port 6467`) with the 6-character hex PIN shown by Android TV, verifying SHA-256 secret hash per the official Android TV Remote v2 protocol.
   - Persistent mTLS control session (`port 6466`) with keepalive ping handling, sending:
     - Navigation keys: `DPAD_UP`, `DPAD_DOWN`, `DPAD_LEFT`, `DPAD_RIGHT`, `DPAD_CENTER`, `BACK`, `HOME`, `MENU`
     - Media keys: `MEDIA_PLAY_PAUSE`, `MEDIA_REWIND`, `MEDIA_FAST_FORWARD`, `MEDIA_PREVIOUS`, `MEDIA_NEXT`
     - Volume keys: `VOLUME_UP`, `VOLUME_DOWN`, `VOLUME_MUTE`
     - Text input (`remote_ime_key_inject` / `remote_ime_batch_edit`)
     - App link launch (`remote_app_link_launch_request`) for launching Aparat/Filimo/Namava/YouTube even when FreeMovie TV is not running.
   - New **«اپ‌ها» (Apps)** tab in bottom navigation:
     - Quick-launch grid of installed media apps (with curated Persian labels/presets for Aparat, Filimo, Namava, Filmnet, GapFilm, Lenz, AslMoviez, Telewebion, YouTube, VLC, Mi Video Player, FreeMovie TV).
     - System Remote v2 pairing card/status pill.
     - Tactile system D-Pad, Back/Home/Menu, Media transport, Volume/Mute, search/text input bar, and deep-link sender (paste Aparat/YouTube link).

## Acceptance Criteria
- `freemovie-tv`: unit tests for app launch validation & serialization, `./gradlew assembleTvDebug testTvDebugUnitTest` passes.
- `freemovie-android-tv-remote`: unit tests for Android TV Remote v2 protobuf codec, pairing secret hashing, and URL/app helpers; `./gradlew assembleDebug testDebugUnitTest` passes.
- Verified live on the connected Xiaomi TV Box (`MiTV-AFKR0`, Android 11, `10.179.187.198`).
