package com.sohail.motorolamusic

import android.Manifest
import android.app.RecoverableSecurityException
import android.widget.Toast
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Background = Color(0xFF000000)
private val SurfaceDark = Color(0xFF0D0D12)
private val SurfaceLight = Color(0xFF15151D)
private val Purple = Color(0xFFB58CFF)
private val Muted = Color(0xFFA19BAF)
private val DividerColor = Color.White.copy(alpha = 0.07f)

private val LightBackground = Color(0xFFF6F4FA)
private val LightSurface = Color.White
private val LightSurfaceVariant = Color(0xFFECE7F3)
private val LightText = Color(0xFF211B2B)
private val LightMuted = Color(0xFF716A7B)
private val LightPurple = Color(0xFF7546A8)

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
    var showNowPlaying by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showVisualizer by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var actionTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var showTrackActions by remember { mutableStateOf(false) }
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

    var isDarkTheme by remember {
        mutableStateOf(preferences.getBoolean("dark_theme", true))
    }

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

    val accent =
        if (isDarkTheme) Purple else LightPurple

    val divider =
        if (isDarkTheme) DividerColor else Color(0xFFE2DCE9)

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

    var recentlyPlayedMap by remember {
        mutableStateOf(musicRepository.getRecentlyPlayedTimestamps())
    }

    DisposableEffect(musicRepository) {
        val libraryPrefs = context.applicationContext.getSharedPreferences(
            "motorola_music_library",
            Context.MODE_PRIVATE
        )
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "recently_played_json") {
                recentlyPlayedMap = musicRepository.getRecentlyPlayedTimestamps()
            }
        }
        libraryPrefs.registerOnSharedPreferenceChangeListener(listener)
        recentlyPlayedMap = musicRepository.getRecentlyPlayedTimestamps()
        onDispose {
            libraryPrefs.unregisterOnSharedPreferenceChangeListener(listener)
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
        if (result.resultCode == android.app.Activity.RESULT_OK) {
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
        filteredTracks.map { song ->
            MediaItem.Builder()
                .setUri(song.contentUri)
                .setMediaId(song.id.toString())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist)
                        .setAlbumTitle(song.album)
                        .setArtworkUri(song.albumArtUri)
                        .build()
                )
                .build()
        }
    }

    MaterialTheme(
        colorScheme = if (isDarkTheme) {
            darkColorScheme(
                primary = Purple,
                background = pageBackground,
                surface = pageSurface,
                onBackground = primaryText,
                onSurface = primaryText
            )
        } else {
            lightColorScheme(
                primary = LightPurple,
                background = pageBackground,
                surface = pageSurface,
                onBackground = primaryText,
                onSurface = primaryText
            )
        }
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

                if (isDarkTheme) {
                    Box(
                        modifier = Modifier
                            .size(300.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = 130.dp, y = (-120).dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        Color(0x332B1450),
                                        Color.Transparent
                                    )
                                ),
                                CircleShape
                            )
                    )
                }

                when {

                    // AUDIO VISUALIZER
                    showVisualizer && controller != null -> {
                        VisualizerScreen(
                            controller = controller,
                            onBack = { showVisualizer = false },
                            isDarkTheme = isDarkTheme
                        )
                    }

                    // EQUALIZER
                    showEqualizer -> {
                        EqualizerScreen(
                            onBack = { showEqualizer = false },
                            isDarkTheme = isDarkTheme
                        )
                    }

                    // PLAY QUEUE
                    showQueue && controller != null -> {
                        QueueScreen(
                            controller = controller,
                            onBack = { showQueue = false },
                            isDarkTheme = isDarkTheme
                        )
                    }

                    // NOW PLAYING
                    showNowPlaying && controller != null -> {
                        NowPlayingScreen(
                            controller = controller,
                            onBack = { showNowPlaying = false },
                            onOpenQueue = { showQueue = true },
                            isDarkTheme = isDarkTheme
                        )
                    }

                    // PLAYLISTS
                    selectedTab == 1 -> {
                        PlaylistScreen(
                            tracks = tracks,
                            controller = controller,
                            repository = playlistRepository,
                            onBack = { selectedTab = 0 },
                            isDarkTheme = isDarkTheme
                        )
                    }

                    // ALBUMS AND ARTISTS
                    selectedTab == 2 -> {
                        AlbumsArtistsScreen(
                            tracks = tracks,
                            controller = controller,
                            isDarkTheme = isDarkTheme,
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
                                HeaderAction("TIMER", accent) {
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
                                    .background(pageSurface, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 4.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LibraryCategoryTab("Tracks", selectedTab == 0, accent, primaryText, secondaryText, Modifier.weight(1f)) { selectedTab = 0 }
                                LibraryCategoryTab("Albums", selectedTab == 2, accent, primaryText, secondaryText, Modifier.weight(1f)) { selectedTab = 2 }
                                LibraryCategoryTab("Artists", selectedTab == 2, accent, primaryText, secondaryText, Modifier.weight(1f)) { selectedTab = 2 }
                                LibraryCategoryTab("Playlists", selectedTab == 1, accent, primaryText, secondaryText, Modifier.weight(1f)) { selectedTab = 1 }
                            }

                            Spacer(Modifier.height(8.dp))

                            // COMPACT SEARCH
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(51.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(pageSurface),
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
                                    focusedBorderColor = accent.copy(alpha = 0.6f),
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
                                    .background(
                                        pageSurface,
                                        RoundedCornerShape(20.dp)
                                    )
                                    .padding(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BottomNavItem(
                                    title = "Library",
                                    symbol = "♫",
                                    selected = selectedTab == 0,
                                    modifier = Modifier.weight(1f),
                                    accent = accent,
                                    textColor = primaryText,
                                    mutedColor = secondaryText,
                                    selectedBackground = if (isDarkTheme) {
                                        Color(0xFF352747)
                                    } else {
                                        Color(0xFFF0E8FA)
                                    }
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
                                    selectedBackground = if (isDarkTheme) {
                                        Color(0xFF352747)
                                    } else {
                                        Color(0xFFF0E8FA)
                                    }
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
                                    selectedBackground = if (isDarkTheme) {
                                        Color(0xFF352747)
                                    } else {
                                        Color(0xFFF0E8FA)
                                    }
                                ) {
                                    selectedTab = 2
                                }
                            }
                        }
                    }
                }

                // SONG ACTIONS
                if (showTrackActions && actionTrack != null) {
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
                                    actionTrack?.title.orEmpty(),
                                    color = primaryText,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(8.dp))
                                TextButton(
                                    onClick = {
                                        val track = actionTrack ?: return@TextButton
                                        scope.launch {
                                            musicRepository.removeFromLibrary(track.id)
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
                                    Text("Remove from Library", color = accent)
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

                // SETTINGS
                if (showSettings) {
                    SettingsDialog(
                        isDarkTheme = isDarkTheme,
                        onThemeChange = { dark ->
                            isDarkTheme = dark
                            preferences.edit()
                                .putBoolean("dark_theme", dark)
                                .apply()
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
                        onDismiss = { showSettings = false }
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
                        darkTheme = isDarkTheme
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

    Row(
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
            .clickable(onClick = onOpen)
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
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        }

        IconButton(onClick = onNext, modifier = Modifier.size(35.dp)) {
            Text("⏭", color = titleColor, fontSize = 17.sp)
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
                    contentColor = Color.White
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
    darkTheme: Boolean
) {
    var customMinutes by remember { mutableStateOf("30") }

    val dialogText = if (darkTheme) Color.White else LightText
    val dialogMuted = if (darkTheme) Muted else LightMuted
    val dialogBackground = if (darkTheme) {
        Color(0xFF211A2D)
    } else {
        Color.White
    }
    val dialogAccent = if (darkTheme) Purple else LightPurple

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

@Composable
private fun SettingsDialog(
    isDarkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    crossfadeEnabled: Boolean,
    crossfadeDuration: Int,
    onCrossfadeEnabledChange: (Boolean) -> Unit,
    onCrossfadeDurationChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val dialogBackground =
        if (isDarkTheme) Color(0xFF211A2D) else Color.White

    val dialogText =
        if (isDarkTheme) Color.White else LightText

    val dialogMuted =
        if (isDarkTheme) Muted else LightMuted

    val dialogAccent =
        if (isDarkTheme) Purple else LightPurple

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogBackground,
        title = {
            Text(
                "Settings",
                color = dialogText,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "APPEARANCE",
                    color = dialogMuted,
                    fontSize = 11.sp,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.Bold
                )

                ThemeChoiceRow(
                    title = "Dark theme",
                    subtitle = "AMOLED black with purple accents",
                    selected = isDarkTheme,
                    dark = isDarkTheme,
                    onClick = { onThemeChange(true) }
                )

                ThemeChoiceRow(
                    title = "Light theme",
                    subtitle = "Bright surfaces with clear contrast",
                    selected = !isDarkTheme,
                    dark = isDarkTheme,
                    onClick = { onThemeChange(false) }
                )

                HorizontalDivider(
                    color = dialogMuted.copy(alpha = 0.25f)
                )

                Text(
                    "PLAYBACK",
                    color = dialogMuted,
                    fontSize = 11.sp,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Crossfade",
                            color = dialogText,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Smooth transition between songs",
                            color = dialogMuted,
                            fontSize = 11.sp
                        )
                    }

                    Switch(
                        checked = crossfadeEnabled,
                        onCheckedChange = onCrossfadeEnabledChange
                    )
                }

                Text(
                    "CROSSFADE DURATION",
                    color = dialogMuted,
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Duration",
                        color = dialogText,
                        fontSize = 12.sp
                    )
                    Text(
                        "$crossfadeDuration seconds",
                        color = dialogAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                Slider(
                    value = crossfadeDuration.toFloat(),
                    onValueChange = {
                        onCrossfadeDurationChange(it.toInt())
                    },
                    valueRange = 2f..12f,
                    steps = 9,
                    enabled = crossfadeEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = dialogAccent,
                        activeTrackColor = dialogAccent
                    )
                )

                Text(
                    "Crossfade playback will be activated in the playback engine update.",
                    color = dialogMuted,
                    fontSize = 10.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = dialogAccent)
            }
        }
    )
}

@Composable
private fun ThemeChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    dark: Boolean,
    onClick: () -> Unit
) {
    val textColor = if (dark) Color.White else LightText
    val mutedColor = if (dark) Muted else LightMuted

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) {
                    if (dark) Color(0xFF382A4B) else Color(0xFFF0E8FA)
                } else {
                    Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = textColor,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(3.dp))
            Text(
                subtitle,
                color = mutedColor,
                fontSize = 11.sp
            )
        }

        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = if (dark) Purple else LightPurple
            )
        )
    }
}


