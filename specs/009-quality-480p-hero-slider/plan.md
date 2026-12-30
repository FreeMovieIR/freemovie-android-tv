# Plan 009 — 480p Default Quality Setting & Professional Hero Slider

## Architecture & Minimal Changes
1. **`core:datastore`** (`UserPreferencesRepository.kt`):
   - Add `PreferredQuality` helper object with `OPTIONS = listOf("1080p", "720p", "480p", "auto")` and `normalize(value: String): String` so both UI and tests share a single source of truth.
   - Keep `DEFAULT = "1080p"` and preserve existing DataStore key `"preferredQuality"`.
2. **`app/src/main/res/values/strings.xml`**:
   - Add `settings_quality_auto` (`خودکار`), `hero_prev_slide` (`اسلاید قبلی`), `hero_next_slide` (`اسلاید بعدی`).
3. **`app/src/main/java/ir/freemovie/tv/ui/settings/SettingsScreen.kt`**:
   - Replace the mislabeled `refresh` cycling button in the `settings_quality` row with a clean `QualitySelectorRow` offering direct selectable chips for `1080p`, `720p`, `480p`, and `خودکار`.
   - Use `FlowRow` (or stacked column on compact screens) so it never overflows on narrow phones while remaining crisp and D-pad-friendly on TV.
4. **`app/src/main/java/ir/freemovie/tv/ui/home/HomeScreen.kt`**:
   - Extract `HeroSliderMath` (or `nextHeroIndex`/`prevHeroIndex`) pure helper for clean testability and upgrade `FmHeroSlider`:
     - `Crossfade` (550ms) between hero items.
     - Subtle animated Ken Burns scale (`1.0f -> 1.055f`) synced to slide display and paused when focused.
     - Layered cinematic gradients (bottom-up slate vignette + directional RTL gradient + subtle top edge sheen for header separation).
     - Glassmorphic metadata pills (type badge in amber, year pill, rating pill with Canvas star vector).
     - Polished CTA button with crisp vector play icon.
     - Responsive TV (`320.dp`, start-aligned `0.58f`) vs Mobile (`268.dp`, bottom-anchored full width).
     - Horizontal swipe gesture (`pointerInput` `detectHorizontalDragGestures`) with RTL-aware direction mapping, plus subtle clickable prev/next glass arrow buttons and D-pad Left/Right support.
     - Animated expanding pill indicators with live amber auto-advance progress bar (`6_000L` cycle, reset on slide change, paused on focus).
5. **Verification**:
   - Extend `core/datastore/src/test/java/ir/freemovie/tv/core/datastore/UserPreferencesTest.kt` for `PreferredQuality` options, normalization, and `480p` inclusion.
   - Run Gradle unit tests for `core:datastore` and `app`, plus `assembleTvDebug` / `assembleMobileDebug` (check flavor names in `app/build.gradle.kts`).
   - Run `SC-006` forbidden-provider grep check.
   - Re-index `codebase-memory-mcp`.
