package org.sonorahq.sonora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import org.sonorahq.sonora.core.*
import org.sonorahq.sonora.model.SonoraController
import org.sonorahq.sonora.ui.components.AddToStreamingPlaylistDialog
import org.sonorahq.sonora.ui.components.PlaylistNameDialog
import org.sonorahq.sonora.ui.components.SonoraMediaCard
import org.sonorahq.sonora.ui.components.SonoraTrackRow
import org.sonorahq.sonora.ui.components.TrackActionsDialog
import org.sonorahq.sonora.ui.layout.LocalSonoraLayout
import org.sonorahq.sonora.ui.theme.LocalSonoraPalette

@Composable
fun LibraryScreen(
    controller: SonoraController,
    onOpenAlbum: (String, String) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onOpenPlaylist: (String, String) -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current
    val activeSlug by controller.activeAccountSlug.collectAsState()
    val songs by controller.librarySongs.collectAsState()
    val albums by controller.libraryAlbums.collectAsState()
    val artists by controller.libraryArtists.collectAsState()
    val playlists by controller.libraryPlaylists.collectAsState()
    val downloads by controller.downloads.collectAsState()
    val likedIds by controller.likedTrackIds.collectAsState()
    val nowPlaying by controller.nowPlaying.collectAsState()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Songs", "Albums", "Artists", "Playlists", "Downloads")

    var showCreatePlaylist by remember { mutableStateOf(false) }
    var actionTrack by remember { mutableStateOf<Track?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<Track?>(null) }

    // Playlist folder stack: list of (folderId, folderName)
    val folderStack = remember { mutableStateListOf<Pair<String, String>>() }
    var folderRows by remember { mutableStateOf<List<PlaylistRow>>(emptyList()) }

    val activeFolder = folderStack.lastOrNull()
    LaunchedEffect(activeSlug, activeFolder) {
        if (activeSlug != null && activeFolder != null) {
            folderRows = controller.loadPlaylistFolder(activeSlug!!, activeFolder.first)
        }
    }

    if (activeSlug == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Sign in to an account to browse your cloud library.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedForeground,
            )
        }
        return
    }

    val flatPlaylists = remember(playlists) {
        playlists?.rows.orEmpty().mapNotNull { row ->
            (row as? PlaylistRow.Playlist)?.playlist
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = layout.horizontalPadding, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { idx, label ->
                    val selected = tab == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) palette.primary else palette.secondary)
                            .clickable {
                                tab = idx
                                if (idx != 3) folderStack.clear()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) palette.primaryForeground else palette.foreground,
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (tab == 3) {
                    Button(
                        onClick = { showCreatePlaylist = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.primaryForeground,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("New", style = MaterialTheme.typography.labelMedium)
                    }
                }
                IconButton(
                    onClick = { controller.loadLibrary(activeSlug!!, refresh = true) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh library",
                        tint = palette.mutedForeground,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        when (tab) {
            0 -> {
                val rows = songs?.rows.orEmpty()
                if (rows.isEmpty()) {
                    EmptyLibraryHint(if (songs?.state?.loading == true) "Loading songs…" else "No saved songs yet")
                } else {
                    val ids = rows.map { it.id }
                    Row(
                        modifier = Modifier.padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                controller.playAll(
                                    activeSlug!!,
                                    ids,
                                    shuffled = false,
                                    origin = Origin(OriginKind.LIBRARY, "songs", "Library"),
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.primaryForeground,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play (${rows.size})", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                controller.playAll(
                                    activeSlug!!,
                                    ids,
                                    shuffled = true,
                                    origin = Origin(OriginKind.LIBRARY, "songs", "Library"),
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Shuffle", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(rows, key = { idx, t -> "lib_${idx}_${t.id}" }) { idx, track ->
                            SonoraTrackRow(
                                title = track.name,
                                subtitle = buildString {
                                    append(track.artists)
                                    if (track.album.isNotBlank()) append(" · ${track.album}")
                                },
                                coverModel = track.cover,
                                durationMs = track.durationMs.toLong(),
                                isPlaying = !nowPlaying.isLocal && nowPlaying.trackId == track.id,
                                explicit = track.explicit,
                                onClick = {
                                    controller.playTracks(
                                        provider = track.provider,
                                        trackIds = ids,
                                        index = idx,
                                        origin = Origin(OriginKind.LIBRARY, "songs", "Library"),
                                    )
                                },
                                onMoreClick = { actionTrack = track },
                            )
                        }
                    }
                }
            }
            1 -> {
                val rows = albums?.rows.orEmpty()
                if (rows.isEmpty()) {
                    EmptyLibraryHint(if (albums?.state?.loading == true) "Loading albums…" else "No saved albums yet")
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(layout.gridColumns),
                        horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                        verticalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(rows, key = { it.id }) { album ->
                            SonoraMediaCard(
                                title = album.name,
                                subtitle = album.artists,
                                coverModel = album.cover,
                                onClick = { onOpenAlbum(album.provider, album.id) },
                            )
                        }
                    }
                }
            }
            2 -> {
                val rows = artists?.rows.orEmpty()
                if (rows.isEmpty()) {
                    EmptyLibraryHint(if (artists?.state?.loading == true) "Loading artists…" else "No saved artists yet")
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(layout.gridColumns),
                        horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                        verticalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(rows, key = { it.id }) { artist ->
                            SonoraMediaCard(
                                title = artist.name,
                                subtitle = "Artist",
                                coverModel = artist.cover,
                                circular = true,
                                onClick = { onOpenArtist(artist.provider, artist.id) },
                            )
                        }
                    }
                }
            }
            3 -> {
                val currentRows = if (activeFolder != null) folderRows else playlists?.rows.orEmpty()
                if (activeFolder != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { folderStack.removeAt(folderStack.lastIndex) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = palette.foreground)
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(activeFolder.second, style = MaterialTheme.typography.titleMedium, color = palette.foreground)
                    }
                }
                if (currentRows.isEmpty()) {
                    EmptyLibraryHint(if (playlists?.state?.loading == true) "Loading playlists…" else "No playlists yet — tap + New to create one.")
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(layout.gridColumns),
                        horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                        verticalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(currentRows) { row ->
                            when (row) {
                                is PlaylistRow.Folder -> {
                                    SonoraMediaCard(
                                        title = row.folder.name,
                                        subtitle = "${row.folder.playlists} playlists",
                                        coverModel = null,
                                        placeholderIcon = Icons.Rounded.Folder,
                                        onClick = { folderStack += row.folder.id to row.folder.name },
                                    )
                                }
                                is PlaylistRow.Playlist -> {
                                    val pl = row.playlist
                                    SonoraMediaCard(
                                        title = pl.name,
                                        subtitle = pl.owner,
                                        coverModel = pl.cover,
                                        onClick = { onOpenPlaylist(pl.provider, pl.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            4 -> {
                val dl = downloads
                val dlCollections = dl?.collections.orEmpty()
                val dlSongs = dl?.songs.orEmpty()
                if (dlCollections.isEmpty() && dlSongs.isEmpty()) {
                    EmptyLibraryHint("No offline downloads yet. Open an album or playlist to download it.")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(dlCollections) { entry ->
                            val (title, subtitle, cover) = itemSummary(entry.item)
                            val statusText = when (entry.state) {
                                DownloadState.DONE -> "Downloaded (${entry.done}/${entry.total})"
                                DownloadState.RUNNING -> "Downloading ${(entry.share * 100).toInt()}%"
                                DownloadState.WAITING -> "Waiting (${entry.done}/${entry.total})"
                                DownloadState.FAILED -> "Failed"
                            }
                            SonoraTrackRow(
                                title = title,
                                subtitle = "$subtitle · $statusText",
                                coverModel = cover,
                                durationMs = 0L,
                                isPlaying = false,
                                onClick = {
                                    handleItemClick(
                                        item = entry.item,
                                        controller = controller,
                                        onOpenAlbum = onOpenAlbum,
                                        onOpenArtist = onOpenArtist,
                                        onOpenPlaylist = onOpenPlaylist,
                                    )
                                },
                            )
                        }
                        if (dlSongs.isNotEmpty()) {
                            val dlIds = dlSongs.map { it.id }
                            itemsIndexed(dlSongs, key = { idx, t -> "dl_${idx}_${t.id}" }) { idx, track ->
                                SonoraTrackRow(
                                    title = track.name,
                                    subtitle = "${track.artists} · Offline",
                                    coverModel = track.cover,
                                    durationMs = track.durationMs.toLong(),
                                    isPlaying = !nowPlaying.isLocal && nowPlaying.trackId == track.id,
                                    onClick = {
                                        controller.playTracks(
                                            provider = track.provider,
                                            trackIds = dlIds,
                                            index = idx,
                                            origin = Origin(OriginKind.LIBRARY, "downloads", "Downloads"),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist) {
        PlaylistNameDialog(
            title = "New Playlist",
            confirmLabel = "Create",
            onConfirm = { name -> controller.createStreamingPlaylist(activeSlug!!, name) },
            onDismiss = { showCreatePlaylist = false },
        )
    }

    actionTrack?.let { tr ->
        TrackActionsDialog(
            title = tr.name,
            subtitle = tr.artists,
            isLiked = likedIds.contains(tr.id),
            onPlayNext = { controller.queueNext(tr.provider, tr.id) },
            onAddToQueue = { controller.queueEnd(tr.provider, tr.id) },
            onAddToPlaylist = { addToPlaylistTrack = tr },
            onToggleLike = { controller.toggleLikeTrack(tr.provider, tr.id) },
            onStartRadio = { controller.startTrackRadio(tr.provider, tr.id) },
            onDismiss = { actionTrack = null },
        )
    }

    addToPlaylistTrack?.let { tr ->
        AddToStreamingPlaylistDialog(
            subtitle = tr.name,
            playlists = flatPlaylists,
            onPick = { pl ->
                controller.addToStreamingPlaylist(tr.provider, pl.id, pl.name, listOf(tr.id))
            },
            onCreateNew = { name ->
                controller.createStreamingPlaylist(tr.provider, name, listOf(tr.id))
            },
            onDismiss = { addToPlaylistTrack = null },
        )
    }
}

@Composable
private fun EmptyLibraryHint(text: String) {
    val palette = LocalSonoraPalette.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedForeground,
        )
    }
}