@Composable
private fun AlbumsArtistsScreen(
    tracks: List<MusicTrack>,
    controller: MediaController?,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onOpenVisualizer: () -> Unit
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    var searchText by remember { mutableStateOf("") }

    BackHandler {
        if (searchText.isNotEmpty()) {
            searchText = ""
        } else {
            onBack()
        }
    }

    val background = if (isDarkTheme) Background else LightBackground
    val surface = if (isDarkTheme) SurfaceDark else LightSurface
    val textColor = if (isDarkTheme) Color.White else LightText
    val mutedColor = if (isDarkTheme) Muted else LightMuted
    val accent = if (isDarkTheme) Purple else LightPurple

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

    fun playTracks(groupTracks: List<MusicTrack>) {
        val player = controller ?: return
        if (groupTracks.isEmpty()) return
        val mediaItems = groupTracks.map { song ->
            MediaItem.Builder()
                .setMediaId(song.id.toString())
                .setUri(song.contentUri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist)
                        .setAlbumTitle(song.album)
                        .setArtworkUri(song.albumArtUri)
                        .build()
                )
                .build()
        }
        player.setMediaItems(mediaItems, 0, 0L)
        player.prepare()
        player.play()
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
                    "Albums & Artists",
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
                    if (selectedSection == 0) "Search albums" else "Search artists",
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
            listOf("Albums", "Artists").forEachIndexed { index, label ->
                val selected = selectedSection == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selected) accent.copy(alpha = 0.22f)
                            else Color.Transparent
                        )
                        .clickable { selectedSection = index }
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

        if (selectedSection == 0) {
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
                        CollectionItem(
                            artwork = first.albumArtUri,
                            title = first.album.ifBlank { "Unknown album" },
                            subtitle = "${first.artist} • ${albumTracks.size} songs",
                            surface = surface,
                            textColor = textColor,
                            mutedColor = mutedColor,
                            accent = accent,
                            onClick = { playTracks(albumTracks) }
                        )
                    }
                }
            }
        } else {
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
                        CollectionItem(
                            artwork = first.albumArtUri,
                            title = artistName,
                            subtitle = "${artistTracks.size} songs • $albumCount albums",
                            surface = surface,
                            textColor = textColor,
                            mutedColor = mutedColor,
                            accent = accent,
                            onClick = { playTracks(artistTracks) }
                        )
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
