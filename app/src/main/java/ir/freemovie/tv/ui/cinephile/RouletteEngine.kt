package ir.freemovie.tv.ui.cinephile

import ir.freemovie.tv.core.model.Title
import kotlin.random.Random

enum class MoodFilter(
    val labelFa: String,
    val tmdbGenres: String,
    val reasonFa: String,
    val keywordsFa: List<String>,
) {
    THRILL(
        labelFa = "هیجانی",
        tmdbGenres = "28|53",
        reasonFa = "پرتنش و پرشتاب برای زمانی که ریتم تند می‌خواهی",
        keywordsFa = listOf("اکشن", "هیجان", "مهیج", "ماجراجویی", "جنایی"),
    ),
    MINDBEND(
        labelFa = "فکری و معمایی",
        tmdbGenres = "878|9648",
        reasonFa = "پر از پیچش و ایده برای درگیر کردن ذهن",
        keywordsFa = listOf("معمایی", "علمی", "فلسفی", "راز", "آینده"),
    ),
    EMOTIONAL(
        labelFa = "احساسی و عمیق",
        tmdbGenres = "18|10749",
        reasonFa = "داستانی ماندگار که تا فردا در ذهنت می‌ماند",
        keywordsFa = listOf("درام", "عاشقانه", "خانوادگی", "بیوگرافی"),
    ),
    COMEDY(
        labelFa = "کمدی و سبک",
        tmdbGenres = "35",
        reasonFa = "برای خنده و خالی کردن ذهن بعد از یک روز شلوغ",
        keywordsFa = listOf("کمدی", "طنز", "انیمیشن", "ماجرا"),
    ),
    LATE_NIGHT(
        labelFa = "آخر شب",
        tmdbGenres = "27|53|80",
        reasonFa = "اتمسفر تاریک و میخکوب‌کننده مناسب سکوت شب",
        keywordsFa = listOf("ترسناک", "وحشت", "جنایی", "رازآلود", "تاریک"),
    ),
    FAMILY(
        labelFa = "جمع خانوادگی",
        tmdbGenres = "10751|16|12",
        reasonFa = "سرگرم‌کننده و مناسب تماشای دسته‌جمعی",
        keywordsFa = listOf("خانوادگی", "انیمیشن", "ماجراجویی", "فانتزی"),
    ),
}

enum class RuntimeFilter(
    val labelFa: String,
    val lteMinutes: Int?,
    val gteMinutes: Int?,
) {
    SHORT("زیر ۹۰ دقیقه", lteMinutes = 95, gteMinutes = 60),
    STANDARD("حدود ۲ ساعت", lteMinutes = 135, gteMinutes = 90),
    ANY("فرقی نداره", lteMinutes = null, gteMinutes = null),
}

enum class RatingFilter(
    val labelFa: String,
    val minRating: Double,
) {
    MASTERPIECE("شاهکار (۸+)", 8.0),
    GOOD("خوب (۷+)", 7.0),
    ANY("هر امتیازی", 0.0),
}

data class RoulettePick(
    val title: Title,
    val rationale: String,
)

object RouletteEngine {
    fun pickTopThree(
        candidates: List<Title>,
        watchedTitleKeys: Set<String>,
        mood: MoodFilter,
        runtime: RuntimeFilter,
        rating: RatingFilter,
        seed: Long = System.currentTimeMillis(),
    ): List<RoulettePick> {
        val unseen = candidates
            .distinctBy { it.key }
            .filter { it.key !in watchedTitleKeys }
            .ifEmpty { candidates.distinctBy { it.key } }

        val rated = unseen.filter { (it.rating ?: 0.0) >= rating.minRating }
            .ifEmpty { unseen }

        val runtimeMatched = rated.filter { title ->
            val r = title.runtimeMinutes ?: return@filter true
            val minOk = runtime.gteMinutes?.let { r >= it } ?: true
            val maxOk = runtime.lteMinutes?.let { r <= it } ?: true
            minOk && maxOk
        }.ifEmpty { rated }

        val rng = Random(seed)
        val topPool = runtimeMatched
            .sortedByDescending { score(it, mood) }
            .take(12)
            .shuffled(rng)
            .take(3)

        return topPool.map { title ->
            RoulettePick(
                title = title,
                rationale = buildRationale(title, mood, rating),
            )
        }
    }

    private fun score(title: Title, mood: MoodFilter): Double {
        var score = (title.rating ?: 6.0) * 10.0
        val hay = (title.genres.joinToString(" ") + " " + (title.overview ?: "")).lowercase()
        val matches = mood.keywordsFa.count { hay.contains(it) }
        score += matches * 12.0
        if (title.backdropPath != null) score += 4.0
        return score
    }

    private fun buildRationale(title: Title, mood: MoodFilter, rating: RatingFilter): String {
        val ratingPart = title.rating?.takeIf { it > 0.0 }?.let {
            val formatted = String.format(java.util.Locale.US, "%.1f", it)
            "امتیاز $formatted"
        }
        val yearPart = title.year?.toString()
        val meta = listOfNotNull(ratingPart, yearPart).joinToString(" - ")
        return if (meta.isNotEmpty()) "${mood.reasonFa} ($meta)" else mood.reasonFa
    }
}
