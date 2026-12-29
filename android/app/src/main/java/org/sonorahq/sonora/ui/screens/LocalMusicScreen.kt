package org.sonorahq.sonora.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.sonorahq.sonora.data.LocalAudioTrack
import org.sonorahq.sonora.data.LocalPlaylist
import org.sonorahq.sonora.model.SonoraController
import org.sonorahq.sonora.ui.components.AddToLocalPlaylistDialog
import org.sonorahq.sonora.ui.components.CoverArt
import org.sonorahq.sonora.ui.components.PlaylistNameDialog
import org.sonorahq.sonora.ui.components.SonoraMediaCard
import org.sonorahq.sonora.ui.components.SonoraTrackRow
import org.sonorahq.sonora.ui.components.TrackActionsDialog
import org.sonorahq.sonora.ui.layout.LocalSonoraLayout
import org.sonorahq.sonora.ui.theme.LocalSonoraPalette

private data class LocalAlbumGroup(
    val albumId: Long,
    val name: String,
    val artist: String,
    val artUri: Uri,
    val tracks: List<LocalAudioTrack>,
)

private data class LocalArtistGroup(
    val name: String,
    val artUri: Uri?,
    val tracks: List<LocalAudioTrack>,
)

@Composable
fun LocalMusicScreen(controller: SonoraController) {
    val context = LocalContext.current
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current
    val tracks by controller.localTracks.collectAsState()
    val scanning by controller.localScanning.collectAsState()
    val localPlaylists by controller.localPlaylists.collectAsState()
    val nowPlaying by controller.nowPlaying.collectAsState()

    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        if (granted) controller.scanLocalMusic()
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission && tracks.isEmpty()) {
            controller.scanLocalMusic()
        }
    }

    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 Songs, 1 Albums, 2 Artists, 3 Playlists
    var filter by rememberSaveable { mutableStateOf("") }
    var openAlbumId by rememberSaveable { mutableStateOf<Long?>(null) }
    var openArtistName by rememberSaveable { mutableStateOf<String?>(null) }
    var openPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }

    var actionTrack by remember { mutableStateOf<LocalAudioTrack?>(null) }
    var addToPlaylistTarget by remember { mutableStateOf<Pair<String, List<Long>>?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var renamingPlaylist by remember { mutableStateOf<LocalPlaylist?>(null) }
    var deletingPlaylist by remember { mutableStateOf<LocalPlaylist?>(null) }

    if (!hasPermission) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = "Local & microSD Music",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.foreground,
                )
                Text(
                    text = "Grant audio access to scan FLAC, MP3, OGG, Opus, and M4A tracks stored on your device or SD card.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedForeground,
                )
                Button(
                    onClick = { permLauncher.launch(permission) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.primaryForeground,
                    ),
                ) {
                    Text("Allow Audio Access")
                }
            }
        }
        return
    }

    val albums = remember(tracks) {
        tracks.groupBy { it.albumId }.map { (albumId, list) ->
            val first = list.first()
            LocalAlbumGroup(
                albumId = albumId,
                name = first.album,
                artist = first.artist,
                artUri = first.albumArtUri,
                tracks = list.sortedBy { it.trackNumber },
            )
        }.sortedBy { it.name.lowercase() }
    }

    val artists = remember(tracks) {
        tracks.groupBy { it.artist }.map { (artist, list) ->
            LocalArtistGroup(
                name = artist,
                artUri = list.firstOrNull()?.albumArtUri,
                tracks = list,
            )
        }.sortedBy { it.name.lowercase() }
    }

    // Drill-down: Local Playlist detail
    val activePlaylist = openPlaylistId?.let { id -> localPlaylists.firstOrNull { it.id == id } }
    if (activePlaylist != null) {
        val plTracks = remember(activePlaylist, tracks) {
            controller.resolveLocalPlaylistTracks(activePlaylist)
        }
        LocalPlaylistDetailView(
            playlist = activePlaylist,
            tracks = plTracks,
            nowPlayingTrackId = if (nowPlaying.isLocal) nowPlaying.trackId else "",
            onBack = { openPlaylistId = null },
            onPlayAll = { shuffled ->
                val list = if (shuffled) plTracks.shuffled() else plTracks
                controller.localEngine.setShuffle(shuffled)
                controller.playLocalTracks(list, 0)
            },
            onPlayIndex = { idx -> controller.playLocalTracks(plTracks, idx) },
            onRename = { renamingPlaylist = activePlaylist },
            onDelete = { deletingPlaylist = activePlaylist },
            onRemoveIndex = { idx -> controller.removeTrackFromLocalPlaylist(activePlaylist.id, idx) },
            onMove = { from, to -> controller.moveTrackInLocalPlaylist(activePlaylist.id, from, to) },
        )
    } else if (openAlbumId != null) {
        val group = albums.firstOrNull { it.albumId == openAlbumId }
        if (group == null) {
            openAlbumId = null
        } else {
            LocalGroupTracksView(
                title = group.name,
                subtitle = "${group.artist} · ${group.tracks.size} tracks",
                coverModel = group.artUri,
                tracks = group.tracks,
                nowPlayingTrackId = if (nowPlaying.isLocal) nowPlaying.trackId else "",
                onBack = { openAlbumId = null },
                onPlay = { idx -> controller.playLocalTracks(group.tracks, idx) },
                onShuffle = {
                    controller.localEngine.setShuffle(true)
                    controller.playLocalTracks(group.tracks.shuffled(), 0)
                },
                onAddAllToPlaylist = {
                    addToPlaylistTarget = group.name to group.tracks.map { it.id }
                },
                onTrackMore = { actionTrack = it },
            )
        }
    } else if (openArtistName != null) {
        val group = artists.firstOrNull { it.name == openArtistName }
        if (group == null) {
            openArtistName = null
        } else {
            LocalGroupTracksView(
                title = group.name,
                subtitle = "${group.tracks.size} tracks",
                coverModel = group.artUri,
                tracks = group.tracks,
                nowPlayingTrackId = if (nowPlaying.isLocal) nowPlaying.trackId else "",
                onBack = { openArtistName = null },
                onPlay = { idx -> controller.playLocalTracks(group.tracks, idx) },
                onShuffle = {
                    controller.localEngine.setShuffle(true)
                    controller.playLocalTracks(group.tracks.shuffled(), 0)
                },
                onAddAllToPlaylist = {
                    addToPlaylistTarget = group.name to group.tracks.map { it.id }
                },
                onTrackMore = { actionTrack = it },
            )
        }
    } else {
        val visibleTracks = remember(tracks, filter) {
            val q = filter.trim()
            if (q.isEmpty()) tracks
            else tracks.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = layout.horizontalPadding, vertical = 8.dp),
        ) {
            // Sub-tabs + refresh / new playlist
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Songs (${tracks.size})",
                        "Albums",
                        "Artists",
                        "Playlists (${localPlaylists.size})",
                    ).forEachIndexed { idx, label ->
                        val selected = tab == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) palette.primary else palette.secondary)
                                .clickable { tab = idx }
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
                        onClick = { controller.scanLocalMusic() },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan local files",
                            tint = palette.mutedForeground,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            when (tab) {
                0 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.secondary)
                                .border(1.dp, palette.border.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = palette.mutedForeground,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (filter.isEmpty()) {
                                    Text(
                                        text = "Filter ${tracks.size} local tracks…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.mutedForeground,
                                    )
                                }
                                BasicTextField(
                                    value = filter,
                                    onValueChange = { filter = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.foreground),
                                    cursorBrush = SolidColor(palette.primary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (visibleTracks.isNotEmpty()) {
                            Button(
                                onClick = {
                                    controller.localEngine.setShuffle(false)
                                    controller.playLocalTracks(visibleTracks, 0)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.primaryForeground,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("Play", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = {
                                    controller.localEngine.setShuffle(true)
                                    controller.playLocalTracks(visibleTracks.shuffled(), 0)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    if (visibleTracks.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (scanning) "Scanning storage for music…"
                                else "No local music files found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.mutedForeground,
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(visibleTracks, key = { _, t -> t.id }) { idx, track ->
                                SonoraTrackRow(
                                    title = track.title,
                                    subtitle = "${track.artist} · ${track.album}",
                                    coverModel = track.albumArtUri,
                                    durationMs = track.durationMs,
                                    isPlaying = nowPlaying.isLocal && nowPlaying.trackId == track.id.toString(),
                                    onClick = { controller.playLocalTracks(visibleTracks, idx) },
                                    onMoreClick = { actionTrack = track },
                                )
                            }
                        }
                    }
                }
                1 -> {
                    if (albums.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No local albums found", color = palette.mutedForeground)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(layout.gridColumns),
                            horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                            verticalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(albums, key = { it.albumId }) { album ->
                                SonoraMediaCard(
                                    title = album.name,
                                    subtitle = "${album.artist} · ${album.tracks.size}",
                                    coverModel = album.artUri,
                                    onClick = { openAlbumId = album.albumId },
                                )
                            }
                        }
                    }
                }
                2 -> {
                    if (artists.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No local artists found", color = palette.mutedForeground)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(layout.gridColumns),
                            horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                            verticalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(artists, key = { it.name }) { artist ->
                                SonoraMediaCard(
                                    title = artist.name,
                                    subtitle = "${artist.tracks.size} tracks",
                                    coverModel = artist.artUri,
                                    circular = true,
                                    onClick = { openArtistName = artist.name },
                                )
                            }
                        }
                    }
                }
                3 -> {
                    if (localPlaylists.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = palette.mutedForeground,
                                    modifier = Modifier.size(34.dp),
                                )
                                Text(
                                    text = "No local playlists yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.foreground,
                                )
                                Text(
                                    text = "Create a playlist here or tap ⋮ on any track to add it.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedForeground,
                                )
                                Button(
                                    onClick = { showCreatePlaylist = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primary,
                                        contentColor = palette.primaryForeground,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Create Playlist")
                                }
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(layout.gridColumns),
                            horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                            verticalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(localPlaylists, key = { it.id }) { pl ->
                                val resolved = controller.resolveLocalPlaylistTracks(pl)
                                SonoraMediaCard(
                                    title = pl.name,
                                    subtitle = "${resolved.size} tracks",
                                    coverModel = resolved.firstOrNull()?.albumArtUri,
                                    placeholderIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                                    onClick = { openPlaylistId = pl.id },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    actionTrack?.let { tr ->
        TrackActionsDialog(
            title = tr.title,
            subtitle = "${tr.artist} · ${tr.album}",
            onPlayNext = { controller.queueLocalNext(tr) },
            onAddToQueue = { controller.queueLocalEnd(tr) },
            onAddToPlaylist = { addToPlaylistTarget = tr.title to listOf(tr.id) },
            onDismiss = { actionTrack = null },
        )
    }

    addToPlaylistTarget?.let { (label, ids) ->
        AddToLocalPlaylistDialog(
            subtitle = label,
            playlists = localPlaylists,
            onPick = { pl -> controller.addTracksToLocalPlaylist(pl.id, pl.name, ids) },
            onCreateNew = { name -> controller.createLocalPlaylist(name, ids) },
            onDismiss = { addToPlaylistTarget = null },
        )
    }

    if (showCreatePlaylist) {
        PlaylistNameDialog(
            title = "New Local Playlist",
            confirmLabel = "Create",
            onConfirm = { name -> controller.createLocalPlaylist(name) },
            onDismiss = { showCreatePlaylist = false },
        )
    }

    renamingPlaylist?.let { pl ->
        PlaylistNameDialog(
            title = "Rename Playlist",
            initialName = pl.name,
            confirmLabel = "Save",
            onConfirm = { newName -> controller.renameLocalPlaylist(pl.id, newName) },
            onDismiss = { renamingPlaylist = null },
        )
    }

    deletingPlaylist?.let { pl ->
        AlertDialog(
            onDismissRequest = { deletingPlaylist = null },
            containerColor = palette.popover,
            title = { Text("Delete \"${pl.name}\"?", color = palette.foreground) },
            text = { Text("This removes the playlist only; your audio files stay untouched.", color = palette.mutedForeground) },
            confirmButton = {
                Button(
                    onClick = {
                        if (openPlaylistId == pl.id) openPlaylistId = null
                        controller.deleteLocalPlaylist(pl.id)
                        deletingPlaylist = null
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlaylist = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun LocalGroupTracksView(
    title: String,
    subtitle: String,
    coverModel: Any?,
    tracks: List<LocalAudioTrack>,
    nowPlayingTrackId: String,
    onBack: () -> Unit,
    onPlay: (Int) -> Unit,
    onShuffle: () -> Unit,
    onAddAllToPlaylist: () -> Unit,
    onTrackMore: (LocalAudioTrack) -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = palette.foreground)
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = layout.horizontalPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "hero") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArt(
                        model = coverModel,
                        contentDescription = title,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(if (layout.useCompactRail) 88.dp else 112.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.headlineSmall, color = palette.foreground, maxLines = 2)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.mutedForeground)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onPlay(0) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.primaryForeground,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Play", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onShuffle,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(
                                onClick = onAddAllToPlaylist,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            itemsIndexed(tracks, key = { idx, t -> "grp_${idx}_${t.id}" }) { idx, track ->
                SonoraTrackRow(
                    title = track.title,
                    subtitle = track.artist,
                    coverModel = null,
                    durationMs = track.durationMs,
                    isPlaying = nowPlayingTrackId == track.id.toString(),
                    indexNumber = if (track.trackNumber > 0) track.trackNumber else idx + 1,
                    onClick = { onPlay(idx) },
                    onMoreClick = { onTrackMore(track) },
                )
            }
        }
    }
}

@Composable
private fun LocalPlaylistDetailView(
    playlist: LocalPlaylist,
    tracks: List<LocalAudioTrack>,
    nowPlayingTrackId: String,
    onBack: () -> Unit,
    onPlayAll: (Boolean) -> Unit,
    onPlayIndex: (Int) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = palette.foreground)
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row {
                IconButton(onClick = onRename, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Edit, "Rename", tint = palette.mutedForeground, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Delete, "Delete", tint = palette.statusError, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (tracks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "This playlist is empty. Tap ⋮ on any local track to add it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedForeground,
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = layout.horizontalPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "pl_hero") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArt(
                        model = tracks.firstOrNull()?.albumArtUri,
                        contentDescription = playlist.name,
                        shape = RoundedCornerShape(10.dp),
                        placeholderIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                        modifier = Modifier.size(if (layout.useCompactRail) 84.dp else 108.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(playlist.name, style = MaterialTheme.typography.headlineSmall, color = palette.foreground)
                        Text("${tracks.size} tracks · Local Playlist", style = MaterialTheme.typography.bodySmall, color = palette.mutedForeground)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onPlayAll(false) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.primaryForeground,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Play", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onPlayAll(true) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            itemsIndexed(tracks, key = { idx, t -> "lpl_${idx}_${t.id}" }) { idx, track ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SonoraTrackRow(
                        title = track.title,
                        subtitle = "${track.artist} · ${track.album}",
                        coverModel = track.albumArtUri,
                        durationMs = track.durationMs,
                        isPlaying = nowPlayingTrackId == track.id.toString(),
                        onClick = { onPlayIndex(idx) },
                        modifier = Modifier.weight(1f),
                    )
                    if (idx > 0) {
                        IconButton(onClick = { onMove(idx, idx - 1) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.ArrowUpward, "Move up", tint = palette.mutedForeground, modifier = Modifier.size(15.dp))
                        }
                    }
                    if (idx < tracks.lastIndex) {
                        IconButton(onClick = { onMove(idx, idx + 1) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.ArrowDownward, "Move down", tint = palette.mutedForeground, modifier = Modifier.size(15.dp))
                        }
                    }
                    IconButton(onClick = { onRemoveIndex(idx) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Delete, "Remove", tint = palette.mutedForeground, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}
