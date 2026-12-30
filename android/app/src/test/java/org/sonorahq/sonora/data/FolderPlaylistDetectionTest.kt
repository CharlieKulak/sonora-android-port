package org.sonorahq.sonora.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderPlaylistDetectionTest {
    private fun fakeTrack(
        id: Long,
        folder: String,
        filename: String,
        album: String,
    ) = FolderTrackRef(
        id = id,
        title = filename.substringBeforeLast('.'),
        album = album,
        displayName = filename,
        relativePath = "Music/$folder/",
        folderName = folder,
    )

    @Test
    fun turnsNonAlbumFoldersIntoOrderedPlaylistsAndSkipsAlbumFolders() {
        val tracks = listOf(
            fakeTrack(1, "Album - CASIOPEA", "01 - Time Limit.flac", "CASIOPEA"),
            fakeTrack(2, "Album - MM..FOOD", "01 - Beef Rap.flac", "MM..FOOD"),
            fakeTrack(10, "PERSONA", "10 - Wake Up.flac", "PERSONA5"),
            fakeTrack(3, "PERSONA", "02 - Battle.flac", "PERSONA3"),
            fakeTrack(4, "PERSONA", "01 - Color Your Night.flac", "PERSONA3"),
            fakeTrack(5, "idk", "02 - Jumba Jawn.flac", "Album B"),
            fakeTrack(6, "idk", "01 - What I Got.flac", "Sublime"),
            fakeTrack(7, "tiktok edits", "01 - Them Changes.flac", "Drunk"),
        )

        val detected = detectFolderPlaylistsFromRefs(tracks)
        assertEquals(listOf("idk", "PERSONA", "tiktok edits"), detected.map { it.name })
        assertEquals(listOf(4L, 3L, 10L), detected.first { it.name == "PERSONA" }.trackIds)
        assertEquals(listOf(6L, 5L), detected.first { it.name == "idk" }.trackIds)
        assertEquals(listOf(7L), detected.first { it.name == "tiktok edits" }.trackIds)
    }

    @Test
    fun albumsDeduplicatePlaylistFolderCopiesAndSplitAlbums() {
        val tracks = listOf(
            fakeTrack(1, "Album - Drunk", "01 - Rabbot Ho.flac", "Drunk"),
            fakeTrack(2, "Album - Drunk", "15 - Them Changes.flac", "Drunk"),
            fakeTrack(3, "tiktok edits", "01 - Them Changes.flac", "Drunk"),
            fakeTrack(4, "Album - Gunesh", "04 - Oriental Souvenir.flac", "Gunesh"),
            fakeTrack(5, "idk", "11 - Oriental Souvenir.flac", "Gunesh"),
            fakeTrack(6, "idk", "07 - crystal settings.flac", "dream OS"),
        )

        val albums = groupAlbumBucketsFromRefs(tracks)
        assertEquals(listOf("Drunk", "Gunesh"), albums.map { it.name })
        assertEquals(listOf(1L, 2L), albums.first { it.name == "Drunk" }.trackIds)
        assertEquals(listOf(4L), albums.first { it.name == "Gunesh" }.trackIds)
    }
}
