package com.sohail.motorolamusic

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.widget.Toast
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.google.common.util.concurrent.ListenableFuture
import com.sohail.motorolamusic.ui.theme.AmoledBackground
import com.sohail.motorolamusic.ui.theme.AppAccentTheme
import com.sohail.motorolamusic.ui.theme.AppThemeMode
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
import com.sohail.motorolamusic.ui.theme.MotorolaMusicTheme
import com.sohail.motorolamusic.ui.theme.VioletDark
import com.sohail.motorolamusic.ui.theme.VioletLight
import com.sohail.motorolamusic.ui.theme.onAccentColor
import com.sohail.motorolamusic.ui.theme.resolveDarkTheme
import android.graphics.drawable.ColorDrawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Background = AmoledBackground
private val SurfaceDark = DarkSurface
private val SurfaceLight = DarkSurfaceVariant
private val Purple = VioletDark
private val Muted = DarkTextSecondary
private val DividerColor = DarkDivider

private val LightText = LightTextPrimary
private val LightMuted = LightTextSecondary
private val LightPurple = VioletLight

class MainActivity : ComponentActivity() {

    private var mediaController by mutableStateOf<MediaController?>(null)
    private var controllerFuture: ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val token = SessionToken(
            this,
            ComponentName(this, PlaybackService::class.java)
        )

        controllerFuture = MediaController.Builder(this, token).buildAsync()

        controllerFuture?.addListener(
            {
                try {
                    mediaController = controllerFuture?.get()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            },
            ContextCompat.getMainExecutor(this)
        )

        setContent {
            MotorolaMusicApp(controller = mediaController)
        }
    }

    override fun onDestroy() {
        controllerFuture?.let {
            MediaController.releaseFuture(it)
        }
        controllerFuture = null
        mediaController = null
        super.onDestroy()
    }
}

