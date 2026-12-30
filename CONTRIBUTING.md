# Contributing to FreeMovie TV

Thank you for helping improve FreeMovie TV!

## Development Setup

1. Install JDK 17 and Android SDK (compileSdk 36).
2. Clone the repository and open it in Android Studio or build from CLI.
3. Keep changes focused and follow the existing Kotlin/Compose architecture under `app/` and `core/`.

## Before Opening a Pull Request

Run the unit tests and debug builds:

```bash
./gradlew assembleTvDebug assembleMobileDebug testTvDebugUnitTest testMobileDebugUnitTest :core:model:test --no-daemon
```

And run the source-leak gate:

```bash
bash scripts/check-apk-sources.sh app/build/outputs/apk/tv/debug/app-tv-debug.apk
bash scripts/check-apk-sources.sh app/build/outputs/apk/mobile/debug/app-mobile-debug.apk
```

## Pull Request Guidelines

- Describe what changed and why.
- Add or update unit tests for behavioral changes.
- Avoid committing keystores, tokens, or `local.properties`.
