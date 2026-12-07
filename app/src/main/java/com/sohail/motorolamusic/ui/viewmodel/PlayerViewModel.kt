package com.sohail.motorolamusic.ui.viewmodel

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.sohail.motorolamusic.MusicTrack
import com.sohail.motorolamusic.PlaybackService
import com.sohail.motorolamusic.SleepTimerManager
import com.sohail.motorolamusic.toMediaItem
import com.sohail.motorolamusic.ui.state.PlayerUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(UnstableApi::class)
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var playerListener: Player.Listener? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var preferredPlaybackSpeed: Float = 1.0f

    init {
        val context = getApplication<Application>()
        val token = SessionToken(
            context,
            ComponentName(context, PlaybackService::class.java),
        )
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val mediaController = future.get()
                    attachController(mediaController)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private fun attachController(mediaController: MediaController) {
        _controller.value = mediaController
        mediaController.setPlaybackSpeed(preferredPlaybackSpeed)

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) {
                    startProgressPolling(mediaController)
                } else {
                    progressJob?.cancel()
                    updateProgressOnce(mediaController)
                }
                refreshSleepTimer()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncMetadata(mediaController, mediaItem)
                updateProgressOnce(mediaController)
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                syncMetadata(mediaController, mediaController.currentMediaItem)
                updateProgressOnce(mediaController)
            }
        }

        playerListener = listener
        mediaController.addListener(listener)

        _uiState.update {
            it.copy(
                isConnected = true,
                isPlaying = mediaController.isPlaying,
                sleepTimerAvailable = SleepTimerManager.current != null,
                sleepTimerRemainingMillis = SleepTimerManager.current?.remainingTimeMillis() ?: 0L,
            )
        }
        syncMetadata(mediaController, mediaController.currentMediaItem)
        updateProgressOnce(mediaController)
        if (mediaController.isPlaying) {
            startProgressPolling(mediaController)
        }
        refreshSleepTimer()
    }

    private fun syncMetadata(mediaController: MediaController, mediaItem: MediaItem?) {
        val item = mediaItem ?: mediaController.currentMediaItem
        if (item != null) {
            _uiState.update {
                it.copy(
                    currentTitle = item.mediaMetadata.title?.toString() ?: "Nothing playing",
                    currentArtist = item.mediaMetadata.artist?.toString() ?: "Unknown artist",
                    currentArtwork = item.mediaMetadata.artworkUri,
                    hasCurrentTrack = true,
                    sleepTimerAvailable = SleepTimerManager.current != null,
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    currentTitle = "Nothing playing",
                    currentArtist = "Choose a song",
                    currentArtwork = null,
                    hasCurrentTrack = false,
                    miniProgress = 0f,
                    sleepTimerAvailable = SleepTimerManager.current != null,
                )
            }
        }
    }

    private fun updateProgressOnce(mediaController: MediaController) {
        val dur = mediaController.duration
        val pos = mediaController.currentPosition.coerceAtLeast(0L)
        val progress = if (dur != C.TIME_UNSET && dur > 0L) {
            (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        _uiState.update { it.copy(miniProgress = progress) }
    }

    private fun startProgressPolling(mediaController: MediaController) {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (mediaController.isPlaying) {
                updateProgressOnce(mediaController)
                delay(500L)
            }
        }
    }

    fun refreshSleepTimer() {
        val timer = SleepTimerManager.current
        _uiState.update {
            it.copy(
                sleepTimerAvailable = timer != null,
                sleepTimerRemainingMillis = timer?.remainingTimeMillis() ?: 0L,
            )
        }
        if (timer?.isRunning == true && sleepTimerJob?.isActive != true) {
            startSleepTimerPolling()
        }
    }

    private fun startSleepTimerPolling() {
        sleepTimerJob?.cancel()
        sleepTimerJob = viewModelScope.launch {
            while (SleepTimerManager.current?.isRunning == true) {
                _uiState.update {
                    it.copy(
                        sleepTimerAvailable = true,
                        sleepTimerRemainingMillis = SleepTimerManager.current?.remainingTimeMillis() ?: 0L,
                    )
                }
                delay(1000L)
            }
            _uiState.update {
                it.copy(
                    sleepTimerAvailable = SleepTimerManager.current != null,
                    sleepTimerRemainingMillis = 0L,
                )
            }
        }
    }

    fun startSleepTimer(minutes: Long) {
        val timer = SleepTimerManager.current ?: return
        val durationMs = minutes * 60_000L
        timer.startTimer(durationMs) { remaining ->
            _uiState.update {
                it.copy(
                    sleepTimerAvailable = true,
                    sleepTimerRemainingMillis = remaining,
                )
            }
        }
        _uiState.update {
            it.copy(
                sleepTimerAvailable = true,
                sleepTimerRemainingMillis = durationMs,
            )
        }
        startSleepTimerPolling()
    }

    fun cancelSleepTimer() {
        SleepTimerManager.current?.cancelTimer()
        sleepTimerJob?.cancel()
        _uiState.update {
            it.copy(
                sleepTimerAvailable = SleepTimerManager.current != null,
                sleepTimerRemainingMillis = 0L,
            )
        }
    }

    fun applyDefaultPlaybackSpeed(speed: Float) {
        preferredPlaybackSpeed = speed
        _controller.value?.setPlaybackSpeed(speed)
    }

    fun playTracks(tracks: List<MusicTrack>, startIndex: Int, shuffle: Boolean = false) {
        val player = _controller.value ?: return
        if (tracks.isEmpty()) return
        val items = (if (shuffle) tracks.shuffled() else tracks).map { it.toMediaItem() }
        player.setMediaItems(items, startIndex.coerceIn(0, items.lastIndex), 0L)
        player.prepare()
        player.play()
    }

    fun playNext(track: MusicTrack): Boolean {
        val player = _controller.value ?: return false
        val item = track.toMediaItem()
        if (player.mediaItemCount == 0) {
            player.setMediaItem(item)
            player.prepare()
            player.play()
        } else {
            val insertIdx = (player.currentMediaItemIndex + 1).coerceIn(0, player.mediaItemCount)
            player.addMediaItem(insertIdx, item)
        }
        return true
    }

    fun addToQueue(track: MusicTrack): Boolean {
        val player = _controller.value ?: return false
        val item = track.toMediaItem()
        if (player.mediaItemCount == 0) {
            player.setMediaItem(item)
            player.prepare()
            player.play()
        } else {
            player.addMediaItem(item)
        }
        return true
    }

    fun togglePlayPause() {
        val player = _controller.value ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            player.play()
        }
    }

    fun seekToPrevious() {
        _controller.value?.seekToPreviousMediaItem()
    }

    fun seekToNext() {
        _controller.value?.seekToNextMediaItem()
    }

    override fun onCleared() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        playerListener?.let { listener ->
            _controller.value?.removeListener(listener)
        }
        playerListener = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        _controller.value = null
        super.onCleared()
    }
}
