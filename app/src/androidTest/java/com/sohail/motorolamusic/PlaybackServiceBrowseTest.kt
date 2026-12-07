package com.sohail.motorolamusic

import android.content.ComponentName
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaConstants
import androidx.media3.session.SessionError
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class PlaybackServiceBrowseTest {

    private fun <T> onMain(block: () -> T): T {
        val ref = AtomicReference<T>()
        val err = AtomicReference<Throwable?>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            try {
                ref.set(block())
            } catch (t: Throwable) {
                err.set(t)
            }
        }
        err.get()?.let { throw it }
        return ref.get()
    }

    @Test
    fun androidAutoBrowseTreeSearchAndVoiceResolutionWorkEndToEnd() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val token = SessionToken(
            context,
            ComponentName(context, PlaybackService::class.java),
        )
        val browser = MediaBrowser.Builder(context, token)
            .buildAsync()
            .get(10, TimeUnit.SECONDS)

        try {
            // 1. Library root + Android Auto content style hints
            val rootResult = onMain { browser.getLibraryRoot(null) }.get(10, TimeUnit.SECONDS)
            assertEquals(LibraryResult.RESULT_SUCCESS, rootResult.resultCode)
            val rootItem = rootResult.value
            assertNotNull(rootItem)
            assertEquals("root", rootItem?.mediaId)
            assertEquals(true, rootItem?.mediaMetadata?.isBrowsable)
            assertEquals(false, rootItem?.mediaMetadata?.isPlayable)
            assertEquals(
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                rootResult.params?.extras?.getInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE),
            )
            assertEquals(
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                rootResult.params?.extras?.getInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE),
            )

            // 2. Root categories
            val rootChildren = onMain {
                browser.getChildren("root", 0, 20, null)
            }.get(10, TimeUnit.SECONDS)
            assertEquals(LibraryResult.RESULT_SUCCESS, rootChildren.resultCode)
            val categories = rootChildren.value.orEmpty()
            assertEquals(
                listOf("tracks", "albums", "artists", "playlists", "favorites"),
                categories.map { it.mediaId },
            )
            assertTrue(categories.all { it.mediaMetadata.isBrowsable == true })

            val albumsCategory = categories.first { it.mediaId == "albums" }
            assertEquals(
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                albumsCategory.mediaMetadata.extras?.getInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                ),
            )

            // 3. Secondary tabs
            val playlistsResult = onMain {
                browser.getChildren("playlists", 0, 20, null)
            }.get(10, TimeUnit.SECONDS)
            assertEquals(LibraryResult.RESULT_SUCCESS, playlistsResult.resultCode)

            val favoritesResult = onMain {
                browser.getChildren("favorites", 0, 20, null)
            }.get(10, TimeUnit.SECONDS)
            assertEquals(LibraryResult.RESULT_SUCCESS, favoritesResult.resultCode)

            // 4. All Songs + Albums + Artists + getItem + Search + Voice Search
            val tracksResult = onMain {
                browser.getChildren("tracks", 0, 10, null)
            }.get(10, TimeUnit.SECONDS)
            assertEquals(LibraryResult.RESULT_SUCCESS, tracksResult.resultCode)
            val tracks = tracksResult.value.orEmpty()

            if (tracks.isNotEmpty()) {
                val firstTrack = tracks.first()
                assertEquals(true, firstTrack.mediaMetadata.isPlayable)
                assertEquals(false, firstTrack.mediaMetadata.isBrowsable)
                assertNotNull(firstTrack.mediaId.toLongOrNull())
                assertFalse(firstTrack.mediaMetadata.title.isNullOrBlank())

                val artBytes = firstTrack.mediaMetadata.artworkData
                if (artBytes != null) {
                    assertTrue(
                        "Car artwork must stay <= 32KB, was ${artBytes.size}",
                        artBytes.size <= 32_768,
                    )
                }

                // Albums drill-down
                val albumsResult = onMain {
                    browser.getChildren("albums", 0, 10, null)
                }.get(10, TimeUnit.SECONDS)
                assertEquals(LibraryResult.RESULT_SUCCESS, albumsResult.resultCode)
                val firstAlbum = albumsResult.value.orEmpty().firstOrNull()
                assertNotNull(firstAlbum)
                val albumTracksResult = onMain {
                    browser.getChildren(firstAlbum!!.mediaId, 0, 10, null)
                }.get(10, TimeUnit.SECONDS)
                assertEquals(LibraryResult.RESULT_SUCCESS, albumTracksResult.resultCode)
                assertTrue(albumTracksResult.value.orEmpty().isNotEmpty())

                // Artists drill-down
                val artistsResult = onMain {
                    browser.getChildren("artists", 0, 10, null)
                }.get(10, TimeUnit.SECONDS)
                assertEquals(LibraryResult.RESULT_SUCCESS, artistsResult.resultCode)
                val firstArtist = artistsResult.value.orEmpty().firstOrNull()
                assertNotNull(firstArtist)
                val artistTracksResult = onMain {
                    browser.getChildren(firstArtist!!.mediaId, 0, 10, null)
                }.get(10, TimeUnit.SECONDS)
                assertEquals(LibraryResult.RESULT_SUCCESS, artistTracksResult.resultCode)
                assertTrue(artistTracksResult.value.orEmpty().isNotEmpty())

                // Single item lookup
                val itemResult = onMain {
                    browser.getItem(firstTrack.mediaId)
                }.get(10, TimeUnit.SECONDS)
                assertEquals(LibraryResult.RESULT_SUCCESS, itemResult.resultCode)
                assertEquals(firstTrack.mediaId, itemResult.value?.mediaId)

                val badItemResult = onMain {
                    browser.getItem("non_existent_track_id")
                }.get(10, TimeUnit.SECONDS)
                assertEquals(SessionError.ERROR_BAD_VALUE, badItemResult.resultCode)

                // Search query
                val query = firstTrack.mediaMetadata.title.toString()
                    .trim()
                    .split(Regex("\\s+"))
                    .firstOrNull { it.length >= 2 }
                    ?: firstTrack.mediaMetadata.title.toString().trim()

                val searchAck = onMain {
                    browser.search(query, null)
                }.get(10, TimeUnit.SECONDS)
                assertEquals(LibraryResult.RESULT_SUCCESS, searchAck.resultCode)

                val searchResults = onMain {
                    browser.getSearchResult(query, 0, 20, null)
                }.get(10, TimeUnit.SECONDS)
                assertEquals(LibraryResult.RESULT_SUCCESS, searchResults.resultCode)
                assertTrue(
                    "Search for '$query' should return track ${firstTrack.mediaId}",
                    searchResults.value.orEmpty().any { it.mediaId == firstTrack.mediaId },
                )

                // Voice query resolution (onSetMediaItems with searchQuery), preserving queue
                val previousQueue = onMain {
                    val snapshot = (0 until browser.mediaItemCount).map { browser.getMediaItemAt(it) }
                    val idx = browser.currentMediaItemIndex
                    val pos = browser.currentPosition
                    Triple(snapshot, idx, pos)
                }
                try {
                    val voiceRequest = MediaItem.Builder()
                        .setRequestMetadata(
                            MediaItem.RequestMetadata.Builder()
                                .setSearchQuery(query)
                                .build(),
                        )
                        .build()

                    val resolvedCount = onMain {
                        browser.setMediaItem(voiceRequest)
                        browser.prepare()
                        browser.mediaItemCount
                    }
                    // Allow async onSetMediaItems resolution to settle
                    var finalCount = resolvedCount
                    var attempts = 0
                    while (finalCount == 0 && attempts < 20) {
                        Thread.sleep(100)
                        finalCount = onMain { browser.mediaItemCount }
                        attempts++
                    }
                    assertTrue("Voice query '$query' should resolve >= 1 playable track", finalCount > 0)
                } finally {
                    onMain {
                        val (prevItems, prevIdx, prevPos) = previousQueue
                        if (prevItems.isNotEmpty() && prevIdx in prevItems.indices) {
                            browser.setMediaItems(prevItems, prevIdx, prevPos)
                            browser.prepare()
                        } else {
                            browser.clearMediaItems()
                        }
                    }
                }
            }
        } finally {
            onMain {
                browser.release()
            }
        }
    }
}
