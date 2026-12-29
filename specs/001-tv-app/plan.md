# Implementation Plan: FreeMovie TV v0.1

**Branch**: `001-tv-app` | **Date**: 2026-12-29 | **Spec**: [spec.md](./spec.md)

## Summary

اپ نیتیو Android TV برای فیری مووی. کاتالوگ از همان TMDB که سایت استفاده می‌کند، لینک‌های
دانلود از همان قرارداد API که `js/direct-links.js` استفاده می‌کند. UI با **Jetpack Compose
for TV** (Leanback منسوخ است)، پخش با **Media3 ExoPlayer**، کش با **Room**، تصویر با **Coil**.

هیچ بک‌اند جدیدی ساخته نمی‌شود. اپ یک کلاینت نازک روی همان داده‌ای است که سایت امروز
می‌خواند — پس هر تغییری در سایت، بدون تغییر در اپ، در اپ هم منعکس می‌شود.

## Technical Context

**Language/Version**: Kotlin 2.2.10، AGP 9.1.1، JDK 17

**Primary Dependencies**:
- Jetpack Compose for TV (`androidx.tv:tv-material`) — **نه Leanback** (deprecated)
- Media3 ExoPlayer (`androidx.media3:media3-exoplayer`, `media3-ui`, `media3-hls`, `media3-dash`)
- Room (کش + کتابخانه) + KSP
- Retrofit/OkHttp + kotlinx.serialization
- Coil 3 (`coil-compose`, `coil-network-okhttp`)
- DataStore (تنظیمات کاربر)
- WorkManager (دانلود پس‌زمینه)

**Storage**: Room SQLite محلی + DataStore برای تنظیمات + فایل سیستم برای دانلودها

**Testing**: JUnit5 + Turbine برای ViewModel، MockWebServer برای لایه شبکه،
Compose UI Test برای صفحه‌ها، تست دستی روی امولاتور Android TV (API 23 و 34)

**Target Platform**: Android TV / Android Box — minSdk **23** (Android 6)، targetSdk **34**

**Project Type**: اپ موبایل/تلویزیون (تک ماژول `app` + ماژول‌های `core:*`)

**Performance Goals**: اولین محتوا < ۵ ثانیه، ناوبری بین صفحه < ۳۰۰ms،
پخش بدون بافر مکرر روی ۱۰Mbps

**Constraints**: APK < ۳۰MB، بدون CDN خارجی (فونت باندل)، بدون telemetry،
کارکرد آفلاین با کش، همه‌چیز با D-pad

**Scale/Scope**: ~۲۵ صفحه/کامپوننت، ۷ موجودیت داده، نسخه ۰.۱ فقط تلویزیون

## Constitution Check

*گیت قبل از Phase 0 — پس از طراحی دوباره چک می‌شود.*

| اصل | وضعیت | یادداشت |
|-----|-------|---------|
| کتابخانه‌محور | ✅ | هر قابلیت یک ماژول `core:*` مستقل و تست‌پذیر |
| بدون بک‌اند جدید | ✅ | فقط مصرف‌کننده همان API سایت |
| Test-First | ✅ | هر FR حداقل یک تست پذیرش دارد |
| سادگی (YAGNI) | ✅ | بدون حساب کاربری، بدون پرداخت، بدون آنالیتیکس در ۰.۱ |
| بدون نشت نام منبع | ✅ | گیت grep روی APK در CI (SC-006) |

## Project Structure

### Documentation (this feature)

```text
specs/001-tv-app/
├── spec.md          # ✅ نوشته شد
├── plan.md          # این فایل
├── research.md      # تصمیم‌های فنی و دلیلشان
├── data-model.md    # اسکیمای Room و مدل‌ها
├── contracts/       # قرارداد APIهای مصرفی
└── tasks.md         # (بعداً با /speckit-tasks)
```

### Source Code (repository root)

```text
freemovie-tv/
├── app/                              # ماژول اپ (Compose for TV)
│   └── src/main/
│       ├── java/ir/freemovie/tv/
│       │   ├── MainActivity.kt
│       │   ├── navigation/           # NavHost + مسیرها
│       │   ├── ui/
│       │   │   ├── theme/            # رنگ‌ها و تایپوگرافی فیری مووی
│       │   │   ├── home/             # اسلایدر جدیدترین فیلم‌ها + ردیف‌های کاتالوگ
│       │   │   ├── detail/           # صفحه فیلم/سریال
│       │   │   ├── search/           # جستجو
│       │   │   ├── library/          # لیست من + ادامه تماشا
│       │   │   ├── downloads/        # مدیریت دانلود
│       │   │   └── player/           # صفحه پخش
│       │   └── di/                   # Koin/Hilt
│       └── res/
│           ├── font/                 # Vazirmatn (باندل)
│           └── drawable/            # بنر TV، آیکون
├── core/
│   ├── network/                      # OkHttp + api.themoviedb.org + قرارداد لینک
│   ├── database/                     # Room: entities, dao, db
│   ├── datastore/                    # تنظیمات
│   ├── model/                        # مدل‌های دامنه
│   └── designsystem/                 # توکن‌های رنگ/تایپ + کامپوننت‌های TV
└── build-logic/                      # convention plugins (اختیاری، اگر لازم شد)
```

