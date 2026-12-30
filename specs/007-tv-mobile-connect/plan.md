# Technical Plan: TV ↔ Mobile Connect (`007-tv-mobile-connect`)

## Architecture
1. **Shared Protocol Models (`app/.../remote/RemoteModels.kt`)**:
   - Extend `RemoteCastRequest` with `startPositionMs: Long = 0L` (backward compatible via default value).
   - Add `RemoteSyncProgressDto`, `RemoteSyncMyListDto`, `RemoteSyncTitleDto`, `RemoteSyncSnapshotResponse`, `RemoteSyncMergeRequest`.
2. **TV Server Enhancements (`app/.../remote/RemoteServer.kt`, `RemoteManager.kt`, `AppModule.kt`, `MainActivity.kt`, `PlayerScreen.kt`)**:
   - Inject `WatchProgressDao` and `MyListDao` into `RemoteManager` / `RemoteServer`.
   - Implement pure `RemoteSyncMerger` helper (unit-testable) for deterministic last-write-wins merging of `watch_progress` and `my_list`.
   - Add `GET /api/v1/sync/snapshot` and `POST /api/v1/sync/merge` (protected by `X-FM-Token`).
   - Pass `startPositionMs` through `Routes.player(...)` into `PlayerScreen` so handoff resumes at the exact second.
3. **Mobile Client (`app/.../remote/TvConnectClient.kt`, `TvConnectManager.kt`, `TvNsdDiscoverer.kt`)**:
   - `TvConnectClient`: Pure Kotlin HTTP/JSON client (zero new deps, `HttpURLConnection` with sensible timeouts, `X-FM-Token` header) talking to every TV endpoint (`/health`, `/pair`, `/state`, `/dpad`, `/navigate`, `/text`, `/playback`, `/cast`, `/queue`, `/sync/snapshot`, `/sync/merge`).
   - `TvNsdDiscoverer`: Android `NsdManager` discovery for `_freemovie._tcp.` emitting live discovered TVs.
   - `TvConnectManager`: Singleton managed by Koin (active on mobile), persists paired TV (`host`, `port`, `token`, `tvName`) in `SharedPreferences`, polls `/api/v1/state` gently while connected, exposes `StateFlow<TvConnectionState>`, and orchestrates pairing, casting, queueing, handoff, pull-to-phone, D-Pad, keyboard, and two-way Room sync.
4. **Mobile UI (`app/.../ui/connect/TvConnectScreen.kt`)**:
   - Clean, cinema-grade dark RTL Persian screen with amber accents.
   - Discovery & manual IP/PIN pairing card when disconnected.
   - 3-tab Cinema Companion (**در حال پخش** / **کنترل و کیبورد** / **همگام‌سازی**) when connected.
   - Integration points:
     - `HomeScreen`: Mobile header pill for TV Connect with live green/amber dot.
     - `DetailScreen`: Mobile "پخش روی تلویزیون" & "صف TV" actions when connected.
     - `PlayerScreen`: Mobile "انتقال به تلویزیون" handoff button when connected + `startPositionMs` support on both flavors.
     - `SettingsScreen`: Mobile TV Connect entry card showing live connection status.
5. **Testing**:
   - Unit tests for `RemoteSyncMerger`, `RemoteCastRequest.startPositionMs`, sync DTO serialization, and `TvConnectClient` URL/error parsing.
