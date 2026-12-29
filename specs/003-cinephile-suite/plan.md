# Implementation Plan: Cinephile Suite (`003-cinephile-suite`)

## Architecture Decisions
1. **Pure Domain Models in `core:model`**:
   - Add `CastMember`, `DirectorInfo`, `CollectionInfo`, `CollectionItem`, `TitleExtras`, `MoodFilter`, `RuntimeFilter`, `RatingFilter`, `RoulettePick`, `CinephileStats` with `@Serializable` support where cached.
2. **Extended TMDB Contracts in `core:network`**:
   - Reuse existing `TmdbApi` and `TmdbDtos` (`append_to_response="external_ids,credits,videos"` is already sent!).
   - Parse `belongs_to_collection`, `credits.cast`, `credits.crew` directly from `TmdbDetailDto`.
   - Add `TmdbApi.collection(id)`, `TmdbApi.personMovieCredits(personId)`, and `TmdbApi.discoverMovies(...)`.
   - Add corresponding DTOs in `TmdbDtos.kt` and unit tests in `NetworkLayerTest.kt`.
3. **Pure Logic Helpers in `app`**:
   - `ui/cinephile/AmbientColorExtractor.kt` — samples a scaled `Bitmap` via Coil/ImageLoader (with safe in-memory `LruCache` and fallback slate-amber tint) with zero extra dependencies.
   - `ui/cinephile/RouletteEngine.kt` — maps mood/runtime/rating filters to TMDB discover params and ranks/explains top 3 picks excluding watched titles.
   - `ui/cinephile/PassportStatsCalculator.kt` — computes watch hours, completed count, favorite genres, top decades, and Persian cinephile archetype purely from Room snapshots.
   - `ui/cinephile/PassportPosterExporter.kt` — draws a high-contrast 1080×1350 PNG card using Android `Canvas` and saves to `MediaStore`/app external files.
   - `ui/player/DualSubtitleState.kt` — clean helper for secondary SRT/VTT cue lookup paired with primary `ExternalSubtitleEngine`.
4. **Screens & Integration**:
   - `ui/cinephile/RouletteScreen.kt` + `RouletteViewModel`
   - `ui/cinephile/PassportScreen.kt` + `PassportViewModel`
   - `ui/detail/DetailScreen.kt` — Ambilight backdrop halo, Cast row, Collection Timeline with watched checkmarks, More from Director row.
   - `ui/home/HomeScreen.kt` — Ambilight hero glow + quick-action pills for «امشب چی ببینم؟» and «سینماپاس».
   - `ui/player/PlayerScreen.kt` — X-Ray Pause/OSD side panel + Dual-Subtitle secondary SRT/VTT loader & stacked rendering.
   - `MainActivity.kt` & `AppModule.kt` — register `roulette` and `passport` routes & Koin ViewModels.
