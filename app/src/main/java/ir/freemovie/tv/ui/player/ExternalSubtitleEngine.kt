package ir.freemovie.tv.ui.player

/**
 * Pure Kotlin SRT & WebVTT subtitle parser with offset-aware cue lookup.
 * Supports UTF-8 BOM, HTML tag stripping, and CRLF/LF line endings.
 */
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

object ExternalSubtitleEngine {
    private val TIME_LINE_REGEX = Regex(
        """(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})""",
    )
    private val TAG_REGEX = Regex("""<[^>]+>""")

    fun parse(rawContent: String): List<SubtitleCue> {
        val cleaned = rawContent
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        val blocks = cleaned.split(Regex("""\n{2,}"""))
        val cues = mutableListOf<SubtitleCue>()

        for (block in blocks) {
            val rawLines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (rawLines.isEmpty()) continue
            val lines = if (rawLines.first().startsWith("WEBVTT", ignoreCase = true)) {
                rawLines.drop(1)
            } else {
                rawLines
            }
            if (lines.isEmpty()) continue
            if (lines.first().startsWith("NOTE", ignoreCase = true)) continue

            val timeIdx = lines.indexOfFirst { TIME_LINE_REGEX.containsMatchIn(it) }
            if (timeIdx == -1) continue

            val match = TIME_LINE_REGEX.find(lines[timeIdx]) ?: continue
            val startMs = parseTimestampMs(
                hours = match.groupValues[1].trimEnd(':'),
                minutes = match.groupValues[2],
                seconds = match.groupValues[3],
                millis = match.groupValues[4],
            )
            val endMs = parseTimestampMs(
                hours = match.groupValues[5].trimEnd(':'),
                minutes = match.groupValues[6],
                seconds = match.groupValues[7],
                millis = match.groupValues[8],
            )
            if (endMs <= startMs) continue

            val text = lines.drop(timeIdx + 1)
                .joinToString("\n") { it.replace(TAG_REGEX, "").trim() }
                .trim()
                .let { SubtitleSanitizer.sanitize(it) }
            if (text.isNotEmpty()) {
                cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = text))
            }
        }
        return cues.sortedBy { it.startMs }
    }

    fun findActiveCue(cues: List<SubtitleCue>, positionMs: Long, delayMs: Int): String? {
        if (cues.isEmpty()) return null
        // Positive delay means subtitles appear later, so subtract delay from playback clock.
        val lookupMs = positionMs - delayMs
        if (lookupMs < 0L) return null

        var low = 0
        var high = cues.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val cue = cues[mid]
            when {
                lookupMs < cue.startMs -> high = mid - 1
                lookupMs > cue.endMs -> low = mid + 1
                else -> return cue.text
            }
        }
        return null
    }

    private fun parseTimestampMs(
        hours: String,
        minutes: String,
        seconds: String,
        millis: String,
    ): Long {
        val h = hours.toLongOrNull() ?: 0L
        val m = minutes.toLongOrNull() ?: 0L
        val s = seconds.toLongOrNull() ?: 0L
        val ms = millis.toLongOrNull() ?: 0L
        return ((h * 3600L) + (m * 60L) + s) * 1000L + ms
    }
}
