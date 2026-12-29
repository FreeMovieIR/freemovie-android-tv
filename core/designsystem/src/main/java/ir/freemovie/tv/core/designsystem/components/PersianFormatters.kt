package ir.freemovie.tv.core.designsystem.components

import java.util.Locale

object PersianFormatters {
    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersianDigits(input: String): String = buildString(input.length) {
        for (ch in input) {
            if (ch in '0'..'9') {
                append(PERSIAN_DIGITS[ch - '0'])
            } else {
                append(ch)
            }
        }
    }

    fun formatNumber(value: Int): String = toPersianDigits(value.toString())

    fun formatRating(rating: Double): String =
        toPersianDigits(String.format(Locale.US, "%.1f", rating))

    fun formatDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val secs = safe % 60
        val raw = if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, secs)
        }
        return toPersianDigits(raw)
    }
}
