package org.sonorahq.sonora.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class LocalPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<Long>,
    val createdAt: Long = System.currentTimeMillis(),
    val sourceFolder: String? = null,
)

/**
 * Persists user-created and auto-imported folder playlists in `filesDir/local_playlists.json`.
 */
class LocalPlaylistStore(context: Context) {
    private val file = File(context.filesDir, "local_playlists.json")
    private val dismissedFile = File(context.filesDir, "local_playlists_dismissed.json")

    private val dismissedFolders = mutableSetOf<String>()
    private val _playlists = MutableStateFlow<List<LocalPlaylist>>(emptyList())
    val playlists: StateFlow<List<LocalPlaylist>> = _playlists.asStateFlow()

    init {
        loadDismissed()
        _playlists.value = load()
    }

    private fun loadDismissed() {
        if (!dismissedFile.exists()) return
        runCatching {
            val arr = JSONArray(dismissedFile.readText())
            for (i in 0 until arr.length()) {
                dismissedFolders += arr.getString(i)
            }
        }
    }

    private fun saveDismissed() {
        runCatching {
            val arr = JSONArray()
            dismissedFolders.forEach { arr.put(it) }
            dismissedFile.writeText(arr.toString())
        }
    }

    private fun load(): List<LocalPlaylist> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val name = obj.optString("name").ifBlank { "Untitled Playlist" }
                    val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    val sourceFolder = obj.optString("sourceFolder", "").ifBlank { null }
                    val tracksJson = obj.optJSONArray("trackIds") ?: JSONArray()
                    val ids = buildList {
                        for (j in 0 until tracksJson.length()) {
                            add(tracksJson.getLong(j))
                        }
                    }
                    add(
                        LocalPlaylist(
                            id = id,
                            name = name,
                            trackIds = ids,
                            createdAt = createdAt,
                            sourceFolder = sourceFolder,
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun save(list: List<LocalPlaylist>) {
        _playlists.value = list
        runCatching {
            val arr = JSONArray()
            list.forEach { pl ->
                val obj = JSONObject().apply {
                    put("id", pl.id)
                    put("name", pl.name)
                    put("createdAt", pl.createdAt)
                    if (pl.sourceFolder != null) put("sourceFolder", pl.sourceFolder)
                    put("trackIds", JSONArray().apply { pl.trackIds.forEach { put(it) } })
                }
                arr.put(obj)
            }
            file.writeText(arr.toString())
        }
    }

    /**
     * Imports detected non-album Music subfolders as playlists and keeps them up to date
     * without duplicating existing playlists or recreating ones the user explicitly deleted.
     */
    fun syncFolderPlaylists(detected: List<DetectedFolderPlaylist>) {
        if (detected.isEmpty()) return
        val current = _playlists.value.toMutableList()
        var changed = false

        for (folder in detected) {
            if (folder.folderKey in dismissedFolders) continue
            val existingIdx = current.indexOfFirst {
                it.sourceFolder == folder.folderKey ||
                    (it.sourceFolder == null && it.name.equals(folder.name, ignoreCase = true))
            }
            if (existingIdx >= 0) {
                val existing = current[existingIdx]
                val existingSet = existing.trackIds.toSet()
                val missing = folder.trackIds.filterNot { it in existingSet }
                if (missing.isNotEmpty() || existing.sourceFolder == null) {
                    current[existingIdx] = existing.copy(
                        sourceFolder = folder.folderKey,
                        trackIds = existing.trackIds + missing,
                    )
                    changed = true
                }
            } else {
                current += LocalPlaylist(
                    id = UUID.randomUUID().toString(),
                    name = folder.name,
                    trackIds = folder.trackIds,
                    sourceFolder = folder.folderKey,
                )
                changed = true
            }
        }

        if (changed) {
            save(current)
        }
    }

    fun create(name: String, initialTrackIds: List<Long> = emptyList()): LocalPlaylist {
        val pl = LocalPlaylist(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "New Playlist" },
            trackIds = initialTrackIds.distinct(),
        )
        save(listOf(pl) + _playlists.value)
        return pl
    }

    fun rename(playlistId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        save(_playlists.value.map { if (it.id == playlistId) it.copy(name = trimmed) else it })
    }

    fun delete(playlistId: String) {
        val target = _playlists.value.firstOrNull { it.id == playlistId }
        if (target?.sourceFolder != null) {
            dismissedFolders += target.sourceFolder
            saveDismissed()
        }
        save(_playlists.value.filterNot { it.id == playlistId })
    }

    fun addTracks(playlistId: String, trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        save(
            _playlists.value.map { pl ->
                if (pl.id == playlistId) {
                    val existing = pl.trackIds.toSet()
                    val toAdd = trackIds.filterNot { it in existing }
                    pl.copy(trackIds = pl.trackIds + toAdd)
                } else pl
            }
        )
    }

    fun removeTrackAt(playlistId: String, index: Int) {
        save(
            _playlists.value.map { pl ->
                if (pl.id == playlistId && index in pl.trackIds.indices) {
                    pl.copy(trackIds = pl.trackIds.toMutableList().apply { removeAt(index) })
                } else pl
            }
        )
    }

    fun moveTrack(playlistId: String, fromIndex: Int, toIndex: Int) {
        save(
            _playlists.value.map { pl ->
                if (pl.id == playlistId && fromIndex in pl.trackIds.indices && toIndex in pl.trackIds.indices) {
                    val list = pl.trackIds.toMutableList()
                    val moved = list.removeAt(fromIndex)
                    list.add(toIndex, moved)
                    pl.copy(trackIds = list)
                } else pl
            }
        )
    }
}
