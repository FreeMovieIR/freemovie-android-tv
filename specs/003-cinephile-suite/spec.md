# Feature Specification: Cinephile Suite (`003-cinephile-suite`)

**Feature Branch**: `003-cinephile-suite`  
**Created**: 2026-12-29  
**Status**: Active

## Goal
Elevate **FreeMovie TV** into a flagship cinephile experience on Android TV without adding any account, tracking, ads, new backend, or heavy third-party Gradle dependencies. Strictly aligned with `DESIGN.md` (slate-950/800/700 canvas, `#F59E0B` amber focus/accent, bundled `Vazirmatn-FD`, full Persian RTL, zero emojis, zero upstream provider names `SC-006`).

## Features / User Stories
1. **US1 — Cinema Ambilight & Pause X-Ray (P1)**:
   - Extract a tasteful dominant ambient color from poster/backdrop images (pure Android `Bitmap` sampling, cached in-memory) and render a subtle radial Ambilight glow behind `HomeScreen` hero and `DetailScreen` header.
   - Inside `PlayerScreen`, allow opening a sleek **X-Ray overlay** (triggered from OSD button or pause action) displaying title metadata, overview snippet, director, and cast chips loaded from TMDB via `CatalogRepository` — fully D-pad navigable without leaving playback.
2. **US2 — Mood & Time Roulette («امشب چی ببینم؟») (P1)**:
   - Add a dedicated D-pad route (`roulette`) reachable from `HomeScreen`.
   - 3-step selector: Mood (هیجانی / فکری / احساسی / کمدی / شبانه / خانوادگی), Runtime (زیر ۹۰ دقیقه / حدود ۲ ساعت / فرقی نداره), Minimum Rating (۷+ / ۸+ / هر امتیازی).
   - Uses TMDB `/discover/movie` and local cached catalog fallback, excludes already-watched titles from Room `WatchProgressDao`, animates a calm cinema reveal, and presents top 3 picks with a Persian rationale ("چرا الان می‌چسبه") and direct navigation to `DetailScreen`.
3. **US3 — Offline Cinephile Passport («سینماپاس») (P1)**:
   - Dedicated route (`passport`) reachable from `HomeScreen`.
   - Computes 100% locally from Room (`WatchProgressDao`, `TitleDao`, `MyListDao`): total watch time, completed/in-progress counts, favorite genres, top decades, and a personalized Persian cinephile archetype title.
   - Displays a shareable-style cinema passport poster card and allows saving a PNG summary card locally to app/pictures storage (`Canvas` rendering, zero new dependencies).
4. **US4 — Dual-Subtitle Mode (P1)**:
   - Extend the existing `ExternalSubtitleEngine` & `PlayerScreen` subtitle panel with a **secondary SRT/VTT slot** so cinephiles and language learners can view two subtitle languages stacked simultaneously (primary Persian above, secondary muted/smaller below), sharing the live delay/size/background/position controls.
5. **US5 — Franchise Collections & Director Journeys (P1)**:
   - Extend `TmdbApi` & `TmdbDtos` with `belongs_to_collection`, `/collection/{id}`, `credits` (director + top cast), and `/person/{id}/movie_credits`.
   - On `DetailScreen`, display a chronological **Collection Timeline** showing watched checkmarks from Room and an `X از Y دیده شده` counter, plus a **More from this Director** carousel with direct navigation to each title.

## Non-Functional Constraints
- `minSdk 23`, `targetSdk 34`, `compileSdk 36`, JDK 17.
- Zero new Gradle dependencies.
- Zero upstream provider names (`SC-006`).
- All user-visible Persian strings in `app/src/main/res/values/strings.xml`.
- Unit tests for pure logic (dominant color/swatch helper, cinephile stats calculator, mood roulette matcher, collection timeline mapper, dual subtitle lookup).
- Must pass unit tests, `./gradlew assembleDebug`, and `scripts/check-apk-sources.sh`.
