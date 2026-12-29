# Tasks — FreeMovie TV v0.1

**Spec**: [spec.md](./spec.md) | **Plan**: [plan.md](./plan.md)

ترتیب کار‌ها طوری چیده شده که هر مرحله قابل اجرا و قابل تست مستقل باشد.
هر تسک یک `FR` را هدف می‌گیرد. هیچ تسکی نباید بدون تست‌اش بسته شود.

---

## Phase 0 — Setup

- [ ] **T001** ایجاد پروژه Gradle با ماژول‌های `app`, `core:network`, `core:database`,
  `core:model`, `core:designsystem`, `core:datastore`
  - `minSdk 23`, `targetSdk 34`, `compileSdk 34`
  - `kotlin.jvmToolchain(17)`
  - `FR`: پایه — همه
- [ ] **T002** افزودن dependencies: Compose for TV, Media3, Room+KSP, Retrofit/OkHttp,
  kotlinx.serialization, Coil 3, DataStore, WorkManager, Koin
  - `FR`: پایه
- [ ] **T003** پیکربندی `core:designsystem` با توکن‌های رنگ/تایپوگرافی فیری مووی
  (جدول در spec.md) + باندل کردن فونت Vazirmatn در `app/src/main/res/font`
  - `FR-018`
- [ ] **T004** پیکربندی R8 shrinking + حذف resourceهای بلااستفاده (برای SC-007)
  - `SC-007`
- [ ] **T005** گیت CI: `./gradlew assembleDebug` + `./gradlew test` + اسکریپت grep
  روی APK برای SC-006 (نام منبع)
  - `SC-006`

## Phase 1 — Core Network (FR-001, FR-002, FR-003, FR-020)

- [ ] **T010** مدل‌های دامنه در `core:model` (`Title`, `DownloadLink`, `Season`,
  `Episode`, `WatchProgress`, `MyListItem`, `DownloadTask`, `SearchHistory`)
  - `FR`: همه; پشتیبانی همه
- [ ] **T011** `TmdbApi` با Retrofit: `trending/movie/week`, `trending/tv/week`,
  `now_playing`, `movie/{id}`, `tv/{id}`, `external_ids`, `similar`, `search/multi`
  - `FR-001`, `FR-002`
  - تست: MockWebServer برای هر endpoint
- [ ] **T012** `DirectLinksApi`: `search`, `get_single_details` (movie + tvseries)
  با همان query ثابت سایت
  - `FR-003`
  - تست: MockWebServer، نمونه‌های واقعی از `js/direct-links.js`
- [ ] **T013** `DirectLinksParser`: استخراج کیفیت، hint، size با فیلتر `LABEL_NOISE`
  و حذف تریلر (INV-1, INV-2)
  - `FR-003`, `FR-004`
  - تست واحد: هر دو ساخته‌شده از داده واقعی + موارد تریلر
- [ ] **T014** `TitleMatcher`: رتبه‌بندی کاندیدها + تطبیق imdbId/عنوان/سال
  (قواعد C1-C3 در contracts)
  - `FR-003`
  - تست: نمونه‌های Dune، Severance
- [ ] **T015** لایه `Result`/`AppError` + تلاش مجدد با backoff (۳ بار، timeout ۱۵s)
  - `FR-020`

## Phase 2 — Storage (FR-005, FR-012, FR-016)

- [ ] **T020** Room: entities + DAOs + database (اسکیمای data-model.md) + ایندکس‌ها
  - `FR-005`
- [ ] **T021** `CacheStore` با TTL (جزئیات ۳۰m، جستجو ۶h، ردیف ۱h) و پاک‌سازی خودکار
  - `FR-005`
- [ ] **T022** `WatchProgressDao` + `MyListDao` + `SearchHistoryDao`
  - `FR-012`, `FR-016`

## Phase 3 — Home (US1, FR-006..FR-010)

- [ ] **T030** `HomeViewModel`: بارگذاری موازی اسلایدر «جدیدترین فیلم‌ها» (`now_playing`) و ردیف‌ها، حالت‌های
  `Loading|Content|Empty|Offline|Error`
  - `FR-001`, `FR-010`, `FR-020`
- [ ] **T031** `FmRow` + `FmCard`: ردیف افقی با اسکرول چپ/راست، فوکوس ۵٪ بزرگ‌نمایی
  با حاشیه amber، اسکرول خودکار به آیتم فوکوس‌شده
  - `FR-006`, `FR-007`, `FR-010`
- [ ] **T031b** `FmHeroSlider`: اسلایدر Hero «جدیدترین فیلم‌ها» در بالای خانه (۶ آیتم از
  `now_playing` با بک‌دراپ، عنوان فارسی، سال، امتیاز، خلاصه کوتاه، نشانگر اسلاید،
  جابه‌جایی با چپ/راست ریموت و توقف چرخش خودکار هنگام فوکوس)
  - `FR-006`, `FR-007`, `FR-010`
- [ ] **T032** `HomeScreen`: اسلایدر «جدیدترین فیلم‌ها» + ردیف‌های «ترند فیلم»، «ترند سریال»،
  «در حال اکران» + حالت خالی/آفلاین
  - `FR-001`, `FR-010`
  - تست دستی روی امولاتور: D-pad چپ/راست + OK
