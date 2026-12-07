package com.sohail.motorolamusic.audio

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.sohail.motorolamusic.CrossfadeSettings

class CrossfadeController(
    private val crossfadeSettings: CrossfadeSettings,
    private val onSwapPlayers: (outgoing: ExoPlayer, incoming: ExoPlayer) -> Unit,
    private val handler: Handler = Handler(Looper.getMainLooper()),
) {

    var activePlayer: ExoPlayer? = null
        private set

    var standbyPlayer: ExoPlayer? = null
        private set

    var isFadeRunning: Boolean = false
        private set

    private var fadeStartedAt = 0L
    private var fadeDurationMs = 0L

    private val fadeRunnable = object : Runnable {
        override fun run() {
            if (!isFadeRunning) return

            if (!isCrossfadeEnabled()) {
                cancelFade()
                return
            }

            val active = activePlayer
            val standby = standbyPlayer
            if (active == null || standby == null || fadeDurationMs <= 0L) {
                cancelFade()
                return
            }

            val elapsed = SystemClock.elapsedRealtime() - fadeStartedAt
            val progress = (elapsed.toFloat() / fadeDurationMs.toFloat()).coerceIn(0f, 1f)

            active.volume = 1f - progress
            standby.volume = progress

            if (progress >= 1f) {
                finishFade()
            } else {
                handler.postDelayed(this, 50L)
            }
        }
    }

    fun attachPlayers(active: ExoPlayer, standby: ExoPlayer) {
        activePlayer = active
        standbyPlayer = standby
        active.volume = 1f
        standby.volume = 1f
    }

    fun isCrossfadeEnabled(): Boolean = crossfadeSettings.enabled

    fun getCrossfadeDurationMs(): Long {
        return crossfadeSettings.durationSeconds.coerceIn(2, 12) * 1000L
    }

    fun checkForCrossfade() {
        val active = activePlayer ?: return
        val standby = standbyPlayer ?: return

        if (!isCrossfadeEnabled()) {
            if (standby.mediaItemCount > 0) {
                standby.pause()
                standby.clearMediaItems()
            }
            return
        }

        if (isFadeRunning) return
        if (!active.isPlaying) return
        if (active.playbackState != Player.STATE_READY) return
        if (active.mediaItemCount < 2) return

        if (standby.mediaItemCount != active.mediaItemCount) {
            syncStandbyQueue()
        }

        val currentIndex = active.currentMediaItemIndex
        val nextIndex = active.nextMediaItemIndex

        if (currentIndex == C.INDEX_UNSET ||
            nextIndex == C.INDEX_UNSET ||
            nextIndex == currentIndex
        ) {
            return
        }

        val duration = active.duration
        if (duration == C.TIME_UNSET || duration <= 0L) return

        val crossfadeMs = getCrossfadeDurationMs()
        val remaining = duration - active.currentPosition

        if (remaining in 1L..crossfadeMs) {
            startFade(nextIndex, crossfadeMs)
        }
    }

    fun startFade(nextIndex: Int, durationMs: Long) {
        val active = activePlayer ?: return
        val standby = standbyPlayer ?: return

        if (isFadeRunning) return
        if (nextIndex !in 0 until active.mediaItemCount) return

        try {
            standby.pause()
            standby.volume = 0f
            standby.seekTo(nextIndex, 0L)
            standby.prepare()

            fadeDurationMs = durationMs.coerceAtLeast(1L)
            fadeStartedAt = SystemClock.elapsedRealtime()
            isFadeRunning = true

            standby.play()
            handler.post(fadeRunnable)
        } catch (e: Exception) {
            e.printStackTrace()
            cancelFade()
        }
    }

    private fun finishFade() {
        if (!isFadeRunning) return

        handler.removeCallbacks(fadeRunnable)
        isFadeRunning = false

        val outgoingPlayer = activePlayer ?: return
        val incomingPlayer = standbyPlayer ?: return

        try {
            incomingPlayer.volume = 1f
            outgoingPlayer.volume = 1f
            outgoingPlayer.pause()

            activePlayer = incomingPlayer
            standbyPlayer = outgoingPlayer

            onSwapPlayers(outgoingPlayer, incomingPlayer)
            syncStandbyQueue()
        } catch (e: Exception) {
            e.printStackTrace()
            activePlayer = outgoingPlayer
            standbyPlayer = incomingPlayer
            outgoingPlayer.volume = 1f
            incomingPlayer.volume = 0f
            incomingPlayer.pause()
        }
    }

    fun cancelFade() {
        handler.removeCallbacks(fadeRunnable)
        isFadeRunning = false

        try {
            activePlayer?.volume = 1f
            standbyPlayer?.volume = 0f
            standbyPlayer?.pause()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun syncStandbyQueue() {
        if (isFadeRunning) return
        val active = activePlayer ?: return
        val standby = standbyPlayer ?: return

        try {
            if (!isCrossfadeEnabled()) {
                if (standby.mediaItemCount > 0) {
                    standby.pause()
                    standby.clearMediaItems()
                }
                return
            }

            val items: List<MediaItem> = (0 until active.mediaItemCount).map {
                active.getMediaItemAt(it)
            }

            if (items.isEmpty()) {
                standby.clearMediaItems()
                return
            }

            val nextIndex = active.nextMediaItemIndex
            val targetIndex = if (nextIndex != C.INDEX_UNSET && nextIndex in items.indices) {
                nextIndex
            } else {
                active.currentMediaItemIndex.coerceIn(0, items.lastIndex)
            }

            standby.pause()
            standby.volume = 0f
            standby.setMediaItems(items, targetIndex, 0L)
            standby.repeatMode = active.repeatMode
            standby.shuffleModeEnabled = active.shuffleModeEnabled
            standby.prepare()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun release() {
        handler.removeCallbacks(fadeRunnable)
        isFadeRunning = false
        activePlayer = null
        standbyPlayer = null
    }
}
