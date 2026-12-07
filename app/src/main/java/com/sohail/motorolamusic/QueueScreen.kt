
package com.sohail.motorolamusic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import coil.compose.AsyncImage

private data class QueueEntry(
    val index: Int,
    val mediaItem: MediaItem,
    val title: String,
    val artist: String,
    val artworkUri: android.net.Uri?
)

@Composable
fun QueueScreen(
    controller: MediaController,
    onBack: () -> Unit,
    isDarkTheme: Boolean = true,
    accentColor: Color = if (isDarkTheme) Color(0xFFB58CFF) else Color(0xFF7546A8),
    playlistRepository: PlaylistRepository? = null
) {
    BackHandler {
        onBack()
    }

    val background = if (isDarkTheme) {
        Color(0xFF000000)
    } else {
        Color(0xFFF5F4F9)
    }

    val primaryText = if (isDarkTheme) {
        Color.White
    } else {
        Color(0xFF1B1924)
    }

    val secondaryText = if (isDarkTheme) {
        Color(0xFFA19BAF)
    } else {
        Color(0xFF6A6678)
    }

    val accent = accentColor

    val cardBackground = if (isDarkTheme) {
        Color(0xFF09090D)
    } else {
        Color.White
    }

    var queueEntries by remember {
        mutableStateOf<List<QueueEntry>>(emptyList())
    }

    var currentIndex by remember {
        mutableIntStateOf(controller.currentMediaItemIndex)
    }

    var showClearDialog by remember {
        mutableStateOf(false)
    }

    var showSavePlaylistDialog by remember {
        mutableStateOf(false)
    }

    var savePlaylistName by remember {
        mutableStateOf("")
    }

    fun refreshQueue() {
        val updatedEntries = buildList {
            for (index in 0 until controller.mediaItemCount) {
                val item = controller.getMediaItemAt(index)
                val metadata = item.mediaMetadata

                add(
                    QueueEntry(
                        index = index,
                        mediaItem = item,
                        title = metadata.title?.toString()
                            ?: item.mediaId.ifBlank { "Unknown song" },
                        artist = metadata.artist?.toString()
                            ?: "Unknown artist",
                        artworkUri = metadata.artworkUri
                    )
                )
            }
        }

        queueEntries = updatedEntries
        currentIndex = controller.currentMediaItemIndex
    }

    DisposableEffect(controller) {
        val listener = object : Player.Listener {
            override fun onEvents(
                player: Player,
                events: Player.Events
            ) {
                if (events.containsAny(
                        Player.EVENT_TIMELINE_CHANGED,
                        Player.EVENT_PLAYBACK_STATE_CHANGED
                    )
                ) {
                    refreshQueue()
                } else if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_POSITION_DISCONTINUITY
                    )
                ) {
                    currentIndex = controller.currentMediaItemIndex
                }
            }
        }

        controller.addListener(listener)
        refreshQueue()

        onDispose {
            controller.removeListener(listener)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
    ) {
        // Header.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text(
                    "‹ Back",
                    color = accent,
                    fontSize = 16.sp
                )
            }

            Spacer(Modifier.weight(1f))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "PLAY QUEUE",
                    color = primaryText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )

                Text(
                    "${queueEntries.size} songs",
                    color = secondaryText,
                    fontSize = 11.sp
                )
            }

            Spacer(Modifier.weight(1f))

            if (playlistRepository != null) {
                TextButton(
                    onClick = {
                        savePlaylistName = ""
                        showSavePlaylistDialog = true
                    },
                    enabled = queueEntries.isNotEmpty()
                ) {
                    Text(
                        "SAVE",
                        color = if (queueEntries.isNotEmpty()) accent else secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            TextButton(
                onClick = {
                    if (queueEntries.isNotEmpty()) {
                        showClearDialog = true
                    }
                },
                enabled = queueEntries.isNotEmpty()
            ) {
                Text(
                    "CLEAR",
                    color = if (queueEntries.isNotEmpty()) {
                        Color(0xFFFF6B78)
                    } else {
                        secondaryText
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        HorizontalDivider(
            color = if (isDarkTheme) {
                Color.White.copy(alpha = 0.08f)
            } else {
                Color.Black.copy(alpha = 0.08f)
            }
        )

        if (queueEntries.isEmpty()) {
            // Empty queue.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(30.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "♫",
                        fontSize = 65.sp,
                        color = accent
                    )

                    Spacer(Modifier.height(15.dp))

                    Text(
                        "Your queue is empty",
                        color = primaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Play a song to start listening",
                        color = secondaryText,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            // Queue information.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "UP NEXT",
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )

                Spacer(Modifier.weight(1f))

                Text(
                    "Tap a song to play",
                    color = secondaryText,
                    fontSize = 11.sp
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 25.dp
                ),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(
                    items = queueEntries,
                    key = { it.index }
                ) { entry ->

                    val isCurrent = entry.index == currentIndex

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(17.dp))
                            .background(
                                if (isCurrent) {
                                    accent.copy(
                                        alpha = if (isDarkTheme) 0.16f else 0.12f
                                    )
                                } else {
                                    cardBackground
                                }
                            )
                            .border(
                                width = if (isCurrent) 1.dp else 0.dp,
                                color = if (isCurrent) {
                                    accent.copy(alpha = 0.55f)
                                } else {
                                    Color.Transparent
                                },
                                shape = RoundedCornerShape(17.dp)
                            )
                            .clickable {
                                controller.seekTo(entry.index, 0L)
                                controller.play()
                            }
                            .padding(
                                horizontal = 12.dp,
                                vertical = 11.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Song artwork.
                        Box(
                            modifier = Modifier
                                .size(53.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            accent.copy(alpha = 0.28f),
                                            Color(0xFF09090D)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (entry.artworkUri != null) {
                                AsyncImage(
                                    model = entry.artworkUri,
                                    contentDescription = "Album artwork",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    "♫",
                                    color = Color.White,
                                    fontSize = 24.sp
                                )
                            }
                        }

                        Spacer(Modifier.width(13.dp))

                        // Song details.
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                entry.title,
                                color = if (isCurrent) accent else primaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(Modifier.height(5.dp))

                            Text(
                                entry.artist,
                                color = secondaryText,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (isCurrent) {
                                Spacer(Modifier.height(4.dp))

                                Text(
                                    "NOW PLAYING",
                                    color = accent,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            }
                        }

                        // Move song up/down in queue.
                        if (queueEntries.size > 1) {
                            IconButton(
                                onClick = {
                                    if (entry.index > 0) {
                                        controller.moveMediaItem(entry.index, entry.index - 1)
                                        refreshQueue()
                                    }
                                },
                                enabled = entry.index > 0,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Text(
                                    "↑",
                                    color = if (entry.index > 0) accent else secondaryText.copy(alpha = 0.35f),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (entry.index < queueEntries.lastIndex) {
                                        controller.moveMediaItem(entry.index, entry.index + 1)
                                        refreshQueue()
                                    }
                                },
                                enabled = entry.index < queueEntries.lastIndex,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Text(
                                    "↓",
                                    color = if (entry.index < queueEntries.lastIndex) accent else secondaryText.copy(alpha = 0.35f),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Remove song.
                        IconButton(
                            onClick = {
                                controller.removeMediaItem(entry.index)
                                refreshQueue()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Text(
                                "×",
                                color = secondaryText,
                                fontSize = 24.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSavePlaylistDialog && playlistRepository != null) {
        AlertDialog(
            onDismissRequest = { showSavePlaylistDialog = false },
            containerColor = cardBackground,
            title = {
                Text(
                    "Save queue as playlist",
                    color = primaryText,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = savePlaylistName,
                    onValueChange = { savePlaylistName = it },
                    singleLine = true,
                    label = { Text("Playlist name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = primaryText,
                        unfocusedTextColor = primaryText,
                        focusedBorderColor = accent,
                        unfocusedBorderColor = secondaryText,
                        focusedLabelColor = accent,
                        unfocusedLabelColor = secondaryText
                    )
                )
            },
            confirmButton = {
                TextButton(
                    enabled = savePlaylistName.isNotBlank(),
                    onClick = {
                        val ids = queueEntries.mapNotNull { it.mediaItem.mediaId.toLongOrNull() }
                        playlistRepository.createPlaylistWithTracks(savePlaylistName.trim(), ids)
                        showSavePlaylistDialog = false
                    }
                ) {
                    Text("Save", color = accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePlaylistDialog = false }) {
                    Text("Cancel", color = secondaryText)
                }
            }
        )
    }

    // Clear queue confirmation.
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = {
                showClearDialog = false
            },
            containerColor = cardBackground,
            title = {
                Text(
                    "Clear queue?",
                    color = primaryText,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "This will remove all songs from the current playback queue.",
                    color = secondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        controller.clearMediaItems()
                        refreshQueue()
                        showClearDialog = false
                    }
                ) {
                    Text(
                        "Clear",
                        color = Color(0xFFFF6B78),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                    }
                ) {
                    Text(
                        "Cancel",
                        color = accent
                    )
                }
            }
        )
    }
}
