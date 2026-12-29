# Data Model — FreeMovie TV v0.1

## 1. مدل‌های دامنه (core:model)

### Title
```kotlin
data class Title(
    val tmdbId: Int,
    val imdbId: String?,        // از external_ids
    val type: TitleType,        // MOVIE | TV
    val title: String,          // فارسی
    val titleEn: String?,       // انگلیسی (برای جستجو)
    val year: Int?,
    val posterPath: String?,    // /abc.jpg
    val backdropPath: String?,
    val overview: String?,
    val rating: Double?,
    val genres: List<String>,
    val runtimeMinutes: Int?,   // movie
    val seasonsCount: Int?,     // tv
)
```

### DownloadLink
```kotlin
data class DownloadLink(
    val quality: String,        // "1080p" | "720p" | ...
    val hint: String?,          // "وب‌دی‌ال" (بدون نام منبع)
    val url: String,            // http(s)
    val size: String?,          // "1.85 GB"
)
```

### Season / Episode
```kotlin
data class Season(
    val seasonNumber: Int,
    val name: String,           // "فصل اول"
    val episodes: List<Episode>,
)

data class Episode(
    val number: Int,
    val name: String,           // "قسمت ۱"
    val url: String?,
    val size: String?,
)
```

### WatchProgress
```kotlin
data class WatchProgress(
    val titleId: String,        // "movie:123" | "tv:456" | "tv:456:s1:e2"
    val seasonNumber: Int?,     // null برای فیلم
    val episodeNumber: Int?,    // null برای فیلم
    val positionSeconds: Long,
    val durationSeconds: Long,
    val updatedAt: Long,
)
```

### MyListItem / DownloadTask / SearchHistory
```kotlin
data class MyListItem(val titleId: String, val addedAt: Long)

data class DownloadTask(
    val id: String,
    val titleId: String,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val quality: String,
    val url: String,
    val localPath: String?,
    val state: DownloadState,   // QUEUED|RUNNING|PAUSED|DONE|FAILED
    val progress: Int,          // 0..100
    val totalBytes: Long?,
    val savedBytes: Long,
    val createdAt: Long,
)

data class SearchHistory(val query: String, val usedAt: Long)
```

## 2. اسکیمای Room (core:database)

```sql
-- کش پاسخ‌های شبکه با TTL
CREATE TABLE cache (
    key        TEXT PRIMARY KEY NOT NULL,
    json       TEXT NOT NULL,
    expires_at INTEGER NOT NULL
);

-- عناوین دیده‌شده (برای ردیف‌ها و بازگشت آفلاین)
CREATE TABLE title (
    tmdb_id         INTEGER PRIMARY KEY NOT NULL,
    type            TEXT NOT NULL,
    imdb_id         TEXT,
    title           TEXT NOT NULL,
    title_en        TEXT,
    year            INTEGER,
    poster_path     TEXT,
    backdrop_path   TEXT,
    overview        TEXT,
    rating          REAL,
    genres_csv      TEXT NOT NULL DEFAULT '',
    runtime_minutes INTEGER,
    seasons_count   INTEGER,
    updated_at      INTEGER NOT NULL
);

CREATE TABLE download_link (
    id             TEXT PRIMARY KEY NOT NULL,
    tmdb_id        INTEGER NOT NULL,
    type           TEXT NOT NULL,
    season_number  INTEGER,
    episode_number INTEGER,
    quality        TEXT NOT NULL,
    hint           TEXT,
    url            TEXT NOT NULL,
    size           TEXT,
    fetched_at     INTEGER NOT NULL
);

CREATE TABLE watch_progress (
    title_id         TEXT PRIMARY KEY NOT NULL,
    season_number    INTEGER,
    episode_number   INTEGER,
    position_seconds INTEGER NOT NULL,
    duration_seconds INTEGER NOT NULL,
    updated_at       INTEGER NOT NULL
);

CREATE TABLE my_list (
    title_id TEXT PRIMARY KEY NOT NULL,
    added_at INTEGER NOT NULL
);

CREATE TABLE download_task (
    id             TEXT PRIMARY KEY NOT NULL,
    title_id       TEXT NOT NULL,
    season_number  INTEGER,
    episode_number INTEGER,
    quality        TEXT NOT NULL,
    url            TEXT NOT NULL,
    local_path     TEXT,
    state          TEXT NOT NULL,
    progress       INTEGER NOT NULL DEFAULT 0,
    total_bytes    INTEGER,
    saved_bytes    INTEGER NOT NULL DEFAULT 0,
    created_at     INTEGER NOT NULL
);

CREATE TABLE search_history (
    query   TEXT PRIMARY KEY NOT NULL,
    used_at INTEGER NOT NULL
);
```