## Phase 0 — Research (تصمیم‌های قطعی)

### R1. چرا Compose for TV و نه Leanback
Leanback توسط گوگل **deprecated** اعلام شده و مستندات به Compose for TV ارجاع می‌دهد.
Leanback برای اپ جدید یعنی بدهی فنی از روز اول. Compose for TV همان `Row`, `Card`,
`Carousel` و مدیریت فوکوس D-pad را می‌دهد و با Compose عادی یکی است.

### R2. منبع داده: TMDB مستقیم، نه اسکرپ سایت
سایت همین حالا مستقیم به `api.themoviedb.org/3` می‌زند (کلید عمومی TMDB در
`js/config.js`). اسکرپ کردن HTML سایت شکننده است و برای TV بی‌دلیل کند.
اپ همان endpointها را می‌زند: `trending/movie/week`, `trending/tv/week`,
`now_playing`, `movie/{id}?append_to_response=credits,videos`, `tv/{id}`, `external_ids`.

### R3. لینک‌های دانلود: همان قرارداد `js/direct-links.js`
سایت از یک API عمومی با `api_secret_key` استفاده می‌کند که در `js/direct-links.js`
هاردکد است (`BASE`, `KEY`, `version=4.5.0`). اپ **همان** این قرارداد را پیاده می‌کند:
`search?q=` → `get_single_details?type=movie|tvseries&id=` → خواندن
`download_links[]` (movie) یا `season[].episodes[]` (tv).
این یعنی اپ و سایت همیشه هم‌گام‌اند و اگر سایت فردا لینک‌ها را عوض کند، اپ هم عوض می‌شود.

**نکته حقوقی/امنیتی**: کلید و آدرس در APK قابل استخراج است. برای ۰.۱ قبول است
(همان وضعیت سایت). برای نسخه بعدی: یک لایه پراکسی سبک.

### R4. کش: Room + TTL
سایت از `localStorage` با TTL استفاده می‌کند (جزئیات ۳۰ دقیقه، جستجو ۶ ساعت).
اپ همان TTL را در Room پیاده می‌کند: جدول `cache(key, json, expiresAt)`.
مزیت: بازگشت به صفحه بدون اینترنت کار می‌کند (FR-005, SC-005).

### R5. پخش: Media3 ExoPlayer، نه WebView
لینک‌های مستقیم HTTP(S) هستند. ExoPlayer دیکود سخت‌افزاری، زیرنویس، سرعت پخش و
کنترل ریموت درست دارد. WebView روی TV کند است و کنترل ریموت را درست نمی‌گیرد.

### R6. هویت بصری: توکن‌های سایت در Compose
`core/designsystem` عیناً توکن‌های `style.css` را دارد (جدول در `spec.md`).
یک کامپوننت `FmCard` مشترک برای کارت فیلم و کارت لینک، تا زبان بصری یکی بماند.

### R7. توزیع: APK مستقیم برای ۰.۱
Google Play برای Android TV نیاز به حساب توسعه‌دهنده و بررسی دارد.
برای ۰.۱ یک APK روی صفحه سایت (یا لینک مستقیم) کافی است. بعداً می‌شود Play TV.

### R8. زبان: فارسی، RTL، فونت باندل
Vazirmatn داخل `res/font` تا آفلاین هم درست نمایش داده شود (سایت از CDN می‌گیرد،
اما APK نمی‌تواند). اعداد فارسی با `Intl`/مبدل محلی.

### تصمیم‌های باز (نیاز به تأیید کاربر)
| # | سؤال | پیشنهاد من |
|---|------|-----------|
| Q1 | نسخه ۰.۱ فقط تلویزیون یا موبایل هم؟ | فقط اندروید‌باکس/تلویزیون |
| Q2 | پخش فقط از لینک مستقیم یا پلیر خارجی هم؟ | پلیر داخلی + گزینه «باز کردن با پلیر دلخواه» |
| Q3 | نام پکیج | `ir.freemovie.tv` |
| Q4 | آیکون و بنر TV | از لوگوی `logo.png` سایت ساخته شود |
| Q5 | دانلود در ۰.۱ یا تعویق به ۰.۲؟ | در ۰.۱ باشد (P3) |

