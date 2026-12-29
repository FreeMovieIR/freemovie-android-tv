# Feature Specification: Non-Intrusive Weekly GitHub Update Check (`005-weekly-update-check`)

**Feature Branch**: `005-weekly-update-check`  
**Created**: 2026-12-29  
**Status**: Active

## Goal
Both **FreeMovie TV** (`FreeMovieIR/freemovie-tv`) and **FreeMovie Android TV Remote** (`FreeMovieIR/freemovie-android-tv-remote`) must check their GitHub Releases endpoint for newer versions at most **once every 7 days**, and suggest the update to the user in a **subtle, dismissible, non-intrusive** way — never interrupting playback, never blocking startup, and never nagging the user more than once per week.

Strictly aligned with the FreeMovie TV Constitution:
- Zero new Gradle dependencies (reuses existing `OkHttpClient`, `kotlinx.serialization`, and `DataStore` / `SharedPreferences`).
- Zero tracking, telemetry, or external backend beyond public `api.github.com/repos/<owner>/<repo>/releases/latest`.
- Zero upstream provider names (`SC-006`).
- Full Persian RTL strings in `strings.xml`.

## User Stories
1. **US1 — Weekly Automatic GitHub Check (P1)**:
   - On app startup (background coroutine, non-blocking), check if at least 7 days (`604,800,000 ms`) have elapsed since the last GitHub API check.
   - If 7 days have NOT elapsed, skip the network call and use cached release metadata if still valid and not snoozed.
   - Compare semantic versions (`major.minor.patch`, stripping leading `v`/`V`).
   - Prefer an `.apk` asset `browser_download_url`; fall back to `html_url` if no APK asset is attached.
   - Fail silently on network errors / rate limits / offline devices without showing any error toast or blocking UI.

2. **US2 — Non-Intrusive Weekly Suggestion & Snooze (P1)**:
   - **Never** show a modal dialog or interrupt video playback (`PlayerScreen`).
   - Show a compact, dismissible banner:
     - **TV app (`freemovie-tv`)**: slim banner under the top bar of `HomeScreen` when a newer version is available and not dismissed within the last 7 days. Offers **نصب نسخه جدید** (opens download URL) and **بعداً** (snoozes suggestions for 7 days).
     - **Remote app (`freemovie-android-tv-remote`)**: compact banner in `ConnectScreen` with **دانلود** and **بعداً** (snoozes suggestions for 7 days).
   - Once the user taps **بعداً** (or dismisses), do not show the prompt again for 7 days (`dismissedAtMs`).

3. **US3 — Manual Check in Settings / Connect Screen (P2)**:
   - Users can tap **بررسی نسخه جدید** in TV `SettingsScreen` (or Remote `ConnectScreen`) to bypass the 7-day cache immediately and check GitHub on demand.
   - Shows the current version, check status (به‌روز است / نسخه جدید موجود است / خطا در اتصال), and download button if a newer version exists.

4. **US4 — Accurate Repo & Version Tracking for Remote App (P1)**:
   - Remote app checks `FreeMovieIR/freemovie-android-tv-remote` against its own `BuildConfig.VERSION_NAME`.
   - Remote app checks `FreeMovieIR/freemovie-tv` (fixed from archived `FreeMovieIR/freemovie-android-tv`) against the connected TV's live `appVersion` (fallback `"0.1.0"`).

## Success Criteria
- Semantic version comparison, GitHub release JSON parsing, 7-day check cadence, and 7-day snooze/dismiss gating have JUnit unit tests in both repos.
- Both apps compile cleanly (`assembleDebug`) and all unit tests pass.
- `scripts/check-apk-sources.sh` passes on `freemovie-tv` with zero leaks.
