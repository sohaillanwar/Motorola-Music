package com.sohail.motorolamusic

import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaybackStateStoreTest {

    private lateinit var store: PlaybackStateStore

    private fun mediaItem(id: Long, title: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri("content://media/external/audio/media/$id".toUri())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist("Artist $id")
                    .setAlbumTitle("Album $id")
                    .setArtworkUri("content://media/external/audio/albumart/$id".toUri())
                    .build(),
            )
            .build()
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("motorola_playback_state", android.content.Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        store = PlaybackStateStore(context)
    }

    @Test
    fun saveFullStateAndLoadState_restoresQueueIndexPositionAndModes() {
        val items = listOf(
            mediaItem(1L, "Track One"),
            mediaItem(2L, "Track Two"),
            mediaItem(3L, "Track Three"),
        )

        store.saveFullState(
            items = items,
            currentIndex = 1,
            positionMs = 45_200L,
            shuffleEnabled = true,
            repeatMode = Player.REPEAT_MODE_ALL,
        )

        val restored = store.loadState(hiddenTrackIds = emptySet())
        assertEquals(3, restored.items.size)
        assertEquals("Track Two", restored.items[1].mediaMetadata.title.toString())
        assertEquals(1, restored.currentIndex)
        assertEquals(45_200L, restored.positionMs)
        assertTrue(restored.shuffleEnabled)
        assertEquals(Player.REPEAT_MODE_ALL, restored.repeatMode)
    }

    @Test
    fun loadState_filtersHiddenTracksAndAdjustsCurrentIndex() {
        val items = listOf(
            mediaItem(10L, "Hidden First"),
            mediaItem(20L, "Kept Second"),
            mediaItem(30L, "Kept Third"),
        )

        store.saveFullState(
            items = items,
            currentIndex = 2,
            positionMs = 12_000L,
            shuffleEnabled = false,
            repeatMode = Player.REPEAT_MODE_ONE,
        )

        val restored = store.loadState(hiddenTrackIds = setOf("10"))
        assertEquals(2, restored.items.size)
        assertEquals("20", restored.items[0].mediaId)
        assertEquals("30", restored.items[1].mediaId)
        assertEquals(1, restored.currentIndex)
        assertEquals(12_000L, restored.positionMs)
    }

    @Test
    fun loadState_resetsPositionWhenActiveTrackWasHiddenAndHandlesEmptyQueue() {
        val items = listOf(
            mediaItem(1L, "Removed Current"),
            mediaItem(2L, "Next Song"),
        )

        store.saveFullState(
            items = items,
            currentIndex = 0,
            positionMs = 88_000L,
            shuffleEnabled = false,
            repeatMode = Player.REPEAT_MODE_OFF,
        )

        val afterSingleHide = store.loadState(hiddenTrackIds = setOf("1"))
        assertEquals(1, afterSingleHide.items.size)
        assertEquals(0, afterSingleHide.currentIndex)
        assertEquals(0L, afterSingleHide.positionMs)

        val afterAllHidden = store.loadState(hiddenTrackIds = setOf("1", "2"))
        assertTrue(afterAllHidden.items.isEmpty())
        assertEquals(C.INDEX_UNSET, afterAllHidden.currentIndex)
        assertEquals(0L, afterAllHidden.positionMs)
    }
}
