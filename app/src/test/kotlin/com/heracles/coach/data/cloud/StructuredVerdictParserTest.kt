package com.heracles.coach.data.cloud

import com.heracles.coach.core.feedback.CueCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StructuredVerdictParserTest {
    @Test
    fun parsesStructuredJson() {
        val raw = """{"verdict":"Wrong","whats_right":["good depth"],"whats_wrong":["leaning forward"],"correction":"Keep your chest tall."}"""
        val result = StructuredVerdictParser.parse(raw)!!
        assertEquals("Wrong", result.verdictLabel)
        assertEquals(listOf("good depth"), result.whatsRight)
        assertEquals(listOf("leaning forward"), result.whatsWrong)
        assertEquals("Keep your chest tall.", result.correction)
    }

    @Test
    fun parsesFencedJsonAndPrefersSpokenCue() {
        val raw = "```json\n{\"verdict\":\"Correct\",\"correction\":\"ignored\",\"spoken_cue\":\"Correct. Drive through heels.\"}\n```"
        val result = StructuredVerdictParser.parse(raw)!!
        assertEquals("Correct. Drive through heels.", result.correction)
    }

    @Test
    fun clipsLongCorrectionToWordCap() {
        val raw = """{"verdict":"Wrong","correction":"one two three four five six seven eight nine ten eleven twelve thirteen"}"""
        val result = StructuredVerdictParser.parse(raw)!!
        val words = result.correction.split(" ")
        assertEquals(CueCatalog.MAX_WORDS, words.size)
        assertTrue(result.correction.startsWith("one two"))
    }

    @Test
    fun invalidOrEmptyJsonReturnsNull() {
        assertNull(StructuredVerdictParser.parse("not json at all"))
        assertNull(StructuredVerdictParser.parse("""{"verdict":"Correct","correction":""}"""))
    }
}
