
package com.sohail.motorolamusic

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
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

    private val effectsManagers =
        mutableMapOf<ExoPlayer, AudioEffectsManager>()

    private val handler = Handler(Looper.getMainLooper())

    private val crossfadePreferences by lazy {
        getSharedPreferences("motorola_crossfade", Context.MODE_PRIVATE)
    }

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

            val elapsed = android.os.SystemClock.elapsedRealtime() -
                    fadeStartedAt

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
            if (!fadeRunning) {
                checkForCrossfade()
            }

            handler.postDelayed(this, 200L)
        }
    }

    private fun createPlayer(): ExoPlayer {
        return ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setHandleAudioBecomingNoisy(true)
            repeatMode = Player.REPEAT_MODE_OFF

            addListener(object : Player.Listener {

                override fun onAudioSessionIdChanged(
                    audioSessionId: Int
                ) {
                    effectsManagers[this@apply]?.release()
                    effectsManagers.remove(this@apply)

                    if (audioSessionId != 0) {
                        try {
                            val manager = AudioEffectsManager(
                                applicationContext,
                                audioSessionId
                            )

                            effectsManagers[this@apply] = manager

                            if (this@apply === activePlayer) {
                                AudioEffectsManager.activate(manager)
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }

                override fun onTimelineChanged(
                    timeline: Timeline,
                    reason: Int
                ) {
                    if (this@apply === activePlayer) {
                        if (fadeRunning) cancelFade()
                        syncStandbyQueue()
                    }
                }

                override fun onMediaItemTransition(
                    mediaItem: androidx.media3.common.MediaItem?,
                    reason: Int
                ) {
                    if (this@apply === activePlayer) {
                        if (fadeRunning) {
                            cancelFade()
                        }
                        syncStandbyQueue()
                    }
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
                    if (this@apply === activePlayer) {
                        standbyPlayer.repeatMode = repeatMode
                    }
                }

                override fun onShuffleModeEnabledChanged(
                    shuffleModeEnabled: Boolean
                ) {
                    if (this@apply === activePlayer) {
                        standbyPlayer.shuffleModeEnabled =
                            shuffleModeEnabled
                    }
                }

                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int
                ) {
                    if (this@apply === activePlayer &&
                        reason != Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                    ) {
                        if (fadeRunning) cancelFade()
                    }
                }
            })
        }
    }

    override fun onCreate() {
        super.onCreate()

        playerA = createPlayer()
        playerB = createPlayer()

        activePlayer = playerA
        standbyPlayer = playerB

        playerA.volume = 1f
        playerB.volume = 1f

        sleepTimerManager = SleepTimerManager(playerA) {
            listOf(playerB)
        }

        mediaSession = MediaSession.Builder(
            this,
            activePlayer
        ).build()

        AudioEffectsManager.activate(effectsManagers[playerA])

        handler.post(monitorRunnable)
    }

    override fun onGetSession(
        controllerInfo: MediaSession.ControllerInfo
    ): MediaSession? {
        return mediaSession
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
        if (!isCrossfadeEnabled()) return
        if (!activePlayer.isPlaying) return
        if (activePlayer.playbackState != Player.STATE_READY) return
        if (activePlayer.mediaItemCount < 2) return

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

        if (remaining <= crossfadeMs && remaining > 0L) {
            startFade(nextIndex, crossfadeMs)
        }
    }

    private fun startFade(
        nextIndex: Int,
        durationMs: Long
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
            fadeStartedAt =
                android.os.SystemClock.elapsedRealtime()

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

            // The MediaSession now forwards commands to the new player.
            mediaSession?.setPlayer(incomingPlayer)

            activePlayer = incomingPlayer
            standbyPlayer = outgoingPlayer

            AudioEffectsManager.activate(
                effectsManagers[activePlayer]
            )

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
            val items = (0 until activePlayer.mediaItemCount).map {
                activePlayer.getMediaItemAt(it)
            }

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
                    items.lastIndex
                )
            }

            standbyPlayer.pause()
            standbyPlayer.volume = 0f

            standbyPlayer.setMediaItems(
                items,
                targetIndex,
                0L
            )

            standbyPlayer.repeatMode = activePlayer.repeatMode
            standbyPlayer.shuffleModeEnabled =
                activePlayer.shuffleModeEnabled

            standbyPlayer.prepare()

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(monitorRunnable)
        handler.removeCallbacks(fadeRunnable)

        fadeRunning = false

        sleepTimerManager?.release()
        sleepTimerManager = null

        effectsManagers.values.forEach {
            it.release()
        }
        effectsManagers.clear()

        mediaSession?.release()
        mediaSession = null

        playerA.release()
        playerB.release()

        super.onDestroy()
    }
}
