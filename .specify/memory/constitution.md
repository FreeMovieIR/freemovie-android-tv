# FreeMovie TV Constitution

## Core Principles

### I. Module-First (کتابخانه‌محور)
Every reusable capability lives in its own focused `core:*` Gradle module (`core:model`, `core:network`, `core:database`, `core:datastore`, `core:designsystem`) so it is independently compilable and testable.

### II. Reuse Existing Site Contracts (بدون بک‌اند جدید)
The Android TV app is a thin native client over the exact same public TMDB and direct-links contracts used by `freemovieir.github.io`. Do not introduce a separate backend for v0.1.

### III. Test-First Verification
Every functional requirement in `core:network`, `core:database`, and domain mappers/matchers ships with automated unit tests (JUnit + MockWebServer where applicable). No task is closed without passing tests.

### IV. Free, Open-Source, Zero-Auth, Zero-Ads (سادگی و رایگان‌بودن مطلق)
FreeMovie TV is a free, open-source project forever. No sign-up/login, no ads, no subscriptions/paywalls, no analytics/telemetry, and no speculative abstractions. Build strictly what Android TV users need to browse, inspect, play, and download.

### V. Source Anonymity (SC-006 — NON-NEGOTIABLE)
No upstream link-provider name (e.g., `moviejavan`, `مووی جوان`) may appear in any user-facing UI text, resource string, or log output inside the APK. Enforced by automated grep check.

## Additional Constraints

- **Platform**: Android TV / Android Box, `minSdk 23`, `targetSdk 34`, `compileSdk 36`, JDK 17.
- **UI**: Jetpack Compose for TV (`androidx.tv:tv-material`), full Persian RTL, bundled Vazirmatn font, FreeMovie amber/slate design tokens (`#f59e0b`, `#fbbf24`, `#020617`, `#1e293b`, `#334155`, `#f1f5f9`, `#94a3b8`).
- **Media**: Media3 ExoPlayer (no WebView playback).
- **Offline Resilience**: Room cache with TTL, graceful offline/error states, retry with backoff.
- **API 23–25 Guard**: Any `TvProvider` / `WatchNext` integration MUST be guarded with `Build.VERSION.SDK_INT >= 26`.

## Development Workflow & Quality Gates

- Follow Spec-Kit specs in `specs/001-tv-app/`.
- Every change must pass `./gradlew assembleDebug` and unit tests before moving to the next phase.
- All user-visible Persian strings belong in `strings.xml`.

## Governance

This constitution supersedes ad-hoc conventions. Amendments must be documented in this file with updated version and date.

**Version**: 1.0.0 | **Ratified**: 2026-12-29 | **Last Amended**: 2026-12-29
