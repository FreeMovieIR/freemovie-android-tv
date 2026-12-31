# FreeMovie TV — DESIGN.md (10-Foot Cinema Direction)

Direction document for the Android TV / Android Box interface. Derived directly from [freemovieir.github.io](https://freemovieir.github.io/) and held to anti-slop craftsmanship rules.

> **Unified Stitch Design System (TV, Mobile, Web & Extension — EN & Persian RTL):**  
> [stitch.google.com/projects/7017347033150250975](https://stitch.google.com/projects/7017347033150250975)

## Identity & Philosophy
- **Brand**: FreeMovie TV (فیری مووی تی‌وی)
- **Promise**: Open-source, free forever, zero sign-up, zero ads, zero subscriptions, zero tracking.
- **Mood**: Focused dark-room cinema — quiet slate surfaces that step back so posters and backdrops carry the frame, with amber strictly reserved for focus, quality badges, and primary actions.

## Color Tokens (Exact Site Match)
| Token | Hex | Purpose |
|---|---|---|
| `Background` | `#020617` (slate-950) | App canvas and TV overscan safe margin |
| `Surface` | `#1E293B` (slate-800) | Cards, download link rows, modals, shimmer base |
| `Border` | `#334155` (slate-700) | Resting structural border |
| `Hairline` | `rgba(255,255,255,0.10)` | Card inner definition without heavy shadows |
| `Accent` | `#F59E0B` (amber-500) | Active D-pad focus ring, primary CTA, quality badge |
| `Accent2` | `#FBBF24` (amber-400) | Focused highlight / pressed accent |
| `TextPrimary` | `#F1F5F9` | Titles and active labels |
| `TextMuted` | `#94A3B8` | Metadata, file sizes, secondary descriptions |
| `Error` | `#EF4444` | Expired links and network error states |

## Typography & RTL
- **Font**: `Vazirmatn-FD` bundled in `core/designsystem/src/main/res/font` (`Regular`, `Medium`, `SemiBold`, `Bold`). No external CDN.
- **Direction**: Full RTL (`LayoutDirection.Rtl`). Technical tokens (`1080p`, `720p`, `1.85 GB`, year) stay crisp LTR where appropriate.
- **Letter spacing**: `0.sp` everywhere (critical for Persian ligatures).
- **No emojis** anywhere in UI copy.

## 10-Foot TV Ergonomics & Focus Rules
- **Safe margins**: `48.dp` horizontal, `28.dp` vertical so nothing clips on older TV overscan.
- **3-meter focus visibility**: Every focusable element displays a clear `2.5.dp` `#F59E0B` border and scales to `1.05f` over `150ms` (no sweeping glow animations).
- **Resting calm**: Unfocused posters remain slightly subdued so the active card reads instantly.
- **Row peek**: Horizontal carousels show the leading edge of the next card to signal horizontal scrolling.
- **D-pad completeness**: Every action is reachable using only 5-way D-pad + OK + Back.

## Layout Patterns
- **Home**: **Latest Movies Hero Slider** (`جدیدترین فیلم‌ها`, top 6 `now_playing` items with backdrop, Persian title, year, rating, concise overview, `جزئیات / پخش` CTAs, slide dots, D-pad left/right switching, and autoplay paused on focus) with smooth backdrop preview + calm horizontal rows (`ادامه تماشا`, `ترند فیلم`, `ترند سریال`, `در حال اکران`).
- **Detail**: Backdrop header, poster, title/original title, year/rating/runtime, synopsis, cast, season/episode picker (for series), and site-matching direct link cards (`quality` badge with fixed `min-width`, size, download/play icon).
- **States**: Every screen explicitly implements `Loading | Content | Empty | Offline | Error` — never a blank screen.

## Explicit Rejections (No AI Slop)
- No neon purple/green/cyan accents or generic SaaS gradients.
- No identical filler hero banners or decorative `01/02/03` numbering.
- No `·` metadata clutter or `→` link arrows.
- No sweeping fade-in animations on every section.
- No upstream link-provider names anywhere in UI, logs, or APK strings (`SC-006`).
