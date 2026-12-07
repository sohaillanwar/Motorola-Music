package com.sohail.motorolamusic.ui.navigation

import android.app.Activity
import android.app.RecoverableSecurityException
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import com.sohail.motorolamusic.EqualizerScreen
import com.sohail.motorolamusic.MusicTrack
import com.sohail.motorolamusic.NowPlayingScreen
import com.sohail.motorolamusic.PlaylistScreen
import com.sohail.motorolamusic.QueueScreen
import com.sohail.motorolamusic.SettingsScreen
import com.sohail.motorolamusic.TrackSortOption
import com.sohail.motorolamusic.VisualizerScreen
import com.sohail.motorolamusic.toMediaItem
import com.sohail.motorolamusic.ui.components.MiniPlayer
import com.sohail.motorolamusic.ui.state.LibraryUiState
import com.sohail.motorolamusic.ui.state.PlayerUiState
import com.sohail.motorolamusic.ui.theme.AmoledBackground
import com.sohail.motorolamusic.ui.theme.DarkDivider
import com.sohail.motorolamusic.ui.theme.DarkSurface
import com.sohail.motorolamusic.ui.theme.DarkSurfaceVariant
import com.sohail.motorolamusic.ui.theme.DarkTextSecondary
import com.sohail.motorolamusic.ui.theme.LightBackground
import com.sohail.motorolamusic.ui.theme.LightDivider
import com.sohail.motorolamusic.ui.theme.LightSurface
import com.sohail.motorolamusic.ui.theme.LightSurfaceVariant
import com.sohail.motorolamusic.ui.theme.LightTextPrimary
import com.sohail.motorolamusic.ui.theme.LightTextSecondary
import com.sohail.motorolamusic.ui.theme.VioletDark
import com.sohail.motorolamusic.ui.theme.VioletLight
import com.sohail.motorolamusic.ui.theme.onAccentColor
import com.sohail.motorolamusic.ui.viewmodel.LibraryViewModel
import com.sohail.motorolamusic.ui.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MusicNavGraph(
    controller: MediaController?,
    playerState: PlayerUiState,
    libraryState: LibraryUiState,
    playerViewModel: PlayerViewModel,
    libraryViewModel: LibraryViewModel,
    isDarkTheme: Boolean,
    accent: Color,
    onKeepScreenActiveChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var exploreSection by remember { mutableIntStateOf(0) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showVisualizer by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var actionTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var showTrackActions by remember { mutableStateOf(false) }
    var showAddToPlaylistDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    LaunchedEffect(showNowPlaying, showVisualizer) {
        onKeepScreenActiveChange(showNowPlaying || showVisualizer)
    }

    LaunchedEffect(libraryState.defaultPlaybackSpeed) {
        playerViewModel.applyDefaultPlaybackSpeed(libraryState.defaultPlaybackSpeed)
    }

    val pageBackground = if (isDarkTheme) AmoledBackground else LightBackground
    val pageSurface = if (isDarkTheme) DarkSurface else LightSurface
    val pageSurfaceVariant = if (isDarkTheme) DarkSurfaceVariant else LightSurfaceVariant
    val primaryText = if (isDarkTheme) Color.White else LightTextPrimary
    val secondaryText = if (isDarkTheme) DarkTextSecondary else LightTextSecondary
    val divider = if (isDarkTheme) DarkDivider else LightDivider

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            libraryViewModel.scanMusic()
            Toast.makeText(context, "Song deleted", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Deletion cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    fun deleteTrack(track: MusicTrack) {
        scope.launch {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val request = MediaStore.createDeleteRequest(
                        context.contentResolver,
                        listOf(track.contentUri),
                    )
                    deleteLauncher.launch(
                        IntentSenderRequest.Builder(request.intentSender).build(),
                    )
                } else {
                    val pendingIntentSender = try {
                        withContext(Dispatchers.IO) {
                            context.contentResolver.delete(track.contentUri, null, null)
                        }
                        null
                    } catch (e: SecurityException) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                            e is RecoverableSecurityException
                        ) {
                            e.userAction.actionIntent.intentSender
                        } else {
                            throw e
                        }
                    }

                    if (pendingIntentSender != null) {
                        deleteLauncher.launch(
                            IntentSenderRequest.Builder(pendingIntentSender).build(),
                        )
                    } else {
                        libraryViewModel.scanMusic()
                        Toast.makeText(context, "Song deleted", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Could not delete song: ${e.message ?: "Unknown error"}",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        libraryViewModel.onPermissionResult(granted)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val success = withContext(Dispatchers.IO) {
                    try {
                        val json = libraryViewModel.exportBackupJson()
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                            it.write(json)
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                Toast.makeText(
                    context,
                    if (success) "Playlists & favorites exported" else "Failed to export backup",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    try {
                        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                            it.readText()
                        } ?: return@withContext null
                        libraryViewModel.importBackupJson(raw)
                    } catch (_: Exception) {
                        null
                    }
                }
                if (result != null) {
                    Toast.makeText(
                        context,
                        "Imported ${result.first} playlists and ${result.second} favorites",
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    Toast.makeText(context, "Invalid backup file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = pageBackground,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .background(pageBackground),
        ) {
            if (isDarkTheme && libraryState.showAmbientGlow) {
                Box(
                    modifier = Modifier
                        .size(300.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 130.dp, y = (-120).dp)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    accent.copy(alpha = 0.22f),
                                    Color.Transparent,
                                ),
                            ),
                            CircleShape,
                        ),
                )
            }

            when {
                showSettings -> {
                    SettingsScreen(
                        isDarkTheme = isDarkTheme,
                        accent = accent,
                        themeMode = libraryState.themeMode,
                        onThemeModeChange = libraryViewModel::onThemeModeChange,
                        accentTheme = libraryState.accentTheme,
                        onAccentThemeChange = libraryViewModel::onAccentThemeChange,
                        showAmbientGlow = libraryState.showAmbientGlow,
                        onShowAmbientGlowChange = libraryViewModel::onShowAmbientGlowChange,
                        crossfadeEnabled = libraryState.crossfadeEnabled,
                        crossfadeDuration = libraryState.crossfadeDuration,
                        onCrossfadeEnabledChange = libraryViewModel::onCrossfadeEnabledChange,
                        onCrossfadeDurationChange = libraryViewModel::onCrossfadeDurationChange,
                        defaultPlaybackSpeed = libraryState.defaultPlaybackSpeed,
                        onDefaultPlaybackSpeedChange = { speed ->
                            libraryViewModel.onDefaultPlaybackSpeedChange(speed)
                            playerViewModel.applyDefaultPlaybackSpeed(speed)
                        },
                        keepScreenOn = libraryState.keepScreenOn,
                        onKeepScreenOnChange = libraryViewModel::onKeepScreenOnChange,
                        minDurationMs = libraryState.minDurationMs,
                        onMinDurationChange = libraryViewModel::onMinDurationChange,
                        trackCount = libraryState.tracks.size,
                        favoriteCount = libraryState.favoriteTrackIds.size,
                        hiddenTrackCount = libraryState.hiddenTrackCount,
                        onRescanLibrary = {
                            if (libraryState.permissionGranted) {
                                libraryViewModel.scanMusic()
                                Toast.makeText(context, "Rescanning library…", Toast.LENGTH_SHORT)
                                    .show()
                            } else {
                                permissionLauncher.launch(libraryViewModel.audioPermissionName)
                            }
                        },
                        onRestoreHiddenTracks = {
                            val restored = libraryViewModel.restoreHiddenTracks()
                            if (restored > 0 && libraryState.permissionGranted) {
                                Toast.makeText(
                                    context,
                                    "Restored $restored hidden ${if (restored == 1) "song" else "songs"}",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        onClearRecentlyPlayed = {
                            libraryViewModel.clearRecentlyPlayed()
                            Toast.makeText(
                                context,
                                "Recently played history cleared",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onExportBackup = {
                            exportBackupLauncher.launch("motorola-music-backup.json")
                        },
                        onImportBackup = {
                            importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        onBack = { showSettings = false },
                    )
                }

                showVisualizer && controller != null -> {
                    VisualizerScreen(
                        controller = controller,
                        onBack = { showVisualizer = false },
                        isDarkTheme = isDarkTheme,
                        accentColor = accent,
                    )
                }

                showEqualizer -> {
                    EqualizerScreen(
                        onBack = { showEqualizer = false },
                        isDarkTheme = isDarkTheme,
                        accentColor = accent,
                    )
                }

                showQueue && controller != null -> {
                    QueueScreen(
                        controller = controller,
                        onBack = { showQueue = false },
                        isDarkTheme = isDarkTheme,
                        accentColor = accent,
                        playlistRepository = libraryViewModel.playlistRepository,
                    )
                }

                showNowPlaying && controller != null -> {
                    NowPlayingScreen(
                        controller = controller,
                        onBack = { showNowPlaying = false },
                        onOpenQueue = { showQueue = true },
                        isDarkTheme = isDarkTheme,
                        accentColor = accent,
                        showAmbientGlow = libraryState.showAmbientGlow,
                        favoriteTrackIds = libraryState.favoriteTrackIds,
                        onToggleFavorite = { trackId ->
                            val nowFav = libraryViewModel.toggleFavorite(trackId)
                            Toast.makeText(
                                context,
                                if (nowFav) "Added to Favorites" else "Removed from Favorites",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                }

                selectedTab == 1 -> {
                    PlaylistScreen(
                        tracks = libraryState.tracks,
                        controller = controller,
                        repository = libraryViewModel.playlistRepository,
                        onBack = { selectedTab = 0 },
                        isDarkTheme = isDarkTheme,
                        accentColor = accent,
                        favoriteTrackIds = libraryState.favoriteTrackIds,
                        onToggleFavorite = { trackId ->
                            libraryViewModel.toggleFavorite(trackId)
                        },
                    )
                }

                selectedTab == 2 -> {
                    AlbumsArtistsScreen(
                        tracks = libraryState.tracks,
                        controller = controller,
                        isDarkTheme = isDarkTheme,
                        accentColor = accent,
                        initialSection = exploreSection,
                        onSectionChange = { exploreSection = it },
                        favoriteTrackIds = libraryState.favoriteTrackIds,
                        onTrackMore = { track ->
                            actionTrack = track
                            showTrackActions = true
                        },
                        onBack = { selectedTab = 0 },
                        onOpenVisualizer = { showVisualizer = true },
                    )
                }

                else -> {
                    BackHandler(enabled = libraryState.searchQuery.isNotEmpty()) {
                        libraryViewModel.onSearchQueryChange("")
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(pageBackground)
                            .padding(horizontal = 20.dp),
                    ) {
                        Spacer(Modifier.height(5.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "MOTOROLA",
                                    color = accent,
                                    fontSize = 8.sp,
                                    letterSpacing = 2.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "MUSIC",
                                    color = primaryText,
                                    fontSize = 17.sp,
                                    letterSpacing = 1.8.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            HeaderAction("EQ", accent) { showEqualizer = true }

                            val timerBadge = if (playerState.sleepTimerRemainingMillis > 0L) {
                                val mins = ((playerState.sleepTimerRemainingMillis + 59_999L) / 60_000L)
                                    .coerceAtLeast(1L)
                                "${mins}m"
                            } else {
                                "TIMER"
                            }
                            HeaderAction(timerBadge, accent) {
                                playerViewModel.refreshSleepTimer()
                                showSleepTimer = true
                            }
                            HeaderAction("SCAN", accent) {
                                if (libraryState.permissionGranted) {
                                    libraryViewModel.scanMusic()
                                } else {
                                    permissionLauncher.launch(libraryViewModel.audioPermissionName)
                                }
                            }
                            HeaderAction("SET", accent) { showSettings = true }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(pageSurface)
                                .border(1.dp, divider, RoundedCornerShape(14.dp))
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LibraryCategoryTab(
                                label = "Tracks",
                                selected = selectedTab == 0,
                                accent = accent,
                                mutedColor = secondaryText,
                                modifier = Modifier.weight(1f),
                            ) { selectedTab = 0 }

                            LibraryCategoryTab(
                                label = "Albums",
                                selected = selectedTab == 2 && exploreSection == 0,
                                accent = accent,
                                mutedColor = secondaryText,
                                modifier = Modifier.weight(1f),
                            ) {
                                exploreSection = 0
                                selectedTab = 2
                            }

                            LibraryCategoryTab(
                                label = "Artists",
                                selected = selectedTab == 2 && exploreSection == 1,
                                accent = accent,
                                mutedColor = secondaryText,
                                modifier = Modifier.weight(1f),
                            ) {
                                exploreSection = 1
                                selectedTab = 2
                            }

                            LibraryCategoryTab(
                                label = "Playlists",
                                selected = selectedTab == 1,
                                accent = accent,
                                mutedColor = secondaryText,
                                modifier = Modifier.weight(1f),
                            ) { selectedTab = 1 }
                        }

                        Spacer(Modifier.height(8.dp))

                        OutlinedTextField(
                            value = libraryState.searchQuery,
                            onValueChange = libraryViewModel::onSearchQueryChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(51.dp),
                            placeholder = {
                                Text(
                                    "Search songs, artists, albums",
                                    color = secondaryText,
                                    fontSize = 12.sp,
                                )
                            },
                            leadingIcon = {
                                Text("⌕", color = accent, fontSize = 22.sp)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(15.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = pageSurface,
                                unfocusedContainerColor = pageSurface,
                                focusedBorderColor = accent.copy(alpha = 0.65f),
                                unfocusedBorderColor = divider,
                                focusedTextColor = primaryText,
                                unfocusedTextColor = primaryText,
                                cursorColor = accent,
                            ),
                        )

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "TRACKS  ·  ${libraryState.filteredTracks.size}",
                                color = primaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                            )

                            if (libraryState.loading) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "SCANNING…",
                                    color = accent,
                                    fontSize = 8.sp,
                                    letterSpacing = 1.sp,
                                )
                            }

                            Spacer(Modifier.weight(1f))

                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(pageSurface)
                                        .border(
                                            width = 1.dp,
                                            color = accent.copy(alpha = 0.28f),
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        .clickable { showSortMenu = true }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "⇅  ${libraryState.sortOption.shortLabel}",
                                        color = accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }

                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
                                    modifier = Modifier.background(pageSurface),
                                ) {
                                    TrackSortOption.entries.forEach { option ->
                                        val isSelected = option == libraryState.sortOption
                                        DropdownMenuItem(
                                            text = {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = option.label,
                                                        color = if (isSelected) accent else primaryText,
                                                        fontSize = 13.sp,
                                                        fontWeight = if (isSelected) {
                                                            FontWeight.SemiBold
                                                        } else {
                                                            FontWeight.Normal
                                                        },
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    if (isSelected) {
                                                        Spacer(Modifier.width(12.dp))
                                                        Text(
                                                            "✓",
                                                            color = accent,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                    }
                                                }
                                            },
                                            onClick = {
                                                libraryViewModel.onSortOptionChange(option)
                                                showSortMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        when {
                            !libraryState.permissionGranted -> {
                                EmptyLibrary(
                                    title = "Your music is waiting",
                                    message = "Allow access to scan audio on your device.",
                                    buttonText = "Allow access",
                                    modifier = Modifier.weight(1f),
                                    titleColor = primaryText,
                                    messageColor = secondaryText,
                                    accent = accent,
                                    onClick = {
                                        permissionLauncher.launch(libraryViewModel.audioPermissionName)
                                    },
                                )
                            }

                            libraryState.loading && libraryState.tracks.isEmpty() -> {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(color = accent)
                                }
                            }

                            libraryState.filteredTracks.isEmpty() -> {
                                EmptyLibrary(
                                    title = if (libraryState.tracks.isEmpty()) {
                                        "No music found"
                                    } else {
                                        "No matching songs"
                                    },
                                    message = if (libraryState.tracks.isEmpty()) {
                                        "Scan your device after adding music."
                                    } else {
                                        "Try another search."
                                    },
                                    buttonText = "Scan again",
                                    modifier = Modifier.weight(1f),
                                    titleColor = primaryText,
                                    messageColor = secondaryText,
                                    accent = accent,
                                    onClick = { libraryViewModel.scanMusic() },
                                )
                            }

                            else -> {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(9.dp),
                                    contentPadding = PaddingValues(bottom = 12.dp),
                                ) {
                                    itemsIndexed(
                                        libraryState.filteredTracks,
                                        key = { _, track -> track.id },
                                    ) { index, track ->
                                        SongRow(
                                            track = track,
                                            titleColor = primaryText,
                                            subtitleColor = secondaryText,
                                            tileColor = pageSurface,
                                            durationColor = secondaryText,
                                            artworkBackground = pageSurfaceVariant,
                                            isFavorite = track.id in libraryState.favoriteTrackIds,
                                            accentColor = accent,
                                            onClick = {
                                                playerViewModel.playTracks(
                                                    tracks = libraryState.filteredTracks,
                                                    startIndex = index,
                                                )
                                            },
                                            onMore = {
                                                actionTrack = track
                                                showTrackActions = true
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        if (controller != null) {
                            MiniPlayer(
                                title = playerState.currentTitle,
                                artist = playerState.currentArtist,
                                artwork = playerState.currentArtwork,
                                isPlaying = playerState.isPlaying,
                                progress = playerState.miniProgress,
                                titleColor = primaryText,
                                subtitleColor = secondaryText,
                                tileColor = pageSurface,
                                accent = accent,
                                onOpen = {
                                    if (playerState.hasCurrentTrack) {
                                        showNowPlaying = true
                                    }
                                },
                                onPrevious = playerViewModel::seekToPrevious,
                                onPlayPause = playerViewModel::togglePlayPause,
                                onNext = playerViewModel::seekToNext,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 7.dp, bottom = 5.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(pageSurface)
                                .border(1.dp, divider, RoundedCornerShape(20.dp))
                                .padding(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val selectedNavBackground = accent.copy(
                                alpha = if (isDarkTheme) 0.20f else 0.14f,
                            )
                            BottomNavItem(
                                title = "Library",
                                symbol = "♫",
                                selected = selectedTab == 0,
                                modifier = Modifier.weight(1f),
                                accent = accent,
                                textColor = primaryText,
                                mutedColor = secondaryText,
                                selectedBackground = selectedNavBackground,
                            ) {
                                selectedTab = 0
                            }

                            BottomNavItem(
                                title = "Playlists",
                                symbol = "▤",
                                selected = selectedTab == 1,
                                modifier = Modifier.weight(1f),
                                accent = accent,
                                textColor = primaryText,
                                mutedColor = secondaryText,
                                selectedBackground = selectedNavBackground,
                            ) {
                                selectedTab = 1
                            }

                            BottomNavItem(
                                title = "Explore",
                                symbol = "▦",
                                selected = selectedTab == 2,
                                modifier = Modifier.weight(1f),
                                accent = accent,
                                textColor = primaryText,
                                mutedColor = secondaryText,
                                selectedBackground = selectedNavBackground,
                            ) {
                                selectedTab = 2
                            }
                        }
                    }
                }
            }

            if (showTrackActions && actionTrack != null) {
                val currentActionTrack = actionTrack!!
                val isFav = currentActionTrack.id in libraryState.favoriteTrackIds
                AlertDialog(
                    onDismissRequest = {
                        showTrackActions = false
                        actionTrack = null
                    },
                    containerColor = pageSurface,
                    title = { Text("Song options", color = primaryText) },
                    text = {
                        Column {
                            Text(
                                currentActionTrack.title,
                                color = primaryText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                currentActionTrack.artist,
                                color = secondaryText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(10.dp))

                            if (controller != null) {
                                TextButton(
                                    onClick = {
                                        if (playerViewModel.playNext(currentActionTrack)) {
                                            Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT)
                                                .show()
                                        }
                                        showTrackActions = false
                                        actionTrack = null
                                    },
                                ) {
                                    Text("Play Next", color = accent)
                                }

                                TextButton(
                                    onClick = {
                                        if (playerViewModel.addToQueue(currentActionTrack)) {
                                            Toast.makeText(
                                                context,
                                                "Added to queue",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                        showTrackActions = false
                                        actionTrack = null
                                    },
                                ) {
                                    Text("Add to Queue", color = accent)
                                }
                            }

                            TextButton(
                                onClick = {
                                    showTrackActions = false
                                    showAddToPlaylistDialog = true
                                },
                            ) {
                                Text("Add to Playlist", color = accent)
                            }

                            TextButton(
                                onClick = {
                                    val nowFav = libraryViewModel.toggleFavorite(currentActionTrack.id)
                                    Toast.makeText(
                                        context,
                                        if (nowFav) "Added to Favorites" else "Removed from Favorites",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    showTrackActions = false
                                    actionTrack = null
                                },
                            ) {
                                Text(
                                    if (isFav) "Remove from Favorites" else "Add to Favorites",
                                    color = accent,
                                )
                            }

                            TextButton(
                                onClick = {
                                    libraryViewModel.removeFromLibrary(currentActionTrack.id) {
                                        Toast.makeText(
                                            context,
                                            "Removed from library",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                    showTrackActions = false
                                    actionTrack = null
                                },
                            ) {
                                Text("Remove from Library", color = secondaryText)
                            }

                            TextButton(
                                onClick = {
                                    showTrackActions = false
                                    showDeleteConfirmation = true
                                },
                            ) {
                                Text("Delete from Device", color = Color(0xFFE57373))
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showTrackActions = false
                                actionTrack = null
                            },
                        ) { Text("Close", color = accent) }
                    },
                )
            }

            if (showAddToPlaylistDialog && actionTrack != null) {
                val targetTrack = actionTrack!!
                val availablePlaylists = remember(targetTrack.id) {
                    libraryViewModel.getPlaylists()
                }
                var inlineNewPlaylist by remember { mutableStateOf("") }

                AlertDialog(
                    onDismissRequest = {
                        showAddToPlaylistDialog = false
                        actionTrack = null
                    },
                    containerColor = pageSurface,
                    title = { Text("Add to playlist", color = primaryText) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (availablePlaylists.isEmpty()) {
                                Text(
                                    "No playlists yet. Create one below:",
                                    color = secondaryText,
                                    fontSize = 12.sp,
                                )
                            } else {
                                availablePlaylists.forEach { playlist ->
                                    val alreadyIn = targetTrack.id in playlist.trackIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(pageSurfaceVariant)
                                            .clickable {
                                                libraryViewModel.addTrackToPlaylist(
                                                    playlist.id,
                                                    targetTrack.id,
                                                )
                                                Toast.makeText(
                                                    context,
                                                    if (alreadyIn) {
                                                        "Already in ${playlist.name}"
                                                    } else {
                                                        "Added to ${playlist.name}"
                                                    },
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                                showAddToPlaylistDialog = false
                                                actionTrack = null
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            playlist.name,
                                            color = primaryText,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            if (alreadyIn) "✓" else "${playlist.trackIds.size}",
                                            color = accent,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = inlineNewPlaylist,
                                onValueChange = { inlineNewPlaylist = it },
                                singleLine = true,
                                label = { Text("Or create new playlist") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = primaryText,
                                    unfocusedTextColor = primaryText,
                                    focusedBorderColor = accent,
                                    unfocusedBorderColor = secondaryText,
                                    focusedLabelColor = accent,
                                    unfocusedLabelColor = secondaryText,
                                ),
                            )
                        }
                    },
                    confirmButton = {
                        if (inlineNewPlaylist.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    val name = inlineNewPlaylist.trim()
                                    libraryViewModel.createPlaylistWithTrack(name, targetTrack)
                                    Toast.makeText(
                                        context,
                                        "Created & added to $name",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    showAddToPlaylistDialog = false
                                    actionTrack = null
                                },
                            ) { Text("Create & Add", color = accent) }
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                showAddToPlaylistDialog = false
                                actionTrack = null
                            },
                        ) { Text("Cancel", color = secondaryText) }
                    },
                )
            }

            if (showDeleteConfirmation && actionTrack != null) {
                AlertDialog(
                    onDismissRequest = {
                        showDeleteConfirmation = false
                        actionTrack = null
                    },
                    containerColor = pageSurface,
                    title = { Text("Delete song?", color = primaryText) },
                    text = {
                        Text(
                            "Delete \"${actionTrack?.title.orEmpty()}\" from your device? This cannot be undone.",
                            color = secondaryText,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val track = actionTrack
                                showDeleteConfirmation = false
                                actionTrack = null
                                if (track != null) deleteTrack(track)
                            },
                        ) { Text("Delete", color = Color(0xFFE57373)) }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                showDeleteConfirmation = false
                                actionTrack = null
                            },
                        ) { Text("Cancel", color = accent) }
                    },
                )
            }

            if (showSleepTimer) {
                SleepTimerDialog(
                    remainingMillis = playerState.sleepTimerRemainingMillis,
                    onStart = playerViewModel::startSleepTimer,
                    onCancel = playerViewModel::cancelSleepTimer,
                    onDismiss = { showSleepTimer = false },
                    timerAvailable = playerState.sleepTimerAvailable,
                    darkTheme = isDarkTheme,
                    accent = accent,
                )
            }
        }
    }
}

@Composable
private fun LibraryCategoryTab(
    label: String,
    selected: Boolean,
    accent: Color,
    mutedColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) accent else mutedColor,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HeaderAction(
    label: String,
    accent: Color,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 6.dp),
    ) {
        Text(
            label,
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp,
        )
    }
}

@Composable
private fun SongRow(
    track: MusicTrack,
    titleColor: Color,
    subtitleColor: Color,
    tileColor: Color,
    durationColor: Color,
    artworkBackground: Color,
    isFavorite: Boolean = false,
    accentColor: Color = VioletDark,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(tileColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = track.albumArtUri,
            contentDescription = track.album,
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(artworkBackground),
            contentScale = ContentScale.Crop,
        )

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                track.title,
                color = titleColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(3.dp))

            Text(
                track.artist,
                color = subtitleColor,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (isFavorite) {
            Text(
                "♥",
                color = accentColor,
                fontSize = 12.sp,
                modifier = Modifier.padding(end = 6.dp),
            )
        }

        Text(
            formatDuration(track.duration),
            color = durationColor,
            fontSize = 10.sp,
        )

        IconButton(
            onClick = onMore,
            modifier = Modifier.size(34.dp),
        ) {
            Text("⋮", color = subtitleColor, fontSize = 22.sp)
        }
    }
}

@Composable
private fun BottomNavItem(
    title: String,
    symbol: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    accent: Color,
    textColor: Color,
    mutedColor: Color,
    selectedBackground: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(if (selected) selectedBackground else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            symbol,
            color = if (selected) accent else mutedColor,
            fontSize = 18.sp,
        )
        Text(
            title,
            color = if (selected) textColor else mutedColor,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun EmptyLibrary(
    title: String,
    message: String,
    buttonText: String,
    modifier: Modifier = Modifier,
    titleColor: Color,
    messageColor: Color,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("♫", color = accent, fontSize = 42.sp)
            Spacer(Modifier.height(12.dp))
            Text(title, color = titleColor, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(message, color = messageColor, fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccentColor(accent),
                ),
            ) {
                Text(buttonText)
            }
        }
    }
}

@Composable
private fun SleepTimerDialog(
    remainingMillis: Long,
    onStart: (Long) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    timerAvailable: Boolean,
    darkTheme: Boolean,
    accent: Color = if (darkTheme) VioletDark else VioletLight,
) {
    var customMinutes by remember { mutableStateOf("30") }

    val dialogText = if (darkTheme) Color.White else LightTextPrimary
    val dialogMuted = if (darkTheme) DarkTextSecondary else LightTextSecondary
    val dialogBackground = if (darkTheme) DarkSurface else Color.White

    val remainingSeconds = (remainingMillis / 1000L).coerceAtLeast(0L)
    val hours = remainingSeconds / 3600L
    val minutes = (remainingSeconds % 3600L) / 60L
    val seconds = remainingSeconds % 60L

    val countdown = if (hours > 0) {
        "%02d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogBackground,
        title = { Text("Sleep Timer", color = dialogText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (remainingMillis > 0L) {
                    Text("Playback stops in", color = dialogMuted)
                    Text(
                        countdown,
                        color = accent,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Text("Choose when playback should stop.", color = dialogMuted)
                }

                if (!timerAvailable) {
                    Text(
                        "Start playing a song before setting a timer.",
                        color = Color(0xFFFF8F9A),
                        fontSize = 12.sp,
                    )
                }

                Text(
                    "QUICK TIMER",
                    color = dialogMuted,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf(15L, 30L, 45L, 60L).forEach { duration ->
                        TextButton(
                            onClick = { onStart(duration) },
                            enabled = timerAvailable,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("${duration}m", color = accent)
                        }
                    }
                }

                OutlinedTextField(
                    value = customMinutes,
                    onValueChange = {
                        if (it.length <= 4 && it.all(Char::isDigit)) {
                            customMinutes = it
                        }
                    },
                    label = { Text("Custom minutes") },
                    singleLine = true,
                    enabled = timerAvailable,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = dialogText,
                        unfocusedTextColor = dialogText,
                        focusedBorderColor = accent,
                        unfocusedBorderColor = dialogMuted,
                        focusedLabelColor = accent,
                        unfocusedLabelColor = dialogMuted,
                        cursorColor = accent,
                    ),
                )

                Button(
                    onClick = {
                        customMinutes.toLongOrNull()?.let {
                            if (it in 1L..1440L) onStart(it)
                        }
                    },
                    enabled = timerAvailable &&
                        (customMinutes.toLongOrNull()?.let { it in 1L..1440L } == true),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Start custom timer")
                }
            }
        },
        confirmButton = {
            if (remainingMillis > 0L) {
                TextButton(onClick = onCancel) {
                    Text("Cancel timer", color = Color(0xFFFF8F9A))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = accent)
            }
        },
    )
}

private data class CollectionDetail(
    val title: String,
    val subtitle: String,
    val artwork: Uri?,
    val tracks: List<MusicTrack>,
)

@Composable
private fun AlbumsArtistsScreen(
    tracks: List<MusicTrack>,
    controller: MediaController?,
    isDarkTheme: Boolean,
    accentColor: Color = if (isDarkTheme) VioletDark else VioletLight,
    initialSection: Int = 0,
    onSectionChange: (Int) -> Unit = {},
    favoriteTrackIds: Set<Long> = emptySet(),
    onTrackMore: (MusicTrack) -> Unit = {},
    onBack: () -> Unit,
    onOpenVisualizer: () -> Unit,
) {
    var selectedSection by remember(initialSection) { mutableIntStateOf(initialSection) }
    var searchText by remember { mutableStateOf("") }
    var selectedDetail by remember { mutableStateOf<CollectionDetail?>(null) }

    BackHandler {
        when {
            selectedDetail != null -> selectedDetail = null
            searchText.isNotEmpty() -> searchText = ""
            else -> onBack()
        }
    }

    val background = if (isDarkTheme) AmoledBackground else LightBackground
    val surface = if (isDarkTheme) DarkSurface else LightSurface
    val surfaceVariant = if (isDarkTheme) DarkSurfaceVariant else LightSurfaceVariant
    val textColor = if (isDarkTheme) Color.White else LightTextPrimary
    val mutedColor = if (isDarkTheme) DarkTextSecondary else LightTextSecondary
    val accent = accentColor

    val albums = remember(tracks) {
        tracks.groupBy { it.albumId to it.album }
            .toList()
            .sortedBy { it.first.second.lowercase() }
    }
    val artists = remember(tracks) {
        tracks.groupBy { it.artist.trim().ifBlank { "Unknown artist" } }
            .toList()
            .sortedBy { it.first.lowercase() }
            .map { (artist, artistTracks) ->
                Triple(artist, artistTracks, artistTracks.map { it.albumId }.distinct().size)
            }
    }
    val folders = remember(tracks) {
        tracks.groupBy { it.folderPath.ifBlank { it.folderName } to it.folderName }
            .toList()
            .sortedBy { it.first.second.lowercase() }
    }
    val visibleAlbums = remember(albums, searchText) {
        if (searchText.isBlank()) {
            albums
        } else {
            albums.filter { (_, albumTracks) ->
                val first = albumTracks.firstOrNull()
                val albumName = first?.album.orEmpty()
                val artistName = first?.artist.orEmpty()
                albumName.contains(searchText, true) || artistName.contains(searchText, true)
            }
        }
    }
    val visibleArtists = remember(artists, searchText) {
        if (searchText.isBlank()) {
            artists
        } else {
            artists.filter { (artist, _, _) ->
                artist.contains(searchText, true)
            }
        }
    }
    val visibleFolders = remember(folders, searchText) {
        if (searchText.isBlank()) {
            folders
        } else {
            folders.filter { (key, _) ->
                key.second.contains(searchText, true) || key.first.contains(searchText, true)
            }
        }
    }

    fun playTracks(groupTracks: List<MusicTrack>, startIndex: Int = 0, shuffle: Boolean = false) {
        val player = controller ?: return
        if (groupTracks.isEmpty()) return
        val itemsToPlay = if (shuffle) groupTracks.shuffled() else groupTracks
        val mediaItems = itemsToPlay.map { it.toMediaItem() }
        player.setMediaItems(mediaItems, startIndex.coerceIn(0, mediaItems.lastIndex), 0L)
        player.prepare()
        player.play()
    }

    val currentDetail = selectedDetail
    if (currentDetail != null) {
        val detailMediaItems = remember(currentDetail) {
            currentDetail.tracks.map { it.toMediaItem() }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(background)
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { selectedDetail = null }) {
                    Text("‹ Back", color = accent, fontSize = 16.sp)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "COLLECTION",
                    color = accent,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(surface)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (currentDetail.artwork != null) {
                        AsyncImage(
                            model = currentDetail.artwork,
                            contentDescription = currentDetail.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Text("♫", color = accent, fontSize = 30.sp)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        currentDetail.title,
                        color = textColor,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        currentDetail.subtitle,
                        color = mutedColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { playTracks(currentDetail.tracks, 0, shuffle = false) },
                    enabled = controller != null && currentDetail.tracks.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("▶  Play All", fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = { playTracks(currentDetail.tracks, 0, shuffle = true) },
                    enabled = controller != null && currentDetail.tracks.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("🔀  Shuffle", color = accent, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(bottom = 18.dp),
            ) {
                itemsIndexed(currentDetail.tracks, key = { _, song -> song.id }) { index, song ->
                    SongRow(
                        track = song,
                        titleColor = textColor,
                        subtitleColor = mutedColor,
                        tileColor = surface,
                        durationColor = mutedColor,
                        artworkBackground = surfaceVariant,
                        isFavorite = song.id in favoriteTrackIds,
                        accentColor = accent,
                        onClick = {
                            controller?.let { player ->
                                player.setMediaItems(detailMediaItems, index, 0L)
                                player.prepare()
                                player.play()
                            }
                        },
                        onMore = { onTrackMore(song) },
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "YOUR COLLECTION",
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                )
                Text(
                    "Explore",
                    color = textColor,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onOpenVisualizer) {
                    Text("Visualizer", color = accent)
                }
                TextButton(onClick = onBack) {
                    Text("Done", color = accent)
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = {
                Text(
                    when (selectedSection) {
                        0 -> "Search albums"
                        1 -> "Search artists"
                        else -> "Search folders"
                    },
                    color = mutedColor,
                    fontSize = 13.sp,
                )
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = textColor,
                unfocusedTextColor = textColor,
                focusedBorderColor = accent,
                unfocusedBorderColor = mutedColor.copy(alpha = 0.3f),
                cursorColor = accent,
            ),
        )
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(surface, RoundedCornerShape(15.dp))
                .padding(4.dp),
        ) {
            listOf("Albums", "Artists", "Folders").forEachIndexed { index, label ->
                val selected = selectedSection == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) accent.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable {
                            selectedSection = index
                            onSectionChange(index)
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (selected) accent else mutedColor,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        when (selectedSection) {
            0 -> {
                Text(
                    "${visibleAlbums.size} ALBUMS",
                    color = mutedColor,
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                if (visibleAlbums.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No albums found", color = mutedColor)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(bottom = 18.dp),
                    ) {
                        itemsIndexed(
                            visibleAlbums,
                            key = { _, entry -> "${entry.first.first}_${entry.first.second}" },
                        ) { _, entry ->
                            val albumTracks = entry.second
                            val first = albumTracks.first()
                            val albumTitle = first.album.ifBlank { "Unknown album" }
                            val albumSub = "${first.artist} • ${albumTracks.size} songs"
                            CollectionItem(
                                artwork = first.albumArtUri,
                                title = albumTitle,
                                subtitle = albumSub,
                                surface = surface,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                accent = accent,
                                onClick = {
                                    selectedDetail = CollectionDetail(
                                        title = albumTitle,
                                        subtitle = albumSub,
                                        artwork = first.albumArtUri,
                                        tracks = albumTracks,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            1 -> {
                Text(
                    "${visibleArtists.size} ARTISTS",
                    color = mutedColor,
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                if (visibleArtists.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No artists found", color = mutedColor)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(bottom = 18.dp),
                    ) {
                        itemsIndexed(
                            visibleArtists,
                            key = { _, entry -> entry.first },
                        ) { _, (artistName, artistTracks, albumCount) ->
                            val first = artistTracks.first()
                            val artistSub = "${artistTracks.size} songs • $albumCount albums"
                            CollectionItem(
                                artwork = first.albumArtUri,
                                title = artistName,
                                subtitle = artistSub,
                                surface = surface,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                accent = accent,
                                onClick = {
                                    selectedDetail = CollectionDetail(
                                        title = artistName,
                                        subtitle = artistSub,
                                        artwork = first.albumArtUri,
                                        tracks = artistTracks,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            else -> {
                Text(
                    "${visibleFolders.size} FOLDERS",
                    color = mutedColor,
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                if (visibleFolders.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No folders found", color = mutedColor)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(bottom = 18.dp),
                    ) {
                        itemsIndexed(
                            visibleFolders,
                            key = { _, entry -> entry.first.first },
                        ) { _, (folderKey, folderTracks) ->
                            val first = folderTracks.first()
                            val folderSub = "${folderTracks.size} songs • ${folderKey.first}"
                            CollectionItem(
                                artwork = first.albumArtUri,
                                title = folderKey.second,
                                subtitle = folderSub,
                                surface = surface,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                accent = accent,
                                onClick = {
                                    selectedDetail = CollectionDetail(
                                        title = folderKey.second,
                                        subtitle = "${folderTracks.size} songs",
                                        artwork = first.albumArtUri,
                                        tracks = folderTracks,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionItem(
    artwork: Uri?,
    title: String,
    subtitle: String,
    surface: Color,
    textColor: Color,
    mutedColor: Color,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(surface)
            .clickable(onClick = onClick)
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = artwork,
            contentDescription = title,
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = 0.12f)),
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                color = mutedColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text("▶", color = accent, fontSize = 14.sp)
    }
}

fun formatDuration(duration: Long): String {
    val totalSeconds = duration / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
