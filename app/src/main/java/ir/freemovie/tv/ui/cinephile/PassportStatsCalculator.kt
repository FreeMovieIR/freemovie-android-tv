package ir.freemovie.tv.ui.cinephile

import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.model.WatchProgress

data class RankedLabel(
    val label: String,
    val count: Int,
)

data class CinephileStats(
    val totalMinutesWatched: Long,
    val completedCount: Int,
    val inProgressCount: Int,
    val myListCount: Int,
    val moviesWatched: Int,
    val seriesWatched: Int,
    val topGenres: List<RankedLabel>,
    val topDecades: List<RankedLabel>,
    val archetypeTitle: String,
    val archetypeSubtitle: String,
) {
    val totalHoursWatched: Int get() = (totalMinutesWatched / 60L).toInt()
    val hasActivity: Boolean get() = completedCount > 0 || inProgressCount > 0 || myListCount > 0
}

object PassportStatsCalculator {
    fun calculate(
        progressList: List<WatchProgress>,
        titleByKey: Map<String, Title>,
        myListCount: Int,
    ): CinephileStats {
        var totalSeconds = 0L
        var completed = 0
        var inProgress = 0
        var movies = 0
        var series = 0
        val genreCounts = mutableMapOf<String, Int>()
        val decadeCounts = mutableMapOf<String, Int>()

        for (wp in progressList) {
            totalSeconds += wp.clampedPositionSeconds
            val isCompleted = wp.durationSeconds > 0 &&
                wp.positionSeconds.toDouble() / wp.durationSeconds.toDouble() >= 0.85
            if (isCompleted) completed++ else inProgress++

            val title = titleByKey[wp.titleId]
            if (title != null) {
                if (title.type == TitleType.MOVIE) movies++ else series++
                for (genre in title.genres) {
                    val cleaned = genre.trim()
                    if (cleaned.isNotEmpty()) {
                        genreCounts[cleaned] = (genreCounts[cleaned] ?: 0) + 1
                    }
                }
                title.year?.let { year ->
                    val decade = "${(year / 10) * 10}s"
                    decadeCounts[decade] = (decadeCounts[decade] ?: 0) + 1
                }
            } else if (wp.titleId.startsWith("tv:")) {
                series++
            } else {
                movies++
            }
        }

        val topGenres = genreCounts.entries
            .sortedByDescending { it.value }
            .take(4)
            .map { RankedLabel(it.key, it.value) }

        val topDecades = decadeCounts.entries
            .sortedByDescending { it.value }
            .take(3)
            .map { RankedLabel(it.key, it.value) }

        val totalMinutes = totalSeconds / 60L
        val (archetype, subtitle) = resolveArchetype(
            totalMinutes = totalMinutes,
            movies = movies,
            series = series,
            topGenre = topGenres.firstOrNull()?.label,
            topDecade = topDecades.firstOrNull()?.label,
        )

        return CinephileStats(
            totalMinutesWatched = totalMinutes,
            completedCount = completed,
            inProgressCount = inProgress,
            myListCount = myListCount,
            moviesWatched = movies,
            seriesWatched = series,
            topGenres = topGenres,
            topDecades = topDecades,
            archetypeTitle = archetype,
            archetypeSubtitle = subtitle,
        )
    }

    private fun resolveArchetype(
        totalMinutes: Long,
        movies: Int,
        series: Int,
        topGenre: String?,
        topDecade: String?,
    ): Pair<String, String> = when {
        totalMinutes == 0L -> "تماشاگر تازه‌نفس" to "اولین فیلمت را پلی کن تا سینماپاست ساخته شود"
        series > movies * 2 -> "سریال‌بازِ حرفه‌ای" to "هیچ فصلی از دستت در نمی‌رود"
        topDecade == "1990s" -> "شیدای دهه ۹۰" to "عاشق دوران طلایی سینمای مدرن هستی"
        topDecade == "1980s" -> "نوستالژی‌باز دهه ۸۰" to "بوی کلاسیک‌ها و نئون‌های ماندگار"
        topGenre != null && topGenre.contains("اکشن") -> "شکارچی آدرنالین" to "پرتنش، پرسرعت و همیشه روی لبه صندلی"
        topGenre != null && (topGenre.contains("درام") || topGenre.contains("Drama", true)) -> "سینماشناسِ داستان‌محور" to "عمق شخصیت‌ها برایت مهم‌تر از همه‌چیز است"
        topGenre != null && (topGenre.contains("علمی") || topGenre.contains("Sci", true)) -> "کاوشگر دنیای آینده" to "عاشق ایده‌های بزرگ و فضاهای بی‌کران"
        totalMinutes >= 1800L -> "اسطوره‌ی سالن تاریک" to "سینما فقط سرگرمی نیست، سبک زندگی توست"
        totalMinutes >= 300L -> "فیلم‌بازِ شب‌زنده‌دار" to "فهرست تماشایت جدی‌تر از همیشه پیش می‌رود"
        else -> "مسافر تازه‌کار سینما" to "با هر فیلم، کارنامه سینمایی‌ات رنگین‌تر می‌شود"
    }
}
