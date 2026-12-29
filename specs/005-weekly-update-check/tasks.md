# Tasks: Non-Intrusive Weekly GitHub Update Check (`005-weekly-update-check`)

- [x] **T001**: Write `spec.md`, `plan.md`, `tasks.md` under `specs/005-weekly-update-check/`.
- [x] **T002**: Extend `UserPreferences` / `UserPreferencesRepository` in `core:datastore` with update check timestamps, snooze timestamp, and cached release metadata.
- [x] **T003**: Create `AppUpdateChecker.kt` and `AppUpdateManager.kt` in `freemovie-tv/app`, register in `AppModule`, and add `appVersion` to `RemoteStateResponse`.
- [x] **T004**: Add Persian RTL strings and integrate non-intrusive banner in `HomeScreen` + manual check card in `SettingsScreen` + startup trigger in `FreeMovieApp`.
- [x] **T005**: Update `freemovie-android-tv-remote` (`UpdateChecker`, `RemoteStorage`, `RemoteModels`, `RemoteViewModel`, `ConnectScreen`) with 7-day cadence, snooze/dismiss, manual check, and fixed `FreeMovieIR/freemovie-tv` repo name.
- [x] **T006**: Add JUnit unit tests for version comparison, JSON parsing, 7-day check cadence, and snooze gating in both apps.
- [x] **T007**: Run unit tests, `assembleDebug` for both apps, and `scripts/check-apk-sources.sh` on `freemovie-tv`.
