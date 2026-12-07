package com.sohail.motorolamusic

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.LruCache
import android.util.Size
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.sohail.motorolamusic.audio.CrossfadeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.future
import java.io.ByteArrayOutputStream

@UnstableApi
class PlaybackService : MediaLibraryService() {

    companion object {
        private const val MEDIA_ID_ROOT = "root"
        private const val MEDIA_ID_TRACKS = "tracks"
        private const val MEDIA_ID_ALBUMS = "albums"
        private const val MEDIA_ID_ARTISTS = "artists"
        private const val MEDIA_ID_PLAYLISTS = "playlists"
        private const val MEDIA_ID_FAVORITES = "favorites"
        private const val PREFIX_ALBUM = "album:"
        private const val PREFIX_ARTIST = "artist:"
        private const val PREFIX_PLAYLIST = "playlist:"
        private const val MAX_CAR_ARTWORK_PX = 192
        private const val MAX_CAR_ARTWORK_BYTES = 32_768
        private const val MAX_BROWSE_ARTWORK_PAGE_ITEMS = 30
    }

    private lateinit var playerA: ExoPlayer
    private lateinit var playerB: ExoPlayer

    private lateinit var activePlayer: ExoPlayer
    private lateinit var standbyPlayer: ExoPlayer

    private var mediaLibrarySession: MediaLibrarySession? = null
    private var sleepTimerManager: SleepTimerManager? = null

    private lateinit var playbackStateStore: PlaybackStateStore
    private lateinit var musicRepository: MusicRepository
    private lateinit var playlistRepository: PlaylistRepository
    private lateinit var crossfadeController: CrossfadeController

    private val effectsManagers = mutableMapOf<ExoPlayer, AudioEffectsManager>()
    private val handler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val albumArtCache = LruCache<Long, ByteArray>(32)

    private var isRestoringState = false
    private var lastPositionSaveAt = 0L

    private val monitorRunnable = object : Runnable {
        override fun run() {
            if (!::activePlayer.isInitialized) return

            if (!crossfadeController.isFadeRunning) {
                crossfadeController.checkForCrossfade()
            }

            val now = SystemClock.elapsedRealtime()
            if (!isRestoringState &&
                activePlayer.isPlaying &&
                now - lastPositionSaveAt >= 2000L
            ) {
                saveCurrentPosition()
                lastPositionSaveAt = now
            }

            if (activePlayer.isPlaying || crossfadeController.isFadeRunning) {
                val nextDelay = if (
                    crossfadeController.isCrossfadeEnabled() || crossfadeController.isFadeRunning
                ) {
                    200L
                } else {
                    1000L
                }
                handler.postDelayed(this, nextDelay)
            }
        }
    }

