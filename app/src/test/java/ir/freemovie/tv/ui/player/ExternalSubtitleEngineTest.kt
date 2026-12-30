package ir.freemovie.tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExternalSubtitleEngineTest {

    @Test
    fun parsesSrtAndStripsTagsAndBom() {
        val srt = "\uFEFF1\r\n00:00:01,500 --> 00:00:04,000\r\n<i>سلام دنیا</i>\r\nخط دوم\r\n\r\n2\r\n00:00:06,000 --> 00:00:08,500\r\nادامه زیرنویس\r\n"
        val cues = ExternalSubtitleEngine.parse(srt)
        assertEquals(2, cues.size)
        assertEquals(1500L, cues[0].startMs)
        assertEquals(4000L, cues[0].endMs)
        assertEquals("سلام دنیا\nخط دوم", cues[0].text)
        assertEquals("ادامه زیرنویس", cues[1].text)
    }

    @Test
    fun parsesWebVttWithOptionalHours() {
        val vtt = "WEBVTT\n\nNOTE ignore me\n\n00:10.000 --> 00:14.250\nHello TV\n"
        val cues = ExternalSubtitleEngine.parse(vtt)
        assertEquals(1, cues.size)
        assertEquals(10_000L, cues[0].startMs)
        assertEquals(14_250L, cues[0].endMs)
        assertEquals("Hello TV", cues[0].text)
    }

    @Test
    fun parsesWebVttWithoutBlankLineAfterHeader() {
        val vtt = "WEBVTT\n00:01.000 --> 00:03.500\nFirst cue\n"
        val cues = ExternalSubtitleEngine.parse(vtt)
        assertEquals(1, cues.size)
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(3_500L, cues[0].endMs)
        assertEquals("First cue", cues[0].text)
    }

    @Test
    fun lookupRespectsDelayOffset() {
        val cues = listOf(
            SubtitleCue(5_000L, 8_000L, "اول"),
            SubtitleCue(12_000L, 15_000L, "دوم"),
        )
        assertEquals("اول", ExternalSubtitleEngine.findActiveCue(cues, positionMs = 6_000L, delayMs = 0))
        // Positive delay (+2000ms) means subtitle shows 2s later: at 6000ms it looks up 4000ms -> null
        assertNull(ExternalSubtitleEngine.findActiveCue(cues, positionMs = 6_000L, delayMs = 2_000))
        assertEquals("اول", ExternalSubtitleEngine.findActiveCue(cues, positionMs = 8_000L, delayMs = 2_000))
        // Negative delay (-2000ms) means subtitle shows 2s earlier
        assertEquals("اول", ExternalSubtitleEngine.findActiveCue(cues, positionMs = 3_500L, delayMs = -2_000))
    }
}
