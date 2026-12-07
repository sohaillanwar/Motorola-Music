package com.sohail.motorolamusic

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.sohail.motorolamusic.data.local.MusicDatabase
import com.sohail.motorolamusic.data.local.TrackDao
import com.sohail.motorolamusic.data.local.toEntity
import com.sohail.motorolamusic.data.local.toMusicTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

enum class TrackSortOption(
    val key: String,
    val label: String,
    val shortLabel: String,
) {
    RECENTLY_PLAYED("recently_played", "Recently Played", "Recently Played"),
    RECENTLY_ADDED("recently_added", "Recently Added", "Recently Added"),
    NAME_ASC("name_asc", "Name A–Z", "Name A–Z"),
    NAME_DESC("name_desc", "Name Z–A", "Name Z–A"),
    DURATION_ASC("duration_asc", "Duration shortest first", "Shortest"),
    DURATION_DESC("duration_desc", "Duration longest first", "Longest");

    companion object {
        fun fromKey(key: String?): TrackSortOption {
            return entries.firstOrNull { it.key == key } ?: NAME_ASC
        }
    }
}

data class MusicTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val contentUri: Uri,
    val albumId: Long,
    val albumArtUri: Uri,
    val dateAdded: Long = 0L,
    val folderName: String = "Music",
    val folderPath: String = "",
)

fun MusicTrack.toMediaItem(): MediaItem {
    return MediaItem.Builder()
        .setUri(contentUri)
        .setMediaId(id.toString())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(albumArtUri)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .build(),
        )
        .build()
}

