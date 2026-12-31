package ir.freemovie.tv.core.designsystem.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import ir.freemovie.tv.core.designsystem.R

/**
 * True on compact touch devices (Android Mobile flavor), false on TV / 10-foot UI.
 */
val LocalCompactLayout = compositionLocalOf { false }

object FmColors {
    val Accent = Color(0xFFF59E0B)           // amber-500 (--fm-accent)
    val Accent2 = Color(0xFFFBBF24)          // amber-400 (--fm-accent-2)
    val Background = Color(0xFF020617)       // slate-950 (--fm-bg)
    val BackgroundElevated = Color(0xFF0F172A) // slate-900 (--fm-bg-elevated)
    val Surface = Color(0xFF1E293B)          // slate-800 (--fm-surface)
    val SurfaceHover = Color(0xFF273449)     // slate-750 (--fm-surface-hover)
    val Glass = Color(0xB80A101E)            // translucent cinema HUD glass
    val GlassStrong = Color(0xEB0A101E)      // modal/scrub-bubble cinema glass
    val Border = Color(0xFF334155)           // slate-700 (--fm-border)
    val Hairline = Color(0x1AFFFFFF)         // rgba(255,255,255,.10)
    val TextPrimary = Color(0xFFF1F5F9)      // (--fm-text)
    val TextMuted = Color(0xFF94A3B8)        // (--fm-text-muted)
    val OnAccent = Color(0xFF020617)
    val Success = Color(0xFF34D399)          // emerald-400 (--fm-success)
    val Error = Color(0xFFEF4444)            // red-500 (--fm-error)
}

val VazirmatnFontFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)
