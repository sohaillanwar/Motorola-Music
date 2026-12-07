package com.sohail.motorolamusic.data.local

import androidx.core.net.toUri
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sohail.motorolamusic.MusicTrack

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val contentUri: String,
    val albumId: Long,
    val albumArtUri: String,
    val dateAdded: Long,
    val folderName: String,
    val folderPath: String,
)

fun TrackEntity.toMusicTrack(): MusicTrack = MusicTrack(
    id = id,
    title = title,
    artist = artist,
    album = album,
    duration = duration,
    contentUri = contentUri.toUri(),
    albumId = albumId,
    albumArtUri = albumArtUri.toUri(),
    dateAdded = dateAdded,
    folderName = folderName,
    folderPath = folderPath,
)

fun MusicTrack.toEntity(): TrackEntity = TrackEntity(
    id = id,
    title = title,
    artist = artist,
    album = album,
    duration = duration,
    contentUri = contentUri.toString(),
    albumId = albumId,
    albumArtUri = albumArtUri.toString(),
    dateAdded = dateAdded,
    folderName = folderName,
    folderPath = folderPath,
)
