# Implementation Plan: Cinema-Grade Android TV Player

## Architecture
Keep all changes strictly inside `app/` to preserve `core:*` module stability and avoid unnecessary rebuilds:
1. **`app/src/main/java/ir/freemovie/tv/ui/player/PlayerLogic.kt`**: Pure, testable Kotlin helpers:
   - Seek clamping (`calculateSeekTarget`), progress fraction (`calculateProgressFraction`), remaining duration (`calculateRemainingMs`)
   - Video resolution badge classification (`resolveVideoQualityLabel`)
   - Playback speed options and Persian labels
   - Resize mode enum (`FIT`, `ZOOM`, `FILL`) mapped to Media3 `AspectRatioFrameLayout`
   - Playback error classification to Persian string resource keys
   - Track option DTO (`PlayerTrackOption`)
2. **`app/src/main/java/ir/freemovie/tv/ui/player/PlayerIcons.kt`**: Minimal, crisp Compose `Canvas` / `ImageVector` icons (Play, Pause, Rewind 10s, Forward 10s, Subtitles, Audio, Speed, Aspect, External Player, Back, Replay, Settings) rendered sharply at 1080p/4K with zero extra APK bloat.
3. **`app/src/main/java/ir/freemovie/tv/ui/player/PlayerScreen.kt`**: Redesigned TV player composable with:
   - Top cinema gradient bar (Back button, title, season/episode subtitle, detected quality badge)
   - Bottom cinema gradient OSD (LTR interactive seek bar with buffered indicator, elapsed/total/remaining time, icon transport controls, settings pills)
   - Floating seek feedback HUD (`-۱۰ ثانیه` / `+۱۰ ثانیه`)
   - Smooth buffering spinner and paused indicator
   - Resume prompt card when saved watch progress > 15s
   - Sleek TV settings drawer/panel (Subtitles, Audio, Speed, Resize Mode)
   - Error overlay (classified Persian message + Retry + External Player)
   - Ended overlay (Replay + Back)
   - `keepScreenOn = true` on `PlayerView`
   - Full D-pad key handling + BackHandler stack (panel -> overlay -> exit)
   - Periodic and on-dispose `WatchProgressDao` + `WatchNextHelper` persistence
4. **`app/src/main/res/values/strings.xml`**: All new Persian UI labels (no emojis, no provider names).
5. **`app/src/main/java/ir/freemovie/tv/MainActivity.kt`**: Pass `onBack = { navController.popBackStack() }` into `PlayerScreen`.
6. **`app/src/test/java/ir/freemovie/tv/ui/player/PlayerLogicTest.kt`**: JUnit tests covering pure player math/classification helpers.
