# Tasks: Cinema-Grade Android TV Player

- [x] T001 Create `specs/002-tv-player-ux/{spec.md,plan.md,tasks.md}`
- [x] T002 Create `PlayerLogic.kt` and `PlayerLogicTest.kt`
- [x] T003 Create `PlayerIcons.kt` and update `app/src/main/res/values/strings.xml`
- [x] T004 Redesign `PlayerScreen.kt` with cinema OSD, scrubber, seek HUD, settings panel, resume prompt, error retry, ended state, and D-pad ergonomics
- [x] T005 Wire `onBack` in `MainActivity.kt`
- [x] T006 Run `:app:testDebugUnitTest :app:assembleDebug` and `scripts/check-apk-sources.sh` (Note: pre-existing compile error in `:core:network:compileDebugUnitTestKotlin` reported to user)
- [x] T007 Re-index `codebase-memory-mcp`
