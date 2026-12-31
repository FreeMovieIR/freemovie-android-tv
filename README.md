<div align="center">

<img src="assets/generated/readme_hero.png" alt="FreeMovie TV Banner" width="100%" />

# FreeMovie TV — فیری مووی تی‌وی

**اپلیکیشن نیتیو، آزاد و متن‌باز Android TV / Android Box برای [فیری مووی](https://freemovieir.github.io/)**

**بدون ثبت‌نام · بدون تبلیغات · بدون اشتراک · همیشه رایگان**

[![Release](https://img.shields.io/github/v/release/FreeMovieIR/freemovie-android-tv?style=flat-square&color=f59e0b&label=Release)](https://github.com/FreeMovieIR/freemovie-android-tv/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-fbbf24.svg?style=flat-square)](LICENSE)
[![Platform](https://img.shields.io/badge/Android%20TV-API%2023%E2%80%9334-1e293b.svg?style=flat-square)](specs/001-tv-app/spec.md)
[![UI](https://img.shields.io/badge/Compose%20for%20TV-Material%203-334155.svg?style=flat-square)](specs/001-tv-app/plan.md)

[**دانلود آخرین نسخه APK**](https://github.com/FreeMovieIR/freemovie-android-tv/releases/latest) · [**اپلیکیشن ریموت گوشی**](https://github.com/FreeMovieIR/freemovie-android-tv-remote) · [**وب‌سایت اصلی**](https://freemovieir.github.io/) · [**طراحی یکپارچه Stitch**](https://stitch.google.com/projects/7017347033150250975) · [**مستندات و معماری**](specs/001-tv-app/spec.md)

</div>

---

## فلسفه پروژه

از اسم **FreeMovie** همه‌چیز مشخص است:
- **بدون حساب کاربری و ورود** — اپ را باز کنید و فیلم ببینید.
- **بدون تبلیغات** — هیچ بنر، پاپ‌آپ یا SDK تبلیغاتی داخل اپ وجود ندارد.
- **بدون اشتراک و پرداخت** — همه‌چیز آزاد و متن‌باز باقی می‌ماند.
- **بدون ردیابی و آنالیتیکس** — هیچ داده‌ای از کاربر جمع‌آوری نمی‌شود.

---

## پیش‌نمایش رابط کاربری

<p align="center">
  <img src="assets/generated/tv_screenshot.png" alt="FreeMovie TV UI Preview" width="88%" />
</p>

---

## ویژگی‌های کلیدی (`v0.2.0`)

- **کاتالوگ زنده روی صفحه بزرگ:** ترند فیلم، ترند سریال و در حال اکران، هماهنگ با دیتای [freemovieir.github.io](https://freemovieir.github.io/) (TMDB).
- **لینک‌های مستقیم دانلود و پخش:** کارت‌های لینک با بج کیفیت (`1080p` / `720p`) و حجم فایل، کاملاً تمیز و بدون نام هیچ ارائه‌دهنده شخص ثالثی (کنترل‌شده با گیت خودکار `SC-006`).
- **پلیر داخلی نیتیو (Media3 ExoPlayer):** کنترل کامل با ریموت (`Play/Pause`، پرش ۱۰ ثانیه، زیرنویس، سرعت پخش، نسبت تصویر، نشانک، پنل X-Ray) و ذخیره خودکار زمان پخش.
- **سرور ریموت محلی (پورت `8765`):** اتصال فوری اپلیکیشن [**FreeMovie Remote**](https://github.com/FreeMovieIR/freemovie-android-tv-remote) با **QR کد**، کد ۶ رقمی، کشف خودکار `mDNS` و حتی کنترل تحت وب.
- **ادامه تماشا و لیست من:** ذخیره محلی وضعیت پخش (شامل فصل و قسمت برای سریال‌ها) و علاقه‌مندی‌ها.
- **جستجوی سریع فارسی و انگلیسی:** همراه با `debounce` سیصد میلی‌ثانیه‌ای، تاریخچه جستجو و تایپ مستقیم از گوشی.
- **دانلود برای تماشای آفلاین:** مدیریت صف، توقف/ادامه و بررسی فضای حافظه قبل از دانلود.
- **هویت بصری یکپارچه و مقاوم در برابر قطعی:** تم `Slate 950 (#020617)` و `Amber (#f59e0b / #fbbf24)`، فارسی کامل RTL با فونت **Vazirmatn-FD**، کش محلی Room با TTL و تلاش مجدد خودکار.

---

## معماری فنی و ماژول‌ها

```mermaid
flowchart TB
    App["app<br/>(Compose for TV · NavHost · ExoPlayer · Remote Server)"]
    DS["core:designsystem<br/>(Slate/Amber Tokens · Vazirmatn-FD)"]
    Model["core:model<br/>(Title · DownloadLink · Season · WatchProgress)"]
    Net["core:network<br/>(TMDB & Direct-Links Retrofit/OkHttp)"]
    DB["core:database<br/>(Room Cache · Watchlist · History)"]
    Store["core:datastore<br/>(User Preferences & Pairing)"]

    App --> DS
    App --> Model
    App --> Net
    App --> DB
    App --> Store
    Net --> Model
    DB --> Model
```

| لایه | فناوری |
|---|---|
| زبان و JDK | Kotlin 2.2 · JDK 17 |
| رابط کاربری تلویزیون | Jetpack Compose for TV (`androidx.tv:tv-material`) |
| پخش ویدیو | Media3 ExoPlayer (`HLS`, `DASH`, `HTTP/HTTPS`) |
| شبکه و ریموت محلی | Retrofit · OkHttp · `kotlinx.serialization` · NSD (`_freemovie._tcp.`) |
| ذخیره‌سازی محلی | Room (کش TTL، کتابخانه، پیشرفت پخش) · DataStore |
| تصاویر | Coil 3 (با فالبک پروکسی تصویر) |
| دانلود پس‌زمینه | WorkManager |
| تزریق وابستگی | Koin |
| هدف دستگاه | Android TV / Android Box (`minSdk 23`, `targetSdk 34`, `compileSdk 36`) |

---

## نصب روی تلویزیون یا اندروید باکس

### روش ۱: نصب مستقیم با فایل APK
1. فایل `freemovie-tv-v0.2.0.apk` را از صفحه [Releases](https://github.com/FreeMovieIR/freemovie-android-tv/releases/latest) دانلود کنید.
2. فایل را با فلش USB یا اپ انتقال فایل (مثل Send Files to TV) روی اندروید باکس کپی و نصب کنید.

### روش ۲: نصب از طریق ADB در شبکه Wi-Fi
```bash
adb connect <TV_IP_ADDRESS>:5555
adb install -r freemovie-tv-v0.2.0.apk
```

### اتصال ریموت گوشی
پس از نصب، اپلیکیشن **FreeMovie TV** را باز کنید، به **تنظیمات ← ریموت گوشی** بروید و با اپ [**FreeMovie Remote**](https://github.com/FreeMovieIR/freemovie-android-tv-remote) روی گوشی، **QR کد** روی صفحه را اسکن کنید.

---

## بیلد و تست از سورس

### پیش‌نیازها
- JDK 17
- Android SDK (`compileSdk 36`, `targetSdk 34`)
- Gradle 9.5+

### دستورات
```bash
# اجرای تست‌های واحد و ساخت APK دیباگ
gradle testDebugUnitTest :app:assembleDebug --no-daemon

# بررسی گیت عدم نشت نام منبع لینک (SC-006)
bash scripts/check-apk-sources.sh app/build/outputs/apk/debug/app-debug.apk

# نصب روی Android Box در شبکه محلی
adb connect <IP_ADDRESS>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## مستندات Spec-Kit

- [مشخصات نیازمندی‌ها (`spec.md`)](specs/001-tv-app/spec.md)
- [برنامه پیاده‌سازی (`plan.md`)](specs/001-tv-app/plan.md)
- [مدل داده (`data-model.md`)](specs/001-tv-app/data-model.md)
- [قراردادهای API (`api-contracts.md`)](specs/001-tv-app/contracts/api-contracts.md)
- [لیست تسک‌ها (`tasks.md`)](specs/001-tv-app/tasks.md)

---

## اکوسیستم FreeMovieIR

- **وب‌سایت اصلی:** [freemovieir.github.io](https://freemovieir.github.io/)
- **اپلیکیشن ریموت گوشی:** [FreeMovieIR/freemovie-android-tv-remote](https://github.com/FreeMovieIR/freemovie-android-tv-remote)
- **مخزن وب‌سایت:** [FreeMovieIR/freemovieir.github.io](https://github.com/FreeMovieIR/freemovieir.github.io)
- **سازمان گیت‌هاب:** [github.com/FreeMovieIR](https://github.com/FreeMovieIR)

---

## مشارکت و مجوز

هرگونه Pull Request، گزارش باگ یا پیشنهاد برای بهبود تجربه کاربری با ریموت روی Android Box استقبال می‌شود. لطفاً قبل از ارسال تغییرات، بیلد و گیت `scripts/check-apk-sources.sh` را اجرا کنید.

منتشرشده تحت مجوز [MIT](LICENSE).
