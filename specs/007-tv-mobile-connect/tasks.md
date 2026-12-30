# Tasks: TV ↔ Mobile Connect (`007-tv-mobile-connect`)

- [ ] **T1**: Extend `RemoteModels.kt` with `startPositionMs` and sync DTOs; add `RemoteSyncMerger.kt` with pure last-write-wins merge logic.
- [ ] **T2**: Add `GET /api/v1/sync/snapshot` and `POST /api/v1/sync/merge` to `RemoteServer.kt` and wire `WatchProgressDao` + `MyListDao` through `RemoteManager` & `AppModule`.
- [ ] **T3**: Add `startPositionMs` support to `Routes.player(...)` in `MainActivity.kt` and `PlayerScreen.kt`.
- [ ] **T4**: Implement `TvConnectClient.kt`, `TvNsdDiscoverer.kt`, and `TvConnectManager.kt` (auto-discovery, pairing, live state polling, cast, queue, handoff, pull-to-phone, D-Pad, keyboard, sync).
- [ ] **T5**: Build `TvConnectScreen.kt` (discovery/PIN pairing + 3-tab Cinema Companion UI) and add Persian strings to `strings.xml`.
- [ ] **T6**: Wire TV Connect entry & actions into `MainActivity.kt`, `HomeScreen.kt`, `DetailScreen.kt`, `PlayerScreen.kt`, and `SettingsScreen.kt`.
- [ ] **T7**: Add JUnit tests in `RemoteSyncTest.kt` and `TvConnectClientTest.kt`.
- [ ] **T8**: Run Gradle builds + unit tests for both `tv` and `mobile` flavors and run `scripts/check-apk-sources.sh`.
