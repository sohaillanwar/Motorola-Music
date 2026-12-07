package com.sohail.motorolamusic.ui.state

import android.net.Uri

data class PlayerUiState(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val currentTitle: String = "Nothing playing",
    val currentArtist: String = "Choose a song",
    val currentArtwork: Uri? = null,
    val hasCurrentTrack: Boolean = false,
    val miniProgress: Float = 0f,
    val sleepTimerRemainingMillis: Long = 0L,
    val sleepTimerAvailable: Boolean = false,
)
