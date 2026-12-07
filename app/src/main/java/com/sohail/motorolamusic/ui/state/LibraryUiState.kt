package com.sohail.motorolamusic.ui.state

import com.sohail.motorolamusic.MusicTrack
import com.sohail.motorolamusic.TrackSortOption
import com.sohail.motorolamusic.ui.theme.AppAccentTheme
import com.sohail.motorolamusic.ui.theme.AppThemeMode

data class LibraryUiState(
    val tracks: List<MusicTrack> = emptyList(),
    val filteredTracks: List<MusicTrack> = emptyList(),
    val searchQuery: String = "",
    val sortOption: TrackSortOption = TrackSortOption.NAME_ASC,
    val loading: Boolean = false,
    val permissionGranted: Boolean = false,
    val favoriteTrackIds: Set<Long> = emptySet(),
    val hiddenTrackCount: Int = 0,
    val minDurationMs: Long = 0L,
    val recentlyPlayedMap: Map<Long, Long> = emptyMap(),
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val accentTheme: AppAccentTheme = AppAccentTheme.VIOLET,
    val showAmbientGlow: Boolean = true,
    val keepScreenOn: Boolean = false,
    val defaultPlaybackSpeed: Float = 1.0f,
    val crossfadeEnabled: Boolean = false,
    val crossfadeDuration: Int = 5,
)
