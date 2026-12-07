package com.sohail.motorolamusic

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MusicRepositorySortTest {

    private val repository by lazy {
        MusicRepository(ApplicationProvider.getApplicationContext())
    }

    private fun track(
        id: Long,
        title: String,
        artist: String = "Artist",
        duration: Long = 180_000L,
        dateAdded: Long = 1000L,
    ) = MusicTrack(
        id = id,
        title = title,
        artist = artist,
        album = "Album",
        duration = duration,
        contentUri = Uri.parse("content://media/external/audio/media/$id"),
        albumId = 10L,
        albumArtUri = Uri.parse("content://media/external/audio/albumart/10"),
        dateAdded = dateAdded,
    )

    private val sampleTracks by lazy {
        listOf(
            track(id = 1L, title = "Zebra", artist = "Beta", duration = 240_000L, dateAdded = 100L),
            track(id = 2L, title = "Alpha", artist = "Gamma", duration = 120_000L, dateAdded = 300L),
            track(id = 3L, title = "Mango", artist = "Alpha", duration = 300_000L, dateAdded = 200L),
        )
    }

    @Test
    fun sortTracks_nameAscAndDesc_sortsAlphabetically() {
        val asc = repository.sortTracks(sampleTracks, TrackSortOption.NAME_ASC)
        assertEquals(listOf("Alpha", "Mango", "Zebra"), asc.map { it.title })

        val desc = repository.sortTracks(sampleTracks, TrackSortOption.NAME_DESC)
        assertEquals(listOf("Zebra", "Mango", "Alpha"), desc.map { it.title })
    }

    @Test
    fun sortTracks_durationAscAndDesc_sortsByDuration() {
        val shortest = repository.sortTracks(sampleTracks, TrackSortOption.DURATION_ASC)
        assertEquals(listOf(2L, 1L, 3L), shortest.map { it.id })

        val longest = repository.sortTracks(sampleTracks, TrackSortOption.DURATION_DESC)
        assertEquals(listOf(3L, 1L, 2L), longest.map { it.id })
    }

    @Test
    fun sortTracks_recentlyAddedAndRecentlyPlayed_respectsTimestamps() {
        val recentlyAdded = repository.sortTracks(sampleTracks, TrackSortOption.RECENTLY_ADDED)
        assertEquals(listOf(2L, 3L, 1L), recentlyAdded.map { it.id })

        val playedTimestamps = mapOf(1L to 5000L, 3L to 9000L)
        val recentlyPlayed = repository.sortTracks(
            tracks = sampleTracks,
            option = TrackSortOption.RECENTLY_PLAYED,
            recentlyPlayed = playedTimestamps,
        )
        assertEquals(listOf(3L, 1L, 2L), recentlyPlayed.map { it.id })
    }
}
