package com.sohail.motorolamusic.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sohail.motorolamusic.CrossfadeSettings
import com.sohail.motorolamusic.MusicRepository
import com.sohail.motorolamusic.MusicTrack
import com.sohail.motorolamusic.PlaylistRepository
import com.sohail.motorolamusic.TrackSortOption
import com.sohail.motorolamusic.ui.state.LibraryUiState
import com.sohail.motorolamusic.ui.theme.AppAccentTheme
import com.sohail.motorolamusic.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = getApplication<Application>()

    val musicRepository = MusicRepository(appContext)
    val playlistRepository = PlaylistRepository(appContext)
    private val crossfadeSettings = CrossfadeSettings(appContext)

    private val settingsPreferences = appContext.getSharedPreferences(
        "motorola_music_settings",
        Context.MODE_PRIVATE,
    )

    private val libraryPreferences = appContext.getSharedPreferences(
        "motorola_music_library",
        Context.MODE_PRIVATE,
    )

    val audioPermissionName: String = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    private data class ControlState(
        val searchQuery: String,
        val sortOption: TrackSortOption,
        val loading: Boolean,
        val permissionGranted: Boolean,
        val favoriteTrackIds: Set<Long>,
        val hiddenTrackCount: Int,
        val minDurationMs: Long,
        val recentlyPlayedMap: Map<Long, Long>,
        val themeMode: AppThemeMode,
        val accentTheme: AppAccentTheme,
        val showAmbientGlow: Boolean,
        val keepScreenOn: Boolean,
        val defaultPlaybackSpeed: Float,
        val crossfadeEnabled: Boolean,
        val crossfadeDuration: Int,
    )

    private val initialPermissionGranted = ContextCompat.checkSelfPermission(
        appContext,
        audioPermissionName,
    ) == PackageManager.PERMISSION_GRANTED

    private val initialThemeMode = if (settingsPreferences.contains("theme_mode")) {
        AppThemeMode.fromKey(settingsPreferences.getString("theme_mode", null))
    } else if (settingsPreferences.getBoolean("dark_theme", true)) {
        AppThemeMode.DARK
    } else {
        AppThemeMode.LIGHT
    }

    private val controlState = MutableStateFlow(
        ControlState(
            searchQuery = "",
            sortOption = TrackSortOption.fromKey(
                settingsPreferences.getString(
                    "library_sort_option",
                    TrackSortOption.NAME_ASC.key,
                ),
            ),
            loading = false,
            permissionGranted = initialPermissionGranted,
            favoriteTrackIds = musicRepository.getFavoriteTrackIds(),
            hiddenTrackCount = musicRepository.getHiddenTrackCount(),
            minDurationMs = musicRepository.getMinDurationMs(),
            recentlyPlayedMap = musicRepository.getRecentlyPlayedTimestamps(),
            themeMode = initialThemeMode,
            accentTheme = AppAccentTheme.fromKey(
                settingsPreferences.getString("accent_theme", null),
            ),
            showAmbientGlow = settingsPreferences.getBoolean("show_ambient_glow", true),
            keepScreenOn = settingsPreferences.getBoolean("keep_screen_on", false),
            defaultPlaybackSpeed = settingsPreferences.getFloat("default_playback_speed", 1.0f),
            crossfadeEnabled = crossfadeSettings.enabled,
            crossfadeDuration = crossfadeSettings.durationSeconds,
        ),
    )

    private val libraryPrefsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                "recently_played_json" -> {
                    controlState.update {
                        it.copy(recentlyPlayedMap = musicRepository.getRecentlyPlayedTimestamps())
                    }
                }
                "favorite_track_ids" -> {
                    controlState.update {
                        it.copy(favoriteTrackIds = musicRepository.getFavoriteTrackIds())
                    }
                }
            }
        }

    val uiState: StateFlow<LibraryUiState> = combine(
        musicRepository.observeTracks(),
        controlState,
    ) { tracks, controls ->
        val sortedTracks = musicRepository.sortTracks(
            tracks = tracks,
            option = controls.sortOption,
            recentlyPlayed = controls.recentlyPlayedMap,
        )
        val query = controls.searchQuery
        val filtered = if (query.isBlank()) {
            sortedTracks
        } else {
            sortedTracks.filter { track ->
                track.title.contains(query, ignoreCase = true) ||
                    track.artist.contains(query, ignoreCase = true) ||
                    track.album.contains(query, ignoreCase = true)
            }
        }

        LibraryUiState(
            tracks = tracks,
            filteredTracks = filtered,
            searchQuery = controls.searchQuery,
            sortOption = controls.sortOption,
            loading = controls.loading,
            permissionGranted = controls.permissionGranted,
            favoriteTrackIds = controls.favoriteTrackIds,
            hiddenTrackCount = controls.hiddenTrackCount,
            minDurationMs = controls.minDurationMs,
            recentlyPlayedMap = controls.recentlyPlayedMap,
            themeMode = controls.themeMode,
            accentTheme = controls.accentTheme,
            showAmbientGlow = controls.showAmbientGlow,
            keepScreenOn = controls.keepScreenOn,
            defaultPlaybackSpeed = controls.defaultPlaybackSpeed,
            crossfadeEnabled = controls.crossfadeEnabled,
            crossfadeDuration = controls.crossfadeDuration,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState(
            permissionGranted = initialPermissionGranted,
            sortOption = controlState.value.sortOption,
            favoriteTrackIds = controlState.value.favoriteTrackIds,
            hiddenTrackCount = controlState.value.hiddenTrackCount,
            minDurationMs = controlState.value.minDurationMs,
            recentlyPlayedMap = controlState.value.recentlyPlayedMap,
            themeMode = controlState.value.themeMode,
            accentTheme = controlState.value.accentTheme,
            showAmbientGlow = controlState.value.showAmbientGlow,
            keepScreenOn = controlState.value.keepScreenOn,
            defaultPlaybackSpeed = controlState.value.defaultPlaybackSpeed,
            crossfadeEnabled = controlState.value.crossfadeEnabled,
            crossfadeDuration = controlState.value.crossfadeDuration,
        ),
    )

    init {
        libraryPreferences.registerOnSharedPreferenceChangeListener(libraryPrefsListener)
        if (initialPermissionGranted) {
            musicRepository.startObservingMediaStore()
            scanMusic()
        }
    }

    fun onPermissionResult(granted: Boolean) {
        controlState.update { it.copy(permissionGranted = granted) }
        if (granted) {
            musicRepository.startObservingMediaStore()
            scanMusic()
        }
    }

    fun scanMusic() {
        viewModelScope.launch {
            controlState.update { it.copy(loading = true) }
            try {
                musicRepository.syncMediaStore()
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                controlState.update { it.copy(loading = false) }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        controlState.update { it.copy(searchQuery = query) }
    }

    fun onSortOptionChange(option: TrackSortOption) {
        controlState.update { it.copy(sortOption = option) }
        settingsPreferences.edit {
            putString("library_sort_option", option.key)
        }
    }

    fun onThemeModeChange(mode: AppThemeMode) {
        controlState.update { it.copy(themeMode = mode) }
        settingsPreferences.edit {
            putString("theme_mode", mode.key)
            putBoolean("dark_theme", mode != AppThemeMode.LIGHT)
        }
    }

    fun onAccentThemeChange(accent: AppAccentTheme) {
        controlState.update { it.copy(accentTheme = accent) }
        settingsPreferences.edit {
            putString("accent_theme", accent.key)
        }
    }

    fun onShowAmbientGlowChange(enabled: Boolean) {
        controlState.update { it.copy(showAmbientGlow = enabled) }
        settingsPreferences.edit {
            putBoolean("show_ambient_glow", enabled)
        }
    }

    fun onCrossfadeEnabledChange(enabled: Boolean) {
        controlState.update { it.copy(crossfadeEnabled = enabled) }
        crossfadeSettings.enabled = enabled
    }

    fun onCrossfadeDurationChange(seconds: Int) {
        val clamped = seconds.coerceIn(2, 12)
        controlState.update { it.copy(crossfadeDuration = clamped) }
        crossfadeSettings.durationSeconds = clamped
    }

    fun onDefaultPlaybackSpeedChange(speed: Float) {
        controlState.update { it.copy(defaultPlaybackSpeed = speed) }
        settingsPreferences.edit {
            putFloat("default_playback_speed", speed)
        }
    }

    fun onKeepScreenOnChange(enabled: Boolean) {
        controlState.update { it.copy(keepScreenOn = enabled) }
        settingsPreferences.edit {
            putBoolean("keep_screen_on", enabled)
        }
    }

    fun onMinDurationChange(ms: Long) {
        musicRepository.setMinDurationMs(ms)
        controlState.update { it.copy(minDurationMs = musicRepository.getMinDurationMs()) }
        if (controlState.value.permissionGranted) {
            scanMusic()
        }
    }

    fun toggleFavorite(trackId: Long): Boolean {
        val nowFavorite = musicRepository.toggleFavorite(trackId)
        controlState.update { it.copy(favoriteTrackIds = musicRepository.getFavoriteTrackIds()) }
        return nowFavorite
    }

    fun removeFromLibrary(trackId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            musicRepository.removeFromLibrary(trackId)
            controlState.update {
                it.copy(hiddenTrackCount = musicRepository.getHiddenTrackCount())
            }
            onDone()
        }
    }

    fun restoreHiddenTracks(): Int {
        val restored = musicRepository.restoreHiddenTracks()
        controlState.update {
            it.copy(hiddenTrackCount = musicRepository.getHiddenTrackCount())
        }
        if (restored > 0 && controlState.value.permissionGranted) {
            scanMusic()
        }
        return restored
    }

    fun clearRecentlyPlayed() {
        musicRepository.clearRecentlyPlayed()
        controlState.update { it.copy(recentlyPlayedMap = emptyMap()) }
    }

    fun exportBackupJson(): String {
        return playlistRepository.exportLibraryJson(controlState.value.favoriteTrackIds)
    }

    fun importBackupJson(raw: String): Pair<Int, Int> {
        val imported = playlistRepository.importLibraryJson(raw) { ids ->
            musicRepository.addFavorites(ids)
        }
        controlState.update {
            it.copy(favoriteTrackIds = musicRepository.getFavoriteTrackIds())
        }
        return imported
    }

    fun getPlaylists() = playlistRepository.getPlaylists()

    fun addTrackToPlaylist(playlistId: String, trackId: Long) {
        playlistRepository.addTrack(playlistId, trackId)
    }

    fun createPlaylistWithTrack(name: String, track: MusicTrack) {
        playlistRepository.createPlaylistWithTracks(name, listOf(track.id))
    }

    override fun onCleared() {
        libraryPreferences.unregisterOnSharedPreferenceChangeListener(libraryPrefsListener)
        musicRepository.stopObservingMediaStore()
        super.onCleared()
    }
}
