package ir.freemovie.tv.ui.downloads

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadsHelpersTest {
    @Test
    fun resolveDownloadQualityPrefersStoredQualityThenUrlFallback() {
        assertEquals("480p", resolveDownloadQuality("480p", "https://example.com/video.mp4"))
        assertEquals("1080p", resolveDownloadQuality("1080p", "https://example.com/video_720p.mp4"))
        assertEquals("720p", resolveDownloadQuality("", "https://example.com/movie-720p.mkv"))
        assertEquals("480p", resolveDownloadQuality("  ", "https://example.com/movie.480P.mp4"))
        assertEquals("1080p", resolveDownloadQuality("unknown", "https://example.com/ep1_1080p.mp4"))
        assertEquals("", resolveDownloadQuality("", "https://example.com/video.mp4"))
    }

    @Test
    fun formatDownloadBytesFormatsReadableUnits() {
        assertEquals("0 KB", formatDownloadBytes(0L))
        assertEquals("512 KB", formatDownloadBytes(512L * 1024L))
        assertEquals("10 MB", formatDownloadBytes(10L * 1024L * 1024L))
        assertEquals("1.50 GB", formatDownloadBytes((1.5 * 1024 * 1024 * 1024).toLong()))
    }
}
