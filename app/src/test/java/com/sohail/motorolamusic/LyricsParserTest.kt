package com.sohail.motorolamusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {

    @Test
    fun lrcParser_parsesMillisecondPrecisionAndSortsOutOfOrderTimestamps() {
        val raw = """
            [ti:Edge Song]
            [ar:Motorola]
            [00:25.125]Later line
            [00:05.5]Earlier line
            [00:12.00]Middle line
        """.trimIndent()

        val data = LrcParser.parse(raw, LyricsSource.LOCAL_FILE)

        assertTrue(data.isSynced)
        assertEquals(3, data.lines.size)
        assertEquals(5_500L, data.lines[0].timestampMs)
        assertEquals("Earlier line", data.lines[0].text)
        assertEquals(12_000L, data.lines[1].timestampMs)
        assertEquals("Middle line", data.lines[1].text)
        assertEquals(25_125L, data.lines[2].timestampMs)
        assertEquals("Later line", data.lines[2].text)
    }

    @Test
    fun lrcParser_clampsNegativeTimestampWithPositiveOffsetToZero() {
        val raw = """
            [offset:5000]
            [00:02.00]Intro line
        """.trimIndent()

        val data = LrcParser.parse(raw, LyricsSource.SAVED_CUSTOM)

        assertTrue(data.isSynced)
        assertEquals(1, data.lines.size)
        assertEquals(0L, data.lines[0].timestampMs)
    }

    @Test
    fun lrcParser_blankOrMetadataOnlyReturnsNoLyrics() {
        val empty = LrcParser.parse("   \n\n  ", LyricsSource.LOCAL_FILE)
        assertFalse(empty.isSynced)
        assertEquals(LyricsSource.NONE, empty.source)
        assertTrue(empty.lines.isEmpty())

        val metaOnly = LrcParser.parse("[ti:Title]\n[ar:Artist]", LyricsSource.LOCAL_FILE)
        assertFalse(metaOnly.isSynced)
        assertEquals(LyricsSource.NONE, metaOnly.source)
        assertTrue(metaOnly.lines.isEmpty())
    }
}
