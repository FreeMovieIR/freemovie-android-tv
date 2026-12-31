# Requirements Checklist (`010-stremio-integration`)

- [x] Zero-auth default preserved
- [x] Passwords never persisted; only `authKey` stored locally in DataStore
- [x] SC-006 source anonymity respected in all manifest/stream/UI strings
- [x] All Persian UI strings externalized to `strings.xml`
- [x] Deep link falls back to Stremio Web when native app is absent
- [x] `/stremio/*` routes exposed with CORS `*` and without requiring pairing token
- [x] Unit tests cover client parsing, API error handling, deep link builder, and addon router
