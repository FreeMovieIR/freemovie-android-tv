# Feature Spec: Stremio Full Integration

**Feature ID**: `010-stremio-integration`
**Created**: 2026-12-30
**Status**: Approved

## Summary
Connect FreeMovie TV (`freemovie-tv` TV & mobile flavors) to [Stremio](https://www.stremio.com/) across all four integration axes, while keeping the app strictly zero-auth by default, zero-ads, open-source, and compliant with Source Anonymity (`SC-006`).

## User Stories
1. **Stremio Addon Client (Inside FreeMovie)**:
   - A user can add/remove Stremio addon `manifest.json` URLs (including `stremio://` links normalized to `https://`).
   - FreeMovie fetches addon manifests, validates them, persists the list locally in DataStore, and queries enabled addons for streams (`stream/{type}/{imdbId}.json`) and subtitles (`subtitles/{type}/{imdbId}.json`) on the Detail screen.
2. **Stremio Addon Provider (FreeMovie inside Stremio)**:
   - FreeMovie exposes a local Stremio Addon Protocol v3 server under `/stremio/*` on the existing embedded HTTP server (`RemoteServer`, port `8765`), with NO pairing token required for read-only addon routes (`CORS *` enabled).
   - Endpoints:
     - `GET /stremio/manifest.json`
     - `GET /stremio/catalog/{type}/{id}.json` (supports `freemovie-trending` & `freemovie-now-playing` for `movie`/`series`)
     - `GET /stremio/meta/{type}/{id}.json`
     - `GET /stremio/stream/{type}/{id}.json`
   - Settings displays the installable URL (`http://<ip>:<port>/stremio/manifest.json` and `stremio://<ip>:<port>/stremio/manifest.json`) so the user can add FreeMovie directly into Stremio.
3. **Open in Stremio (Deep Link)**:
   - On the Detail screen, when a title has an `imdbId` (or falls back to search), users can tap «باز کردن در Stremio» to open `stremio:///detail/{movie|series}/{imdbId}` (with fallback to `https://web.stremio.com/#/detail/{movie|series}/{imdbId}` if the native Stremio app is not installed).
4. **Optional Stremio Account Sync**:
   - Similar to `008-tvi-mcp-connect`, users can optionally log in with their Stremio account (`POST https://api.strem.io/api/login`) or paste an `authKey`.
   - Connected users can sync their Stremio library (`datastoreGet` / `datastorePut` for `libraryItem`), view connection status and library count, and push titles from Detail screen into their Stremio library / watchlist.
   - Passwords are NEVER stored locally; only the `authKey` and email are persisted locally in DataStore and cleared on disconnect.

## Security & Constitution Constraints
- **Zero-Auth Default**: All Stremio features are strictly optional; core FreeMovie browsing, playback, and downloads work with zero account.
- **No Hardcoded Credentials**: No auth keys, tokens, or passwords in code, logs, or repo.
- **Local-Only Storage**: Installed addon URLs and optional Stremio `authKey` live exclusively in local DataStore.
- **Source Anonymity (`SC-006`)**: Addon manifest, catalog, stream titles, UI strings, and logs MUST NOT contain upstream link-provider names.
- **Input Validation**: Only `http://`/`https://` URLs allowed for Stremio addon manifests and direct streams (`stremio://` normalized to `https://`).