class MusicRepository(
    private val context: Context,
    private val trackDao: TrackDao = MusicDatabase.getInstance(context).trackDao(),
) {

    companion object {
        private val ioExecutor = Executors.newSingleThreadExecutor()
        private const val OBSERVER_DEBOUNCE_MS = 800L

        fun sortTracks(
            tracks: List<MusicTrack>,
            option: TrackSortOption,
            recentlyPlayed: Map<Long, Long> = emptyMap(),
        ): List<MusicTrack> {
            return when (option) {
                TrackSortOption.RECENTLY_PLAYED -> tracks.sortedWith(
                    compareByDescending<MusicTrack> { recentlyPlayed[it.id] ?: 0L }
                        .thenBy { it.title.lowercase() },
                )

                TrackSortOption.RECENTLY_ADDED -> tracks.sortedWith(
                    compareByDescending<MusicTrack> { it.dateAdded }
                        .thenByDescending { it.id }
                        .thenBy { it.title.lowercase() },
                )

                TrackSortOption.NAME_ASC -> tracks.sortedWith(
                    compareBy<MusicTrack> { it.title.lowercase() }
                        .thenBy { it.artist.lowercase() },
                )

                TrackSortOption.NAME_DESC -> tracks.sortedWith(
                    compareByDescending<MusicTrack> { it.title.lowercase() }
                        .thenByDescending { it.artist.lowercase() },
                )

                TrackSortOption.DURATION_ASC -> tracks.sortedWith(
                    compareBy<MusicTrack> { it.duration }
                        .thenBy { it.title.lowercase() },
                )

                TrackSortOption.DURATION_DESC -> tracks.sortedWith(
                    compareByDescending<MusicTrack> { it.duration }
                        .thenBy { it.title.lowercase() },
                )
            }
        }
    }

    private val appContext = context.applicationContext

    private val preferences = appContext.getSharedPreferences(
        "motorola_music_library",
        Context.MODE_PRIVATE,
    )

    private val observerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val observerRegistered = AtomicBoolean(false)
    private var debounceSyncJob: Job? = null
    private val filterVersion = MutableStateFlow(0)

    private val mediaStoreObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            onChange(selfChange, null)
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            debounceSyncJob?.cancel()
            debounceSyncJob = observerScope.launch {
                delay(OBSERVER_DEBOUNCE_MS)
                try {
                    syncMediaStore()
                } catch (_: SecurityException) {
                    // Permission may not be granted yet.
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    @Volatile
    private var recentlyPlayedCache: ConcurrentHashMap<Long, Long>? = null

    @Volatile
    private var favoriteIdsCache: MutableSet<Long>? = null

    fun startObservingMediaStore() {
        if (observerRegistered.compareAndSet(false, true)) {
            appContext.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaStoreObserver,
            )
        }
    }

    fun stopObservingMediaStore() {
        if (observerRegistered.compareAndSet(true, false)) {
            debounceSyncJob?.cancel()
            debounceSyncJob = null
            try {
                appContext.contentResolver.unregisterContentObserver(mediaStoreObserver)
            } catch (_: Exception) {
                // Ignore if already unregistered.
            }
        }
    }

    fun observeTracks(): Flow<List<MusicTrack>> {
        return combine(
            trackDao.observeAllTracks(),
            filterVersion,
        ) { entities, _ ->
            applyLibraryFilters(entities.map { it.toMusicTrack() })
        }.flowOn(Dispatchers.IO)
    }

    suspend fun getCachedTracks(): List<MusicTrack> = withContext(Dispatchers.IO) {
        applyLibraryFilters(trackDao.getAllTracksOnce().map { it.toMusicTrack() })
    }

    suspend fun getTrackById(id: Long): MusicTrack? = withContext(Dispatchers.IO) {
        val entity = trackDao.getTrackById(id) ?: return@withContext null
        val track = entity.toMusicTrack()
        if (track.id.toString() in getHiddenTrackIds()) null else track
    }

    suspend fun searchCachedTracks(query: String): List<MusicTrack> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val raw = if (trimmed.isEmpty()) {
            trackDao.getAllTracksOnce()
        } else {
            trackDao.searchTracks(trimmed)
        }
        applyLibraryFilters(raw.map { it.toMusicTrack() })
    }

    private fun applyLibraryFilters(tracks: List<MusicTrack>): List<MusicTrack> {
        val hiddenIds = getHiddenTrackIds()
        val minDurationMs = getMinDurationMs()
        if (hiddenIds.isEmpty() && minDurationMs <= 0L) return tracks
        return tracks.filter { track ->
            track.id.toString() !in hiddenIds &&
                (minDurationMs <= 0L || track.duration >= minDurationMs)
        }
    }

    fun getHiddenTrackIds(): Set<String> {
        return preferences.getStringSet("hidden_track_ids", emptySet())
            ?.toSet() ?: emptySet()
    }

    fun getHiddenTrackCount(): Int = getHiddenTrackIds().size

    fun restoreHiddenTracks(): Int {
        val count = getHiddenTrackCount()
        if (count > 0) {
            preferences.edit {
                remove("hidden_track_ids")
            }
            filterVersion.value += 1
        }
        return count
    }

    fun getMinDurationMs(): Long {
        return preferences.getLong("min_duration_ms", 0L).coerceAtLeast(0L)
    }

    fun setMinDurationMs(durationMs: Long) {
        preferences.edit {
            putLong("min_duration_ms", durationMs.coerceAtLeast(0L))
        }
        filterVersion.value += 1
    }

    private fun ensureFavoriteIdsCache(): MutableSet<Long> {
        favoriteIdsCache?.let { return it }
        val set = ConcurrentHashMap.newKeySet<Long>()
        preferences.getStringSet("favorite_track_ids", emptySet())
            ?.forEach { raw ->
                raw.toLongOrNull()?.let { set.add(it) }
            }
        favoriteIdsCache = set
        return set
    }

    fun getFavoriteTrackIds(): Set<Long> {
        return ensureFavoriteIdsCache().toSet()
    }

    fun isFavorite(trackId: Long): Boolean {
        return trackId in ensureFavoriteIdsCache()
    }

    fun toggleFavorite(trackId: Long): Boolean {
        if (trackId <= 0L) return false
        val cache = ensureFavoriteIdsCache()
        val nowFavorite = if (cache.contains(trackId)) {
            cache.remove(trackId)
            false
        } else {
            cache.add(trackId)
            true
        }
        val snapshot = cache.map { it.toString() }.toSet()
        preferences.edit {
            putStringSet("favorite_track_ids", snapshot)
        }
        return nowFavorite
    }

    fun addFavorites(trackIds: Collection<Long>): Int {
        if (trackIds.isEmpty()) return 0
        val cache = ensureFavoriteIdsCache()
        var added = 0
        trackIds.forEach { id ->
            if (id > 0L && cache.add(id)) {
                added++
            }
        }
        if (added > 0) {
            val snapshot = cache.map { it.toString() }.toSet()
            preferences.edit {
                putStringSet("favorite_track_ids", snapshot)
            }
        }
        return added
    }

    private fun ensureRecentlyPlayedCache(): ConcurrentHashMap<Long, Long> {
        recentlyPlayedCache?.let { return it }

        val map = ConcurrentHashMap<Long, Long>()
        val raw = preferences.getString("recently_played_json", "{}") ?: "{}"
        try {
            val json = JSONObject(raw)
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val id = key.toLongOrNull() ?: continue
                val timestamp = json.optLong(key, 0L)
                if (timestamp > 0L) {
                    map[id] = timestamp
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        recentlyPlayedCache = map
        return map
    }

    fun recordTrackPlayed(
        trackId: Long,
        timestampMillis: Long = System.currentTimeMillis(),
    ) {
        if (trackId <= 0L) return

        val cache = ensureRecentlyPlayedCache()
        cache[trackId] = timestampMillis
        val snapshot = cache.entries.toList()

        ioExecutor.execute {
            try {
                val json = JSONObject()
                snapshot
                    .asSequence()
                    .sortedByDescending { it.value }
                    .take(1000)
                    .forEach { (id, timestamp) ->
                        json.put(id.toString(), timestamp)
                    }

                preferences.edit {
                    putString("recently_played_json", json.toString())
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun getRecentlyPlayedTimestamps(): Map<Long, Long> {
        return ensureRecentlyPlayedCache().toMap()
    }

    fun clearRecentlyPlayed() {
        recentlyPlayedCache?.clear()
        ioExecutor.execute {
            preferences.edit {
                remove("recently_played_json")
            }
        }
    }

    fun sortTracks(
        tracks: List<MusicTrack>,
        option: TrackSortOption,
        recentlyPlayed: Map<Long, Long> = getRecentlyPlayedTimestamps(),
    ): List<MusicTrack> {
        return Companion.sortTracks(tracks, option, recentlyPlayed)
    }

    suspend fun syncMediaStore(): List<MusicTrack> =
        withContext(Dispatchers.IO) {
            val rawTracks = queryMediaStoreTracks()
            trackDao.replaceAll(rawTracks.map { it.toEntity() })
            applyLibraryFilters(rawTracks)
        }

    suspend fun loadTracks(): List<MusicTrack> = syncMediaStore()

    private fun queryMediaStoreTracks(): List<MusicTrack> {
        val tracks = mutableListOf<MusicTrack>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val folderColumnName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Audio.Media.DATA
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATE_ADDED,
            folderColumnName,
        )

        val selection =
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND " +
                "${MediaStore.Audio.Media.DURATION} > 0"

        val sortOrder =
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        appContext.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val dateAddedColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val folderColumn = cursor.getColumnIndex(folderColumnName)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val duration = cursor.getLong(durationColumn)
                val albumId = cursor.getLong(albumIdColumn)
                val dateAdded = if (dateAddedColumn >= 0) {
                    cursor.getLong(dateAddedColumn)
                } else {
                    0L
                }

                val rawFolder = if (folderColumn >= 0) {
                    cursor.getString(folderColumn).orEmpty()
                } else {
                    ""
                }
                val cleanFolderPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    rawFolder.trimEnd('/', '\\')
                } else {
                    File(rawFolder).parent.orEmpty()
                }
                val folderName = cleanFolderPath
                    .substringAfterLast('/')
                    .substringAfterLast('\\')
                    .ifBlank { "Internal storage" }

                val trackUri = ContentUris.withAppendedId(collection, id)
                val albumArtUri = "content://media/external/audio/albumart/$albumId".toUri()

                tracks.add(
                    MusicTrack(
                        id = id,
                        title = cursor.getString(titleColumn) ?: "Unknown title",
                        artist = cursor.getString(artistColumn) ?: "Unknown artist",
                        album = cursor.getString(albumColumn) ?: "Unknown album",
                        duration = duration,
                        contentUri = trackUri,
                        albumId = albumId,
                        albumArtUri = albumArtUri,
                        dateAdded = dateAdded,
                        folderName = folderName,
                        folderPath = cleanFolderPath,
                    ),
                )
            }
        }

        return tracks
    }

    suspend fun removeFromLibrary(trackId: Long) =
        withContext(Dispatchers.IO) {
            val hiddenIds = preferences.getStringSet(
                "hidden_track_ids",
                emptySet(),
            )?.toMutableSet() ?: mutableSetOf()

            hiddenIds.add(trackId.toString())

            preferences.edit {
                putStringSet("hidden_track_ids", hiddenIds)
            }
            filterVersion.value += 1
        }
}
