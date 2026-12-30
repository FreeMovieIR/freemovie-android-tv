# Feature Spec: TVI Platform MCP Integration

**Feature ID**: `008-tvi-mcp-connect`
**Created**: 2026-12-30
**Status**: Approved

## Summary
Allow users of FreeMovie apps (`freemovie-tv` TV & mobile flavors, `freemovie-android`) and the website (`freemovieir.github.io`) to optionally connect their own `tvi.ir` account via the TVI Platform MCP endpoint (`https://tvi.ir/api/v1/mcp`) using their own personal Bearer token (`tvi_mcp_...`).

## User Stories
1. **Connection Settings**: A user can enter their personal TVI MCP Bearer token, test the connection (`initialize` + `get_my_watchlist`), view connection status, and disconnect/clear the token.
2. **Watchlist & Favorites Sync**: A connected user can sync their local My List / Watchlist with TVI (`get_my_watchlist`, `get_favorites`, `toggle_favorite`, `mark_movie_status`).
3. **Watched Status & Rating**: From a movie or series detail screen, a connected user can mark a movie as `watched` / `watchlist` / `remove` (with optional 1–5 rating), toggle favorites, and mark or unmark a TV series as watched.

## Security & Constitution Constraints
- **Zero-Auth Default**: TVI connection is strictly optional; the app and website remain fully functional with no account.
- **No Hardcoded Tokens**: No personal token may ever be hardcoded, logged, or committed to any repository.
- **Local-Only Token Storage**: Tokens are stored locally on the user's device (`DataStore` on Android, `localStorage` on web) and sent only to `https://tvi.ir/api/v1/mcp` over HTTPS.
- **Direct Web Calls**: The website calls `https://tvi.ir/api/v1/mcp` directly without introducing a new backend proxy (the site origin will be allowlisted on `tvi.ir`).
