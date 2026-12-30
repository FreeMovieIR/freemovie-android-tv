# Tasks 009 — 480p Default Quality Setting & Professional Hero Slider

- [x] Write `spec.md`, `plan.md`, and `tasks.md`
- [x] Add `PreferredQuality` options (`1080p`, `720p`, `480p`, `auto`) and normalization in `core:datastore`
- [x] Add Persian strings for `auto` quality, slider navigation, and downloads labels in `strings.xml`
- [x] Replace `settings_quality` cycle button with direct selectable chips (`1080p`, `720p`, `480p`, `خودکار`) in `SettingsScreen.kt`
- [x] Redesign `FmHeroSlider` in `HomeScreen.kt` (Crossfade, Ken Burns, layered scrim, glass badges, play icon CTA, responsive TV/mobile layout, swipe + D-pad + arrows, animated progress pill indicators)
- [x] Upgrade `DownloadsScreen.kt` to display poster thumbnail, movie/series title, season/episode chips, resolved quality badge (with URL fallback), status color, Persian percentage, and downloaded/total file size
- [x] Add unit tests in `UserPreferencesTest.kt`, `HomeSliderTest.kt`, and `DownloadsHelpersTest.kt`
- [x] Run unit tests, build TV & Mobile debug APKs, and verify `SC-006`
- [x] Update `codebase-memory-mcp` index and mark tasks done
