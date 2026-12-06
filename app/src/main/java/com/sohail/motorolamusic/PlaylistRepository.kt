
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

    fun createPlaylist(name: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return

        val playlists = getPlaylists().toMutableList()

        if (playlists.any { it.name.equals(cleanName, ignoreCase = true) }) {
            return
        }

        playlists.add(
            Playlist(
                id = java.util.UUID.randomUUID().toString(),
                name = cleanName,
                trackIds = emptyList()
            )
        )

        savePlaylists(playlists)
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
}
