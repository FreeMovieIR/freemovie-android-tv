# API Contracts — FreeMovie TV v0.1

قرارداد دقیق سرویس‌هایی که اپ مصرف می‌کند. همه از سایت فعلی استخراج شده‌اند.

---

## A. TMDB — کاتالوگ و متادیتا

**Base**: `https://api.themoviedb.org/3`
**Auth**: `api_key` به‌صورت query param (کلید عمومی، همان که در `js/config.js` سایت است)
**Language**: `language=fa-IR` (پیش‌فرض)، `language=en-US` برای عنوان انگلیسی

### A1. ردیف‌های کاتالوگ

| Endpoint | کاربرد |
|----------|--------|
| `GET /trending/movie/week` | ردیف «ترند فیلم» |
| `GET /trending/tv/week` | ردیف «ترند سریال» |
| `GET /movie/now_playing` | ردیف «در حال اکران» |
| `GET /tv/popular` | ردیف «سریال‌های محبوب» |
| `GET /movie/top_rated` | ردیف «برترین فیلم‌ها» |

**پاسخ (خلاصه)**:
```json
{
  "page": 1,
  "results": [
    {
      "id": 693134,
      "title": "تلماسه: بخش دوم",
      "original_title": "Dune: Part Two",
      "release_date": "2024-02-27",
      "poster_path": "/1pdfLvkbY9ohJlCjQH2CZjjYVvJ.jpg",
      "backdrop_path": "/xOMo8BRK7PfcJv9JCnx7s5hj0PX.jpg",
      "overview": "...",
      "vote_average": 8.2,
      "genre_ids": [878, 12]
    }
  ],
  "total_pages": 500
}
```

### A2. جزئیات فیلم

```
GET /movie/{id}?language=fa-IR&append_to_response=credits,videos
GET /movie/{id}?language=en-US
GET /movie/{id}/external_ids
GET /movie/{id}/release_dates
```
- `append_to_response` برای بازیگران و تریلر
- `external_ids` برای `imdb_id` (لازم برای لینک‌های دانلود)
- `release_dates` برای دروازه انتشار (منطق `releaseGate` سایت)

### A3. جزئیات سریال

```
GET /tv/{id}?language=fa-IR&append_to_response=external_ids,videos,credits
GET /tv/{id}/season/{seasonNumber}
GET /tv/{id}/similar
```
- `number_of_seasons` برای ساخت فصل‌ها
- `season/{n}` برای قسمت‌ها

### A4. جستجو

```
GET /search/multi?query={q}&language=fa-IR&page=1
```
**پاسخ**: `results[]` با `media_type` = `movie` | `tv`.

### A5. تصاویر

```
https://image.tmdb.org/t/p/w500{poster_path}
https://image.tmdb.org/t/p/w1280{backdrop_path}
```
> سایت از `wsrv.nl` به‌عنوان پروکسی تصویر استفاده می‌کند. اپ می‌تواند مستقیم
> `image.tmdb.org` را بزند (روی TV معمولاً باز است) و در صورت خطا به پروکسی برگردد.

---

## B. Direct Links — لینک‌های دانلود

**قرارداد عیناً همان `js/direct-links.js` سایت.**

**Base**: `https://winappserver.com/playstore/api/`
**Query ثابت**:
```
api_secret_key={KEY}&&version=4.5.0&&sp=1&&country=IR
```
> منبع کلیدها و تنظیمات: `freemovieir.github.io/js/config.js` و `js/direct-links.js`
> (`proxyBaseUrl` و `imageBaseUrl = https://wsrv.nl/?url=image.tmdb.org/t/p/`).
> ⚠️ این کلید و آدرس در APK قابل استخراج است. برای ۰.۱ پذیرفته است (همان وضعیت
> سایت). در نسخه بعدی باید به یک لایه پراکسی منتقل شود. **این یادداشت در کد
> به‌صورت TODO ثبت شود.**
>
> **SC-006 Blocklist**: رشته‌های ممنوعه برای گیت grep روی APK (بدون نام منبع):
> `moviejavan`, `مووی جوان`, `مووی‌جوان` (هم‌راستا با regex `LABEL_NOISE` در `js/direct-links.js`).