- [ ] **T033** ناوبری `Home → Detail` با NavHost + `BackHandler`
  - `FR-008`

## Phase 4 — Detail + Links (US2, FR-011, FR-013)

- [ ] **T040** `DetailViewModel`: واکشی جزئیات + external_ids + لینک‌ها به‌صورت موازی
  - `FR-002`, `FR-003`
- [ ] **T041** `DetailScreen`: پوستر، عنوان، عنوان انگلیسی، سال، امتیاز، خلاصه،
  بازیگران، ژانر
  - `FR-002`
- [ ] **T042** `DownloadLinksSection`: کارت‌های لینک با بَج کیفیت، حجم، آیکون دانلود —
  همان زبان بصری `js/direct-links.js` سایت
  - `FR-003`, `FR-004`
  - تست: هیچ نام منبعی در بَرندِ رندرشده نیست
- [ ] **T043** حالت‌های صفحه لینک: «هنوز لینکی نیست»، «لینک منقضی شد» + دکمه تازه‌سازی
  - `FR-020`
  - `US2-4`
- [ ] **T044** `PlayerScreen` با Media3 ExoPlayer: Play/Pause، ±۱۰s، کیفیت،
  زیرنویس، کنترل با D-pad
  - `FR-011`
- [ ] **T045** ذخیره و بازیابی `WatchProgress` (ذخیره هر ۱۰ ثانیه + هنگام خروج)
  - `FR-012`
- [ ] **T046** `ContinueWatchingRow` روی Home با نوار پیشرفت
  - `FR-012`, `US4`

## Phase 5 — Search (US3, FR-015)

- [ ] **T050** `SearchScreen`: فیلد ورودی + پیشنهادها + تاریخچه جستجو
  - `FR-015`
- [ ] **T051** debounce ۳۰۰ms + جستجوی هم‌زمان فارسی/انگلیسی
  - `FR-015`
- [ ] **T052** حالت‌های «چیزی پیدا نشد» و «در حال جستجو»
  - `FR-015`

## Phase 6 — Library (US4, FR-016)

- [ ] **T060** `MyListScreen` + افزودن/حذف از صفحه جزئیات
  - `FR-016`
- [ ] **T061** `HistoryScreen` (بر اساس WatchProgress)
  - `FR-016`

## Phase 7 — Downloads (US5, FR-013, FR-014)

- [ ] **T070** `DownloadManager` با WorkManager: صف، توقف، ادامه، حذف
  - `FR-013`
- [ ] **T071** `DownloadsScreen` با پیشرفت درصد و سرعت
  - `FR-013`
- [ ] **T072** بررسی فضای حافظه پیش از شروع + هشدار
  - `FR-014`
- [ ] **T073** پخش فایل محلی بدون اینترنت (Media3 local file)
  - `FR-013`, `US5`

## Phase 8 — TV Shell (FR-019)

- [ ] **T080** `AndroidManifest`: `android.software.leanback`, `android.hardware.touchscreen=false`,
  `LEANBACK_LAUNCHER` intent-filter، banner 320x180
  - `FR-019`
- [ ] **T081** کانال‌های لانچر: ردیف «ادامه تماشا» در `WatchNext` / TvProvider
  - `FR-019`
- [ ] **T082** بنر و آیکون از `logo.png` سایت (ساخته‌شده، نه placeholder)

## Phase 9 — Polish & Verify

- [ ] **T090** همه رشته‌های فارسی در `strings.xml` (گیت T093)
  - `FR-017`, `SC-003`
- [ ] **T091** حالت‌های خطا/آفلاین/خالی در همه صفحه‌ها
  - `FR-020`
- [ ] **T092** تست دستی روی امولاتور Android TV API 23 و API 34
  - `SC-004`
- [ ] **T093** گیت SC-006: grep روی خروجی APK (strings) برای نام منبع
  - `SC-006`
- [ ] **T094** اندازه‌گیری SC-001 (زمان تا پخش) و SC-002 (first contentful)
  - `SC-001`, `SC-002`
- [ ] **T095** اندازه‌گیری حجم APK (SC-007) و بررسی پخش ۷۲۰p (SC-008)
  - `SC-007`, `SC-008`
- [ ] **T096** به‌روزرسانی `README.md` با دستور build و نصب روی اندروید‌باکس

---

## ترتیب اجرا (برای آنتی‌گرویتی)

```
T001 → T002 → T003 → T004 → T005
T010 → T011 → T012 → T013 → T014 → T015
T020 → T021 → T022
T030 → T031 → T031b → T032 → T033
T040 → T041 → T042 → T043 → T044 → T045 → T046
T050 → T051 → T052
T060 → T061
T070 → T071 → T072 → T073
T080 → T081 → T082
T090 → T091 → T092 → T093 → T096
```

## معیار پذیرش فاز

هر فاز وقتی «تمام» است که:
1. `./gradlew assembleDebug` پاس شود
2. تست‌های واحد آن فاز پاس شوند
3. روی امولاتور با D-pad تست دستی شده باشد
4. هیچ رشته فارسی هاردکد در کد نباشد
