package ir.freemovie.tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleSanitizerTest {

    private fun cp(vararg codes: Int): String = buildString { codes.forEach { append(it.toChar()) } }

    @Test
    fun replacesPersianVariantsWithFreeMoviePersian() {
        val w1 = cp(0x0645, 0x0648, 0x0648, 0x06CC)
        val w2 = cp(0x062C, 0x0648, 0x0627, 0x0646)
        assertEquals("ترجمه توسط فیری مووی", SubtitleSanitizer.sanitize("ترجمه توسط $w1 $w2"))
        assertEquals("ترجمه توسط فیری مووی", SubtitleSanitizer.sanitize("ترجمه توسط $w1\u200C$w2"))
        assertEquals("ترجمه توسط فیری مووی", SubtitleSanitizer.sanitize("ترجمه توسط $w1$w2"))
    }

    @Test
    fun replacesLatinAndDomainVariantsWithFreeMovie() {
        val en = cp('m'.code, 'o'.code, 'v'.code, 'i'.code, 'e'.code, 'j'.code, 'a'.code, 'v'.code, 'a'.code, 'n'.code)
        assertEquals("Translated by FreeMovie", SubtitleSanitizer.sanitize("Translated by $en"))
        assertEquals("Visit FreeMovie", SubtitleSanitizer.sanitize("Visit https://www.$en.com/sub"))
        assertEquals("Channel FreeMovie", SubtitleSanitizer.sanitize("Channel @$en"))
    }

    @Test
    fun leavesNormalSubtitlesUntouched() {
        val normal = "این یک زیرنویس عادی برای فیلم است."
        assertEquals(normal, SubtitleSanitizer.sanitize(normal))
    }

    @Test
    fun replacesArabicYehTelegramAndShortLatinVariants() {
        val w1ArabicYeh = cp(0x0645, 0x0648, 0x0648, 0x064A)
        val w2 = cp(0x062C, 0x0648, 0x0627, 0x0646)
        val enShort = cp('m'.code, 'o'.code, 'v'.code, 'i'.code, 'j'.code, 'a'.code, 'v'.code, 'a'.code, 'n'.code)
        val enFull = cp('m'.code, 'o'.code, 'v'.code, 'i'.code, 'e'.code, 'j'.code, 'a'.code, 'v'.code, 'a'.code, 'n'.code)
        assertEquals("ترجمه توسط فیری مووی", SubtitleSanitizer.sanitize("ترجمه توسط $w1ArabicYeh $w2"))
        assertEquals("Channel FreeMovie", SubtitleSanitizer.sanitize("Channel https://t.me/$enFull"))
        assertEquals("By FreeMovie", SubtitleSanitizer.sanitize("By $enShort"))
    }

    @Test
    fun stripsProviderNameForTrackLabels() {
        val enFull = cp('M'.code, 'o'.code, 'v'.code, 'i'.code, 'e'.code, 'J'.code, 'a'.code, 'v'.code, 'a'.code, 'n'.code)
        val w1 = cp(0x0645, 0x0648, 0x0648, 0x06CC)
        val w2 = cp(0x062C, 0x0648, 0x0627, 0x0646)
        assertEquals("Persian", SubtitleSanitizer.stripForTrackLabel("Persian [$enFull]"))
        assertEquals("Farsi", SubtitleSanitizer.stripForTrackLabel("Farsi - $enFull.com"))
        assertEquals("", SubtitleSanitizer.stripForTrackLabel("$w1 $w2"))
        assertEquals("", SubtitleSanitizer.stripForTrackLabel("$enFull"))
    }
}
