# Implementation Plan: Remote Companion Server (`004-remote-companion`)

## Architecture
Keep the TV-side server ultra-lightweight inside `app/src/main/java/ir/freemovie/tv/remote/`:
- `RemoteModels.kt` — Pure Kotlin `@Serializable` DTOs for health, pair, state, dpad, navigate, text, playback, cast, and catalog responses.
- `RemoteAuth.kt` — Pure Kotlin PIN generation, constant-time PIN check, token issuance/revocation/validation.
- `RemoteHttpParser.kt` — Pure Kotlin HTTP/1.1 request parser (method, path, query params, headers, UTF-8 body) & JSON response builder so it is 100% unit-testable on the JVM without sockets.
- `RemoteCommandBus.kt` — Singleton coroutine/StateFlow hub bridging the embedded HTTP server with `MainActivity`, `SearchViewModel`, and `PlayerScreen` (holds live `RemotePlaybackState`, active command callbacks, and current route).
- `RemoteServer.kt` — Embedded `java.net.ServerSocket` HTTP server running on `Dispatchers.IO`, dispatching requests through `RemoteAuth`, `RemoteHttpParser`, `RemoteCommandBus`, and `CatalogRepository`. Also serves the built-in mobile web remote HTML at `GET /`.
- `RemoteNsdAdvertiser.kt` — Android `NsdManager` wrapper registering `_freemovie._tcp.` on the LAN with safe teardown.
- `RemoteManager.kt` — Lifecycle owner started from `MainActivity` (enabled by default or toggled in Settings), exposes live `RemoteServerStatus` (running, ip, port, pin, pairedCount).

## Security & Privacy
- Binds only for local Wi-Fi usage; requires `X-FM-Token` on all mutating and catalog endpoints.
- Constant-time string comparison for PIN and token checks.
- Strictly sanitizes request size (max 64 KB body) and rejects malformed HTTP requests cleanly.
- Zero external dependencies, zero internet callbacks, zero upstream provider names (`SC-006`).
- All Persian strings in `app/src/main/res/values/strings.xml`.

## Companion Phone App (`freemovie-android-tv-remote`)
Created as a standalone Android project at `/Users/ricksabchez/workspace/projects/freemovie-android-tv-remote` matching `https://github.com/FreeMovieIR/freemovie-android-tv-remote`:
- Kotlin 2.2, Jetpack Compose Material 3, Navigation Compose, OkHttp, `kotlinx.serialization`, DataStore, Coil 3, Koin (same pinned versions as `freemovie-tv`).
- Bundled `Vazirmatn-FD` font, full RTL Persian UI, FreeMovie slate/amber palette.
- 4 screens: Remote (D-Pad + Touchpad + Quick Keyboard), Player (Scrub bar + Seek + Volume + Speed + Subtitles + Bookmarks + X-Ray + Sleep Timer), Discover & Cast (Trending + Search + Quality Picker + Cast to TV), Connect (NSD Auto-discovery + Manual IP:Port + 6-digit PIN Pairing).
