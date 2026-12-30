package org.sonorahq.sonora.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LocalAudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val trackNumber: Int,
    val contentUri: Uri,
    val albumArtUri: Uri,
    val mimeType: String,
    val displayName: String = "",
    val relativePath: String = "",
    val folderName: String = "",
)

data class DetectedFolderPlaylist(
    val folderKey: String,
    val name: String,
    val trackIds: List<Long>,
)

data class LocalAlbumGroup(
    val key: String,
    val name: String,
    val artist: String,
    val artUri: Uri,
    val tracks: List<LocalAudioTrack>,
)

data class LocalArtistGroup(
    val key: String,
    val name: String,
    val artUri: Uri?,
    val tracks: List<LocalAudioTrack>,
)

data class AlbumBucket(
    val key: String,
    val name: String,
    val trackIds: List<Long>,
)

/**
 * Pure JVM-testable core of [groupLocalAlbums] that deduplicates albums across MediaStore's
 * folder/artist-dependent `ALBUM_ID` values and filters out playlist-folder duplicates.
 */
fun groupAlbumBucketsFromRefs(tracks: List<FolderTrackRef>): List<AlbumBucket> {
    if (tracks.isEmpty()) return emptyList()

    val playlistFolderKeys = detectFolderPlaylistsFromRefs(tracks)
        .map { it.folderKey }
        .toSet()

    val usesAlbumPrefixConvention = tracks.any {
        it.folderName.startsWith("Album - ", ignoreCase = true)
    }

    val candidates = if (usesAlbumPrefixConvention) {
        tracks.filterNot { it.relativePath.trimEnd('/') in playlistFolderKeys }
    } else {
        tracks
    }

    fun albumDisplayName(track: FolderTrackRef): String {
        if (track.folderName.startsWith("Album - ", ignoreCase = true)) {
            val fromFolder = track.folderName.substring("Album - ".length).trim()
            if (fromFolder.isNotEmpty()) return fromFolder
        }
        return track.album.trim().ifBlank { "Unknown Album" }
    }

    return candidates
        .groupBy { albumDisplayName(it).lowercase() }
        .entries
        .mapNotNull { (key, groupTracks) ->
            if (groupTracks.isEmpty()) return@mapNotNull null
            val deduped = groupTracks
                .sortedBy { if (it.relativePath.trimEnd('/') in playlistFolderKeys) 1 else 0 }
                .distinctBy { it.title.trim().lowercase() }
                .sortedWith { a, b ->
                    naturalCompare(a.displayName.ifBlank { a.title }, b.displayName.ifBlank { b.title })
                }
            AlbumBucket(
                key = key,
                name = albumDisplayName(deduped.first()),
                trackIds = deduped.map { it.id },
            )
        }
        .sortedBy { it.name.lowercase() }
}

/**
 * Groups local tracks into deduplicated albums without splitting an album across MediaStore's
 * folder/artist-dependent `ALBUM_ID` values or duplicating songs that also exist in playlist folders.
 */
fun groupLocalAlbums(tracks: List<LocalAudioTrack>): List<LocalAlbumGroup> {
    if (tracks.isEmpty()) return emptyList()

    val playlistFolderKeys = detectFolderPlaylists(tracks)
        .map { it.folderKey }
        .toSet()

    val usesAlbumPrefixConvention = tracks.any {
        it.folderName.startsWith("Album - ", ignoreCase = true)
    }

    val candidates = if (usesAlbumPrefixConvention) {
        tracks.filterNot { it.relativePath.trimEnd('/') in playlistFolderKeys }
    } else {
        tracks
    }

    fun albumDisplayName(track: LocalAudioTrack): String {
        if (track.folderName.startsWith("Album - ", ignoreCase = true)) {
            val fromFolder = track.folderName.substring("Album - ".length).trim()
            if (fromFolder.isNotEmpty()) return fromFolder
        }
        return track.album.trim().ifBlank { "Unknown Album" }
    }

    val byAlbumKey = candidates.groupBy { albumDisplayName(it).lowercase() }

    return byAlbumKey.entries.mapNotNull { (key, groupTracks) ->
        if (groupTracks.isEmpty()) return@mapNotNull null

        // Prefer non-playlist-folder copies if the same track appears twice in one album
        val deduped = groupTracks
            .sortedBy { if (it.relativePath.trimEnd('/') in playlistFolderKeys) 1 else 0 }
            .distinctBy { "${it.title.trim().lowercase()}|${it.durationMs / 1000L}" }
            .sortedWith { a, b ->
                val trackCmp = when {
                    a.trackNumber > 0 && b.trackNumber > 0 -> a.trackNumber.compareTo(b.trackNumber)
                    else -> 0
                }
                if (trackCmp != 0) trackCmp
                else naturalCompare(a.displayName.ifBlank { a.title }, b.displayName.ifBlank { b.title })
            }

        val displayName = albumDisplayName(deduped.first())
        val primaryArtist = deduped
            .groupingBy { it.artist.trim() }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            ?.ifBlank { "Unknown Artist" }
            ?: "Unknown Artist"

        LocalAlbumGroup(
            key = key,
            name = displayName,
            artist = primaryArtist,
            artUri = deduped.first().albumArtUri,
            tracks = deduped,
        )
    }.sortedBy { it.name.lowercase() }
}

