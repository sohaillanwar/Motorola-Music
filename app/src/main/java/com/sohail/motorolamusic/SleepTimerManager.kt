
package com.sohail.motorolamusic

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.exoplayer.ExoPlayer

class SleepTimerManager(
    private val player: ExoPlayer,
    private val additionalPlayers: () -> List<ExoPlayer> = { emptyList() }
) {

    companion object {
        @Volatile
        var current: SleepTimerManager? = null
            private set
    }

    private val handler = Handler(Looper.getMainLooper())

    private var endTime = 0L
    private var running = false
    private var onTick: ((Long) -> Unit)? = null

    private val timerRunnable = object : Runnable {
        override fun run() {
            if (!running) return

            val remaining = endTime - SystemClock.elapsedRealtime()

            if (remaining <= 0L) {
                running = false
                endTime = 0L

                pauseAllPlayers()
                onTick?.invoke(0L)
                onTick = null
            } else {
                onTick?.invoke(remaining)
                handler.postDelayed(this, 1000L)
            }
        }
    }

    val isRunning: Boolean
        get() = running

    fun remainingTimeMillis(): Long {
        return if (running) {
            (endTime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else {
            0L
        }
    }

    fun startTimer(
        durationMillis: Long,
        callback: ((Long) -> Unit)? = null
    ) {
        cancelTimer()

        if (durationMillis <= 0L) return

        onTick = callback
        endTime = SystemClock.elapsedRealtime() + durationMillis
        running = true

        handler.post(timerRunnable)
    }

    fun cancelTimer() {
        handler.removeCallbacks(timerRunnable)
        running = false
        endTime = 0L
        onTick?.invoke(0L)
        onTick = null
    }

    private fun pauseAllPlayers() {
        try {
            player.pause()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        additionalPlayers().forEach { secondary ->
            try {
                secondary.pause()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun release() {
        cancelTimer()

        if (current === this) {
            current = null
        }
    }

    init {
        current = this
    }
}
