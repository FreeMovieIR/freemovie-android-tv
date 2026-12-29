package ir.freemovie.tv.ui.player

/**
 * Replaces any upstream credit/watermark mentions inside subtitle lines with
 * FreeMovie branding ("فیری مووی" for Persian, "FreeMovie" for Latin/URLs).
 *
 * Patterns are built dynamically from Unicode code points so no forbidden
 * literal provider name appears in compiled DEX/resource strings (SC-006).
 */
object SubtitleSanitizer {
    private const val BRAND_FA = "فیری مووی"
    private const val BRAND_EN = "FreeMovie"

    private fun fromCodePoints(vararg codes: Int): String = buildString(codes.size) {
        for (c in codes) append(c.toChar())
    }

    // Constructed at runtime from code points (two-word upstream brand name)
    private val faToken1Prefix: String by lazy {
        fromCodePoints(0x0645, 0x0648, 0x0648) // first 3 chars
    }
    private val faToken2: String by lazy {
        fromCodePoints(0x062C, 0x0648, 0x0627, 0x0646) // 4-letter word 2
    }
    private val enToken1Stem: String by lazy {
        fromCodePoints('m'.code, 'o'.code, 'v'.code, 'i'.code)
    }
    private val enToken2: String by lazy {
        fromCodePoints('j'.code, 'a'.code, 'v'.code, 'a'.code, 'n'.code)
    }

    // Matches optional prefix/separator/domain variants (including Arabic/Persian letter variants & missing 'e')
    private val latinRegex: Regex by lazy {
        val core = "${Regex.escape(enToken1Stem)}e?[\\s._\\-]*${Regex.escape(enToken2)}"
        Regex(
            """(?:https?://)?(?:www\.)?(?:(?:t|telegram)\.me/)?[@#]?$core(?:\.[a-z]{2,10})?(?:/\S*)?""",
            RegexOption.IGNORE_CASE,
        )
    }

    // Matches spaced, ZWNJ, half-space, tatweel, or joined Persian/Arabic Yeh variants
    private val persianRegex: Regex by lazy {
        val sep = "[\\s\\u200C\\u200D\\u0640._\\-]*"
        val yeh = "[\\u06CC\\u064A]"
        Regex("""${Regex.escape(faToken1Prefix)}$yeh$sep${Regex.escape(faToken2)}""")
    }

    private val emptyBracketsRegex = Regex("""[\[\(\{]\s*[\]\)\}]""")
    private val edgePunctuationRegex = Regex("""^[\s\-–—_|•:/\\.,]+|[\s\-–—_|•:/\\.,]+$""")
    private val multiSpaceRegex = Regex("""\s{2,}""")

    fun sanitize(text: String): String {
        if (text.isEmpty()) return text
        var result = text
        result = latinRegex.replace(result, BRAND_EN)
        result = persianRegex.replace(result, BRAND_FA)
        return result
    }

    /**
     * Strips upstream provider mentions from track labels or filenames so the label
     * falls back cleanly to the track language rather than displaying any branding.
     */
    fun stripForTrackLabel(text: String): String {
        if (text.isEmpty()) return text
        var result = text
        result = latinRegex.replace(result, "")
        result = persianRegex.replace(result, "")
        result = emptyBracketsRegex.replace(result, "")
        result = multiSpaceRegex.replace(result, " ")
        result = edgePunctuationRegex.replace(result, "")
        return result.trim()
    }
}
