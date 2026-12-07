package com.sohail.motorolamusic

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

@UnstableApi
class PlaybackService : MediaSessionService() {

    private lateinit var playerA: ExoPlayer
    private lateinit var playerB: ExoPlayer

    private lateinit var activePlayer: ExoPlayer
    private lateinit var standbyPlayer: ExoPlayer

    private var mediaSession: MediaSession? = null
    private var sleepTimerManager: SleepTimerManager? = null

    private lateinit var playbackStateStore: PlaybackStateStore
    private lateinit var musicRepository: MusicRepository

    private val effectsManagers =
        mutableMapOf<ExoPlayer, AudioEffectsManager>()

    private val handler = Handler(Looper.getMainLooper())

    private val crossfadePreferences by lazy {
        getSharedPreferences("motorola_crossfade", MODE_PRIVATE)
    }

    private var isRestoringState = false
    private var lastPositionSaveAt = 0L

    private var fadeRunning = false
    private var fadeStartedAt = 0L
    private var fadeDurationMs = 0L

    private val fadeRunnable = object : Runnable {
        override fun run() {
            if (!fadeRunning) return

            if (!isCrossfadeEnabled()) {
                cancelFade()
                return
            }

            val elapsed = SystemClock.elapsedRealtime() - fadeStartedAt

            val progress = (
                elapsed.toFloat() / fadeDurationMs.toFloat()
            ).coerceIn(0f, 1f)

            activePlayer.volume = 1f - progress
            standbyPlayer.volume = progress

            if (progress >= 1f) {
                finishFade()
            } else {
                handler.postDelayed(this, 50L)
            }
        }
    }

