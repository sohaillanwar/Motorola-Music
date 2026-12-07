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
}
