# Implementation Plan: Stremio Full Integration (`010-stremio-integration`)

## Constitution Check
- **Module-First**: DTOs/models in `core:model`, HTTP clients in `core:network` (`stremio/` package), persistence in `core:datastore`, orchestration & UI in `app` (`stremio/` package).
- **No New Backend**: Reuses existing embedded `RemoteServer` for the local Stremio Addon endpoint and calls Stremio public endpoints directly (`api.strem.io`, user-configured addon hosts).
- **Test-First**: Unit tests with `MockWebServer` in `core:network` for `StremioAddonClient` and `StremioApiClient`; unit tests in `app` for `StremioAddonRouter` and `StremioDeepLink`.
- **Zero-Auth Default**: Everything optional.
- **SC-006**: Verified with `scripts/check-apk-sources.sh`.

## Architecture
1. **`core:model`** (`StremioModels.kt`): `StremioAddon`, `StremioStream`, `StremioSubtitle`, `StremioLibraryItem`.
2. **`core:datastore`** (`UserPreferencesRepository.kt`):
   - `stremioAddonsJson: String` (serialized list of installed addons)
   - `stremioAuthKey: String`, `stremioEmail: String`, `stremioConnected: Boolean`, `stremioLastSyncAtMs: Long`
   - `stremioServerEnabled: Boolean` (default `true`)
3. **`core:network`** (`stremio/`):
   - `StremioAddonClient.kt`: URL normalization (`stremio://` → `https://`), `fetchManifest`, `fetchStreams`, `fetchSubtitles`.
   - `StremioApiClient.kt`: `login(email, password)`, `getLibrary(authKey)`, `putLibraryItem(authKey, item)`.
   - `StremioDeepLink.kt`: builds `stremio:///detail/{movie|series}/{imdbId}` and `https://web.stremio.com/#/detail/...` URIs.
4. **`app`** (`stremio/` & `remote/`):
   - `StremioManager.kt`: coordinates DataStore, installed addons, stream/subtitle aggregation, and account sync.
   - `StremioAddonRouter.kt`: handles `/stremio/manifest.json`, `/stremio/catalog/...`, `/stremio/meta/...`, `/stremio/stream/...` using `CatalogRepository`.
   - Hook `StremioAddonRouter` into `RemoteServer.kt` BEFORE the `X-FM-Token` auth check so Stremio clients can read the addon without pairing.
5. **UI**:
   - `SettingsScreen.kt`: Stremio section with:
     - Local Addon Server URL + toggle (so user can add FreeMovie into Stremio)
     - Installed Addons manager (add `manifest.json` URL, toggle enabled, remove)
     - Optional Stremio Account login/authKey sync + disconnect
   - `DetailScreen.kt`:
     - «باز کردن در Stremio» deep link button
     - «افزودن به کتابخانه Stremio» button (when account connected)
     - Additional streams section from enabled Stremio addons (playable directly in ExoPlayer if HTTP/HTTPS)
   - All Persian UI strings in `app/src/main/res/values/strings.xml`.
