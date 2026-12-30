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
    val Accent = Color(0xFFF59E0B)       // amber-500 (--accent)
    val Accent2 = Color(0xFFFBBF24)      // amber-400 (--accent-2)
    val Background = Color(0xFF020617)   // slate-950 (--bg)
    val Surface = Color(0xFF1E293B)      // slate-800 (--surface)
    val Border = Color(0xFF334155)       // slate-700 (--border)
    val Hairline = Color(0x1AFFFFFF)     // rgba(255,255,255,.1)
    val TextPrimary = Color(0xFFF1F5F9)  // (--text)
    val TextMuted = Color(0xFF94A3B8)    // (--text-muted)
    val OnAccent = Color(0xFF020617)
    val Error = Color(0xFFEF4444)
}

val VazirmatnFontFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)
