# Implementation Plan: TVI Platform MCP Integration

## Architecture
- **Protocol**: Streamable HTTP JSON-RPC 2.0 POST to `https://tvi.ir/api/v1/mcp`
  - Headers: `Content-Type: application/json`, `Accept: application/json`, `Authorization: Bearer <token>` (for authenticated tool calls)
  - Methods used: `initialize`, `tools/call`
  - Tools used:
    - `get_my_watchlist`
    - `get_favorites`
    - `toggle_favorite` (`show_id` or `query`, `action`: `toggle`/`add`/`remove`)
    - `mark_movie_status` (`movie_id` or `query`, `status`: `watched`/`watchlist`/`remove`, optional `year`, optional `rating`)
    - `mark_series_watched` (`show_id` or `query`, optional `seasons`, optional `subscribe`)
    - `unmark_series_watched` (`show_id` or `query`, optional `seasons`)

## Android (`freemovie-tv` & `freemovie-android`)
1. `core:datastore`: Add `tviMcpToken`, `tviMcpConnected`, `tviMcpLastSyncAtMs` to `UserPreferences` & `UserPreferencesRepository` (with `setTviMcpToken`, `setTviConnectionState`, `clearTviConnection`).
2. `core:network`: Add `ir.freemovie.tv.core.network.tvi.TviMcpClient` using `OkHttpClient` + `kotlinx.serialization` JSON-RPC 2.0 + unit tests with `MockWebServer`.
3. `app`:
   - `TviSyncManager` registered in Koin `appModule` managing connection test, disconnect, favorites toggle, movie status, series watched/unwatched, and watchlist/favorites summary.
   - `SettingsScreen`: Add TVI (MCP) connection card with masked token input, Connect/Test button, status indicator, Sync Now button, and Disconnect button.
   - `DetailScreen`: Add compact TVI sync actions (mark watched / watchlist / favorite / rating for movies; mark watched / unmark / favorite for series) when TVI token is configured.
   - `LibraryScreen`: Show TVI sync status & quick sync button when connected.
   - All Persian strings in `res/values/strings.xml`.
4. Mirror the exact same integration into `/Users/ricksabchez/workspace/projects/freemovie-android`.

## Website (`freemovieir.github.io`)
1. `js/tviMcpClient.js`: Pure browser JSON-RPC 2.0 client calling `https://tvi.ir/api/v1/mcp` directly with token stored in `localStorage` (`tvi_mcp_token`).
2. `settings/index.html` & `js/tviSettings.js`: UI card to enter token, test connection, sync watchlist, and disconnect, with clear CORS error messaging if the origin is not yet allowlisted.
3. `watchlist/index.html` (and script): TVI sync button & status badge when connected.
4. `movie/` & `series/` detail pages: TVI action bar (watched / watchlist / favorite / rating) when connected.
