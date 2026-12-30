# Feature Specification: TV ↔ Mobile Connect & Cinema Companion (`007-tv-mobile-connect`)

**Feature ID**: `007-tv-mobile-connect`  
**Created**: 2026-12-30  
**Status**: In Progress

## Goal
Deliver a seamless, zero-backend, LAN-only connection between **FreeMovie TV** (`ir.freemovie.tv`) and **FreeMovie Mobile** (`ir.freemovie.mobile`) that gives movie lovers a true **cinema companion experience**:
- Auto-discover TVs on the local network (`_freemovie._tcp.`) and pair once with a 6-digit PIN.
- One-tap **"پخش روی تلویزیون" (Play on TV)** and **"افزودن به صف تلویزیون" (Add to TV Queue)** from any movie or series detail screen on mobile.
- Seamless **Handoff** in both directions:
  - **Mobile → TV**: Pause phone player and continue on TV at the exact second (`startPositionMs`).
  - **TV → Mobile ("ادامه روی گوشی")**: Pull what's currently playing on TV straight onto the phone at the exact second and pause the TV.
- **Two-Way Sync** of **Continue Watching (`watch_progress`)** and **My List (`my_list`)** using last-write-wins (`updatedAt` / `addedAt`), with zero cloud or accounts.
- Rich **Second-Screen Cinema Companion** (`TvConnectScreen`) with Now Playing controls, scrubber, volume, speed, aspect ratio, subtitle toggle/delay, bookmark moment, X-Ray info card, live Watch Queue, tactile D-Pad + quick screen jumps, Persian/English keyboard to TV search, and one-tap Sync.

## Constitutional Compliance
- **Zero new Gradle dependencies** (uses JDK `HttpURLConnection` / `NsdManager` / existing `kotlinx.serialization`).
- **Zero external backend / cloud / accounts / analytics**.
- **LAN-only with 6-digit PIN & `X-FM-Token` header auth**.
- **Zero upstream provider names (`SC-006`)**.
- `minSdk 23`, `targetSdk 34`, `compileSdk 36`, JDK 17.
- Full Persian RTL, Vazirmatn font, FreeMovie amber/slate tokens.

## User Stories
1. **US1 — Auto-Discovery & Persistent Pairing (P1)**: Mobile discovers `_freemovie._tcp.` TVs via `NsdManager` (plus manual IP:Port fallback), pairs with the 6-digit PIN shown on TV, persists host/port/token/tvName, and auto-reconnects when the app opens on the same Wi-Fi.
2. **US2 — Cast to TV & Watch Queue (P1)**: From `DetailScreen` on mobile, users tap **"پخش روی تلویزیون"** to start any movie quality or TV episode on TV, or **"افزودن به صف"** to queue it for marathon watching.
3. **US3 — Two-Way Seamless Handoff (P1)**: From `PlayerScreen` on mobile, users tap **"انتقال به TV"** to launch on TV at the exact `positionMs` and pause locally. From `TvConnectScreen`, users tap **"ادامه روی گوشی"** to pause TV and resume on mobile at the exact `positionMs`.
4. **US4 — Two-Way Sync of Continue Watching & My List (P1)**: New TV endpoints `GET /api/v1/sync/snapshot` and `POST /api/v1/sync/merge` exchange and merge `watch_progress` and `my_list` (last-write-wins), persisting directly into Room on both devices.
5. **US5 — Second-Screen Cinema Companion UI (P1)**: Dedicated `TvConnectScreen` reachable from Home header (live connected dot pill) and Settings, with 3 tabs: **در حال پخش** (second-screen player + X-Ray + queue), **کنترل و کیبورد** (D-Pad + quick routes + search keyboard), and **همگام‌سازی** (archive/progress sync + connection controls).

## Acceptance Criteria
- All new sync merge, request/response serialization, and TV client URL/auth helpers have JUnit unit tests.
- Backward-compatible with existing `freemovie-android-tv-remote` endpoints.
- `./gradlew assembleTvDebug assembleMobileDebug testTvDebugUnitTest testMobileDebugUnitTest :core:model:test` passes cleanly.
- `scripts/check-apk-sources.sh` passes with zero leaks.
