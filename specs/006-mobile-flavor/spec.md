# Feature Specification: FreeMovie Mobile Flavor & Automated Sync

**Feature ID**: `006-mobile-flavor`
**Status**: In Progress
**Target Repos**:
- Source of truth: `FreeMovieIR/freemovie-android-tv` (`main`)
- Public mobile mirror & releases: `FreeMovieIR/freemovie-android` (`master`)

## User Requirements

1. Maintain `freemovie-android-tv` as the single source of truth with two Gradle product flavors: `tv` (`ir.freemovie.tv`) and `mobile` (`ir.freemovie.mobile`).
2. Keep 100% feature parity between TV and mobile across all shared modules (`core:*`, catalog, search, details, library, downloads, cinephile passport, roulette, player, settings), disabling only TV-exclusive capabilities on mobile:
   - Android TV Home Screen Channels & Watch Next (`TvChannelRefreshWorker`, `TvChannelsHelper`, `WatchNextHelper`, `TvChannelInitializeReceiver`).
   - TV Remote Companion HTTP/NSD QR server (`RemoteManager`, `RemoteIntroScreen`).
3. Full mobile UX adaptation:
   - Display name: `FreeMovie`.
   - Bottom navigation bar on top-level tabs (`خانه`, `جستجو`, `آرشیو`, `دانلودها`, `تنظیمات`).
   - Free screen rotation for browsing; auto-landscape + immersive mode inside `PlayerScreen` with restoration on exit.
   - Touch-friendly player gestures: single-tap controls toggle, double-tap ±10s seek, vertical left-side brightness drag, vertical right-side volume drag.
   - Roulette & Passport quick access from Home header on mobile.
4. Separate weekly update checks via `BuildConfig.UPDATE_REPO`:
   - `tv`: `FreeMovieIR/freemovie-android-tv`
   - `mobile`: `FreeMovieIR/freemovie-android`
5. Automated CI/CD sync:
   - Push to `main`: sync source + mobile README to `FreeMovieIR/freemovie-android` (`master`).
   - Tag `v*`: sync source + build signed `assembleMobileRelease` APK + run SC-006 source-anonymity check + publish GitHub Release on `FreeMovieIR/freemovie-android`.
6. Release signing via dedicated mobile keystore stored strictly in GitHub Secrets (never committed to git).

## Acceptance Criteria

- [ ] `./gradlew assembleTvDebug assembleMobileDebug testTvDebugUnitTest testMobileDebugUnitTest :core:model:test` passes cleanly.
- [ ] SC-006 check (`scripts/check-apk-sources.sh`) passes on both TV and mobile APKs.
- [ ] Mobile manifest contains no `LEANBACK_LAUNCHER`, no EPG permissions, no `TvChannelInitializeReceiver`, and no locked landscape orientation.
- [ ] Mobile APK installs alongside TV APK (`ir.freemovie.mobile` vs `ir.freemovie.tv`).
- [ ] `FreeMovieIR/freemovie-android` `master` contains the synced buildable project and updated mobile README, plus the signed release APK attached to a GitHub Release.
