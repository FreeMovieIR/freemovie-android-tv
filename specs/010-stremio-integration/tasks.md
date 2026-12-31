# Tasks: Stremio Full Integration (`010-stremio-integration`)

- [x] T001 Inspect existing architecture, TVI pattern, RemoteServer, DetailScreen, SettingsScreen.
- [x] T002 Create `core:model` Stremio domain models (`StremioModels.kt`).
- [x] T003 Extend `core:datastore` `UserPreferences` & `UserPreferencesRepository` for Stremio addons, server toggle, and optional account authKey.
- [x] T004 Implement `StremioAddonClient`, `StremioApiClient`, and `StremioDeepLink` in `core:network`.
- [x] T005 Add unit tests (`MockWebServer`) for `StremioAddonClient`, `StremioApiClient`, and `StremioDeepLink`.
- [x] T006 Implement `StremioAddonRouter` and wire `/stremio/*` routes into `RemoteServer.kt` (no pairing token, CORS `*`).
- [x] T007 Implement `StremioManager` in `app` and register Stremio singletons in `AppModule.kt`.
- [x] T008 Add unit tests for `StremioAddonRouter`.
- [x] T009 Add Persian UI strings in `strings.xml`.
- [x] T010 Wire Stremio card in `SettingsScreen.kt` (server URL, addons manager, account sync).
- [x] T011 Wire «باز کردن در Stremio», Stremio library button, and addon streams in `DetailScreen.kt`.
- [x] T012 Run Gradle unit tests, `:app:assembleTvDebug`, `:app:assembleMobileDebug`, and `scripts/check-apk-sources.sh`.
- [x] T013 Re-index `codebase-memory-mcp` repository graph.
