package ir.freemovie.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DownloadWorkerHelperTest {

    @Test
    fun `sanitizeTaskId removes traversal and unsafe characters`() {
        val sanitized = DownloadWorker.sanitizeTaskId("../../etc/passwd:1080p")
        assertFalse(sanitized.contains("/"))
        assertFalse(sanitized.contains(".."))
        assertFalse(sanitized.contains(":"))
        assertEquals("etc_passwd_1080p", sanitized)
    }

    @Test
    fun `sanitizeTaskId falls back when blank`() {
        assertEquals("download", DownloadWorker.sanitizeTaskId("___"))
    }

    @Test
    fun `resolveExtension preserves known video extensions and strips query`() {
        assertEquals(".mkv", DownloadWorker.resolveExtension("https://cdn.example.com/movie.mkv?token=123#t=10"))
        assertEquals(".webm", DownloadWorker.resolveExtension("https://cdn.example.com/clip.WEBM"))
        assertEquals(".mp4", DownloadWorker.resolveExtension("https://cdn.example.com/stream/noext?id=5"))
        assertEquals(".mp4", DownloadWorker.resolveExtension("https://cdn.example.com/archive.zip"))
    }
}
