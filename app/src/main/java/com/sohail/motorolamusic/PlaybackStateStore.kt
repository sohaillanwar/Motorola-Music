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

data class QueueItemSnapshot(
    val mediaId: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUri: String,
)

data class RestoredSnapshotResult(
    val items: List<QueueItemSnapshot>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
)

class PlaybackStateStore(context: Context) {

    companion object {
        private val ioExecutor = Executors.newSingleThreadExecutor()

        fun computeSignatureFromSnapshots(items: List<QueueItemSnapshot>): String {
            if (items.isEmpty()) return ""
            return buildString(items.size * 12) {
                items.forEach { item ->
                    append(item.mediaId)
                    append('|')
                    append(item.uri)
                    append(';')
                }
            }
        }

        fun serializeSnapshots(items: List<QueueItemSnapshot>): String {
            val array = JSONArray()
            items.forEach { item ->
                if (item.uri.isBlank()) return@forEach
                array.put(
                    JSONObject().apply {
                        put("mediaId", item.mediaId)
                        put("uri", item.uri)
                        put("title", item.title)
                        put("artist", item.artist)
                        put("album", item.album)
                        put("artworkUri", item.artworkUri)
                    },
                )
            }
            return array.toString()
        }

        fun restoreSnapshots(
            queueJson: String,
            savedIndex: Int,
            savedPositionMs: Long,
            shuffleEnabled: Boolean,
            savedRepeatMode: Int,
            hiddenTrackIds: Set<String>,
        ): RestoredSnapshotResult {
            val repeatMode = when (savedRepeatMode) {
                Player.REPEAT_MODE_OFF,
                Player.REPEAT_MODE_ONE,
                Player.REPEAT_MODE_ALL -> savedRepeatMode
                else -> Player.REPEAT_MODE_OFF
            }

            val parsedItems = mutableListOf<QueueItemSnapshot>()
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

                    parsedItems.add(
                        QueueItemSnapshot(
                            mediaId = mediaId,
                            uri = uriString,
                            title = obj.optString("title", "Unknown title"),
                            artist = obj.optString("artist", "Unknown artist"),
                            album = obj.optString("album", "Unknown album"),
                            artworkUri = obj.optString("artworkUri", ""),
                        ),
                    )
                }
            } catch (_: Exception) {
                // Malformed JSON falls back to empty state.
            }

            if (parsedItems.isEmpty()) {
                return RestoredSnapshotResult(
                    items = emptyList(),
                    currentIndex = C.INDEX_UNSET,
                    positionMs = 0L,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                )
            }

            val safeIndex = adjustedIndex.coerceIn(0, parsedItems.lastIndex)
            val safePosition = if (currentItemRemoved) 0L else savedPositionMs.coerceAtLeast(0L)

            return RestoredSnapshotResult(
                items = parsedItems,
                currentIndex = safeIndex,
                positionMs = safePosition,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
            )
        }
    }

    private val preferences = context.applicationContext.getSharedPreferences(
        "motorola_playback_state",
        Context.MODE_PRIVATE,
    )

    @Volatile
    private var lastQueueSignature: String? = null

    private fun toSnapshots(items: List<MediaItem>): List<QueueItemSnapshot> {
        return items.mapNotNull { item ->
            val uri = item.localConfiguration?.uri?.toString()
                ?: item.requestMetadata.mediaUri?.toString()
                ?: return@mapNotNull null

            val metadata = item.mediaMetadata
            QueueItemSnapshot(
                mediaId = item.mediaId,
                uri = uri,
                title = metadata.title?.toString() ?: "Unknown title",
                artist = metadata.artist?.toString() ?: "Unknown artist",
                album = metadata.albumTitle?.toString() ?: "Unknown album",
                artworkUri = metadata.artworkUri?.toString() ?: "",
            )
        }
    }

    fun saveFullState(
        items: List<MediaItem>,
        currentIndex: Int,
        positionMs: Long,
        shuffleEnabled: Boolean,
        repeatMode: Int,
    ) {
        val snapshots = toSnapshots(items)
        val signature = computeSignatureFromSnapshots(snapshots)
        val queueChanged = signature != lastQueueSignature
        val queueJson = if (queueChanged) serializeSnapshots(snapshots) else null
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
        val snapshots = toSnapshots(items)
        val signature = computeSignatureFromSnapshots(snapshots)
        if (signature == lastQueueSignature) {
            savePosition(currentIndex, positionMs)
            return
        }
        lastQueueSignature = signature

        val safePosition = positionMs.coerceAtLeast(0L)
        ioExecutor.execute {
            val serialized = serializeSnapshots(snapshots)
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
        val savedRepeat = preferences.getInt("repeat_mode", Player.REPEAT_MODE_OFF)
        val savedIndex = preferences.getInt("current_index", 0)
        val savedPosition = preferences.getLong("position_ms", 0L).coerceAtLeast(0L)
        val queueJson = preferences.getString("queue_json", "[]") ?: "[]"

        val restored = restoreSnapshots(
            queueJson = queueJson,
            savedIndex = savedIndex,
            savedPositionMs = savedPosition,
            shuffleEnabled = shuffleEnabled,
            savedRepeatMode = savedRepeat,
            hiddenTrackIds = hiddenTrackIds,
        )

        lastQueueSignature = computeSignatureFromSnapshots(restored.items)

        val mediaItems = restored.items.map { snapshot ->
            val metadata = MediaMetadata.Builder()
                .setTitle(snapshot.title)
                .setArtist(snapshot.artist)
                .setAlbumTitle(snapshot.album)
                .apply {
                    snapshot.artworkUri.takeIf { it.isNotBlank() }?.let {
                        setArtworkUri(it.toUri())
                    }
                }
                .build()

            MediaItem.Builder()
                .setUri(snapshot.uri.toUri())
                .setMediaId(snapshot.mediaId)
                .setMediaMetadata(metadata)
                .build()
        }

        return RestoredPlaybackState(
            items = mediaItems,
            currentIndex = restored.currentIndex,
            positionMs = restored.positionMs,
            shuffleEnabled = restored.shuffleEnabled,
            repeatMode = restored.repeatMode,
        )
    }
}
