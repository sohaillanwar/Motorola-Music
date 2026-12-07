package com.sohail.motorolamusic

import com.sohail.motorolamusic.ui.theme.AppAccentTheme
import com.sohail.motorolamusic.ui.theme.AppThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorolaMusicUnitTest {

    @Test
    fun sortOptionFromKey_resolvesAllOptionsAndDefaultsToNameAsc() {
        TrackSortOption.entries.forEach { option ->
            assertEquals(option, TrackSortOption.fromKey(option.key))
        }
        assertEquals(TrackSortOption.NAME_ASC, TrackSortOption.fromKey(null))
        assertEquals(TrackSortOption.NAME_ASC, TrackSortOption.fromKey("unknown_key"))
    }

    @Test
    fun themeAndAccentEnums_resolveKeysAndProvideThemeSpecificColors() {
        AppThemeMode.entries.forEach { mode ->
            assertEquals(mode, AppThemeMode.fromKey(mode.key))
        }
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromKey(null))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromKey("invalid"))

        AppAccentTheme.entries.forEach { accent ->
            assertEquals(accent, AppAccentTheme.fromKey(accent.key))
            assertNotEquals(accent.accentFor(true), accent.accentFor(false))
        }
        assertEquals(AppAccentTheme.VIOLET, AppAccentTheme.fromKey(null))
        assertEquals(AppAccentTheme.VIOLET, AppAccentTheme.fromKey("invalid"))
    }

    @Test
    fun fallbackDelta_bassBoostBoostsLowFrequenciesOnly() {
        val subBass = AudioEffectsManager.computeFallbackDelta(
            freqHz = 60,
            maxLift = 1500f,
            bassFallbackActive = true,
            bassStrength = 1000,
            virtualizerFallbackActive = false,
            virtualizerStrength = 0,
        )
        val upperBass = AudioEffectsManager.computeFallbackDelta(
            freqHz = 230,
            maxLift = 1500f,
            bassFallbackActive = true,
            bassStrength = 1000,
            virtualizerFallbackActive = false,
            virtualizerStrength = 0,
        )
        val treble = AudioEffectsManager.computeFallbackDelta(
            freqHz = 3600,
            maxLift = 1500f,
            bassFallbackActive = true,
            bassStrength = 1000,
            virtualizerFallbackActive = false,
            virtualizerStrength = 0,
        )

        assertTrue(subBass > upperBass)
        assertTrue(upperBass > 0)
        assertEquals(0, treble)
    }

    @Test
    fun fallbackDelta_virtualizerShapesSpatialClarityAndCombinesWithBass() {
        val midDip = AudioEffectsManager.computeFallbackDelta(
            freqHz = 230,
            maxLift = 1500f,
            bassFallbackActive = false,
            bassStrength = 0,
            virtualizerFallbackActive = true,
            virtualizerStrength = 1000,
        )
        val presence = AudioEffectsManager.computeFallbackDelta(
            freqHz = 910,
            maxLift = 1500f,
            bassFallbackActive = false,
            bassStrength = 0,
            virtualizerFallbackActive = true,
            virtualizerStrength = 1000,
        )
        val brilliance = AudioEffectsManager.computeFallbackDelta(
            freqHz = 3600,
            maxLift = 1500f,
            bassFallbackActive = false,
            bassStrength = 0,
            virtualizerFallbackActive = true,
            virtualizerStrength = 1000,
        )
        val combined = AudioEffectsManager.computeFallbackDelta(
            freqHz = 230,
            maxLift = 1500f,
            bassFallbackActive = true,
            bassStrength = 1000,
            virtualizerFallbackActive = true,
            virtualizerStrength = 1000,
        )

        assertTrue(midDip < 0)
        assertTrue(presence > 0)
        assertTrue(brilliance > presence)
        assertTrue(combined > midDip)
        assertEquals(
            0,
            AudioEffectsManager.computeFallbackDelta(
                freqHz = 60,
                maxLift = 0f,
                bassFallbackActive = true,
                bassStrength = 1000,
                virtualizerFallbackActive = true,
                virtualizerStrength = 1000,
            ),
        )
    }

    @Test
    fun lrcParser_parsesSyncedMultiTimestampAndFindsActiveLine() {
        val raw = """
            [ti:Sample Track]
            [ar:Sohail]
            [offset:500]
            [00:10.00]First line
            [00:15.50][00:30.00]Chorus line
            [00:20.00]Verse line
        """.trimIndent()

        val parsed = LrcParser.parse(raw, LyricsSource.LOCAL_FILE)
        assertTrue(parsed.isSynced)
        assertEquals(LyricsSource.LOCAL_FILE, parsed.source)
        assertEquals(4, parsed.lines.size)
        assertEquals(9500L, parsed.lines[0].timestampMs)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(15000L, parsed.lines[1].timestampMs)
        assertEquals("Chorus line", parsed.lines[1].text)
        assertEquals(19500L, parsed.lines[2].timestampMs)
        assertEquals(29500L, parsed.lines[3].timestampMs)

        assertEquals(-1, LrcParser.findActiveLineIndex(parsed.lines, 5000L))
        assertEquals(0, LrcParser.findActiveLineIndex(parsed.lines, 10000L))
        assertEquals(1, LrcParser.findActiveLineIndex(parsed.lines, 16000L))
        assertEquals(3, LrcParser.findActiveLineIndex(parsed.lines, 40000L))
    }

    @Test
    fun lrcParser_handlesPlainTextLyricsWithoutTimestamps() {
        val plain = "Line one\n\nLine two\nLine three"
        val parsed = LrcParser.parse(plain, LyricsSource.EMBEDDED_TAG)
        assertEquals(false, parsed.isSynced)
        assertEquals(3, parsed.lines.size)
        assertEquals(null, parsed.lines[0].timestampMs)
        assertEquals("Line two", parsed.lines[1].text)
    }

    @Test
    fun audioLyricsExtractor_extractsId3v2UsltUtf8Frame() {
        val lyricsBody = "Hello AMOLED\nSynced spirit"
        val framePayload = byteArrayOf(3) + // UTF-8
            "eng".toByteArray(Charsets.ISO_8859_1) +
            byteArrayOf(0) + // empty content descriptor
            lyricsBody.toByteArray(Charsets.UTF_8)

        val frameSize = framePayload.size
        val frameHeader = "USLT".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(
            ((frameSize shr 24) and 0xFF).toByte(),
            ((frameSize shr 16) and 0xFF).toByte(),
            ((frameSize shr 8) and 0xFF).toByte(),
            (frameSize and 0xFF).toByte(),
            0, 0,
        )
        val tagPayload = frameHeader + framePayload
        val tagSize = tagPayload.size
        val id3Header = "ID3".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(
            3, 0, 0, // ID3v2.3
            ((tagSize shr 21) and 0x7F).toByte(),
            ((tagSize shr 14) and 0x7F).toByte(),
            ((tagSize shr 7) and 0x7F).toByte(),
            (tagSize and 0x7F).toByte(),
        )
        val fullBytes = id3Header + tagPayload
        val extracted = AudioLyricsExtractor.extractFromStream(fullBytes.inputStream())
        assertEquals(lyricsBody, extracted)
    }
}
