
package com.sohail.motorolamusic

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import com.sohail.motorolamusic.ui.theme.onAccentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NowPlayingScreen(
    controller: MediaController,
    onBack: () -> Unit,
    onOpenQueue: () -> Unit,
    isDarkTheme: Boolean = true,
    accentColor: Color = if (isDarkTheme) Color(0xFFB58CFF) else Color(0xFF7546A8),
    showAmbientGlow: Boolean = true,
    favoriteTrackIds: Set<Long> = emptySet(),
    onToggleFavorite: ((Long) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lyricsRepository = remember(context) { LyricsRepository(context) }

    val background =
        if (isDarkTheme) Color(0xFF000000) else Color(0xFFF5F4F9)

    val primaryText =
        if (isDarkTheme) Color.White else Color(0xFF1B1924)

    val secondaryText =
        if (isDarkTheme) Color(0xFFA19BAF) else Color(0xFF6A6678)

    val accent = accentColor

    val panelBackground =
        if (isDarkTheme) Color(0xFF09090D) else Color.White

    val inactiveTrack =
        if (isDarkTheme) Color(0xFF2B2A35) else Color(0xFFDCD8E8)

    var title by remember { mutableStateOf("Nothing playing") }
    var artist by remember { mutableStateOf("Unknown artist") }
    var artwork by remember { mutableStateOf<Uri?>(null) }

    var playing by remember { mutableStateOf(controller.isPlaying) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }

    var shuffle by remember {
        mutableStateOf(controller.shuffleModeEnabled)
    }

    var repeat by remember {
        mutableIntStateOf(controller.repeatMode)
    }

    var currentTrackId by remember {
        mutableLongStateOf(controller.currentMediaItem?.mediaId?.toLongOrNull() ?: -1L)
    }

    var currentMediaUri by remember {
        mutableStateOf(controller.currentMediaItem?.localConfiguration?.uri)
    }

    var currentAlbum by remember {
        mutableStateOf(controller.currentMediaItem?.mediaMetadata?.albumTitle?.toString() ?: "")
    }

    var playbackSpeed by remember {
        mutableFloatStateOf(controller.playbackParameters.speed)
    }

    var showSongInfo by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var lyricsData by remember {
        mutableStateOf(LyricsData(emptyList(), false, "", LyricsSource.NONE))
    }
    var lyricsLoading by remember { mutableStateOf(false) }
    var lyricsRevision by remember { mutableIntStateOf(0) }
    var showEditLyricsDialog by remember { mutableStateOf(false) }
    var editLyricsText by remember { mutableStateOf("") }

    BackHandler {
        if (showLyrics) {
            showLyrics = false
        } else {
            onBack()
        }
    }

    val importLyricsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && currentTrackId > 0L) {
            scope.launch {
                val importedText = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                            it.readText()
                        }
                    } catch (_: Exception) {
                        null
                    }
                }
                if (!importedText.isNullOrBlank()) {
                    lyricsRepository.saveCustomLyrics(currentTrackId, importedText)
                    lyricsRevision++
                    Toast.makeText(context, "Lyrics imported", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Selected file is empty or unreadable", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(currentTrackId, currentMediaUri, lyricsRevision) {
        if (currentTrackId <= 0L && currentMediaUri == null) {
            lyricsData = LyricsData(emptyList(), false, "", LyricsSource.NONE)
            return@LaunchedEffect
        }
        lyricsLoading = true
        lyricsData = lyricsRepository.loadLyrics(currentTrackId, currentMediaUri)
        lyricsLoading = false
    }

    // Update current track information.
    DisposableEffect(controller) {

        fun updateTrack() {
            val item = controller.currentMediaItem
            val metadata = item?.mediaMetadata

            currentTrackId = item?.mediaId?.toLongOrNull() ?: -1L
            currentMediaUri = item?.localConfiguration?.uri
            title = metadata?.title?.toString() ?: "Nothing playing"
            artist = metadata?.artist?.toString() ?: "Unknown artist"
            currentAlbum = metadata?.albumTitle?.toString() ?: ""
            artwork = metadata?.artworkUri

            duration = controller.duration.takeIf {
                it != C.TIME_UNSET && it > 0L
            } ?: 0L

            position = controller.currentPosition.coerceAtLeast(0L)
            playing = controller.isPlaying
            shuffle = controller.shuffleModeEnabled
            repeat = controller.repeatMode
            playbackSpeed = controller.playbackParameters.speed
        }

        val listener = object : Player.Listener {

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onMediaItemTransition(
                mediaItem: MediaItem?,
                reason: Int
            ) {
                updateTrack()
            }

            override fun onPlaybackStateChanged(state: Int) {
                updateTrack()
            }

            override fun onShuffleModeEnabledChanged(enabled: Boolean) {
                shuffle = enabled
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                repeat = repeatMode
            }
        }

        controller.addListener(listener)
        updateTrack()

        onDispose {
            controller.removeListener(listener)
        }
    }

    // Playback progress updates (tighter cadence when synced lyrics are visible).
    LaunchedEffect(controller, playing, showLyrics, lyricsData.isSynced) {
        position = controller.currentPosition.coerceAtLeast(0L)
        val initialDuration = controller.duration
        if (initialDuration != C.TIME_UNSET && initialDuration > 0L) {
            duration = initialDuration
        }

        val pollDelayMs = if (showLyrics && lyricsData.isSynced) 200L else 500L
        while (playing) {
            if (!dragging) {
                position = controller.currentPosition.coerceAtLeast(0L)
            }

            val currentDuration = controller.duration

            if (currentDuration != C.TIME_UNSET && currentDuration > 0L) {
                duration = currentDuration
            }

            delay(pollDelayMs)
        }
    }

    // Artwork animation.
    val artworkTransition =
        rememberInfiniteTransition(label = "artwork_animation")

    val artworkScale by artworkTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "artwork_scale"
    )

    val artworkRotation by artworkTransition.animateFloat(
        initialValue = -0.8f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(5000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "artwork_rotation"
    )

    val progress = if (duration > 0L) {
        position.coerceIn(0L, duration).toFloat()
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
    ) {

        // Blurred album artwork background.
        Crossfade(
            targetState = artwork,
            animationSpec = tween(800),
            label = "background_artwork_transition"
        ) { currentArtwork ->

            if (currentArtwork != null) {
                AsyncImage(
                    model = currentArtwork,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(45.dp),
                    contentScale = ContentScale.Crop
                )
            }
        }

        // Background overlay (pure black base on AMOLED dark).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (isDarkTheme) {
                            listOf(
                                Color(0xD8000000),
                                Color(0xB0000000),
                                Color(0xFA000000)
                            )
                        } else {
                            listOf(
                                Color(0xDDF5F4F9),
                                Color(0xCFF5F4F9),
                                Color(0xF5F5F4F9)
                            )
                        }
                    )
                )
        )

        // Ambient accent glow.
        if (isDarkTheme && showAmbientGlow) {
            Box(
                modifier = Modifier
                    .size(330.dp)
                    .align(Alignment.TopCenter)
                    .offset(y = (-100).dp)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                accent.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        ),
                        CircleShape
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 25.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Spacer(Modifier.height(18.dp))

            // Header with Lyrics & Queue buttons.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {

                TextButton(onClick = onBack) {
                    Text(
                        "‹ Back",
                        color = accent,
                        fontSize = 17.sp
                    )
                }

                Spacer(Modifier.weight(1f))

                Text(
                    "NOW PLAYING",
                    color = accent,
                    fontSize = 10.sp,
                    letterSpacing = 2.4.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.weight(1f))

                val hasLyrics = lyricsData.lines.isNotEmpty()
                TextButton(
                    onClick = { showLyrics = !showLyrics },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        when {
                            showLyrics -> "ART"
                            hasLyrics -> "LYRICS •"
                            else -> "LYRICS"
                        },
                        color = if (showLyrics || hasLyrics) accent else secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                TextButton(
                    onClick = onOpenQueue,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        "QUEUE",
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.weight(0.7f))

            // Album artwork or Lyrics viewer.
            val activeLineIndex = remember(lyricsData, position) {
                if (lyricsData.isSynced) {
                    LrcParser.findActiveLineIndex(lyricsData.lines, position)
                } else {
                    -1
                }
            }
            val lyricsListState = rememberLazyListState()

            LaunchedEffect(activeLineIndex, showLyrics) {
                if (showLyrics && activeLineIndex >= 0 && activeLineIndex < lyricsData.lines.size) {
                    val targetIdx = (activeLineIndex - 2).coerceAtLeast(0)
                    lyricsListState.animateScrollToItem(targetIdx)
                }
            }

            if (showLyrics) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(30.dp))
                        .background(panelBackground.copy(alpha = if (isDarkTheme) 0.94f else 0.96f))
                        .border(
                            1.dp,
                            accent.copy(alpha = if (isDarkTheme) 0.28f else 0.22f),
                            RoundedCornerShape(30.dp)
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                if (lyricsData.isSynced && lyricsData.source != LyricsSource.NONE) {
                                    "SYNCED · ${lyricsData.source.label}"
                                } else {
                                    lyricsData.source.label
                                },
                                color = accent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        if (currentTrackId > 0L) {
                            TextButton(
                                onClick = {
                                    importLyricsLauncher.launch(arrayOf("text/*", "*/*"))
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Import .lrc", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(
                                onClick = {
                                    editLyricsText = lyricsData.rawText
                                    showEditLyricsDialog = true
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Edit", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (lyricsRepository.hasCustomLyrics(currentTrackId)) {
                                TextButton(
                                    onClick = {
                                        lyricsRepository.clearCustomLyrics(currentTrackId)
                                        lyricsRevision++
                                        Toast.makeText(context, "Custom lyrics cleared", Toast.LENGTH_SHORT).show()
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Reset", color = Color(0xFFFF7A85), fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    when {
                        lyricsLoading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = accent)
                            }
                        }

                        lyricsData.lines.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("♪", color = accent, fontSize = 36.sp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "No embedded or .lrc lyrics found",
                                    color = primaryText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Place a matching .lrc file next to the song, or import / paste lyrics below.",
                                    color = secondaryText,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center
                                )
                                if (currentTrackId > 0L) {
                                    Spacer(Modifier.height(14.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                importLyricsLauncher.launch(arrayOf("text/*", "*/*"))
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Import .lrc", color = accent, fontSize = 12.sp)
                                        }
                                        Button(
                                            onClick = {
                                                editLyricsText = ""
                                                showEditLyricsDialog = true
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = accent,
                                                contentColor = onAccentColor(accent)
                                            )
                                        ) {
                                            Text("Paste Lyrics", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            LazyColumn(
                                state = lyricsListState,
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                itemsIndexed(lyricsData.lines) { idx, line ->
                                    val isActive = lyricsData.isSynced && idx == activeLineIndex
                                    val isPast = lyricsData.isSynced && activeLineIndex >= 0 && idx < activeLineIndex
                                    val lineColor = when {
                                        !lyricsData.isSynced -> primaryText.copy(alpha = 0.92f)
                                        isActive -> accent
                                        isPast -> secondaryText.copy(alpha = 0.55f)
                                        else -> primaryText.copy(alpha = 0.72f)
                                    }
                                    val ts = line.timestampMs
                                    Text(
                                        text = line.text,
                                        color = lineColor,
                                        fontSize = if (isActive) 17.sp else 14.sp,
                                        lineHeight = if (isActive) 23.sp else 20.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .then(
                                                if (ts != null) {
                                                    Modifier.clickable {
                                                        controller.seekTo(ts)
                                                        position = ts
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .background(
                                                if (isActive) accent.copy(alpha = 0.12f)
                                                else Color.Transparent
                                            )
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .graphicsLayer {
                            scaleX = if (playing) artworkScale else 1f
                            scaleY = if (playing) artworkScale else 1f
                            rotationZ = if (playing) artworkRotation else 0f
                        }
                        .background(
                            Brush.linearGradient(
                                if (isDarkTheme) {
                                    listOf(
                                        accent.copy(alpha = 0.22f),
                                        Color(0xFF09090D),
                                        accent.copy(alpha = 0.14f)
                                    )
                                } else {
                                    listOf(
                                        accent.copy(alpha = 0.16f),
                                        Color.White,
                                        accent.copy(alpha = 0.12f)
                                    )
                                }
                            ),
                            RoundedCornerShape(30.dp)
                        )
                        .border(
                            1.dp,
                            if (isDarkTheme) {
                                accent.copy(alpha = 0.24f)
                            } else {
                                accent.copy(alpha = 0.20f)
                            },
                            RoundedCornerShape(30.dp)
                        )
                        .padding(10.dp)
                ) {

                    Crossfade(
                        targetState = artwork,
                        animationSpec = tween(650),
                        label = "album_artwork_transition"
                    ) { currentArtwork ->

                        if (currentArtwork != null) {
                            AsyncImage(
                                model = currentArtwork,
                                contentDescription = "Album artwork",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(23.dp))
                                    .background(panelBackground),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(23.dp))
                                    .background(
                                        Brush.linearGradient(
                                            if (isDarkTheme) {
                                                listOf(
                                                    accent.copy(alpha = 0.22f),
                                                    Color(0xFF050508),
                                                    accent.copy(alpha = 0.12f)
                                                )
                                            } else {
                                                listOf(
                                                    accent.copy(alpha = 0.18f),
                                                    Color(0xFFF3F2F7),
                                                    accent.copy(alpha = 0.12f)
                                                )
                                            }
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "♫",
                                    fontSize = 100.sp,
                                    color = if (isDarkTheme) Color.White.copy(alpha = 0.85f) else accent
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            // Song title, artist, favorite, speed & info.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        color = primaryText,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(7.dp))

                    Text(
                        artist,
                        color = accent,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onToggleFavorite != null && currentTrackId > 0L) {
                    val isFav = currentTrackId in favoriteTrackIds
                    IconButton(onClick = { onToggleFavorite(currentTrackId) }) {
                        Text(
                            if (isFav) "♥" else "♡",
                            color = if (isFav) accent else secondaryText,
                            fontSize = 24.sp
                        )
                    }
                }

                TextButton(
                    onClick = {
                        val nextSpeed = when {
                            playbackSpeed < 0.9f -> 1.0f
                            playbackSpeed < 1.15f -> 1.25f
                            playbackSpeed < 1.4f -> 1.5f
                            else -> 0.8f
                        }
                        playbackSpeed = nextSpeed
                        controller.setPlaybackSpeed(nextSpeed)
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        "${playbackSpeed}x",
                        color = if (playbackSpeed != 1.0f) accent else secondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = { showSongInfo = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Text("ⓘ", color = secondaryText, fontSize = 18.sp)
                }
            }

            Spacer(Modifier.height(22.dp))

            // Playback progress slider.
            Slider(
                value = progress,
                onValueChange = {
                    dragging = true
                    position = it.toLong()
                },
                onValueChangeFinished = {
                    controller.seekTo(position)
                    dragging = false
                },
                valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
                enabled = duration > 0L,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = inactiveTrack
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Current time and total duration.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {

                Text(
                    formatNowPlayingDuration(position),
                    color = secondaryText,
                    fontSize = 11.sp
                )

                Text(
                    formatNowPlayingDuration(duration),
                    color = secondaryText,
                    fontSize = 11.sp
                )
            }

            Spacer(Modifier.height(25.dp))

            // Playback controls.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            if (isDarkTheme) {
                                listOf(
                                    accent.copy(alpha = 0.16f),
                                    Color(0xEE09090D),
                                    accent.copy(alpha = 0.16f)
                                )
                            } else {
                                listOf(
                                    accent.copy(alpha = 0.10f),
                                    Color.White,
                                    accent.copy(alpha = 0.10f)
                                )
                            }
                        ),
                        RoundedCornerShape(28.dp)
                    )
                    .border(
                        1.dp,
                        if (isDarkTheme) {
                            Color.White.copy(alpha = 0.16f)
                        } else {
                            accent.copy(alpha = 0.15f)
                        },
                        RoundedCornerShape(28.dp)
                    )
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {

                // Shuffle.
                TextButton(
                    onClick = {
                        controller.shuffleModeEnabled =
                            !controller.shuffleModeEnabled
                    }
                ) {
                    Text(
                        "🔀",
                        fontSize = 19.sp,
                        color = if (shuffle) accent else secondaryText
                    )
                }

                // Previous.
                IconButton(
                    onClick = {
                        controller.seekToPreviousMediaItem()
                    }
                ) {
                    Text(
                        "⏮",
                        color = primaryText,
                        fontSize = 25.sp
                    )
                }

                // Play / Pause.
                Button(
                    onClick = {
                        if (controller.isPlaying) {
                            controller.pause()
                        } else {
                            if (controller.playbackState == Player.STATE_IDLE) {
                                controller.prepare()
                            }
                            controller.play()
                        }
                    },
                    modifier = Modifier.size(66.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccentColor(accent)
                    ),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        if (playing) "Ⅱ" else "▶",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Next.
                IconButton(
                    onClick = {
                        controller.seekToNextMediaItem()
                    }
                ) {
                    Text(
                        "⏭",
                        color = primaryText,
                        fontSize = 25.sp
                    )
                }

                // Repeat.
                TextButton(
                    onClick = {
                        controller.repeatMode = when (controller.repeatMode) {
                            Player.REPEAT_MODE_OFF ->
                                Player.REPEAT_MODE_ALL

                            Player.REPEAT_MODE_ALL ->
                                Player.REPEAT_MODE_ONE

                            else ->
                                Player.REPEAT_MODE_OFF
                        }
                    }
                ) {
                    Text(
                        when (repeat) {
                            Player.REPEAT_MODE_ONE -> "🔂"
                            Player.REPEAT_MODE_ALL -> "🔁"
                            else -> "↻"
                        },
                        fontSize = 19.sp,
                        color = if (repeat != Player.REPEAT_MODE_OFF) {
                            accent
                        } else {
                            secondaryText
                        }
                    )
                }
            }

            Spacer(Modifier.weight(0.8f))

            Text(
                "MOTOROLA MUSIC",
                color = secondaryText.copy(alpha = 0.75f),
                fontSize = 10.sp,
                letterSpacing = 4.sp
            )

            Spacer(Modifier.height(25.dp))
        }

        if (showSongInfo) {
            AlertDialog(
                onDismissRequest = { showSongInfo = false },
                containerColor = panelBackground,
                title = {
                    Text("Track details", color = primaryText, fontWeight = FontWeight.SemiBold)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Title: $title", color = primaryText, fontSize = 13.sp)
                        Text("Artist: $artist", color = secondaryText, fontSize = 13.sp)
                        if (currentAlbum.isNotBlank()) {
                            Text("Album: $currentAlbum", color = secondaryText, fontSize = 13.sp)
                        }
                        Text(
                            "Duration: ${formatNowPlayingDuration(duration)}",
                            color = secondaryText,
                            fontSize = 13.sp
                        )
                        Text(
                            "Playback speed: ${playbackSpeed}x",
                            color = secondaryText,
                            fontSize = 13.sp
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSongInfo = false }) {
                        Text("Close", color = accent)
                    }
                }
            )
        }

        if (showEditLyricsDialog && currentTrackId > 0L) {
            AlertDialog(
                onDismissRequest = { showEditLyricsDialog = false },
                containerColor = panelBackground,
                title = {
                    Text("Edit Lyrics", color = primaryText, fontWeight = FontWeight.SemiBold)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Paste plain text or timed [mm:ss.xx] LRC lines.",
                            color = secondaryText,
                            fontSize = 11.sp
                        )
                        OutlinedTextField(
                            value = editLyricsText,
                            onValueChange = { editLyricsText = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 260.dp),
                            placeholder = {
                                Text("[00:12.00]First line...", color = secondaryText, fontSize = 12.sp)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = primaryText,
                                unfocusedTextColor = primaryText,
                                focusedBorderColor = accent,
                                unfocusedBorderColor = secondaryText.copy(alpha = 0.4f),
                                cursorColor = accent
                            )
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            lyricsRepository.saveCustomLyrics(currentTrackId, editLyricsText)
                            lyricsRevision++
                            showEditLyricsDialog = false
                            Toast.makeText(context, "Lyrics saved", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Save", color = accent, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEditLyricsDialog = false }) {
                        Text("Cancel", color = secondaryText)
                    }
                }
            )
        }
    }
}

// Format milliseconds as minutes:seconds.
private fun formatNowPlayingDuration(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L

    return "%d:%02d".format(minutes, seconds)
}