/**
 * Groups local tracks by artist (case-insensitively) and removes duplicate copies of the same
 * track that appear in both an album folder and a playlist folder.
 */
fun groupLocalArtists(tracks: List<LocalAudioTrack>): List<LocalArtistGroup> {
    if (tracks.isEmpty()) return emptyList()

    val playlistFolderKeys = detectFolderPlaylists(tracks)
        .map { it.folderKey }
        .toSet()

    return tracks
        .groupBy { it.artist.trim().lowercase().ifBlank { "unknown artist" } }
        .entries
        .map { (key, list) ->
            val deduped = list
                .sortedBy { if (it.relativePath.trimEnd('/') in playlistFolderKeys) 1 else 0 }
                .distinctBy { "${it.title.trim().lowercase()}|${it.album.trim().lowercase()}" }
            LocalArtistGroup(
                key = key,
                name = deduped.first().artist.trim().ifBlank { "Unknown Artist" },
                artUri = deduped.firstOrNull()?.albumArtUri,
                tracks = deduped,
            )
        }
        .sortedBy { it.name.lowercase() }
}

/**
 * Natural sort comparator so filenames like "2 - Foo.flac" come before "10 - Bar.flac".
 */
internal fun naturalCompare(a: String, b: String): Int {
    var i = 0
    var j = 0
    while (i < a.length && j < b.length) {
        val ca = a[i]
        val cb = b[j]
        if (ca.isDigit() && cb.isDigit()) {
            var numA = 0L
            while (i < a.length && a[i].isDigit()) {
                numA = numA * 10 + (a[i] - '0')
                i++
            }
            var numB = 0L
            while (j < b.length && b[j].isDigit()) {
                numB = numB * 10 + (b[j] - '0')
                j++
            }
            if (numA != numB) return numA.compareTo(numB)
        } else {
            val diff = ca.lowercaseChar().compareTo(cb.lowercaseChar())
            if (diff != 0) return diff
            i++
            j++
        }
    }
    return a.length.compareTo(b.length)
}

/**
 * Extracts the immediate folder name from a MediaStore relative path such as
 * `"Music/PERSONA/"` -> `"PERSONA"` or `"Music/Album - CASIOPEA/"` -> `"Album - CASIOPEA"`.
 */
internal fun extractImmediateFolder(relativePath: String): String {
    val segments = relativePath
        .replace('\\', '/')
        .split('/')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (segments.isEmpty()) return ""
    val last = segments.last()
    // Ignore root generic music folders
    if (segments.size == 1 && last.equals("Music", ignoreCase = true)) return ""
    if (last.startsWith(".")) return ""
    return last
}

/**
 * Detects non-album folders inside Music directories and turns them into ordered playlists.
 *
 * A folder is treated as a playlist folder when its name does not begin with `"Album - "` AND:
 * - the library uses the `"Album - "` naming convention for albums, OR
 * - tracks in the folder span multiple distinct albums, OR
 * - the folder name does not match the embedded album metadata of its tracks.
 */
data class FolderTrackRef(
    val id: Long,
    val title: String,
    val album: String,
    val displayName: String,
    val relativePath: String,
    val folderName: String,
)

