package com.sohail.motorolamusic

import android.content.Context
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

data class RestoredPlaybackState(
    val items: List<MediaItem>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
)

class PlaybackStateStore(context: Context) {

    companion object {
        private val ioExecutor = Executors.newSingleThreadExecutor()
    }

    private val preferences = context.applicationContext.getSharedPreferences(
        "motorola_playback_state",
        Context.MODE_PRIVATE,
    )

    @Volatile
    private var lastQueueSignature: String? = null

    private fun computeQueueSignature(items: List<MediaItem>): String {
        if (items.isEmpty()) return ""
        return buildString(items.size * 12) {
            items.forEach { item ->
                append(item.mediaId)
                append('|')
                append(item.localConfiguration?.uri?.toString() ?: "")
                append(';')
            }
        }
    }

    fun saveFullState(
        items: List<MediaItem>,
        currentIndex: Int,
        positionMs: Long,
        shuffleEnabled: Boolean,
        repeatMode: Int,
    ) {
        val signature = computeQueueSignature(items)
        val queueChanged = signature != lastQueueSignature
        val queueJson = if (queueChanged) serializeQueue(items) else null
        if (queueChanged) {
            lastQueueSignature = signature
        }

        preferences.edit(commit = true) {
            if (queueJson != null) {
                putString("queue_json", queueJson)
            }
            putInt("current_index", currentIndex)
            putLong("position_ms", positionMs.coerceAtLeast(0L))
            putBoolean("shuffle_enabled", shuffleEnabled)
            putInt("repeat_mode", repeatMode)
        }
    }

    fun saveQueue(
        items: List<MediaItem>,
        currentIndex: Int,
        positionMs: Long,
    ) {
        val signature = computeQueueSignature(items)
        if (signature == lastQueueSignature) {
            savePosition(currentIndex, positionMs)
            return
        }
        lastQueueSignature = signature

        val safePosition = positionMs.coerceAtLeast(0L)
        ioExecutor.execute {
            val serialized = serializeQueue(items)
            preferences.edit {
                putString("queue_json", serialized)
                putInt("current_index", currentIndex)
                putLong("position_ms", safePosition)
            }
        }
    }

    fun savePosition(
        currentIndex: Int,
        positionMs: Long,
    ) {
        preferences.edit {
            putInt("current_index", currentIndex)
            putLong("position_ms", positionMs.coerceAtLeast(0L))
        }
    }

    fun saveModes(
        shuffleEnabled: Boolean,
        repeatMode: Int,
    ) {
        preferences.edit {
            putBoolean("shuffle_enabled", shuffleEnabled)
            putInt("repeat_mode", repeatMode)
        }
    }

    fun loadState(hiddenTrackIds: Set<String>): RestoredPlaybackState {
        val shuffleEnabled = preferences.getBoolean("shuffle_enabled", false)
        val repeatMode = when (
            val savedRepeat = preferences.getInt("repeat_mode", Player.REPEAT_MODE_OFF)
        ) {
            Player.REPEAT_MODE_OFF,
            Player.REPEAT_MODE_ONE,
            Player.REPEAT_MODE_ALL -> savedRepeat

            else -> Player.REPEAT_MODE_OFF
        }

        val savedIndex = preferences.getInt("current_index", 0)
        val savedPosition = preferences.getLong("position_ms", 0L).coerceAtLeast(0L)
        val queueJson = preferences.getString("queue_json", "[]") ?: "[]"

        val parsedItems = mutableListOf<MediaItem>()
        var adjustedIndex = savedIndex
        var currentItemRemoved = false

        try {
            val array = JSONArray(queueJson)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val mediaId = obj.optString("mediaId", "")
                val uriString = obj.optString("uri", "")
                if (uriString.isBlank()) continue

                if (mediaId.isNotBlank() && mediaId in hiddenTrackIds) {
                    if (i < savedIndex) {
                        adjustedIndex--
                    } else if (i == savedIndex) {
                        currentItemRemoved = true
                    }
                    continue
                }

                val artworkString = obj.optString("artworkUri", "")
                    .takeIf { it.isNotBlank() }

                val metadata = MediaMetadata.Builder()
                    .setTitle(obj.optString("title", "Unknown title"))
                    .setArtist(obj.optString("artist", "Unknown artist"))
                    .setAlbumTitle(obj.optString("album", "Unknown album"))
                    .apply {
                        artworkString?.let { setArtworkUri(it.toUri()) }
                    }
                    .build()

                val mediaItem = MediaItem.Builder()
                    .setUri(uriString.toUri())
                    .setMediaId(mediaId)
                    .setMediaMetadata(metadata)
                    .build()

                parsedItems.add(mediaItem)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (parsedItems.isEmpty()) {
            lastQueueSignature = ""
            return RestoredPlaybackState(
                items = emptyList(),
                currentIndex = C.INDEX_UNSET,
                positionMs = 0L,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
            )
        }

        lastQueueSignature = computeQueueSignature(parsedItems)
        val safeIndex = adjustedIndex.coerceIn(0, parsedItems.lastIndex)
        val safePosition = if (currentItemRemoved) 0L else savedPosition

        return RestoredPlaybackState(
            items = parsedItems,
            currentIndex = safeIndex,
            positionMs = safePosition,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
        )
    }

    private fun serializeQueue(items: List<MediaItem>): String {
        val array = JSONArray()

        items.forEach { item ->
            val uri = item.localConfiguration?.uri?.toString()
                ?: item.requestMetadata.mediaUri?.toString()
                ?: return@forEach

            val metadata = item.mediaMetadata
            array.put(
                JSONObject().apply {
                    put("mediaId", item.mediaId)
                    put("uri", uri)
                    put("title", metadata.title?.toString() ?: "Unknown title")
                    put("artist", metadata.artist?.toString() ?: "Unknown artist")
                    put("album", metadata.albumTitle?.toString() ?: "Unknown album")
                    put("artworkUri", metadata.artworkUri?.toString() ?: "")
                },
            )
        }

        return array.toString()
    }
}
