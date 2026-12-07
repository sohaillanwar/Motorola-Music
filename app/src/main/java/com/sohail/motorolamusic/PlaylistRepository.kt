
package com.sohail.motorolamusic

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PlaylistRepository(context: Context) {

    private val preferences = context.getSharedPreferences(
        "motorola_music_playlists",
        Context.MODE_PRIVATE
    )

    data class Playlist(
        val id: String,
        val name: String,
        val trackIds: List<Long>
    )

    fun getPlaylists(): List<Playlist> {
        val saved = preferences.getString("playlists", "[]") ?: "[]"
        val result = mutableListOf<Playlist>()

        try {
            val array = JSONArray(saved)

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val ids = item.getJSONArray("trackIds")
                val trackIds = mutableListOf<Long>()

                for (j in 0 until ids.length()) {
                    trackIds.add(ids.getLong(j))
                }

                result.add(
                    Playlist(
                        id = item.getString("id"),
                        name = item.getString("name"),
                        trackIds = trackIds
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return result
    }

    private fun savePlaylists(playlists: List<Playlist>) {
        val array = JSONArray()

        playlists.forEach { playlist ->
            val ids = JSONArray()
            playlist.trackIds.forEach { ids.put(it) }

            array.put(
                JSONObject().apply {
                    put("id", playlist.id)
                    put("name", playlist.name)
                    put("trackIds", ids)
                }
            )
        }

        preferences.edit()
            .putString("playlists", array.toString())
            .apply()
    }

    fun createPlaylist(name: String): Boolean {
        return createPlaylistWithTracks(name, emptyList())
    }

    fun createPlaylistWithTracks(name: String, trackIds: List<Long>): Boolean {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return false

        val playlists = getPlaylists().toMutableList()

        if (playlists.any { it.name.equals(cleanName, ignoreCase = true) }) {
            return false
        }

        playlists.add(
            Playlist(
                id = java.util.UUID.randomUUID().toString(),
                name = cleanName,
                trackIds = trackIds.distinct()
            )
        )

        savePlaylists(playlists)
        return true
    }

    fun renamePlaylist(id: String, newName: String): Boolean {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return false

        val playlists = getPlaylists()
        if (playlists.any { it.id != id && it.name.equals(cleanName, ignoreCase = true) }) {
            return false
        }

        val updated = playlists.map { playlist ->
            if (playlist.id == id) {
                playlist.copy(name = cleanName)
            } else {
                playlist
            }
        }
        savePlaylists(updated)
        return true
    }

    fun deletePlaylist(id: String) {
        savePlaylists(getPlaylists().filterNot { it.id == id })
    }

    fun addTrack(playlistId: String, trackId: Long) {
        val updated = getPlaylists().map { playlist ->
            if (playlist.id == playlistId &&
                trackId !in playlist.trackIds
            ) {
                playlist.copy(trackIds = playlist.trackIds + trackId)
            } else {
                playlist
            }
        }

        savePlaylists(updated)
    }

    fun removeTrack(playlistId: String, trackId: Long) {
        val updated = getPlaylists().map { playlist ->
            if (playlist.id == playlistId) {
                playlist.copy(
                    trackIds = playlist.trackIds.filterNot { it == trackId }
                )
            } else {
                playlist
            }
        }

        savePlaylists(updated)
    }

    fun moveTrack(playlistId: String, fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        val updated = getPlaylists().map { playlist ->
            if (playlist.id == playlistId &&
                fromIndex in playlist.trackIds.indices &&
                toIndex in playlist.trackIds.indices
            ) {
                val mutable = playlist.trackIds.toMutableList()
                val moved = mutable.removeAt(fromIndex)
                mutable.add(toIndex, moved)
                playlist.copy(trackIds = mutable)
            } else {
                playlist
            }
        }
        savePlaylists(updated)
    }

    fun exportLibraryJson(favoriteTrackIds: Set<Long>): String {
        val root = JSONObject()
        root.put("version", 1)

        val favArray = JSONArray()
        favoriteTrackIds.sorted().forEach { favArray.put(it) }
        root.put("favorites", favArray)

        val playlistArray = JSONArray()
        getPlaylists().forEach { playlist ->
            val ids = JSONArray()
            playlist.trackIds.forEach { ids.put(it) }
            playlistArray.put(
                JSONObject().apply {
                    put("name", playlist.name)
                    put("trackIds", ids)
                }
            )
        }
        root.put("playlists", playlistArray)
        return root.toString(2)
    }

    fun importLibraryJson(
        rawJson: String,
        onAddFavorites: (List<Long>) -> Int
    ): Pair<Int, Int> {
        val root = JSONObject(rawJson)
        val favIds = mutableListOf<Long>()
        val favArray = root.optJSONArray("favorites")
        if (favArray != null) {
            for (i in 0 until favArray.length()) {
                val id = favArray.optLong(i, -1L)
                if (id > 0L) favIds.add(id)
            }
        }
        val favAdded = onAddFavorites(favIds)

        val existing = getPlaylists().toMutableList()
        var playlistsImported = 0
        val playlistArray = root.optJSONArray("playlists")
        if (playlistArray != null) {
            for (i in 0 until playlistArray.length()) {
                val obj = playlistArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isBlank()) continue

                val idsArray = obj.optJSONArray("trackIds")
                val importedIds = mutableListOf<Long>()
                if (idsArray != null) {
                    for (j in 0 until idsArray.length()) {
                        val id = idsArray.optLong(j, -1L)
                        if (id > 0L) importedIds.add(id)
                    }
                }

                val existingIndex = existing.indexOfFirst {
                    it.name.equals(name, ignoreCase = true)
                }
                if (existingIndex >= 0) {
                    val current = existing[existingIndex]
                    val merged = (current.trackIds + importedIds).distinct()
                    if (merged.size != current.trackIds.size) {
                        existing[existingIndex] = current.copy(trackIds = merged)
                        playlistsImported++
                    }
                } else {
                    existing.add(
                        Playlist(
                            id = java.util.UUID.randomUUID().toString(),
                            name = name,
                            trackIds = importedIds.distinct()
                        )
                    )
                    playlistsImported++
                }
            }
        }
        if (playlistsImported > 0) {
            savePlaylists(existing)
        }
        return playlistsImported to favAdded
    }
}
