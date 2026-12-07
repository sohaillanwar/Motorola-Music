package com.sohail.motorolamusic

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sohail.motorolamusic.ui.components.MiniPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MiniPlayerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun miniPlayer_displaysTrackInfoAndTriggersPlaybackCallbacks() {
        var openCount = 0
        var prevCount = 0
        var playPauseCount = 0
        var nextCount = 0

        composeTestRule.setContent {
            MiniPlayer(
                title = "Midnight Echoes",
                artist = "Sohail Anwar",
                artwork = null,
                isPlaying = false,
                progress = 0.45f,
                titleColor = Color.White,
                subtitleColor = Color.Gray,
                tileColor = Color(0xFF09090D),
                accent = Color(0xFFB58CFF),
                onOpen = { openCount++ },
                onPrevious = { prevCount++ },
                onPlayPause = { playPauseCount++ },
                onNext = { nextCount++ },
            )
        }

        composeTestRule.onNodeWithText("NOW PLAYING").assertIsDisplayed()
        composeTestRule.onNodeWithText("Midnight Echoes").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sohail Anwar").assertIsDisplayed()
        composeTestRule.onNodeWithText("▶").assertIsDisplayed()

        composeTestRule.onNodeWithTag("mini_player_previous").performClick()
        composeTestRule.onNodeWithTag("mini_player_play_pause").performClick()
        composeTestRule.onNodeWithTag("mini_player_next").performClick()
        composeTestRule.onNodeWithTag("mini_player").performClick()

        assertEquals(1, prevCount)
        assertEquals(1, playPauseCount)
        assertEquals(1, nextCount)
        assertTrue(openCount >= 1)
    }

    @Test
    fun miniPlayer_showsPauseGlyphWhenPlaying() {
        composeTestRule.setContent {
            MiniPlayer(
                title = "Playing Track",
                artist = "Test Artist",
                artwork = null,
                isPlaying = true,
                progress = 0.25f,
                titleColor = Color.White,
                subtitleColor = Color.Gray,
                tileColor = Color(0xFF09090D),
                accent = Color(0xFFB58CFF),
                onOpen = {},
                onPrevious = {},
                onPlayPause = {},
                onNext = {},
            )
        }

        composeTestRule.onNodeWithText("Ⅱ").assertIsDisplayed()
    }
}