    private val monitorRunnable = object : Runnable {
        override fun run() {
            if (!::activePlayer.isInitialized) return

            if (!fadeRunning) {
                checkForCrossfade()
            }

            val now = SystemClock.elapsedRealtime()
            if (!isRestoringState &&
                activePlayer.isPlaying &&
                now - lastPositionSaveAt >= 2000L
            ) {
                saveCurrentPosition()
                lastPositionSaveAt = now
            }

            if (activePlayer.isPlaying || fadeRunning) {
                val nextDelay = if (isCrossfadeEnabled() || fadeRunning) 200L else 1000L
                handler.postDelayed(this, nextDelay)
            }
        }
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
            val manager = AudioEffectsManager(
                applicationContext,
                audioSessionId,
            )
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

                override fun onAudioSessionIdChanged(
                    audioSessionId: Int,
                ) {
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
                    if (::activePlayer.isInitialized &&
                        this@apply === activePlayer
                    ) {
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

                override fun onTimelineChanged(
                    timeline: Timeline,
                    reason: Int,
                ) {
                    if (::activePlayer.isInitialized &&
                        this@apply === activePlayer
                    ) {
                        if (fadeRunning &&
                            reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED
                        ) {
                            cancelFade()
                        }
                        syncStandbyQueue()

                        if (!isRestoringState &&
                            reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED
                        ) {
                            saveCurrentQueue()
                        }
                    }
                }

                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    if (::activePlayer.isInitialized &&
                        this@apply === activePlayer
                    ) {
                        if (fadeRunning) {
                            cancelFade()
                        }
                        syncStandbyQueue()

                        if (!isRestoringState) {
                            saveCurrentPosition()
                            if (this@apply.isPlaying || this@apply.playWhenReady) {
                                recordTrackPlayed(mediaItem)
                            }
                        }
                    }
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
                    if (::activePlayer.isInitialized &&
                        this@apply === activePlayer
                    ) {
                        standbyPlayer.repeatMode = repeatMode
                        if (!isRestoringState) {
                            saveCurrentModes()
                        }
                    }
                }

                override fun onShuffleModeEnabledChanged(
                    shuffleModeEnabled: Boolean,
                ) {
                    if (::activePlayer.isInitialized &&
                        this@apply === activePlayer
                    ) {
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
                        if (fadeRunning) cancelFade()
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

        playerA = createPlayer()
        playerB = createPlayer()

        activePlayer = playerA
        standbyPlayer = playerB

        playerA.volume = 1f
        playerB.volume = 1f

        ensureActiveAudioEffects(
            player = activePlayer,
            audioSessionId = activePlayer.audioSessionId,
            forceRecreate = false,
        )

        sleepTimerManager = SleepTimerManager(playerA) {
            listOf(playerB)
        }

        mediaSession = MediaSession.Builder(
            this,
            activePlayer,
        ).build()

        AudioEffectsManager.activate(effectsManagers[activePlayer])

        restorePlaybackState()
        if (activePlayer.isPlaying) {
            scheduleMonitor()
        }
    }

    override fun onGetSession(
        controllerInfo: MediaSession.ControllerInfo,
    ): MediaSession? {
        return mediaSession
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
                syncStandbyQueue()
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

    private fun isCrossfadeEnabled(): Boolean {
        return crossfadePreferences.getBoolean("enabled", false)
    }

    private fun getCrossfadeDuration(): Long {
        return crossfadePreferences
            .getInt("duration_seconds", 5)
            .coerceIn(2, 12) * 1000L
    }

    private fun checkForCrossfade() {
        if (!isCrossfadeEnabled()) {
            if (standbyPlayer.mediaItemCount > 0) {
                standbyPlayer.pause()
                standbyPlayer.clearMediaItems()
            }
            return
        }
        if (!activePlayer.isPlaying) return
        if (activePlayer.playbackState != Player.STATE_READY) return
        if (activePlayer.mediaItemCount < 2) return

        if (standbyPlayer.mediaItemCount != activePlayer.mediaItemCount) {
            syncStandbyQueue()
        }

        val currentIndex = activePlayer.currentMediaItemIndex
        val nextIndex = activePlayer.nextMediaItemIndex

        if (currentIndex == C.INDEX_UNSET ||
            nextIndex == C.INDEX_UNSET ||
            nextIndex == currentIndex
        ) {
            return
        }

        val duration = activePlayer.duration
        if (duration == C.TIME_UNSET || duration <= 0L) return

        val crossfadeMs = getCrossfadeDuration()
        val remaining = duration - activePlayer.currentPosition

        if (remaining in 1L..crossfadeMs) {
            startFade(nextIndex, crossfadeMs)
        }
    }

    private fun startFade(
        nextIndex: Int,
        durationMs: Long,
    ) {
        if (fadeRunning) return
        if (nextIndex !in 0 until activePlayer.mediaItemCount) return

        try {
            // Keep the standby player on the next queue item.
            standbyPlayer.pause()
            standbyPlayer.volume = 0f
            standbyPlayer.seekTo(nextIndex, 0L)
            standbyPlayer.prepare()

            fadeDurationMs = durationMs
            fadeStartedAt = SystemClock.elapsedRealtime()

            fadeRunning = true

            standbyPlayer.play()

            handler.post(fadeRunnable)

        } catch (e: Exception) {
            e.printStackTrace()
            cancelFade()
        }
    }

    private fun finishFade() {
        if (!fadeRunning) return

        handler.removeCallbacks(fadeRunnable)
        fadeRunning = false

        val outgoingPlayer = activePlayer
        val incomingPlayer = standbyPlayer

        try {
            incomingPlayer.volume = 1f
            outgoingPlayer.volume = 1f
            outgoingPlayer.pause()

            // Release outgoing effect handles before attaching to the incoming session
            // so we stay within the system audio effect memory budget.
            releasePlayerEffects(outgoingPlayer)

            // The MediaSession now forwards commands to the new player.
            mediaSession?.player = incomingPlayer

            activePlayer = incomingPlayer
            standbyPlayer = outgoingPlayer

            ensureActiveAudioEffects(
                player = activePlayer,
                audioSessionId = activePlayer.audioSessionId,
                forceRecreate = false,
            )

            recordTrackPlayed(activePlayer.currentMediaItem)
            saveCurrentPosition()

            syncStandbyQueue()

        } catch (e: Exception) {
            e.printStackTrace()

            outgoingPlayer.volume = 1f
            incomingPlayer.volume = 0f
            incomingPlayer.pause()
        }
    }

    private fun cancelFade() {
        handler.removeCallbacks(fadeRunnable)

        fadeRunning = false

        try {
            activePlayer.volume = 1f
            standbyPlayer.volume = 0f
            standbyPlayer.pause()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun syncStandbyQueue() {
        if (fadeRunning) return

        try {
            if (!isCrossfadeEnabled()) {
                if (standbyPlayer.mediaItemCount > 0) {
                    standbyPlayer.pause()
                    standbyPlayer.clearMediaItems()
                }
                return
            }

            val items = currentQueueItems()

            if (items.isEmpty()) {
                standbyPlayer.clearMediaItems()
                return
            }

            val nextIndex = activePlayer.nextMediaItemIndex
            val targetIndex = if (
                nextIndex != C.INDEX_UNSET &&
                nextIndex in items.indices
            ) {
                nextIndex
            } else {
                activePlayer.currentMediaItemIndex.coerceIn(
                    0,
                    items.lastIndex,
                )
            }

            standbyPlayer.pause()
            standbyPlayer.volume = 0f

            standbyPlayer.setMediaItems(
                items,
                targetIndex,
                0L,
            )

            standbyPlayer.repeatMode = activePlayer.repeatMode
            standbyPlayer.shuffleModeEnabled =
                activePlayer.shuffleModeEnabled

            standbyPlayer.prepare()

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        saveFullPlaybackState()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        saveFullPlaybackState()

        handler.removeCallbacks(monitorRunnable)
        handler.removeCallbacks(fadeRunnable)

        fadeRunning = false

        sleepTimerManager?.release()
        sleepTimerManager = null

        effectsManagers.values.forEach {
            it.release()
        }
        effectsManagers.clear()
        AudioEffectsManager.activate(null)

        mediaSession?.release()
        mediaSession = null

        playerA.release()
        playerB.release()

        super.onDestroy()
    }
}
