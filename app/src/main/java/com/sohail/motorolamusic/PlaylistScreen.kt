
package com.sohail.motorolamusic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.session.MediaController
import coil.compose.AsyncImage

private const val FAVORITES_PLAYLIST_ID = "__favorites__"

@Composable
fun PlaylistScreen(
    tracks: List<MusicTrack>,
    controller: MediaController?,
    repository: PlaylistRepository,
    onBack: () -> Unit,
    isDarkTheme: Boolean = true,
    accentColor: Color = if (isDarkTheme) Color(0xFFB58CFF) else Color(0xFF7546A8),
    favoriteTrackIds: Set<Long> = emptySet(),
    onToggleFavorite: ((Long) -> Unit)? = null
) {
    val background = if (isDarkTheme) Color(0xFF000000) else Color(0xFFF5F4F9)
    val surface = if (isDarkTheme) Color(0xFF100F17) else Color.White
    val secondarySurface = if (isDarkTheme) Color(0xFF191723) else Color(0xFFEBE9F2)
    val primaryText = if (isDarkTheme) Color.White else Color(0xFF1B1924)
    val muted = if (isDarkTheme) Color(0xFFA19BAF) else Color(0xFF6A6678)
    val accent = accentColor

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

    var showRenameDialog by remember {
        mutableStateOf(false)
    }

    var renamePlaylistText by remember {
        mutableStateOf("")
    }

    var addSearch by remember {
        mutableStateOf("")
    }

    fun refresh() {
        playlists = repository.getPlaylists()
    }

    val isFavoritesSelected = selectedPlaylistId == FAVORITES_PLAYLIST_ID

    val selectedPlaylist = remember(playlists, selectedPlaylistId) {
        if (selectedPlaylistId == FAVORITES_PLAYLIST_ID) null
        else playlists.find { it.id == selectedPlaylistId }
    }

    val tracksById = remember(tracks) {
        tracks.associateBy { it.id }
    }

    val favoriteTracks = remember(tracks, favoriteTrackIds) {
        tracks.filter { it.id in favoriteTrackIds }
    }

    val playlistTracks = remember(isFavoritesSelected, favoriteTracks, selectedPlaylist, tracksById) {
        if (isFavoritesSelected) {
            favoriteTracks
        } else {
            selectedPlaylist?.trackIds?.mapNotNull { id -> tracksById[id] } ?: emptyList()
        }
    }

    val addableTracks = remember(tracks, selectedPlaylist, addSearch) {
        if (selectedPlaylist == null) {
            emptyList()
        } else {
            val existingIds = selectedPlaylist.trackIds.toHashSet()
            tracks.filter { song ->
                song.id !in existingIds && (
                    addSearch.isBlank() ||
                        song.title.contains(addSearch, ignoreCase = true) ||
                        song.artist.contains(addSearch, ignoreCase = true)
                    )
            }
        }
    }

    val playlistMediaItems = remember(playlistTracks) {
        playlistTracks.map { it.toMediaItem() }
    }

    BackHandler {
        if (selectedPlaylistId != null) {
            selectedPlaylistId = null
            addSearch = ""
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
                        addSearch = ""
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

        if (!isFavoritesSelected && selectedPlaylist == null) {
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

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item(key = FAVORITES_PLAYLIST_ID) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(surface)
                            .border(
                                1.dp,
                                accent.copy(alpha = 0.25f),
                                RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                selectedPlaylistId = FAVORITES_PLAYLIST_ID
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("♥", color = accent, fontSize = 28.sp)

                        Spacer(Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Favorites",
                                color = primaryText,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                "${favoriteTracks.size} songs",
                                color = muted,
                                fontSize = 12.sp
                            )
                        }

                        Text("›", color = accent, fontSize = 22.sp)
                    }
                }

                if (playlists.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No custom playlists yet.\nCreate your first playlist above.",
                                color = muted,
                                lineHeight = 24.sp
                            )
                        }
                    }
                } else {
                    items(playlists, key = { it.id }) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(surface, RoundedCornerShape(18.dp))
                                .clickable {
                                    selectedPlaylistId = playlist.id
                                    addSearch = ""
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
            val headerTitle = if (isFavoritesSelected) {
                "Favorites"
            } else {
                selectedPlaylist?.name.orEmpty()
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    headerTitle,
                    color = primaryText,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Light,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (selectedPlaylist != null) {
                    TextButton(
                        onClick = {
                            renamePlaylistText = selectedPlaylist.name
                            showRenameDialog = true
                        }
                    ) {
                        Text("RENAME", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                "${playlistTracks.size} SONGS",
                color = muted,
                fontSize = 11.sp,
                letterSpacing = 2.sp
            )

            Spacer(Modifier.height(16.dp))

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

            Spacer(Modifier.height(16.dp))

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
                if (playlistTracks.isEmpty()) {
                    item {
                        Text(
                            if (isFavoritesSelected) {
                                "Tap ♥ on any song to save it to Favorites."
                            } else {
                                "No songs in this playlist yet."
                            },
                            color = muted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }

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
                                .size(50.dp)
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

                        if (selectedPlaylist != null && playlistTracks.size > 1) {
                            IconButton(
                                onClick = {
                                    if (songIndex > 0) {
                                        repository.moveTrack(selectedPlaylist.id, songIndex, songIndex - 1)
                                        refresh()
                                    }
                                },
                                enabled = songIndex > 0,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Text(
                                    "↑",
                                    color = if (songIndex > 0) accent else muted.copy(alpha = 0.35f),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (songIndex < playlistTracks.lastIndex) {
                                        repository.moveTrack(selectedPlaylist.id, songIndex, songIndex + 1)
                                        refresh()
                                    }
                                },
                                enabled = songIndex < playlistTracks.lastIndex,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Text(
                                    "↓",
                                    color = if (songIndex < playlistTracks.lastIndex) accent else muted.copy(alpha = 0.35f),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (isFavoritesSelected && onToggleFavorite != null) {
                            IconButton(
                                onClick = { onToggleFavorite(song.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Text("♥", color = accent, fontSize = 18.sp)
                            }
                        } else if (selectedPlaylist != null) {
                            TextButton(
                                onClick = {
                                    repository.removeTrack(
                                        selectedPlaylist.id,
                                        song.id
                                    )
                                    refresh()
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text("×", color = Color(0xFFFF7180), fontSize = 22.sp)
                            }
                        }
                    }
                }

                if (selectedPlaylist != null) {
                    item {
                        Spacer(Modifier.height(10.dp))

                        Text(
                            "ADD SONGS",
                            color = muted,
                            fontSize = 11.sp,
                            letterSpacing = 2.sp
                        )

                        Spacer(Modifier.height(8.dp))

                        OutlinedTextField(
                            value = addSearch,
                            onValueChange = { addSearch = it },
                            singleLine = true,
                            placeholder = {
                                Text("Search songs to add", color = muted, fontSize = 12.sp)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = primaryText,
                                unfocusedTextColor = primaryText,
                                focusedBorderColor = accent,
                                unfocusedBorderColor = muted.copy(alpha = 0.35f)
                            )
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

    if (showRenameDialog && selectedPlaylist != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = surface,
            title = { Text("Rename playlist", color = primaryText) },
            text = {
                OutlinedTextField(
                    value = renamePlaylistText,
                    onValueChange = { renamePlaylistText = it },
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
                    enabled = renamePlaylistText.isNotBlank(),
                    onClick = {
                        repository.renamePlaylist(selectedPlaylist.id, renamePlaylistText.trim())
                        showRenameDialog = false
                        refresh()
                    }
                ) {
                    Text("SAVE", color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("CANCEL", color = muted)
                }
            }
        )
    }
}

