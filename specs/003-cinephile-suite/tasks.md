# Tasks: Cinephile Suite (`003-cinephile-suite`)

- [x] T001 Inspect codebase, constitution, and existing player/subtitle architecture
- [ ] T002 Write `003-cinephile-suite` spec, plan, and tasks
- [ ] T003 Add cinephile domain models (`CastMember`, `DirectorInfo`, `CollectionInfo`, `TitleExtras`, filters, stats) in `core:model`
- [ ] T004 Extend `TmdbApi` & `TmdbDtos` with credits, collection, person movie credits, and discover endpoints + tests
- [ ] T005 Extend `CatalogRepository` with `loadTitleExtras`, `discoverForRoulette`, and cached title lookup
- [ ] T006 Implement `AmbientColorExtractor`, `RouletteEngine`, `PassportStatsCalculator`, and `PassportPosterExporter` + unit tests
- [ ] T007 Add Dual-Subtitle & X-Ray overlay to `PlayerScreen`
- [ ] T008 Build `RouletteScreen` and `PassportScreen` with full D-pad navigation and RTL styling
- [ ] T009 Integrate Ambilight, Collection Timeline, Cast, and More from Director into `HomeScreen` and `DetailScreen`
- [ ] T010 Wire routes & Koin DI in `MainActivity.kt` and `AppModule.kt`, add strings to `strings.xml`
- [ ] T011 Run unit tests, `./gradlew assembleDebug`, and `scripts/check-apk-sources.sh`
