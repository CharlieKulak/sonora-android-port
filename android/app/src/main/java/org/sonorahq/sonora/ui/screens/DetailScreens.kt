package org.sonorahq.sonora.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.sonorahq.sonora.core.*
import org.sonorahq.sonora.model.SonoraController
import org.sonorahq.sonora.ui.components.AddToStreamingPlaylistDialog
import org.sonorahq.sonora.ui.components.CoverArt
import org.sonorahq.sonora.ui.components.PlaylistNameDialog
import org.sonorahq.sonora.ui.components.SectionHeader
import org.sonorahq.sonora.ui.components.SonoraMediaCard
import org.sonorahq.sonora.ui.components.SonoraTrackRow
import org.sonorahq.sonora.ui.components.TrackActionsDialog
import org.sonorahq.sonora.ui.layout.LocalSonoraLayout
import org.sonorahq.sonora.ui.theme.LocalSonoraPalette

@Composable
fun AlbumDetailScreen(
    provider: String,
    albumId: String,
    controller: SonoraController,
    onBack: () -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current
    val nowPlaying by controller.nowPlaying.collectAsState()
    val libraryPlaylists by controller.libraryPlaylists.collectAsState()
    val likedIds by controller.likedTrackIds.collectAsState()
    val flatPlaylists = remember(libraryPlaylists) {
        libraryPlaylists?.rows.orEmpty().mapNotNull { (it as? PlaylistRow.Playlist)?.playlist }
    }
    var detail by remember(provider, albumId) { mutableStateOf<AlbumDetail?>(null) }
    var loading by remember(provider, albumId) { mutableStateOf(true) }
    var actionTrack by remember { mutableStateOf<Track?>(null) }
    var addToPlTarget by remember { mutableStateOf<Pair<String, List<String>>?>(null) }

    LaunchedEffect(provider, albumId) {
        loading = true
        detail = controller.loadAlbum(provider, albumId)
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DetailTopBar(title = detail?.album?.name ?: "Album", onBack = onBack)

        if (loading && detail == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.primary)
            }
            return
        }

        val d = detail ?: run {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Could not load album", color = palette.mutedForeground)
            }
            return
        }

        val trackIds = d.tracks.map { it.id }
        val origin = Origin(OriginKind.ALBUM, d.album.id, d.album.name)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = layout.horizontalPadding, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "hero") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArt(
                        model = d.album.cover,
                        contentDescription = d.album.name,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(if (layout.useCompactRail) 96.dp else 120.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = d.album.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.foreground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                append(d.album.artists)
                                if (d.album.year > 0) append(" · ${d.album.year}")
                                append(" · ${d.tracks.size} tracks")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedForeground,
                            maxLines = 2,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { controller.playAll(provider, trackIds, shuffled = false, origin = origin) },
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
                                onClick = { controller.playAll(provider, trackIds, shuffled = true, origin = origin) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(
                                onClick = { addToPlTarget = d.album.name to trackIds },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", modifier = Modifier.size(18.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    controller.downloadCollection(
                                        provider,
                                        CollectionKind.ALBUM,
                                        d.album.id,
                                        d.album.name,
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            itemsIndexed(d.tracks, key = { idx, t -> "alb_${idx}_${t.id}" }) { idx, track ->
                SonoraTrackRow(
                    title = track.name,
                    subtitle = track.artists,
                    coverModel = null,
                    durationMs = track.durationMs.toLong(),
                    isPlaying = !nowPlaying.isLocal && nowPlaying.trackId == track.id,
                    explicit = track.explicit,
                    indexNumber = if (track.trackNumber > 0U) track.trackNumber.toInt() else idx + 1,
                    onClick = {
                        controller.playTracks(provider, trackIds, idx, origin)
                    },
                    onMoreClick = { actionTrack = track },
                )
            }
        }
    }

    actionTrack?.let { tr ->
        TrackActionsDialog(
            title = tr.name,
            subtitle = tr.artists,
            isLiked = likedIds.contains(tr.id),
            onPlayNext = { controller.queueNext(tr.provider, tr.id) },
            onAddToQueue = { controller.queueEnd(tr.provider, tr.id) },
            onAddToPlaylist = { addToPlTarget = tr.name to listOf(tr.id) },
            onToggleLike = { controller.toggleLikeTrack(tr.provider, tr.id) },
            onStartRadio = { controller.startTrackRadio(tr.provider, tr.id) },
            onDismiss = { actionTrack = null },
        )
    }

    addToPlTarget?.let { (label, ids) ->
        AddToStreamingPlaylistDialog(
            subtitle = label,
            playlists = flatPlaylists,
            onPick = { pl -> controller.addToStreamingPlaylist(provider, pl.id, pl.name, ids) },
            onCreateNew = { name -> controller.createStreamingPlaylist(provider, name, ids) },
            onDismiss = { addToPlTarget = null },
        )
    }
}

@Composable
fun PlaylistDetailScreen(
    provider: String,
    playlistId: String,
    controller: SonoraController,
    onBack: () -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current
    val nowPlaying by controller.nowPlaying.collectAsState()
    val libraryPlaylists by controller.libraryPlaylists.collectAsState()
    val likedIds by controller.likedTrackIds.collectAsState()
    val flatPlaylists = remember(libraryPlaylists) {
        libraryPlaylists?.rows.orEmpty().mapNotNull { (it as? PlaylistRow.Playlist)?.playlist }
    }
    var detail by remember(provider, playlistId) { mutableStateOf<PlaylistDetail?>(null) }
    var loading by remember(provider, playlistId) { mutableStateOf(true) }
    var reloadNonce by remember(provider, playlistId) { mutableIntStateOf(0) }
    var actionTrack by remember { mutableStateOf<Track?>(null) }
    var addToPlTarget by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    LaunchedEffect(provider, playlistId, reloadNonce) {
        loading = true
        detail = controller.loadPlaylist(provider, playlistId)
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DetailTopBar(title = detail?.playlist?.name ?: "Playlist", onBack = onBack)

        if (loading && detail == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.primary)
            }
            return
        }

        val d = detail ?: run {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Could not load playlist", color = palette.mutedForeground)
            }
            return
        }

        val trackIds = d.tracks.map { it.id }
        val origin = Origin(OriginKind.PLAYLIST, d.playlist.id, d.playlist.name)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = layout.horizontalPadding, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "hero") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArt(
                        model = d.playlist.cover,
                        contentDescription = d.playlist.name,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(if (layout.useCompactRail) 96.dp else 120.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = d.playlist.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.foreground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                if (d.playlist.owner.isNotBlank()) append("${d.playlist.owner} · ")
                                append("${d.tracks.size} tracks")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedForeground,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { controller.playAll(provider, trackIds, shuffled = false, origin = origin) },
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
                                onClick = { controller.playAll(provider, trackIds, shuffled = true, origin = origin) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    controller.downloadCollection(
                                        provider,
                                        CollectionKind.PLAYLIST,
                                        d.playlist.id,
                                        d.playlist.name,
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                            }
                            if (d.playlist.rights.edit || d.playlist.owned) {
                                OutlinedButton(
                                    onClick = { showRename = true },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp),
                                ) {
                                    Icon(Icons.Rounded.Edit, "Rename", modifier = Modifier.size(16.dp))
                                }
                                OutlinedButton(
                                    onClick = { showDelete = true },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp),
                                ) {
                                    Icon(Icons.Rounded.Delete, "Delete", tint = palette.statusError, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            itemsIndexed(d.tracks, key = { idx, t -> "pl_${idx}_${t.id}" }) { idx, track ->
                SonoraTrackRow(
                    title = track.name,
                    subtitle = "${track.artists} · ${track.album}",
                    coverModel = track.cover,
                    durationMs = track.durationMs.toLong(),
                    isPlaying = !nowPlaying.isLocal && nowPlaying.trackId == track.id,
                    explicit = track.explicit,
                    onClick = { controller.playTracks(provider, trackIds, idx, origin) },
                    onMoreClick = { actionTrack = track },
                )
            }
        }
    }

    actionTrack?.let { tr ->
        val canRemove = detail?.playlist?.let { it.rights.songs || it.owned } == true
        TrackActionsDialog(
            title = tr.name,
            subtitle = tr.artists,
            isLiked = likedIds.contains(tr.id),
            onPlayNext = { controller.queueNext(tr.provider, tr.id) },
            onAddToQueue = { controller.queueEnd(tr.provider, tr.id) },
            onAddToPlaylist = { addToPlTarget = tr.name to listOf(tr.id) },
            onToggleLike = { controller.toggleLikeTrack(tr.provider, tr.id) },
            onStartRadio = { controller.startTrackRadio(tr.provider, tr.id) },
            onRemoveFromPlaylist = if (canRemove) {
                {
                    controller.removeFromStreamingPlaylist(provider, playlistId, listOf(tr.id)) {
                        reloadNonce++
                    }
                }
            } else null,
            onDismiss = { actionTrack = null },
        )
    }

    addToPlTarget?.let { (label, ids) ->
        AddToStreamingPlaylistDialog(
            subtitle = label,
            playlists = flatPlaylists,
            onPick = { pl -> controller.addToStreamingPlaylist(provider, pl.id, pl.name, ids) },
            onCreateNew = { name -> controller.createStreamingPlaylist(provider, name, ids) },
            onDismiss = { addToPlTarget = null },
        )
    }

    if (showRename && detail != null) {
        PlaylistNameDialog(
            title = "Rename Playlist",
            initialName = detail!!.playlist.name,
            confirmLabel = "Save",
            onConfirm = { newName ->
                controller.renameStreamingPlaylist(provider, playlistId, newName) { reloadNonce++ }
            },
            onDismiss = { showRename = false },
        )
    }

    if (showDelete && detail != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = palette.popover,
            title = { Text("Delete \"${detail!!.playlist.name}\"?", color = palette.foreground) },
            text = { Text("This deletes the playlist on ${provider}.", color = palette.mutedForeground) },
            confirmButton = {
                Button(onClick = {
                    showDelete = false
                    controller.deleteStreamingPlaylist(provider, playlistId) { onBack() }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun ArtistDetailScreen(
    provider: String,
    artistId: String,
    controller: SonoraController,
    onBack: () -> Unit,
    onOpenAlbum: (String, String) -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current
    val nowPlaying by controller.nowPlaying.collectAsState()
    var detail by remember(provider, artistId) { mutableStateOf<ArtistDetail?>(null) }
    var loading by remember(provider, artistId) { mutableStateOf(true) }

    LaunchedEffect(provider, artistId) {
        loading = true
        detail = controller.loadArtist(provider, artistId)
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DetailTopBar(title = detail?.name ?: "Artist", onBack = onBack)

        if (loading && detail == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.primary)
            }
            return
        }

        val d = detail ?: run {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Could not load artist", color = palette.mutedForeground)
            }
            return
        }

        val topIds = d.topTracks.map { it.id }
        val origin = Origin(OriginKind.ARTIST, d.id, d.name)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = layout.horizontalPadding, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "hero") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArt(
                        model = d.cover,
                        contentDescription = d.name,
                        shape = CircleShape,
                        modifier = Modifier.size(if (layout.useCompactRail) 84.dp else 108.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = d.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.foreground,
                            maxLines = 2,
                        )
                        d.monthlyListeners?.let { listeners ->
                            Text(
                                text = "%,d monthly listeners".format(listeners.toLong()),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedForeground,
                            )
                        }
                        if (topIds.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { controller.playAll(provider, topIds, shuffled = false, origin = origin) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primary,
                                        contentColor = palette.primaryForeground,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play Top", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { controller.playAll(provider, topIds, shuffled = true, origin = origin) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp),
                                ) {
                                    Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (d.topTracks.isNotEmpty()) {
                item(key = "top_hdr") { SectionHeader(title = "Popular") }
                itemsIndexed(d.topTracks.take(10), key = { idx, t -> "art_${idx}_${t.id}" }) { idx, track ->
                    SonoraTrackRow(
                        title = track.name,
                        subtitle = track.album,
                        coverModel = track.cover,
                        durationMs = track.durationMs.toLong(),
                        isPlaying = !nowPlaying.isLocal && nowPlaying.trackId == track.id,
                        explicit = track.explicit,
                        indexNumber = idx + 1,
                        onClick = { controller.playTracks(provider, topIds, idx, origin) },
                        onMoreClick = { controller.queueNext(provider, track.id) },
                    )
                }
            }

            if (d.albums.isNotEmpty()) {
                item(key = "albums") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = "Discography")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing)) {
                            items(d.albums, key = { it.id }) { album ->
                                SonoraMediaCard(
                                    title = album.name,
                                    subtitle = if (album.year > 0) album.year.toString() else album.artists,
                                    coverModel = album.cover,
                                    onClick = { onOpenAlbum(album.provider, album.id) },
                                    modifier = Modifier.width(layout.cardWidth),
                                )
                            }
                        }
                    }
                }
            }

            d.biography?.takeIf { it.isNotBlank() }?.let { bio ->
                item(key = "bio") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SectionHeader(title = "About")
                        Text(
                            text = bio,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedForeground,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailTopBar(title: String, onBack: () -> Unit) {
    val palette = LocalSonoraPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = palette.foreground,
            )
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
}