fun detectFolderPlaylists(tracks: List<LocalAudioTrack>): List<DetectedFolderPlaylist> =
    detectFolderPlaylistsFromRefs(
        tracks.map {
            FolderTrackRef(
                id = it.id,
                title = it.title,
                album = it.album,
                displayName = it.displayName,
                relativePath = it.relativePath,
                folderName = it.folderName,
            )
        }
    )

fun detectFolderPlaylistsFromRefs(tracks: List<FolderTrackRef>): List<DetectedFolderPlaylist> {
    val grouped = tracks
        .filter { it.folderName.isNotBlank() && !it.folderName.startsWith(".") }
        .groupBy { it.relativePath.trimEnd('/') to it.folderName }

    if (grouped.isEmpty()) return emptyList()

    val usesAlbumPrefixConvention = grouped.keys.any { (_, folder) ->
        folder.startsWith("Album - ", ignoreCase = true)
    }

    return grouped.entries.mapNotNull { (key, folderTracks) ->
        val (relPath, folderName) = key
        if (folderTracks.isEmpty()) return@mapNotNull null

        // Explicit album folders stay albums, not playlists
        if (folderName.startsWith("Album - ", ignoreCase = true)) {
            return@mapNotNull null
        }

        val distinctAlbums = folderTracks
            .map { it.album.trim().lowercase() }
            .filter { it.isNotEmpty() && it != "unknown album" }
            .toSet()

        val normalizedFolder = folderName.trim().lowercase()
        val matchesEmbeddedAlbum = distinctAlbums.size == 1 && (
            distinctAlbums.first() == normalizedFolder ||
                distinctAlbums.first().contains(normalizedFolder) ||
                normalizedFolder.contains(distinctAlbums.first())
            )

        val isPlaylistFolder = usesAlbumPrefixConvention ||
            distinctAlbums.size >= 2 ||
            !matchesEmbeddedAlbum

        if (!isPlaylistFolder) return@mapNotNull null

        val ordered = folderTracks.sortedWith { a, b ->
            val keyA = a.displayName.ifBlank { a.title }
            val keyB = b.displayName.ifBlank { b.title }
            naturalCompare(keyA, keyB)
        }

        DetectedFolderPlaylist(
            folderKey = relPath.ifBlank { folderName },
            name = folderName,
            trackIds = ordered.map { it.id },
        )
    }.sortedBy { it.name.lowercase() }
}

class LocalMusicRepository(private val context: Context) {
    suspend fun scanDeviceMusic(): List<LocalAudioTrack> = withContext(Dispatchers.IO) {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 5000"
        val sortOrder = "${MediaStore.Audio.Media.ARTIST} ASC, ${MediaStore.Audio.Media.ALBUM} ASC, ${MediaStore.Audio.Media.TRACK} ASC"

        val results = mutableListOf<LocalAudioTrack>()
        val artworkBase = Uri.parse("content://media/external/audio/albumart")

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                @Suppress("DEPRECATION")
                val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val albumId = cursor.getLong(albumIdCol)
                    val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol).orEmpty() else ""
                    val rawPath = when {
                        relPathCol >= 0 -> cursor.getString(relPathCol).orEmpty()
                        dataCol >= 0 -> cursor.getString(dataCol).orEmpty().substringBeforeLast('/', "")
                        else -> ""
                    }
                    val folderName = extractImmediateFolder(rawPath)

                    results += LocalAudioTrack(
                        id = id,
                        title = cursor.getString(titleCol).orEmpty().ifBlank { "Unknown Track" },
                        artist = cursor.getString(artistCol).orEmpty()
                            .takeUnless { it == "<unknown>" } ?: "Unknown Artist",
                        album = cursor.getString(albumCol).orEmpty()
                            .takeUnless { it == "<unknown>" } ?: "Unknown Album",
                        albumId = albumId,
                        durationMs = cursor.getLong(durationCol).coerceAtLeast(0L),
                        trackNumber = cursor.getInt(trackCol) % 1000,
                        contentUri = ContentUris.withAppendedId(collection, id),
                        albumArtUri = ContentUris.withAppendedId(artworkBase, albumId),
                        mimeType = cursor.getString(mimeCol).orEmpty(),
                        displayName = displayName,
                        relativePath = rawPath,
                        folderName = folderName,
                    )
                }
            }
        }
        results
    }
}
