
package com.sohail.motorolamusic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import coil.compose.AsyncImage

@Composable
fun PlaylistScreen(
    tracks: List<MusicTrack>,
    controller: MediaController?,
    repository: PlaylistRepository,
    onBack: () -> Unit,
    isDarkTheme: Boolean = true
) {
    val background = if (isDarkTheme) Color(0xFF000000) else Color(0xFFF6F4FA)
    val surface = if (isDarkTheme) Color(0xFF14121B) else Color.White
    val secondarySurface = if (isDarkTheme) Color(0xFF0D0D12) else Color(0xFFEDE7F5)
    val primaryText = if (isDarkTheme) Color.White else Color(0xFF14121B)
    val muted = if (isDarkTheme) Color(0xFFA19BAF) else Color(0xFF716A7B)
    val accent = if (isDarkTheme) Color(0xFFB58CFF) else Color(0xFF7546A8)

    var playlists by remember {
        mutableStateOf(repository.getPlaylists())
    }

    var selectedPlaylistId by remember {
        mutableStateOf<String?>(null)
    }

    var showCreateDialog by remember {
        mutableStateOf(false)
    }

    var newPlaylistName by remember {
        mutableStateOf("")
    }

    fun refresh() {
        playlists = repository.getPlaylists()
    }

    val selectedPlaylist = remember(playlists, selectedPlaylistId) {
        playlists.find { it.id == selectedPlaylistId }
    }

    val tracksById = remember(tracks) {
        tracks.associateBy { it.id }
    }

    val playlistTracks = remember(selectedPlaylist, tracksById) {
        selectedPlaylist?.trackIds?.mapNotNull { id -> tracksById[id] } ?: emptyList()
    }

    val addableTracks = remember(tracks, selectedPlaylist) {
        if (selectedPlaylist == null) {
            emptyList()
        } else {
            val existingIds = selectedPlaylist.trackIds.toHashSet()
            tracks.filter { it.id !in existingIds }
        }
    }

    val playlistMediaItems = remember(playlistTracks) {
        playlistTracks.map { song ->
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

    BackHandler {
        if (selectedPlaylistId != null) {
            selectedPlaylistId = null
        } else {
            onBack()
        }
    }

    fun playFrom(index: Int) {
        val player = controller ?: return
        if (index !in playlistMediaItems.indices) return

        player.setMediaItems(playlistMediaItems, index, 0L)
        player.prepare()
        player.play()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    if (selectedPlaylistId != null) {
                        selectedPlaylistId = null
                    } else {
                        onBack()
                    }
                }
            ) {
                Text("‹ BACK", color = accent)
            }

            Spacer(Modifier.weight(1f))

            Text(
                "MOTOROLA MUSIC",
                color = accent,
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(20.dp))

        if (selectedPlaylist == null) {
            Text(
                "Your Playlists",
                color = primaryText,
                fontSize = 30.sp,
                fontWeight = FontWeight.Light
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "${playlists.size} PLAYLISTS",
                color = muted,
                fontSize = 11.sp,
                letterSpacing = 2.sp
            )

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    showCreateDialog = true
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = background
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("+  Create playlist", fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(18.dp))

            if (playlists.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No playlists yet.\nCreate your first playlist.",
                        color = muted,
                        lineHeight = 24.sp
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(playlists, key = { it.id }) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(surface, RoundedCornerShape(18.dp))
                                .clickable {
                                    selectedPlaylistId = playlist.id
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("♫", color = accent, fontSize = 30.sp)

                            Spacer(Modifier.width(14.dp))

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    playlist.name,
                                    color = primaryText,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    "${playlist.trackIds.size} songs",
                                    color = muted,
                                    fontSize = 12.sp
                                )
                            }

                            TextButton(
                                onClick = {
                                    repository.deletePlaylist(playlist.id)
                                    refresh()
                                }
                            ) {
                                Text(
                                    "DELETE",
                                    color = Color(0xFFFF7180),
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Text(
                selectedPlaylist.name,
                color = primaryText,
                fontSize = 30.sp,
                fontWeight = FontWeight.Light
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "${playlistTracks.size} SONGS",
                color = muted,
                fontSize = 11.sp,
                letterSpacing = 2.sp
            )

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    playFrom(0)
                },
                enabled = playlistTracks.isNotEmpty() && controller != null,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = background
                )
            ) {
                Text("▶  PLAY ALL")
            }

            Spacer(Modifier.height(18.dp))

            Text(
                "YOUR SONGS",
                color = muted,
                fontSize = 11.sp,
                letterSpacing = 2.sp
            )

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                itemsIndexed(playlistTracks, key = { _, song -> song.id }) { songIndex, song ->

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(surface, RoundedCornerShape(16.dp))
                            .clickable {
                                playFrom(songIndex)
                            }
                            .padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = song.albumArtUri,
                            contentDescription = song.album,
                            modifier = Modifier
                                .size(52.dp)
                                .background(secondarySurface, RoundedCornerShape(10.dp))
                        )

                        Spacer(Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                song.title,
                                color = primaryText,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                song.artist,
                                color = muted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text("▶", color = accent)

                        TextButton(
                            onClick = {
                                repository.removeTrack(
                                    selectedPlaylist.id,
                                    song.id
                                )
                                refresh()
                            }
                        ) {
                            Text("×", color = Color(0xFFFF7180), fontSize = 22.sp)
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(8.dp))

                    Text(
                        "ADD SONGS",
                        color = muted,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp
                    )

                    Spacer(Modifier.height(8.dp))
                }

                items(
                    addableTracks,
                    key = { it.id }
                ) { song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(secondarySurface, RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = song.albumArtUri,
                            contentDescription = song.album,
                            modifier = Modifier.size(43.dp)
                        )

                        Spacer(Modifier.width(10.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                song.title,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                song.artist,
                                color = muted,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }

                        TextButton(
                            onClick = {
                                repository.addTrack(selectedPlaylist.id, song.id)
                                refresh()
                            }
                        ) {
                            Text("+ ADD", color = accent, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
            },
            containerColor = surface,
            title = {
                Text("New playlist", color = primaryText)
            },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    singleLine = true,
                    label = { Text("Playlist name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = primaryText,
                        unfocusedTextColor = primaryText,
                        focusedBorderColor = accent,
                        unfocusedBorderColor = muted,
                        focusedLabelColor = accent,
                        unfocusedLabelColor = muted
                    )
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newPlaylistName.isNotBlank(),
                    onClick = {
                        repository.createPlaylist(newPlaylistName.trim())
                        newPlaylistName = ""
                        showCreateDialog = false
                        refresh()
                    }
                ) {
                    Text("CREATE", color = accent)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreateDialog = false
                    }
                ) {
                    Text("CANCEL", color = muted)
                }
            }
        )
    }
}