### B1. جستجو

```
GET {BASE}search?api_secret_key={KEY}&&version=4.5.0&&sp=1&&country=IR&&q={query}
```
**پاسخ**:
```json
{
  "movie": [
    { "videos_id": 10272, "title": "Dune Part Two", "release": "2024" }
  ],
  "tvseries": [
    { "videos_id": 8831, "title": "Severance", "release": "2022" }
  ]
}
```

### B2. جزئیات فیلم

```
GET {BASE}get_single_details?...&&type=movie&&id={videos_id}
```
**پاسخ (خلاصه)**:
```json
{
  "title": "Dune Part Two",
  "imdbid": "tt15239678",
  "release": "2024",
  "download_links": [
    { "label": "1080p WEB-DL", "download_url": "https://...", "file_size": "1900" },
    { "label": "720p WEB-DL",  "download_url": "https://...", "file_size": "950" }
  ],
  "videos": [ /* fallback اگر download_links خالی بود */ ]
}
```

### B3. جزئیات سریال

```
GET {BASE}get_single_details?...&&type=tvseries&&id={videos_id}
```
**پاسخ (خلاصه)**:
```json
{
  "title": "Severance",
  "imdbid": "tt11280740",
  "season": [
    {
      "seasons_name": "فصل اول",
      "episodes": [
        { "order": 1, "episodes_name": "1", "file_url": "https://...", "file_size": "780" }
      ]
    }
  ]
}
```

### B4. قواعد استخراج (همان سایت)

1. منبع لینک‌ها: `download_links` اگر غیرخالی بود، وگرنه `videos`.
2. فیلتر: `label` شامل «تیزر»/`trailer` یا URL شامل `/teaser/` → حذف.
3. `quality` از `label` با regex `(2160|1440|1080|720|480|360)p` استخراج می‌شود.
4. `hint` = `label` منهای کیفیت و کلمات پرکننده (`LABEL_NOISE`).
5. `size` = `file_size` مگابایتی؛ اگر ≥ ۱۰۲۴ → گیگابایت با ۲ رقم اعشار.
6. **نام منبع هرگز در `hint` یا هر جای دیگر نمی‌آید.**

---

## C. قواعد مشترک

### C1. رتبه‌بندی کاندیدها
```
score = (عنوان دقیق ? +10 : عنوان شامل ? +4 : 0) + (سال برابر ? +5 : 0)
```
حداکثر ۴ کاندید برتر بررسی می‌شوند.

### C2. تطبیق نهایی
- اگر `imdbId` خواسته شده و `detail.imdbid` برابر بود → پذیرفته.
- اگر `imdbId` نبود → `norm(title)` برابر و سال برابر.

### C3. نرمال‌سازی عنوان
```kotlin
fun norm(s: String) = s.lowercase()
    .replace(Regex("[^\\p{L}\\p{N}\\s]+"), " ")
    .replace(Regex("\\s+"), " ")
    .trim()
```

### C4. خطاها
| وضعیت | رفتار اپ |
|-------|---------|
| HTTP 4xx/5xx | پیام «مشکل در دریافت اطلاعات» + تلاش مجدد |
| timeout (۱۵s) | همان بالا |
| پاسخ خالی | حالت Empty با متن مناسب |
| لینک منقضی | پیام «لینک منقضی شد» + دکمه تازه‌سازی |
| بدون اینترنت | نمایش کش + نوار «آفلاین» |

### C5. هدرها
```
User-Agent: FreeMovieTV/0.1 (Android TV)
Accept: application/json
```
(بدون هیچ هدر شناسایی‌کننده کاربر؛ بدون لاگ‌گیری.)

---

## D. آنچه در ۰.۱ **نیست**

- احراز هویت / حساب کاربری
- پرداخت / اشتراک
- آنالیتیکس / ردیابی
- API بک‌اند اختصاصی
- Live TV / IPTV
