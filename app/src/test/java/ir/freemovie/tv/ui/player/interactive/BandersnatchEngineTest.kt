package ir.freemovie.tv.ui.player.interactive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BandersnatchEngineTest {
    private fun loadRealEngine(): BandersnatchEngine {
        val candidates = listOf(
            File("src/main/assets/bandersnatch_graph.json"),
            File("app/src/main/assets/bandersnatch_graph.json"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("bandersnatch_graph.json not found in test working directory")
        return BandersnatchEngine.fromJson(file.readText(Charsets.UTF_8))
    }

    @Test
    fun `isBandersnatch matches only tmdb id 569547`() {
        assertTrue(BandersnatchEngine.isBandersnatch(569547))
        assertFalse(BandersnatchEngine.isBandersnatch(157336))
        assertFalse(BandersnatchEngine.isBandersnatch(0))
    }

    @Test
    fun `loads real graph with initial segment and choices`() {
        val engine = loadRealEngine()
        assertTrue(engine.segments.size >= 200)
        assertEquals(engine.initialSegment, engine.getSegmentId(0L))
        assertNotNull(engine.segments[engine.initialSegment])
    }

    @Test
    fun `finds breakfast choice moment with persian and english labels`() {
        val engine = loadRealEngine()
        val firstChoiceTs = engine.findNextChoiceTimestampMs("1A", 0L)
            ?: engine.findNextChoiceTimestampMs(engine.initialSegment, 0L)
        assertNotNull("Expected an initial interactive choice moment", firstChoiceTs)

        val segId = engine.getSegmentId(firstChoiceTs!!)
        val moment = engine.getActiveMoment(segId, firstChoiceTs)
        assertNotNull(moment)
        assertTrue(moment!!.choices.size >= 2)
        assertTrue(moment.choices.all { it.label(ChoiceLanguage.ENGLISH).isNotBlank() })
        assertTrue(moment.choices.all { it.label(ChoiceLanguage.PERSIAN).isNotBlank() })
    }

    @Test
    fun `resolves phone keypad code 20541 to index 0 and others to index 1`() {
        val json = """
            {
              "initialSegment": "P1",
              "expectedDurationMs": 10000,
              "stateHistory": {},
              "preconditions": {},
              "segmentGroups": {},
              "segments": {
                "P1": { "startMs": 0, "endMs": 10000 },
                "OK": { "startMs": 10000, "endMs": 20000 },
                "BAD": { "startMs": 20000, "endMs": 30000 }
              },
              "moments": {
                "P1": [{
                  "type": "scene:cs_bs_phone",
                  "startMs": 1000,
                  "endMs": 9000,
                  "defaultChoiceIndex": 1,
                  "disableImmediateTransition": false,
                  "choices": [
                    { "segmentId": "OK", "en": "YES", "fa": "بله" },
                    { "segmentId": "BAD", "en": "NO", "fa": "نه" }
                  ]
                }]
              }
            }
        """.trimIndent()
        val engine = BandersnatchEngine.fromJson(json)
        val moment = engine.getActiveMoment("P1", 2000L)!!
        assertTrue(moment.isPhoneKeypad)
        assertEquals("OK", engine.resolvePhoneChoice(moment, "20541")?.segmentId)
        assertEquals("BAD", engine.resolvePhoneChoice(moment, "12345")?.segmentId)
    }

    @Test
    fun `evaluates persistent state preconditions and resets cleanly`() {
        val json = """
            {
              "initialSegment": "S1",
              "expectedDurationMs": 10000,
              "stateHistory": { "hasKey": false },
              "preconditions": {
                "hasKeyCond": ["persistentState", "hasKey"],
                "noKeyCond": ["not", ["persistentState", "hasKey"]]
              },
              "segmentGroups": {
                "doorGroup": [
                  { "precondition": "hasKeyCond", "segment": "UNLOCKED" },
                  { "precondition": "noKeyCond", "segment": "LOCKED" }
                ]
              },
              "segments": {
                "S1": { "startMs": 0, "endMs": 10000 },
                "UNLOCKED": { "startMs": 10000, "endMs": 20000 },
                "LOCKED": { "startMs": 20000, "endMs": 30000 }
              },
              "moments": {
                "S1": [{
                  "type": "scene:choice",
                  "startMs": 1000,
                  "endMs": 9000,
                  "defaultChoiceIndex": 0,
                  "disableImmediateTransition": false,
                  "choices": [
                    { "sg": "doorGroup", "en": "Take key", "fa": "برداشتن کلید", "set": { "hasKey": true } }
                  ]
                }]
              }
            }
        """.trimIndent()
        val engine = BandersnatchEngine.fromJson(json)
        assertEquals("LOCKED", engine.resolveSegmentGroup("doorGroup"))
        val moment = engine.getActiveMoment("S1", 2000L)!!
        assertEquals("UNLOCKED", engine.resolveNextSegment("S1", moment.choices[0]))
        engine.reset()
        assertEquals("LOCKED", engine.resolveSegmentGroup("doorGroup"))
    }

    @Test
    fun `records deduplicated history`() {
        val engine = loadRealEngine()
        engine.recordVisit("1A")
        engine.recordVisit("1A")
        engine.recordVisit("2B")
        assertEquals(listOf("1A", "2B"), engine.visitedHistory)
        assertNull(engine.getSegmentId(-1L))
    }
}