### ایندکس‌ها
```sql
CREATE INDEX idx_download_link_title ON download_link(tmdb_id, type);
CREATE INDEX idx_cache_expires      ON cache(expires_at);
CREATE INDEX idx_progress_updated   ON watch_progress(updated_at DESC);
```

## 3. سیاست کش (هم‌راستا با سایت)

| نوع داده | TTL | یادداشت |
|----------|-----|---------|
| جزئیات فیلم/سریال | ۳۰ دقیقه | لینک‌ها زمان‌دارند (~۴ ساعت) |
| جستجو | ۶ ساعت | |
| ردیف‌های کاتالوگ | ۱ ساعت | |
| لینک‌های دانلود | ۳۰ دقیقه | پیش از پخش اگر منقضی شد، تازه‌سازی |

## 4. کلیدهای DataStore (تنظیمات)

```text
language            fa | en        (پیش‌فرض: fa)
preferredQuality    1080p | 720p | auto
autoPlayNext        true | false
subtitleEnabled     true | false
subtitleLanguage    fa | en
downloadOnWifiOnly  true | false
```

## 5. نگاشت پاسخ API → مدل

### TMDB `movie/{id}`
```text
id                → tmdbId
title             → title
original_title    → titleEn (fallback)
release_date[0:4] → year
poster_path       → posterPath
overview          → overview
vote_average      → rating
genres[].name     → genres
runtime           → runtimeMinutes
```

### TMDB `external_ids`
```text
imdb_id → imdbId
```

### Direct-links `search`
```text
data.movie[]     → کاندیدها برای فیلم
data.tvseries[]  → کاندیدها برای سریال
videos_id        → شناسه داخلی منبع (نه tmdbId)
title, release   → برای تطبیق و رتبه‌بندی
```

### Direct-links `get_single_details`
```text
movie:
  download_links[].label         → hint (پاک‌سازی‌شده)
  download_links[].download_url  → url
  download_links[].file_size     → size

tvseries:
  season[].seasons_name          → Season.name
  season[].episodes[]            → Episode
```

## 6. قواعد تطبیق (همان منطق سایت)

1. جستجو با عنوان انگلیسی (و اگر نتیجه نبود فارسی).
2. رتبه‌بندی کاندیدها: تطابق دقیق عنوان +۱۰، شامل بودن +۴، تطابق سال +۵.
3. اگر `imdbId` موجود بود، فقط کاندید با `imdbid` برابر پذیرفته می‌شود.
4. اگر `imdbId` نبود، عنوان نرمال‌شده + سال باید برابر باشند.
5. حداکثر ۴ کاندید بررسی می‌شود (مثل سایت).
6. لینک‌های تیزر/تریلر حذف می‌شوند (`/teaser/` در URL یا «تیزر» در برچسب).

## 7. invariants (قواعد قطعی)

- **INV-1**: هیچ `DownloadLink.hint` نباید نام منبع داشته باشد — فیلتر
  `LABEL_NOISE` معادل سایت (شامل کلمات «دانلود، کیفیت، فیلم، سریال، قسمت، ...»).
- **INV-2**: `quality` همیشه با الگوی `(2160|1440|1080|720|480|360)p` استخراج می‌شود.
- **INV-3**: `WatchProgress.positionSeconds` هرگز از `durationSeconds` بیشتر نمی‌شود.
- **INV-4**: هر `Title` باید `tmdbId` مثبت داشته باشد.
- **INV-5**: `DownloadTask.state` فقط یکی از پنج مقدار مجاز است.
