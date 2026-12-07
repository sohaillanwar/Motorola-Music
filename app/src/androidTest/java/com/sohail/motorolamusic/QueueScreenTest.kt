package com.sohail.motorolamusic

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.reflect.Proxy

@RunWith(AndroidJUnit4::class)
class QueueScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeQueueState(initialItems: List<MediaItem>) {
        val items = initialItems.toMutableList()
        var currentIndex = if (items.isEmpty()) -1 else 0
        var playCount = 0
        val listeners = mutableListOf<Player.Listener>()

        fun notifyTimelineChanged() {
            listeners.forEach { listener ->
                listener.onEvents(
                    player,
                    Player.Events(
                        androidx.media3.common.FlagSet.Builder()
                            .add(Player.EVENT_TIMELINE_CHANGED)
                            .build(),
                    ),
                )
            }
        }

        val player: Player = Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { _, method, args ->
            when (method.name) {
                "addListener" -> {
                    val listener = args?.firstOrNull() as? Player.Listener
                    if (listener != null) listeners.add(listener)
                    Unit
                }
                "removeListener" -> {
                    val listener = args?.firstOrNull() as? Player.Listener
                    if (listener != null) listeners.remove(listener)
                    Unit
                }
                "getMediaItemCount" -> items.size
                "getMediaItemAt" -> items[(args?.get(0) as Int)]
                "getCurrentMediaItemIndex" -> currentIndex
                "seekTo" -> {
                    if (args != null && args.size == 2 && args[0] is Int) {
                        currentIndex = args[0] as Int
                    }
                    Unit
                }
                "play" -> {
                    playCount++
                    Unit
                }
                "moveMediaItem" -> {
                    val from = args?.get(0) as Int
                    val to = args[1] as Int
                    val moved = items.removeAt(from)
                    items.add(to, moved)
                    if (currentIndex == from) {
                        currentIndex = to
                    }
                    notifyTimelineChanged()
                    Unit
                }
                "removeMediaItem" -> {
                    val index = args?.get(0) as Int
                    items.removeAt(index)
                    if (items.isEmpty()) {
                        currentIndex = -1
                    } else if (currentIndex >= items.size) {
                        currentIndex = items.lastIndex
                    }
                    notifyTimelineChanged()
                    Unit
                }
                "clearMediaItems" -> {
                    items.clear()
                    currentIndex = -1
                    notifyTimelineChanged()
                    Unit
                }
                "getCurrentTimeline" -> Timeline.EMPTY
                "getAvailableCommands" -> Player.Commands.EMPTY
                else -> when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    Float::class.javaPrimitiveType -> 0f
                    else -> null
                }
            }
        } as Player
    }

    private fun testMediaItem(id: String, title: String, artist: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri("content://media/external/audio/media/$id")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .build(),
            )
            .build()
    }

    @Test
    fun queueScreen_rendersItemsAndAllowsSelectionAndClearing() {
        val fake = FakeQueueState(
            listOf(
                testMediaItem("1", "First Song", "Artist A"),
                testMediaItem("2", "Second Song", "Artist B"),
            ),
        )
        var backPressed = false

        composeTestRule.setContent {
            QueueScreen(
                controller = fake.player,
                onBack = { backPressed = true },
                isDarkTheme = true,
            )
        }

        composeTestRule.onNodeWithText("PLAY QUEUE").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 songs").assertIsDisplayed()
        composeTestRule.onNodeWithText("First Song").assertIsDisplayed()
        composeTestRule.onNodeWithText("Second Song").assertIsDisplayed()
        composeTestRule.onNodeWithText("NOW PLAYING").assertIsDisplayed()

        composeTestRule.onNodeWithText("Second Song").performClick()
        assertEquals(1, fake.currentIndex)
        assertTrue(fake.playCount >= 1)

        composeTestRule.onNodeWithText("CLEAR").performClick()
        composeTestRule.onNodeWithText("Clear queue?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Clear").performClick()

        composeTestRule.onNodeWithText("Your queue is empty").assertIsDisplayed()

        composeTestRule.onNodeWithText("‹ Back").performClick()
        assertTrue(backPressed)
    }
}