@Composable
fun MotorolaMusicApp(controller: MediaController?) {

    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    var tracks by remember { mutableStateOf(emptyList<MusicTrack>()) }
    var search by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }

    var currentTitle by remember { mutableStateOf("Nothing playing") }
    var currentArtist by remember { mutableStateOf("Choose a song") }
    var currentArtwork by remember { mutableStateOf<android.net.Uri?>(null) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var exploreSection by remember { mutableIntStateOf(0) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showVisualizer by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var actionTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var showTrackActions by remember { mutableStateOf(false) }
    var showAddToPlaylistDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    val preferences = remember {
        context.getSharedPreferences(
            "motorola_music_settings",
            Context.MODE_PRIVATE
        )
    }

    val crossfadeSettings = remember {
        CrossfadeSettings(context)
    }

    var crossfadeEnabled by remember {
        mutableStateOf(crossfadeSettings.enabled)
    }

    var crossfadeDuration by remember {
        mutableIntStateOf(crossfadeSettings.durationSeconds)
    }

    var themeMode by remember {
        mutableStateOf(
            if (preferences.contains("theme_mode")) {
                AppThemeMode.fromKey(preferences.getString("theme_mode", null))
            } else if (preferences.getBoolean("dark_theme", true)) {
                AppThemeMode.DARK
            } else {
                AppThemeMode.LIGHT
            }
        )
    }

    var accentTheme by remember {
        mutableStateOf(
            AppAccentTheme.fromKey(preferences.getString("accent_theme", null))
        )
    }

    var showAmbientGlow by remember {
        mutableStateOf(preferences.getBoolean("show_ambient_glow", true))
    }

    var keepScreenOn by remember {
        mutableStateOf(preferences.getBoolean("keep_screen_on", false))
    }

    var defaultPlaybackSpeed by remember {
        mutableFloatStateOf(preferences.getFloat("default_playback_speed", 1.0f))
    }

    val isDarkTheme = resolveDarkTheme(themeMode)

    var sortOption by remember {
        mutableStateOf(
            TrackSortOption.fromKey(
                preferences.getString(
                    "library_sort_option",
                    TrackSortOption.NAME_ASC.key
                )
            )
        )
    }
    var showSortMenu by remember { mutableStateOf(false) }

    val pageBackground =
        if (isDarkTheme) Background else LightBackground

    val pageSurface =
        if (isDarkTheme) SurfaceDark else LightSurface

    val pageSurfaceVariant =
        if (isDarkTheme) SurfaceLight else LightSurfaceVariant

    val primaryText =
        if (isDarkTheme) Color.White else LightText

    val secondaryText =
        if (isDarkTheme) Muted else LightMuted

    val accent by animateColorAsState(
        targetValue = accentTheme.accentFor(isDarkTheme),
        animationSpec = tween(durationMillis = 260),
        label = "app_accent_color"
    )

    val divider =
        if (isDarkTheme) DividerColor else LightDivider

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(pageBackground.toArgb()))
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                @Suppress("DEPRECATION")
                window.statusBarColor = pageBackground.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = pageBackground.toArgb()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDarkTheme
            insetsController.isAppearanceLightNavigationBars = !isDarkTheme
        }
    }

    DisposableEffect(keepScreenOn, showNowPlaying, showVisualizer) {
        val window = (context as? Activity)?.window
        val shouldKeepOn = keepScreenOn && (showNowPlaying || showVisualizer)
        if (shouldKeepOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var timerRemainingMillis by remember {
        mutableLongStateOf(
            SleepTimerManager.current?.remainingTimeMillis() ?: 0L
        )
    }

    val permissionName = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                permissionName
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val musicRepository = remember { MusicRepository(context) }
    val playlistRepository = remember { PlaylistRepository(context) }

    var minDurationMs by remember {
        mutableLongStateOf(musicRepository.getMinDurationMs())
    }

    var hiddenTrackCount by remember {
        mutableIntStateOf(musicRepository.getHiddenTrackCount())
    }

    LaunchedEffect(controller, defaultPlaybackSpeed) {
        controller?.setPlaybackSpeed(defaultPlaybackSpeed)
    }

    var recentlyPlayedMap by remember {
        mutableStateOf(musicRepository.getRecentlyPlayedTimestamps())
    }

    var favoriteTrackIds by remember {
        mutableStateOf(musicRepository.getFavoriteTrackIds())
    }

    DisposableEffect(musicRepository) {
        val libraryPrefs = context.applicationContext.getSharedPreferences(
            "motorola_music_library",
            Context.MODE_PRIVATE
        )
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                "recently_played_json" -> {
                    recentlyPlayedMap = musicRepository.getRecentlyPlayedTimestamps()
                }
                "favorite_track_ids" -> {
                    favoriteTrackIds = musicRepository.getFavoriteTrackIds()
                }
            }
        }
        libraryPrefs.registerOnSharedPreferenceChangeListener(listener)
        recentlyPlayedMap = musicRepository.getRecentlyPlayedTimestamps()
        favoriteTrackIds = musicRepository.getFavoriteTrackIds()
        onDispose {
            libraryPrefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    LaunchedEffect(showSleepTimer) {
        while (showSleepTimer || SleepTimerManager.current?.isRunning == true) {
            timerRemainingMillis = SleepTimerManager.current?.remainingTimeMillis() ?: 0L
            delay(1000L)
        }
        timerRemainingMillis = 0L
    }

    var miniProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(controller, isPlaying) {
        if (controller == null) {
            miniProgress = 0f
            return@LaunchedEffect
        }
        fun updateMiniProgress() {
            val dur = controller.duration
            val pos = controller.currentPosition.coerceAtLeast(0L)
            miniProgress = if (dur != C.TIME_UNSET && dur > 0L) {
                (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
        }
        updateMiniProgress()
        while (isPlaying) {
            delay(500L)
            updateMiniProgress()
        }
    }

    fun scanMusic() {
        scope.launch {
            loading = true
            try {
                tracks = musicRepository.loadTracks()
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                loading = false
            }
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            scanMusic()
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
                        listOf(track.contentUri)
                    )
                    deleteLauncher.launch(
                        IntentSenderRequest.Builder(request.intentSender).build()
                    )
                } else {
                    val recoverableException = try {
                        withContext(Dispatchers.IO) {
                            context.contentResolver.delete(track.contentUri, null, null)
                        }
                        null
                    } catch (e: RecoverableSecurityException) {
                        e
                    }

                    if (recoverableException != null && Build.VERSION.SDK_INT >= 29) {
                        deleteLauncher.launch(
                            IntentSenderRequest.Builder(
                                recoverableException.userAction.actionIntent.intentSender
                            ).build()
                        )
                    } else {
                        scanMusic()
                        Toast.makeText(context, "Song deleted", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Could not delete song: ${e.message ?: "Unknown error"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) scanMusic()
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val success = withContext(Dispatchers.IO) {
                    try {
                        val json = playlistRepository.exportLibraryJson(favoriteTrackIds)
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
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    try {
                        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                            it.readText()
                        } ?: return@withContext null
                        playlistRepository.importLibraryJson(raw) { ids ->
                            musicRepository.addFavorites(ids)
                        }
                    } catch (_: Exception) {
                        null
                    }
                }
                if (result != null) {
                    favoriteTrackIds = musicRepository.getFavoriteTrackIds()
                    Toast.makeText(
                        context,
                        "Imported ${result.first} playlists and ${result.second} favorites",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(context, "Invalid backup file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) scanMusic()
    }

    DisposableEffect(controller) {
        if (controller == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {

                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int
                ) {
                    currentTitle =
                        mediaItem?.mediaMetadata?.title?.toString()
                            ?: "Nothing playing"

                    currentArtist =
                        mediaItem?.mediaMetadata?.artist?.toString()
                            ?: "Unknown artist"

                    currentArtwork = mediaItem?.mediaMetadata?.artworkUri
                }
            }

            controller.addListener(listener)
            isPlaying = controller.isPlaying

            val item = controller.currentMediaItem
            if (item != null) {
                currentTitle =
                    item.mediaMetadata.title?.toString() ?: "Nothing playing"
                currentArtist =
                    item.mediaMetadata.artist?.toString() ?: "Unknown artist"
                currentArtwork = item.mediaMetadata.artworkUri
            } else {
                currentTitle = "Nothing playing"
                currentArtist = "Choose a song"
                currentArtwork = null
            }

            onDispose {
                controller.removeListener(listener)
            }
        }
    }

    val sortedTracks = remember(tracks, sortOption, recentlyPlayedMap) {
        musicRepository.sortTracks(
            tracks = tracks,
            option = sortOption,
            recentlyPlayed = recentlyPlayedMap
        )
    }

    val filteredTracks = remember(sortedTracks, search) {
        if (search.isBlank()) {
            sortedTracks
        } else {
            sortedTracks.filter {
                it.title.contains(search, ignoreCase = true) ||
                    it.artist.contains(search, ignoreCase = true) ||
                    it.album.contains(search, ignoreCase = true)
            }
        }
    }

    val queueMediaItems = remember(filteredTracks) {
        filteredTracks.map { it.toMediaItem() }
    }

    MotorolaMusicTheme(
        darkTheme = isDarkTheme,
        accentColor = accent
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = pageBackground
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .background(pageBackground)
            ) {

                if (isDarkTheme && showAmbientGlow) {
                    Box(
                        modifier = Modifier
                            .size(300.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = 130.dp, y = (-120).dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        accent.copy(alpha = 0.22f),
                                        Color.Transparent
                                    )
                                ),
                                CircleShape
                            )
                    )
                }

                when {

                    // SETTINGS
                    showSettings -> {
                        SettingsScreen(
                            isDarkTheme = isDarkTheme,
                            accent = accent,
                            themeMode = themeMode,
                            onThemeModeChange = { mode ->
                                themeMode = mode
                                preferences.edit {
                                    putString("theme_mode", mode.key)
                                    putBoolean("dark_theme", mode != AppThemeMode.LIGHT)
                                }
                            },
                            accentTheme = accentTheme,
                            onAccentThemeChange = { option ->
                                accentTheme = option
                                preferences.edit {
                                    putString("accent_theme", option.key)
                                }
                            },
                            showAmbientGlow = showAmbientGlow,
                            onShowAmbientGlowChange = { enabled ->
                                showAmbientGlow = enabled
                                preferences.edit {
                                    putBoolean("show_ambient_glow", enabled)
                                }
                            },
                            crossfadeEnabled = crossfadeEnabled,
                            crossfadeDuration = crossfadeDuration,
                            onCrossfadeEnabledChange = { enabled ->
                                crossfadeEnabled = enabled
                                crossfadeSettings.enabled = enabled
                            },
                            onCrossfadeDurationChange = { duration ->
                                crossfadeDuration = duration
                                crossfadeSettings.durationSeconds = duration
                            },
                            defaultPlaybackSpeed = defaultPlaybackSpeed,
                            onDefaultPlaybackSpeedChange = { speed ->
                                defaultPlaybackSpeed = speed
                                preferences.edit {
                                    putFloat("default_playback_speed", speed)
                                }
                                controller?.setPlaybackSpeed(speed)
                            },
                            keepScreenOn = keepScreenOn,
                            onKeepScreenOnChange = { enabled ->
                                keepScreenOn = enabled
                                preferences.edit {
                                    putBoolean("keep_screen_on", enabled)
                                }
                            },
                            minDurationMs = minDurationMs,
                            onMinDurationChange = { ms ->
                                minDurationMs = ms
                                musicRepository.setMinDurationMs(ms)
                                if (permissionGranted) scanMusic()
                            },
                            trackCount = tracks.size,
                            favoriteCount = favoriteTrackIds.size,
                            hiddenTrackCount = hiddenTrackCount,
                            onRescanLibrary = {
                                if (permissionGranted) {
                                    scanMusic()
                                    Toast.makeText(context, "Rescanning library…", Toast.LENGTH_SHORT).show()
                                } else {
                                    permissionLauncher.launch(permissionName)
                                }
                            },
                            onRestoreHiddenTracks = {
                                val restored = musicRepository.restoreHiddenTracks()
                                hiddenTrackCount = musicRepository.getHiddenTrackCount()
                                if (restored > 0 && permissionGranted) {
                                    scanMusic()
                                    Toast.makeText(
                                        context,
                                        "Restored $restored hidden ${if (restored == 1) "song" else "songs"}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onClearRecentlyPlayed = {
                                musicRepository.clearRecentlyPlayed()
                                recentlyPlayedMap = emptyMap()
                                Toast.makeText(context, "Recently played history cleared", Toast.LENGTH_SHORT).show()
                            },
                            onExportBackup = {
                                exportBackupLauncher.launch("motorola-music-backup.json")
                            },
                            onImportBackup = {
                                importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                            onBack = { showSettings = false }
                        )
                    }

                    // AUDIO VISUALIZER
                    showVisualizer && controller != null -> {
                        VisualizerScreen(
                            controller = controller,
                            onBack = { showVisualizer = false },
                            isDarkTheme = isDarkTheme,
                            accentColor = accent
                        )
                    }

                    // EQUALIZER
                    showEqualizer -> {
                        EqualizerScreen(
                            onBack = { showEqualizer = false },
                            isDarkTheme = isDarkTheme,
                            accentColor = accent
                        )
                    }

                    // PLAY QUEUE
                    showQueue && controller != null -> {
                        QueueScreen(
                            controller = controller,
                            onBack = { showQueue = false },
                            isDarkTheme = isDarkTheme,
                            accentColor = accent,
                            playlistRepository = playlistRepository
                        )
                    }

                    // NOW PLAYING
                    showNowPlaying && controller != null -> {
                        NowPlayingScreen(
                            controller = controller,
                            onBack = { showNowPlaying = false },
                            onOpenQueue = { showQueue = true },
                            isDarkTheme = isDarkTheme,
                            accentColor = accent,
                            showAmbientGlow = showAmbientGlow,
                            favoriteTrackIds = favoriteTrackIds,
                            onToggleFavorite = { trackId ->
                                val nowFav = musicRepository.toggleFavorite(trackId)
                                favoriteTrackIds = musicRepository.getFavoriteTrackIds()
                                Toast.makeText(
                                    context,
                                    if (nowFav) "Added to Favorites" else "Removed from Favorites",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }

                    // PLAYLISTS
                    selectedTab == 1 -> {
                        PlaylistScreen(
                            tracks = tracks,
                            controller = controller,
                            repository = playlistRepository,
                            onBack = { selectedTab = 0 },
                            isDarkTheme = isDarkTheme,
                            accentColor = accent,
                            favoriteTrackIds = favoriteTrackIds,
                            onToggleFavorite = { trackId ->
                                musicRepository.toggleFavorite(trackId)
                                favoriteTrackIds = musicRepository.getFavoriteTrackIds()
                            }
                        )
                    }

                    // ALBUMS, ARTISTS AND FOLDERS
                    selectedTab == 2 -> {
                        AlbumsArtistsScreen(
                            tracks = tracks,
                            controller = controller,
                            isDarkTheme = isDarkTheme,
                            accentColor = accent,
                            initialSection = exploreSection,
                            onSectionChange = { exploreSection = it },
                            favoriteTrackIds = favoriteTrackIds,
                            onTrackMore = { track ->
                                actionTrack = track
                                showTrackActions = true
                            },
                            onBack = { selectedTab = 0 },
                            onOpenVisualizer = { showVisualizer = true }
                        )
                    }

                    // MAIN LIBRARY
                    else -> {
                        BackHandler(enabled = search.isNotEmpty()) {
                            search = ""
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(pageBackground)
                                .padding(horizontal = 20.dp)
                        ) {

                            Spacer(Modifier.height(5.dp))

                            // COMPACT APP HEADER
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "MOTOROLA",
                                        color = accent,
                                        fontSize = 8.sp,
                                        letterSpacing = 2.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "MUSIC",
                                        color = primaryText,
                                        fontSize = 17.sp,
                                        letterSpacing = 1.8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                HeaderAction("EQ", accent) { showEqualizer = true }
                                val timerBadge = if (timerRemainingMillis > 0L) {
                                    val mins = ((timerRemainingMillis + 59_999L) / 60_000L).coerceAtLeast(1L)
                                    "${mins}m"
                                } else {
                                    "TIMER"
                                }
                                HeaderAction(timerBadge, accent) {
                                    timerRemainingMillis = SleepTimerManager.current
                                        ?.remainingTimeMillis() ?: 0L
                                    showSleepTimer = true
                                }
                                HeaderAction("SCAN", accent) {
                                    if (permissionGranted) scanMusic()
                                    else permissionLauncher.launch(permissionName)
                                }
                                HeaderAction("SET", accent) { showSettings = true }
                            }

                            Spacer(Modifier.height(8.dp))

                            // MUSIC CATEGORY TABS
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pageSurface)
                                    .border(1.dp, divider, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 4.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LibraryCategoryTab("Tracks", selectedTab == 0, accent, primaryText, secondaryText, Modifier.weight(1f)) { selectedTab = 0 }
                                LibraryCategoryTab("Albums", selectedTab == 2 && exploreSection == 0, accent, primaryText, secondaryText, Modifier.weight(1f)) {
                                    exploreSection = 0
                                    selectedTab = 2
                                }
                                LibraryCategoryTab("Artists", selectedTab == 2 && exploreSection == 1, accent, primaryText, secondaryText, Modifier.weight(1f)) {
                                    exploreSection = 1
                                    selectedTab = 2
                                }
                                LibraryCategoryTab("Playlists", selectedTab == 1, accent, primaryText, secondaryText, Modifier.weight(1f)) { selectedTab = 1 }
                            }

                            Spacer(Modifier.height(8.dp))

                            // COMPACT SEARCH
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(51.dp),
                                placeholder = {
                                    Text(
                                        "Search songs, artists, albums",
                                        color = secondaryText,
                                        fontSize = 12.sp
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
                                    cursorColor = accent
                                )
                            )

                            Spacer(Modifier.height(12.dp))

                            // TRACK COUNT / LIBRARY SORT & STATUS
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "TRACKS  ·  ${filteredTracks.size}",
                                    color = primaryText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                )

                                if (loading) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "SCANNING…",
                                        color = accent,
                                        fontSize = 8.sp,
                                        letterSpacing = 1.sp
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
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable { showSortMenu = true }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "⇅  ${sortOption.shortLabel}",
                                            color = accent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = showSortMenu,
                                        onDismissRequest = { showSortMenu = false },
                                        modifier = Modifier.background(pageSurface)
                                    ) {
                                        TrackSortOption.entries.forEach { option ->
                                            val isSelected = option == sortOption
                                            DropdownMenuItem(
                                                text = {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = option.label,
                                                            color = if (isSelected) accent else primaryText,
                                                            fontSize = 13.sp,
                                                            fontWeight = if (isSelected) {
                                                                FontWeight.SemiBold
                                                            } else {
                                                                FontWeight.Normal
                                                            },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        if (isSelected) {
                                                            Spacer(Modifier.width(12.dp))
                                                            Text(
                                                                "✓",
                                                                color = accent,
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    sortOption = option
                                                    preferences.edit()
                                                        .putString("library_sort_option", option.key)
                                                        .apply()
                                                    showSortMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            when {

                                !permissionGranted -> {
                                    EmptyLibrary(
                                        title = "Your music is waiting",
                                        message = "Allow access to scan audio on your device.",
                                        buttonText = "Allow access",
                                        modifier = Modifier.weight(1f),
                                        titleColor = primaryText,
                                        messageColor = secondaryText,
                                        accent = accent,
                                        onClick = {
                                            permissionLauncher.launch(permissionName)
                                        }
                                    )
                                }

                                loading -> {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(color = accent)
                                    }
                                }

                                filteredTracks.isEmpty() -> {
                                    EmptyLibrary(
                                        title = if (tracks.isEmpty()) {
                                            "No music found"
                                        } else {
                                            "No matching songs"
                                        },
                                        message = if (tracks.isEmpty()) {
                                            "Scan your device after adding music."
                                        } else {
                                            "Try another search."
                                        },
                                        buttonText = "Scan again",
                                        modifier = Modifier.weight(1f),
                                        titleColor = primaryText,
                                        messageColor = secondaryText,
                                        accent = accent,
                                        onClick = { scanMusic() }
                                    )
                                }

                                else -> {
                                    LazyColumn(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(9.dp),
                                        contentPadding = PaddingValues(bottom = 12.dp)
                                    ) {
                                        itemsIndexed(
                                            filteredTracks,
                                            key = { _, track -> track.id }
                                        ) { index, track ->

                                            SongRow(
                                                track = track,
                                                titleColor = primaryText,
                                                subtitleColor = secondaryText,
                                                tileColor = pageSurface,
                                                durationColor = secondaryText,
                                                artworkBackground = pageSurfaceVariant,
                                                isFavorite = track.id in favoriteTrackIds,
                                                accentColor = accent,
                                                onClick = {
                                                    controller?.let { player ->
                                                        player.setMediaItems(
                                                            queueMediaItems,
                                                            index,
                                                            0L
                                                        )
                                                        player.prepare()
                                                        player.play()
                                                    }
                                                },
                                                onMore = {
                                                    actionTrack = track
                                                    showTrackActions = true
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // MINI PLAYER
                            if (controller != null) {
                                MiniPlayer(
                                    title = currentTitle,
                                    artist = currentArtist,
                                    artwork = currentArtwork,
                                    isPlaying = isPlaying,
                                    progress = miniProgress,
                                    titleColor = primaryText,
                                    subtitleColor = secondaryText,
                                    tileColor = pageSurface,
                                    accent = accent,
                                    onOpen = {
                                        if (controller.currentMediaItem != null) {
                                            showNowPlaying = true
                                        }
                                    },
                                    onPrevious = {
                                        controller.seekToPreviousMediaItem()
                                    },
                                    onPlayPause = {
                                        if (controller.isPlaying) {
                                            controller.pause()
                                        } else {
                                            if (controller.playbackState == Player.STATE_IDLE) {
                                                controller.prepare()
                                            }
                                            controller.play()
                                        }
                                    },
                                    onNext = {
                                        controller.seekToNextMediaItem()
                                    }
                                )
                            }

                            // BOTTOM NAVIGATION
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 7.dp, bottom = 5.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(pageSurface)
                                    .border(1.dp, divider, RoundedCornerShape(20.dp))
                                    .padding(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val selectedNavBackground = accent.copy(
                                    alpha = if (isDarkTheme) 0.20f else 0.14f
                                )
                                BottomNavItem(
                                    title = "Library",
                                    symbol = "♫",
                                    selected = selectedTab == 0,
                                    modifier = Modifier.weight(1f),
                                    accent = accent,
                                    textColor = primaryText,
                                    mutedColor = secondaryText,
                                    selectedBackground = selectedNavBackground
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
                                    selectedBackground = selectedNavBackground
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
                                    selectedBackground = selectedNavBackground
                                ) {
                                    selectedTab = 2
                                }
                            }
                        }
                    }
                }

                // SONG ACTIONS
                if (showTrackActions && actionTrack != null) {
                    val currentActionTrack = actionTrack!!
                    val isFav = currentActionTrack.id in favoriteTrackIds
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
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    currentActionTrack.artist,
                                    color = secondaryText,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(10.dp))

                                if (controller != null) {
                                    TextButton(
                                        onClick = {
                                            val item = currentActionTrack.toMediaItem()
                                            if (controller.mediaItemCount == 0) {
                                                controller.setMediaItem(item)
                                                controller.prepare()
                                                controller.play()
                                            } else {
                                                val insertIdx = (controller.currentMediaItemIndex + 1)
                                                    .coerceIn(0, controller.mediaItemCount)
                                                controller.addMediaItem(insertIdx, item)
                                            }
                                            Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT).show()
                                            showTrackActions = false
                                            actionTrack = null
                                        }
                                    ) {
                                        Text("Play Next", color = accent)
                                    }

                                    TextButton(
                                        onClick = {
                                            val item = currentActionTrack.toMediaItem()
                                            if (controller.mediaItemCount == 0) {
                                                controller.setMediaItem(item)
                                                controller.prepare()
                                                controller.play()
                                            } else {
                                                controller.addMediaItem(item)
                                            }
                                            Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                                            showTrackActions = false
                                            actionTrack = null
                                        }
                                    ) {
                                        Text("Add to Queue", color = accent)
                                    }
                                }

                                TextButton(
                                    onClick = {
                                        showTrackActions = false
                                        showAddToPlaylistDialog = true
                                    }
                                ) {
                                    Text("Add to Playlist", color = accent)
                                }

                                TextButton(
                                    onClick = {
                                        val nowFav = musicRepository.toggleFavorite(currentActionTrack.id)
                                        favoriteTrackIds = musicRepository.getFavoriteTrackIds()
                                        Toast.makeText(
                                            context,
                                            if (nowFav) "Added to Favorites" else "Removed from Favorites",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        showTrackActions = false
                                        actionTrack = null
                                    }
                                ) {
                                    Text(
                                        if (isFav) "Remove from Favorites" else "Add to Favorites",
                                        color = accent
                                    )
                                }

                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            musicRepository.removeFromLibrary(currentActionTrack.id)
                                            hiddenTrackCount = musicRepository.getHiddenTrackCount()
                                            tracks = musicRepository.loadTracks()
                                            Toast.makeText(
                                                context,
                                                "Removed from library",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        showTrackActions = false
                                        actionTrack = null
                                    }
                                ) {
                                    Text("Remove from Library", color = secondaryText)
                                }
                                TextButton(
                                    onClick = {
                                        showTrackActions = false
                                        showDeleteConfirmation = true
                                    }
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
                                }
                            ) { Text("Close", color = accent) }
                        }
                    )
                }

                if (showAddToPlaylistDialog && actionTrack != null) {
                    val targetTrack = actionTrack!!
                    val availablePlaylists = remember(targetTrack.id) {
                        playlistRepository.getPlaylists()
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
                                        fontSize = 12.sp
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
                                                    playlistRepository.addTrack(playlist.id, targetTrack.id)
                                                    Toast.makeText(
                                                        context,
                                                        if (alreadyIn) "Already in ${playlist.name}" else "Added to ${playlist.name}",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                    showAddToPlaylistDialog = false
                                                    actionTrack = null
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                playlist.name,
                                                color = primaryText,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                if (alreadyIn) "✓" else "${playlist.trackIds.size}",
                                                color = accent,
                                                fontSize = 12.sp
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
                                        unfocusedLabelColor = secondaryText
                                    )
                                )
                            }
                        },
                        confirmButton = {
                            if (inlineNewPlaylist.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        playlistRepository.createPlaylistWithTracks(
                                            inlineNewPlaylist.trim(),
                                            listOf(targetTrack.id)
                                        )
                                        Toast.makeText(
                                            context,
                                            "Created & added to ${inlineNewPlaylist.trim()}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        showAddToPlaylistDialog = false
                                        actionTrack = null
                                    }
                                ) { Text("Create & Add", color = accent) }
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    showAddToPlaylistDialog = false
                                    actionTrack = null
                                }
                            ) { Text("Cancel", color = secondaryText) }
                        }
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
                                color = secondaryText
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    val track = actionTrack
                                    showDeleteConfirmation = false
                                    actionTrack = null
                                    if (track != null) deleteTrack(track)
                                }
                            ) { Text("Delete", color = Color(0xFFE57373)) }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    showDeleteConfirmation = false
                                    actionTrack = null
                                }
                            ) { Text("Cancel", color = accent) }
                        }
                    )
                }

                // SLEEP TIMER
                if (showSleepTimer) {
                    SleepTimerDialog(
                        remainingMillis = timerRemainingMillis,
                        onStart = { minutes ->
                            SleepTimerManager.current?.let { timer ->
                                timer.startTimer(minutes * 60_000L) { remaining ->
                                    timerRemainingMillis = remaining
                                }
                                timerRemainingMillis = minutes * 60_000L
                            }
                        },
                        onCancel = {
                            SleepTimerManager.current?.cancelTimer()
                            timerRemainingMillis = 0L
                        },
                        onDismiss = {
                            showSleepTimer = false
                        },
                        timerAvailable = SleepTimerManager.current != null,
                        darkTheme = isDarkTheme,
                        accent = accent
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeroCard(
    songCount: Int,
    artistCount: Int,
    currentTitle: String,
    currentArtist: String,
    currentArtwork: android.net.Uri?,
    hasCurrentTrack: Boolean,
    accent: Color,
    titleColor: Color,
    subtitleColor: Color,
    darkTheme: Boolean,
    onContinue: () -> Unit
) {
    val cardShape = RoundedCornerShape(26.dp)
    val base = if (darkTheme) Color(0xFF171321) else Color(0xFFF0EAF8)
    val secondary = if (darkTheme) Color(0xFF29203A) else Color(0xFFE6DDF1)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = if (darkTheme) 0.30f else 0.20f),
                        base,
                        secondary
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.22f), cardShape)
            .clickable(enabled = hasCurrentTrack, onClick = onContinue)
            .padding(17.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "YOUR MUSIC SPACE",
                color = accent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.8.sp
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = "Made for\nyour music.",
                color = titleColor,
                fontSize = 25.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(
                        songCount.toString(),
                        color = titleColor,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("SONGS", color = subtitleColor, fontSize = 8.sp, letterSpacing = 1.sp)
                }
                Spacer(Modifier.width(20.dp))
                Column {
                    Text(
                        artistCount.toString(),
                        color = titleColor,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("ARTISTS", color = subtitleColor, fontSize = 8.sp, letterSpacing = 1.sp)
                }
            }
            if (hasCurrentTrack) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("▶", color = accent, fontSize = 10.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "CONTINUE LISTENING",
                        color = accent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(RoundedCornerShape(21.dp))
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.42f), secondary)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (currentArtwork != null && hasCurrentTrack) {
                AsyncImage(
                    model = currentArtwork,
                    contentDescription = "Currently playing album artwork",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("♫", color = titleColor, fontSize = 49.sp)
                    Text(
                        "MOTOROLA MUSIC",
                        color = titleColor.copy(alpha = 0.8f),
                        fontSize = 7.sp,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }

    if (hasCurrentTrack) {
        Spacer(Modifier.height(6.dp))
        Text(
            "Playing: $currentTitle${if (currentArtist.isNotBlank()) " · $currentArtist" else ""}",
            color = subtitleColor,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryCategoryTab(
    label: String,
    selected: Boolean,
    accent: Color,
    textColor: Color,
    mutedColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) accent else mutedColor,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeaderAction(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 6.dp)
    ) {
        Text(
            label,
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp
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
    accentColor: Color = Purple,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(tileColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = track.albumArtUri,
            contentDescription = track.album,
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(artworkBackground),
            contentScale = ContentScale.Crop
        )

        Spacer(Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                track.title,
                color = titleColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(3.dp))

            Text(
                track.artist,
                color = subtitleColor,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isFavorite) {
            Text(
                "♥",
                color = accentColor,
                fontSize = 12.sp,
                modifier = Modifier.padding(end = 6.dp)
            )
        }

        Text(
            formatDuration(track.duration),
            color = durationColor,
            fontSize = 10.sp
        )

        IconButton(
            onClick = onMore,
            modifier = Modifier.size(34.dp)
        ) {
            Text("⋮", color = subtitleColor, fontSize = 22.sp)
        }
    }
}

@Composable
private fun MiniPlayer(
    title: String,
    artist: String,
    artwork: android.net.Uri?,
    isPlaying: Boolean,
    progress: Float,
    titleColor: Color,
    subtitleColor: Color,
    tileColor: Color,
    accent: Color,
    onOpen: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val cardShape = RoundedCornerShape(23.dp)
    var dragDelta by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.20f),
                        tileColor,
                        tileColor.copy(alpha = 0.96f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = accent.copy(alpha = 0.22f),
                shape = cardShape
            )
            .pointerInput(onNext, onPrevious) {
                detectHorizontalDragGestures(
                    onDragStart = { dragDelta = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragDelta += dragAmount
                    },
                    onDragEnd = {
                        when {
                            dragDelta < -70f -> onNext()
                            dragDelta > 70f -> onPrevious()
                        }
                        dragDelta = 0f
                    },
                    onDragCancel = { dragDelta = 0f }
                )
            }
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.15f))
            ) {
                AsyncImage(
                    model = artwork,
                    contentDescription = "Current album artwork",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                if (artwork == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("♫", color = accent, fontSize = 28.sp)
                    }
                }
            }

            Spacer(Modifier.width(9.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpen)
            ) {
                Text(
                    "NOW PLAYING",
                    color = accent,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    title,
                    color = titleColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    artist,
                    color = subtitleColor,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onPrevious, modifier = Modifier.size(35.dp)) {
                Text("⏮", color = titleColor, fontSize = 17.sp)
            }

            Box(
                modifier = Modifier
                    .size(43.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(accent, accent.copy(alpha = 0.72f))
                        )
                    )
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isPlaying) "Ⅱ" else "▶",
                    color = onAccentColor(accent),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            IconButton(onClick = onNext, modifier = Modifier.size(35.dp)) {
                Text("⏭", color = titleColor, fontSize = 17.sp)
            }
        }

        if (progress > 0f) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = accent,
                trackColor = accent.copy(alpha = 0.14f)
            )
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
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(
                if (selected) selectedBackground else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            symbol,
            color = if (selected) accent else mutedColor,
            fontSize = 18.sp
        )
        Text(
            title,
            color = if (selected) textColor else mutedColor,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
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
    onClick: () -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "♫",
                color = accent,
                fontSize = 42.sp
            )
            Spacer(Modifier.height(12.dp))
            Text(
                title,
                color = titleColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                message,
                color = messageColor,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccentColor(accent)
                )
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
    accent: Color = if (darkTheme) Purple else LightPurple
) {
    var customMinutes by remember { mutableStateOf("30") }

    val dialogText = if (darkTheme) Color.White else LightText
    val dialogMuted = if (darkTheme) Muted else LightMuted
    val dialogBackground = if (darkTheme) {
        SurfaceDark
    } else {
        Color.White
    }
    val dialogAccent = accent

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
        title = {
            Text("Sleep Timer", color = dialogText)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (remainingMillis > 0L) {
                    Text("Playback stops in", color = dialogMuted)
                    Text(
                        countdown,
                        color = dialogAccent,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        "Choose when playback should stop.",
                        color = dialogMuted
                    )
                }

                if (!timerAvailable) {
                    Text(
                        "Start playing a song before setting a timer.",
                        color = Color(0xFFFF8F9A),
                        fontSize = 12.sp
                    )
                }

                Text(
                    "QUICK TIMER",
                    color = dialogMuted,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    listOf(15L, 30L, 45L, 60L).forEach { duration ->
                        TextButton(
                            onClick = { onStart(duration) },
                            enabled = timerAvailable,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("${duration}m", color = dialogAccent)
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
                        focusedBorderColor = dialogAccent,
                        unfocusedBorderColor = dialogMuted,
                        focusedLabelColor = dialogAccent,
                        unfocusedLabelColor = dialogMuted,
                        cursorColor = dialogAccent
                    )
                )

                Button(
                    onClick = {
                        customMinutes.toLongOrNull()?.let {
                            if (it in 1L..1440L) onStart(it)
                        }
                    },
                    enabled = timerAvailable &&
                            (customMinutes.toLongOrNull()?.let {
                                it in 1L..1440L
                            } == true),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = dialogAccent,
                        contentColor = Color.White
                    )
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
                Text("Close", color = dialogAccent)
            }
        }
    )
}

private data class CollectionDetail(
    val title: String,
    val subtitle: String,
    val artwork: android.net.Uri?,
    val tracks: List<MusicTrack>
)

@Composable
private fun AlbumsArtistsScreen(
    tracks: List<MusicTrack>,
    controller: MediaController?,
    isDarkTheme: Boolean,
    accentColor: Color = if (isDarkTheme) Purple else LightPurple,
    initialSection: Int = 0,
    onSectionChange: (Int) -> Unit = {},
    favoriteTrackIds: Set<Long> = emptySet(),
    onTrackMore: (MusicTrack) -> Unit = {},
    onBack: () -> Unit,
    onOpenVisualizer: () -> Unit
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

    val background = if (isDarkTheme) Background else LightBackground
    val surface = if (isDarkTheme) SurfaceDark else LightSurface
    val surfaceVariant = if (isDarkTheme) SurfaceLight else LightSurfaceVariant
    val textColor = if (isDarkTheme) Color.White else LightText
    val mutedColor = if (isDarkTheme) Muted else LightMuted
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
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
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
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(surface)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (currentDetail.artwork != null) {
                        AsyncImage(
                            model = currentDetail.artwork,
                            contentDescription = currentDetail.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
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
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        currentDetail.subtitle,
                        color = mutedColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { playTracks(currentDetail.tracks, 0, shuffle = false) },
                    enabled = controller != null && currentDetail.tracks.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("▶  Play All", fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = { playTracks(currentDetail.tracks, 0, shuffle = true) },
                    enabled = controller != null && currentDetail.tracks.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("🔀  Shuffle", color = accent, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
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
                        onMore = { onTrackMore(song) }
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
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "YOUR COLLECTION",
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    "Explore",
                    color = textColor,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.SemiBold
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
                    fontSize = 13.sp
                )
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = textColor,
                unfocusedTextColor = textColor,
                focusedBorderColor = accent,
                unfocusedBorderColor = mutedColor.copy(alpha = 0.3f),
                cursorColor = accent
            )
        )
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(surface, RoundedCornerShape(15.dp))
                .padding(4.dp)
        ) {
            listOf("Albums", "Artists", "Folders").forEachIndexed { index, label ->
                val selected = selectedSection == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selected) accent.copy(alpha = 0.22f)
                            else Color.Transparent
                        )
                        .clickable {
                            selectedSection = index
                            onSectionChange(index)
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (selected) accent else mutedColor,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp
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
                    fontWeight = FontWeight.SemiBold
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
                        contentPadding = PaddingValues(bottom = 18.dp)
                    ) {
                        itemsIndexed(
                            visibleAlbums,
                            key = { _, entry -> "${entry.first.first}_${entry.first.second}" }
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
                                        tracks = albumTracks
                                    )
                                }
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
                    fontWeight = FontWeight.SemiBold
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
                        contentPadding = PaddingValues(bottom = 18.dp)
                    ) {
                        itemsIndexed(
                            visibleArtists,
                            key = { _, entry -> entry.first }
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
                                        tracks = artistTracks
                                    )
                                }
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
                    fontWeight = FontWeight.SemiBold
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
                        contentPadding = PaddingValues(bottom = 18.dp)
                    ) {
                        itemsIndexed(
                            visibleFolders,
                            key = { _, entry -> entry.first.first }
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
                                        tracks = folderTracks
                                    )
                                }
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
    artwork: android.net.Uri?,
    title: String,
    subtitle: String,
    surface: Color,
    textColor: Color,
    mutedColor: Color,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(surface)
            .clickable(onClick = onClick)
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = artwork,
            contentDescription = title,
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = 0.12f)),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                color = mutedColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
