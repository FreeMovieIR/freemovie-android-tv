# Implementation Plan: Non-Intrusive Weekly GitHub Update Check (`005-weekly-update-check`)

## Architecture

### Android TV App (`freemovie-tv`)
1. **`core:datastore` (`UserPreferencesRepository`)**:
   - Add persisted update preferences:
     - `lastUpdateCheckAtMs: Long = 0L`
     - `lastUpdateDismissedAtMs: Long = 0L`
     - `cachedUpdateTag: String = ""`
     - `cachedUpdateUrl: String = ""`
     - `cachedUpdateNotes: String = ""`
   - Expose helper `saveUpdateCheckResult(...)`, `snoozeUpdatePrompt(nowMs)`, and `clearCachedUpdate()`.
2. **`app` (`ir.freemovie.tv.update.AppUpdateChecker` & `AppUpdateManager`)**:
   - Pure Kotlin helper `AppUpdateChecker`:
     - `WEEK_MS = 7L * 24L * 60L * 60L * 1000L`
     - `isNewerVersion(currentVersion, latestTag): Boolean`
     - `shouldCheckNow(lastCheckAtMs, nowMs, force): Boolean`
     - `shouldShowPrompt(currentVersion, latestTag, dismissedAtMs, nowMs): Boolean`
     - `parseReleaseJson(jsonBody, currentVersion): AppUpdateInfo?`
   - `AppUpdateManager(context, okHttpClient, prefsRepository)`:
     - Holds `StateFlow<AppUpdateState>` (`visibleBanner`, `latestUpdate`, `checking`, `lastStatus`).
     - `checkIfDue(force: Boolean = false)` runs on `Dispatchers.IO`, silently catches errors.
     - `dismissForWeek()` persists `lastUpdateDismissedAtMs = nowMs` and hides the banner.
     - `openDownload(context, url)` opens `Intent(ACTION_VIEW, Uri.parse(url))` safely via `runCatching`.
3. **UI Integration**:
   - `FreeMovieApp`: trigger `updateManager.checkIfDue()` asynchronously on startup (non-blocking, skipped if checked < 7 days ago).
   - `HomeScreen`: render a slim, D-pad-focusable, dismissible update banner right below the top bar only when `visibleBanner != null` (never during playback).
   - `SettingsScreen`: add an **بروزرسانی برنامه** card showing current version (`BuildConfig.VERSION_NAME`), latest status, **بررسی نسخه جدید** button, and **نصب / دانلود** button when an update is available.
4. **Remote Protocol**:
   - Add `appVersion: String = BuildConfig.VERSION_NAME` to `RemoteStateResponse` so the companion phone app can compare the actual installed TV version.

### Companion Remote App (`freemovie-android-tv-remote`)
1. **`RemoteStorage`**:
   - Persist `lastUpdateCheckAtMs`, `lastUpdateDismissedAtMs`, `cachedRemoteTag/Url`, `cachedTvTag/Url`.
2. **`UpdateChecker`**:
   - Add `WEEK_MS`, `shouldCheckNow(...)`, `shouldShowPrompt(...)`, and `parseRelease(...)`.
   - Fix TV repo constant to `FreeMovieIR/freemovie-tv`.
3. **`RemoteViewModel`**:
   - Check at startup only if `shouldCheckNow(...)` is true (7-day cadence).
   - Expose `checkForUpdates(force = true)` and `dismissUpdatesForWeek()`.
   - Use `tvState.appVersion` (fallback `"0.1.0"`) when comparing TV version.
   - Surface non-intrusive dismissible banner on `ConnectScreen` with **دانلود**, **بعداً**, and a manual **بررسی نسخه جدید** button.