    private val librarySessionCallback = object : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootExtras = Bundle(params?.extras ?: Bundle.EMPTY).apply {
                putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                )
                putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                )
            }
            val rootParams = LibraryParams.Builder()
                .setOffline(params?.isOffline ?: false)
                .setRecent(params?.isRecent ?: false)
                .setSuggested(params?.isSuggested ?: false)
                .setExtras(rootExtras)
                .build()

            val rootItem = MediaItem.Builder()
                .setMediaId(MEDIA_ID_ROOT)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("Motorola Music")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        .setExtras(rootExtras)
                        .build(),
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, rootParams))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            serviceScope.future(Dispatchers.IO) {
                val pagedItems: List<MediaItem> = when {
                    parentId == MEDIA_ID_ROOT -> {
                        paginateList(buildRootCategories(), page, pageSize)
                    }
                    parentId == MEDIA_ID_TRACKS -> {
                        toCarBrowseTrackItems(loadLibraryTracks(), page, pageSize)
                    }
                    parentId == MEDIA_ID_FAVORITES -> {
                        val favIds = musicRepository.getFavoriteTrackIds()
                        val favTracks = loadLibraryTracks().filter { it.id in favIds }
                        toCarBrowseTrackItems(favTracks, page, pageSize)
                    }
                    parentId == MEDIA_ID_ALBUMS -> {
                        val albumGroups = loadLibraryTracks()
                            .groupBy { it.albumId to it.album }
                            .toList()
                            .sortedBy { it.first.second.lowercase() }
                        val pagedGroups = paginateList(albumGroups, page, pageSize)
                        val attachArt = pagedGroups.size <= MAX_BROWSE_ARTWORK_PAGE_ITEMS
                        pagedGroups.map { (key, tracks) ->
                            val firstTrack = tracks.first()
                            val artBytes = if (attachArt) {
                                loadAlbumArtworkBytes(firstTrack)
                            } else {
                                null
                            }
                            buildBrowsableNode(
                                mediaId = "$PREFIX_ALBUM${key.first}",
                                title = key.second.ifBlank { "Unknown album" },
                                subtitle = "${firstTrack.artist} · ${tracks.size} songs",
                                mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                                artworkUri = firstTrack.albumArtUri,
                                artworkData = artBytes,
                            )
                        }
                    }
                    parentId.startsWith(PREFIX_ALBUM) -> {
                        val albumId = parentId.removePrefix(PREFIX_ALBUM).toLongOrNull()
                        val albumTracks = if (albumId == null) {
                            emptyList()
                        } else {
                            loadLibraryTracks().filter { it.albumId == albumId }
                        }
                        toCarBrowseTrackItems(albumTracks, page, pageSize)
                    }
                    parentId == MEDIA_ID_ARTISTS -> {
                        val artistGroups = loadLibraryTracks()
                            .groupBy { it.artist.trim().ifBlank { "Unknown artist" } }
                            .toList()
                            .sortedBy { it.first.lowercase() }
                        paginateList(artistGroups, page, pageSize).map { (artistName, tracks) ->
                            buildBrowsableNode(
                                mediaId = "$PREFIX_ARTIST${Uri.encode(artistName)}",
                                title = artistName,
                                subtitle = "${tracks.size} songs",
                                mediaType = MediaMetadata.MEDIA_TYPE_ARTIST,
                                artworkUri = tracks.firstOrNull()?.albumArtUri,
                            )
                        }
                    }
                    parentId.startsWith(PREFIX_ARTIST) -> {
                        val artistName = Uri.decode(parentId.removePrefix(PREFIX_ARTIST))
                        val artistTracks = loadLibraryTracks().filter {
                            it.artist.trim().ifBlank { "Unknown artist" } == artistName
                        }
                        toCarBrowseTrackItems(artistTracks, page, pageSize)
                    }
                    parentId == MEDIA_ID_PLAYLISTS -> {
                        paginateList(playlistRepository.getPlaylists(), page, pageSize).map { playlist ->
                            buildBrowsableNode(
                                mediaId = "$PREFIX_PLAYLIST${playlist.id}",
                                title = playlist.name,
                                subtitle = "${playlist.trackIds.size} songs",
                                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST,
                            )
                        }
                    }
                    parentId.startsWith(PREFIX_PLAYLIST) -> {
                        val playlistId = parentId.removePrefix(PREFIX_PLAYLIST)
                        val playlist = playlistRepository.getPlaylists()
                            .firstOrNull { it.id == playlistId }
                        val playlistTracks = if (playlist == null) {
                            emptyList()
                        } else {
                            val byId = loadLibraryTracks().associateBy { it.id }
                            playlist.trackIds.mapNotNull { byId[it] }
                        }
                        toCarBrowseTrackItems(playlistTracks, page, pageSize)
                    }
                    else -> emptyList()
                }

                LibraryResult.ofItemList(
                    ImmutableList.copyOf(pagedItems),
                    params,
                )
            }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            serviceScope.future(Dispatchers.IO) {
                val trackId = mediaId.toLongOrNull()
                val track = trackId?.let { musicRepository.getTrackById(it) }
                if (track != null) {
                    LibraryResult.ofItem(track.toCarMediaItem(includeArtworkBytes = true), null)
                } else {
                    LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
                }
            }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> =
            serviceScope.future(Dispatchers.IO) {
                val results = searchTracksForBrowse(query)
                session.notifySearchResultChanged(browser, query, results.size, params)
                LibraryResult.ofVoid(params)
            }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            serviceScope.future(Dispatchers.IO) {
                val items = toCarBrowseTrackItems(searchTracksForBrowse(query), page, pageSize)
                LibraryResult.ofItemList(
                    ImmutableList.copyOf(items),
                    params,
                )
            }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            serviceScope.future(Dispatchers.IO) {
                resolveMediaItems(mediaItems).toMutableList()
            }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> =
            serviceScope.future(Dispatchers.IO) {
                // Handle voice queries from Google Assistant / Android Auto ("Play ... on Motorola Music").
                if (mediaItems.size == 1 && mediaItems[0].requestMetadata.searchQuery != null) {
                    val query = mediaItems[0].requestMetadata.searchQuery?.trim().orEmpty()
                    val matchedTracks = if (query.isEmpty()) {
                        loadLibraryTracks()
                    } else {
                        searchTracksForBrowse(query)
                    }
                    val resolved = matchedTracks.mapIndexed { index, track ->
                        track.toCarMediaItem(includeArtworkBytes = index < MAX_BROWSE_ARTWORK_PAGE_ITEMS)
                    }
                    return@future MediaSession.MediaItemsWithStartPosition(
                        resolved,
                        if (resolved.isEmpty()) C.INDEX_UNSET else 0,
                        0L,
                    )
                }

                val resolved = resolveMediaItems(mediaItems)
                val safeStartIndex = if (resolved.isEmpty()) {
                    C.INDEX_UNSET
                } else {
                    startIndex.coerceIn(0, resolved.lastIndex)
                }
                val safeStartPos = if (startPositionMs == C.TIME_UNSET) 0L else startPositionMs.coerceAtLeast(0L)
                MediaSession.MediaItemsWithStartPosition(resolved, safeStartIndex, safeStartPos)
            }
    }

    private suspend fun resolveMediaItems(mediaItems: List<MediaItem>): List<MediaItem> {
        val attachArt = mediaItems.size <= MAX_BROWSE_ARTWORK_PAGE_ITEMS
        return mediaItems.mapIndexed { index, item ->
            val trackId = item.mediaId.toLongOrNull()
            val track = trackId?.let { musicRepository.getTrackById(it) }
            when {
                track != null -> track.toCarMediaItem(
                    includeArtworkBytes = attachArt || index == 0,
                )
                item.localConfiguration != null -> item
                else -> item
            }
        }
    }

    private fun toCarBrowseTrackItems(
        tracks: List<MusicTrack>,
        page: Int,
        pageSize: Int,
    ): List<MediaItem> {
        val paged = paginateList(tracks, page, pageSize)
        val attachArt = paged.size <= MAX_BROWSE_ARTWORK_PAGE_ITEMS
        return paged.map { it.toCarMediaItem(includeArtworkBytes = attachArt) }
    }

    private fun MusicTrack.toCarMediaItem(includeArtworkBytes: Boolean): MediaItem {
        val artBytes = if (includeArtworkBytes) loadAlbumArtworkBytes(this) else null
        return MediaItem.Builder()
            .setUri(contentUri)
            .setMediaId(id.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(albumArtUri)
                    .apply {
                        if (artBytes != null) {
                            setArtworkData(artBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                        }
                    }
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .build(),
            )
            .build()
    }

    private fun loadAlbumArtworkBytes(track: MusicTrack): ByteArray? {
        albumArtCache.get(track.albumId)?.let { return it }

        val bitmap = decodeCarThumbnail(track) ?: return null
        val bytes = compressThumbnail(bitmap) ?: return null
        if (bitmap.isRecycled.not()) {
            bitmap.recycle()
        }
        albumArtCache.put(track.albumId, bytes)
        return bytes
    }

    private fun decodeCarThumbnail(track: MusicTrack): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                return contentResolver.loadThumbnail(
                    track.contentUri,
                    Size(MAX_CAR_ARTWORK_PX, MAX_CAR_ARTWORK_PX),
                    null,
                )
            } catch (_: Exception) {
                // Fallback to albumArtUri or embedded picture below.
            }
            try {
                return contentResolver.loadThumbnail(
                    track.albumArtUri,
                    Size(MAX_CAR_ARTWORK_PX, MAX_CAR_ARTWORK_PX),
                    null,
                )
            } catch (_: Exception) {
                // Fallback below.
            }
        }

        try {
            contentResolver.openInputStream(track.albumArtUri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream)
                if (raw != null) return scaleBitmapIfNeeded(raw)
            }
        } catch (_: Exception) {
            // Fallback to embedded picture.
        }

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(applicationContext, track.contentUri)
            val embedded = retriever.embeddedPicture ?: return null
            val raw = BitmapFactory.decodeByteArray(embedded, 0, embedded.size) ?: return null
            scaleBitmapIfNeeded(raw)
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
                // Ignore release errors.
            }
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap): Bitmap {
        val maxDim = maxOf(bitmap.width, bitmap.height)
        if (maxDim <= MAX_CAR_ARTWORK_PX) return bitmap
        val ratio = MAX_CAR_ARTWORK_PX.toFloat() / maxDim.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) {
            bitmap.recycle()
        }
        return scaled
    }

    private fun compressThumbnail(bitmap: Bitmap): ByteArray? {
        val out = ByteArrayOutputStream()
        for (quality in intArrayOf(78, 60, 45)) {
            out.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val candidate = out.toByteArray()
            if (candidate.size <= MAX_CAR_ARTWORK_BYTES) {
                return candidate
            }
        }
        return null
    }

    private suspend fun loadLibraryTracks(): List<MusicTrack> {
        val cached = musicRepository.getCachedTracks()
        if (cached.isNotEmpty()) return cached
        return try {
            musicRepository.syncMediaStore()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    private suspend fun searchTracksForBrowse(query: String): List<MusicTrack> {
        val cached = musicRepository.searchCachedTracks(query)
        if (cached.isNotEmpty()) return cached
        return try {
            musicRepository.syncMediaStore().filter { track ->
                track.title.contains(query, ignoreCase = true) ||
                    track.artist.contains(query, ignoreCase = true) ||
                    track.album.contains(query, ignoreCase = true)
            }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    private fun buildRootCategories(): List<MediaItem> {
        val albumsExtras = Bundle().apply {
            putInt(
                MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
            )
            putInt(
                MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            )
        }
        return listOf(
            buildBrowsableNode(
                mediaId = MEDIA_ID_TRACKS,
                title = "All Songs",
                subtitle = "Your device music",
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
            ),
            buildBrowsableNode(
                mediaId = MEDIA_ID_ALBUMS,
                title = "Albums",
                subtitle = "Browse by album",
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                extras = albumsExtras,
            ),
            buildBrowsableNode(
                mediaId = MEDIA_ID_ARTISTS,
                title = "Artists",
                subtitle = "Browse by artist",
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS,
            ),
            buildBrowsableNode(
                mediaId = MEDIA_ID_PLAYLISTS,
                title = "Playlists",
                subtitle = "Your custom playlists",
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
            ),
            buildBrowsableNode(
                mediaId = MEDIA_ID_FAVORITES,
                title = "Favorites",
                subtitle = "Liked songs",
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
            ),
        )
    }

    private fun buildBrowsableNode(
        mediaId: String,
        title: String,
        subtitle: String,
        mediaType: Int,
        artworkUri: Uri? = null,
        artworkData: ByteArray? = null,
        extras: Bundle? = null,
    ): MediaItem {
        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .apply {
                        artworkUri?.let { setArtworkUri(it) }
                        artworkData?.let {
                            setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                        }
                        extras?.let { setExtras(it) }
                    }
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(mediaType)
                    .build(),
            )
            .build()
    }

    private fun <T> paginateList(
        items: List<T>,
        page: Int,
        pageSize: Int,
    ): List<T> {
        if (items.isEmpty() || page < 0 || pageSize <= 0) {
            return items
        }
        val fromIndex = (page * pageSize).coerceAtMost(items.size)
        val toIndex = (fromIndex + pageSize).coerceAtMost(items.size)
        return items.subList(fromIndex, toIndex)
    }

    private fun scheduleMonitor(delayMs: Long = 0L) {
        handler.removeCallbacks(monitorRunnable)
        if (delayMs <= 0L) {
            handler.post(monitorRunnable)
        } else {
            handler.postDelayed(monitorRunnable, delayMs)
        }
    }

    private fun releasePlayerEffects(player: ExoPlayer) {
        val removed = effectsManagers.remove(player)
        removed?.release()
        if (::activePlayer.isInitialized && player === activePlayer) {
            AudioEffectsManager.activate(null)
        }
    }

    private fun ensureActiveAudioEffects(
        player: ExoPlayer,
        audioSessionId: Int,
        forceRecreate: Boolean,
    ) {
        if (!::activePlayer.isInitialized || player !== activePlayer) {
            return
        }

        if (audioSessionId <= 0) {
            if (forceRecreate) {
                releasePlayerEffects(player)
            }
            return
        }

        val existing = effectsManagers[player]
        if (existing != null && !forceRecreate) {
            existing.ensureEffectsInitialized()
            AudioEffectsManager.activate(existing)
            return
        }

        existing?.release()
        effectsManagers.remove(player)

        try {
            val manager = AudioEffectsManager(applicationContext, audioSessionId)
            effectsManagers[player] = manager
            AudioEffectsManager.activate(manager)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun createPlayer(): ExoPlayer {
        return ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setHandleAudioBecomingNoisy(true)
            repeatMode = Player.REPEAT_MODE_OFF

            addListener(object : Player.Listener {

                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    if (::activePlayer.isInitialized && this@apply === activePlayer) {
                        ensureActiveAudioEffects(
                            player = this@apply,
                            audioSessionId = audioSessionId,
                            forceRecreate = true,
                        )
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY &&
                        ::activePlayer.isInitialized &&
                        this@apply === activePlayer
                    ) {
                        ensureActiveAudioEffects(
                            player = this@apply,
                            audioSessionId = this@apply.audioSessionId,
                            forceRecreate = false,
                        )
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (::activePlayer.isInitialized && this@apply === activePlayer) {
                        if (isPlaying) {
                            ensureActiveAudioEffects(
                                player = this@apply,
                                audioSessionId = this@apply.audioSessionId,
                                forceRecreate = false,
                            )
                        }

                        if (!isRestoringState) {
                            if (isPlaying) {
                                recordTrackPlayed(this@apply.currentMediaItem)
                            } else {
                                saveCurrentPosition()
                            }
                        }

                        if (isPlaying) {
                            scheduleMonitor()
                        }
                    }
                }

                override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                    if (::activePlayer.isInitialized && this@apply === activePlayer) {
                        if (crossfadeController.isFadeRunning &&
                            reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED
                        ) {
                            crossfadeController.cancelFade()
                        }
                        crossfadeController.syncStandbyQueue()

                        if (!isRestoringState &&
                            reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED
                        ) {
                            saveCurrentQueue()
                        }
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    if (::activePlayer.isInitialized && this@apply === activePlayer) {
                        if (crossfadeController.isFadeRunning) {
                            crossfadeController.cancelFade()
                        }
                        crossfadeController.syncStandbyQueue()

                        if (!isRestoringState) {
                            saveCurrentPosition()
                            if (this@apply.isPlaying || this@apply.playWhenReady) {
                                recordTrackPlayed(mediaItem)
                            }
                        }
                    }
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
                    if (::activePlayer.isInitialized && this@apply === activePlayer) {
                        standbyPlayer.repeatMode = repeatMode
                        if (!isRestoringState) {
                            saveCurrentModes()
                        }
                    }
                }

                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                    if (::activePlayer.isInitialized && this@apply === activePlayer) {
                        standbyPlayer.shuffleModeEnabled = shuffleModeEnabled
                        if (!isRestoringState) {
                            saveCurrentModes()
                        }
                    }
                }

                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int,
                ) {
                    if (::activePlayer.isInitialized &&
                        this@apply === activePlayer &&
                        reason != Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                    ) {
                        if (crossfadeController.isFadeRunning) {
                            crossfadeController.cancelFade()
                        }
                        if (!isRestoringState) {
                            saveCurrentPosition()
                        }
                    }
                }
            })
        }
    }

    override fun onCreate() {
        super.onCreate()

        playbackStateStore = PlaybackStateStore(applicationContext)
        musicRepository = MusicRepository(applicationContext)
        playlistRepository = PlaylistRepository(applicationContext)

        crossfadeController = CrossfadeController(
            crossfadeSettings = CrossfadeSettings(applicationContext),
            onSwapPlayers = { outgoingPlayer, incomingPlayer ->
                // Release outgoing effect handles before attaching to the incoming session
                // so we stay within the system audio effect memory budget.
                releasePlayerEffects(outgoingPlayer)

                mediaLibrarySession?.player = incomingPlayer
                activePlayer = incomingPlayer
                standbyPlayer = outgoingPlayer

                ensureActiveAudioEffects(
                    player = activePlayer,
                    audioSessionId = activePlayer.audioSessionId,
                    forceRecreate = false,
                )

                recordTrackPlayed(activePlayer.currentMediaItem)
                saveCurrentPosition()
            },
            handler = handler,
        )

        playerA = createPlayer()
        playerB = createPlayer()

        activePlayer = playerA
        standbyPlayer = playerB
        crossfadeController.attachPlayers(active = activePlayer, standby = standbyPlayer)

        ensureActiveAudioEffects(
            player = activePlayer,
            audioSessionId = activePlayer.audioSessionId,
            forceRecreate = false,
        )

        sleepTimerManager = SleepTimerManager(playerA) { listOf(playerB) }

        mediaLibrarySession = MediaLibrarySession.Builder(
            this,
            activePlayer,
            librarySessionCallback,
        ).build()

        AudioEffectsManager.activate(effectsManagers[activePlayer])

        restorePlaybackState()
        if (activePlayer.isPlaying) {
            scheduleMonitor()
        }
    }

    override fun onGetSession(
        controllerInfo: MediaSession.ControllerInfo,
    ): MediaLibrarySession? {
        return mediaLibrarySession
    }

    private fun restorePlaybackState() {
        isRestoringState = true
        try {
            val restored = playbackStateStore.loadState(
                hiddenTrackIds = musicRepository.getHiddenTrackIds(),
            )

            activePlayer.repeatMode = restored.repeatMode
            standbyPlayer.repeatMode = restored.repeatMode
            activePlayer.shuffleModeEnabled = restored.shuffleEnabled
            standbyPlayer.shuffleModeEnabled = restored.shuffleEnabled

            if (restored.items.isNotEmpty() &&
                restored.currentIndex in restored.items.indices
            ) {
                activePlayer.setMediaItems(
                    restored.items,
                    restored.currentIndex,
                    restored.positionMs,
                )
                activePlayer.prepare()
                crossfadeController.syncStandbyQueue()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            isRestoringState = false
        }
    }

    private fun currentQueueItems(): List<MediaItem> {
        return (0 until activePlayer.mediaItemCount).map {
            activePlayer.getMediaItemAt(it)
        }
    }

    private fun saveCurrentQueue() {
        if (!::activePlayer.isInitialized) return
        playbackStateStore.saveQueue(
            items = currentQueueItems(),
            currentIndex = activePlayer.currentMediaItemIndex,
            positionMs = activePlayer.currentPosition,
        )
    }

    private fun saveCurrentPosition() {
        if (!::activePlayer.isInitialized) return
        playbackStateStore.savePosition(
            currentIndex = activePlayer.currentMediaItemIndex,
            positionMs = activePlayer.currentPosition,
        )
        lastPositionSaveAt = SystemClock.elapsedRealtime()
    }

    private fun saveCurrentModes() {
        if (!::activePlayer.isInitialized) return
        playbackStateStore.saveModes(
            shuffleEnabled = activePlayer.shuffleModeEnabled,
            repeatMode = activePlayer.repeatMode,
        )
    }

    private fun saveFullPlaybackState() {
        if (!::activePlayer.isInitialized) return
        playbackStateStore.saveFullState(
            items = currentQueueItems(),
            currentIndex = activePlayer.currentMediaItemIndex,
            positionMs = activePlayer.currentPosition,
            shuffleEnabled = activePlayer.shuffleModeEnabled,
            repeatMode = activePlayer.repeatMode,
        )
    }

    private fun recordTrackPlayed(mediaItem: MediaItem?) {
        val trackId = mediaItem?.mediaId?.toLongOrNull() ?: return
        musicRepository.recordTrackPlayed(trackId)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        saveFullPlaybackState()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        saveFullPlaybackState()

        handler.removeCallbacks(monitorRunnable)
        crossfadeController.release()

        sleepTimerManager?.release()
        sleepTimerManager = null

        effectsManagers.values.forEach { it.release() }
        effectsManagers.clear()
        AudioEffectsManager.activate(null)

        mediaLibrarySession?.release()
        mediaLibrarySession = null

        albumArtCache.evictAll()

        playerA.release()
        playerB.release()

        serviceScope.cancel()
        super.onDestroy()
    }
}