## Phase 1 — Design

*جزئیات در `data-model.md` و `contracts/`.*

### معماری لایه‌ها

```text
UI (Compose for TV)
   └── ViewModel (StateFlow<UiState>)
         └── Repository (core:network + core:database)
               ├── TmdbApi          (کاتالوگ، جزئیات، جستجو)
               ├── DirectLinksApi   (لینک‌های دانلود — همان قرارداد سایت)
               └── LocalStore       (Room: cache, progress, mylist, downloads)
```

### جریان صفحه‌ها

```text
Home ──► Detail(movie|tv) ──► Player
  │            │
  │            └──► DownloadSheet ──► Downloads
  ├──► Search ──► Detail
  ├──► MyList ──► Detail
  └──► Settings
```

### حالت هر صفحه (قاعده مشترک)

هر صفحه یک `UiState` دارد: `Loading | Content(data) | Empty(msg) | Offline(cached) | Error(msg, retry)`.
هیچ صفحه‌ای «خالی» نشان نمی‌دهد — همیشه یکی از پنج حالت را دارد.

## Phase 2 — Architecture Decisions

1. **تک Activity، NavHost چند مسیر** — روی TV، Activity چندتایی فقط گیج‌کننده است.
2. **State در ViewModel، نه در Composable** — تست‌پذیری و بقای هنگام چرخش.
3. **فوکوس صریح**: هر صفحه `FocusRequester` اولیه دارد که روی اولین عنصر می‌نشیند؛
   از دکمه Back، `BackHandler` در هر صفحه.
4. **بدون انیمیشن اجباری**: فقط بزرگ‌نمایی فوکوس ۵٪ با `animateFloatAsState` (۱۵۰ms).
5. **خطا نقطه‌ای، نه سراسری**: خطای یک ردیف نباید کل صفحه را بمیراند.
6. **تمام متن‌ها در `strings.xml`** — هیچ رشته‌ی فارسی هاردکد در کد.

## Risks & Mitigations

| ریسک | تأثیر | کاهش |
|------|-------|------|
| API لینک‌ها بشکند | اپ بی‌لینک | همان قرارداد سایت + تست روزانه با MockWebServer |
| لینک‌ها منقضی شوند (زمان‌دار) | پخش خطا | تازه‌سازی خودکار صفحه هنگام خطا (US2-3) |
| دستگاه‌های قدیمی API 23 | کرش | minSdk 23 + تست روی امولاتور قدیمی |
| فیلترینگ اینترنت | خطای شبکه | کش + پیام واضح + تلاش مجدد |
| حجم APK زیاد شود | نصب سخت | R8 shrinking، حذف resourceهای بلااستفاده |
| نام منبع لینک لو برود | مشکل حقوقی/برندی | گیت grep روی APK در CI (SC-006) |
| مجوزهای ذخیره‌سازی در Android 11+ | دانلود نشکند | MediaStore / `RequestLegacyExternalStorage` + scoped storage |

## Constitution Check (بعد از Phase 1)

| اصل | وضعیت | یادداشت |
|-----|-------|---------|
| کتابخانه‌محور | ✅ | `core:network`, `core:database`, `core:designsystem` |
| Test-First | ✅ | تست‌ها در `tasks.md` قبل از پیاده‌سازی هر FR |
| سادگی | ✅ | هیچ abstraction اضافه‌ای برای یک مصرف‌کننده |
| بدون نام منبع | ✅ | گیت grep در CI |

## Definition of Done (برای هر کار در tasks.md)

- [ ] کد نوشته شد و کامپایل می‌شود (`./gradlew assembleDebug`)
- [ ] تست واحد مربوط به FR نوشته و پاس شد
- [ ] روی امولاتور Android TV با ریموت (شبیه‌سازی) تست دستی شد
- [ ] هیچ رشته هاردکد فارسی در کد نیست
- [ ] فوکوس با D-pad در صفحه جدید کار می‌کند
- [ ] حالت Offline و Error صفحه پیاده شد

## Execution Hint (برای آنتی‌گرویتی)

ترتیب اجرای پیشنهادی برای شروع کدنویسی:

1. اسکلت پروژه: `app` + `core:*`، `minSdk 23`، dependencyها، تم `FmTheme`
2. `core:network` + `core:model` + تست MockWebServer
3. `core:database` (Room) + تست
4. `Home` با ردیف‌ها (US1)
5. `Detail` + لینک‌ها (US2)
6. `Player` (Media3)
7. `Search` (US3)
8. `MyList` + `Continue` (US4)
9. `Downloads` (US5)
10. `Settings` + صفحه About + تست نهایی روی امولاتور
