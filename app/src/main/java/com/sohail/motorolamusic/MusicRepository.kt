
package com.sohail.motorolamusic

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class MusicTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val contentUri: Uri,
    val albumId: Long,
    val albumArtUri: Uri
)

class MusicRepository(private val context: Context) {

    private val preferences = context.getSharedPreferences(
        "motorola_music_library",
        Context.MODE_PRIVATE
    )

    suspend fun loadTracks(): List<MusicTrack> =
        withContext(Dispatchers.IO) {

            val hiddenIds = preferences.getStringSet(
                "hidden_track_ids",
                emptySet()
            )?.toSet() ?: emptySet()

            val tracks = mutableListOf<MusicTrack>()

            val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.ALBUM_ID
            )

            val selection =
                "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND " +
                        "${MediaStore.Audio.Media.DURATION} > 0"

            val sortOrder =
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->

                val idColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media._ID
                )
                val titleColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.TITLE
                )
                val artistColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.ARTIST
                )
                val albumColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.ALBUM
                )
                val durationColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.DURATION
                )
                val albumIdColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.ALBUM_ID
                )

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)

                    // Skip songs removed from this app's library.
                    if (id.toString() in hiddenIds) continue

                    val albumId = cursor.getLong(albumIdColumn)

                    val trackUri = ContentUris.withAppendedId(
                        collection,
                        id
                    )

                    val albumArtUri = Uri.parse(
                        "content://media/external/audio/albumart/$albumId"
                    )

                    tracks.add(
                        MusicTrack(
                            id = id,
                            title = cursor.getString(titleColumn)
                                ?: "Unknown title",
                            artist = cursor.getString(artistColumn)
                                ?: "Unknown artist",
                            album = cursor.getString(albumColumn)
                                ?: "Unknown album",
                            duration = cursor.getLong(durationColumn),
                            contentUri = trackUri,
                            albumId = albumId,
                            albumArtUri = albumArtUri
                        )
                    )
                }
            }

            tracks
        }

    suspend fun removeFromLibrary(trackId: Long) =
        withContext(Dispatchers.IO) {
            val hiddenIds = preferences.getStringSet(
                "hidden_track_ids",
                emptySet()
            )?.toMutableSet() ?: mutableSetOf()

            hiddenIds.add(trackId.toString())

            preferences.edit()
                .putStringSet("hidden_track_ids", hiddenIds)
                .apply()
        }
}
