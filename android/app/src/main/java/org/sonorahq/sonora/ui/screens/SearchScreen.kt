package org.sonorahq.sonora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import org.sonorahq.sonora.core.*
import org.sonorahq.sonora.model.SonoraController
import org.sonorahq.sonora.ui.components.AddToStreamingPlaylistDialog
import org.sonorahq.sonora.ui.components.SectionHeader
import org.sonorahq.sonora.ui.components.SonoraMediaCard
import org.sonorahq.sonora.ui.components.SonoraTrackRow
import org.sonorahq.sonora.ui.components.TrackActionsDialog
import org.sonorahq.sonora.ui.layout.LocalSonoraLayout
import org.sonorahq.sonora.ui.theme.LocalSonoraPalette

@Composable
fun SearchScreen(
    controller: SonoraController,
    onOpenAlbum: (String, String) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onOpenPlaylist: (String, String) -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current
    val activeSlug by controller.activeAccountSlug.collectAsState()
    val results by controller.searchResults.collectAsState()
    val loading by controller.searchLoading.collectAsState()
    val nowPlaying by controller.nowPlaying.collectAsState()
    val libraryPlaylists by controller.libraryPlaylists.collectAsState()
    val likedIds by controller.likedTrackIds.collectAsState()
    val flatPlaylists = androidx.compose.runtime.remember(libraryPlaylists) {
        libraryPlaylists?.rows.orEmpty().mapNotNull { (it as? PlaylistRow.Playlist)?.playlist }
    }

    var query by rememberSaveable { mutableStateOf("") }
    var actionTrack by androidx.compose.runtime.remember { mutableStateOf<Track?>(null) }
    var addToPlTrack by androidx.compose.runtime.remember { mutableStateOf<Track?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = layout.horizontalPadding, vertical = 10.dp),
    ) {
        // Compact Sonora search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.secondary)
                .border(1.dp, palette.border.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = palette.mutedForeground,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = if (activeSlug == null) "Sign in to a streaming service to search"
                        else "Search songs, albums, artists, playlists…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedForeground,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { next ->
                        query = next
                        controller.search(next)
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
                    cursorBrush = SolidColor(palette.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (loading) {
                CircularProgressIndicator(
                    color = palette.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                )
            } else if (query.isNotEmpty()) {
                IconButton(
                    onClick = {
                        query = ""
                        controller.search("")
                    },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = palette.mutedForeground,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (activeSlug == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Sign in to a service in Settings to search streaming catalogs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedForeground,
                )
            }
            return
        }

        val hasAnything = results.tracks.isNotEmpty() ||
            results.albums.isNotEmpty() ||
            results.artists.isNotEmpty() ||
            results.playlists.isNotEmpty()

        if (!hasAnything && query.isNotBlank() && !loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No results for \"$query\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedForeground,
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (results.tracks.isNotEmpty()) {
                item(key = "tracks_hdr") {
                    SectionHeader(title = "Songs")
                }
                val trackIds = results.tracks.map { it.id }
                itemsIndexed(results.tracks.take(15), key = { idx, t -> "t_${idx}_${t.id}" }) { idx, track ->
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
                                trackIds = trackIds,
                                index = idx,
                                origin = Origin(OriginKind.SEARCH, query, query),
                            )
                        },
                        onMoreClick = {
                            actionTrack = track
                        },
                    )
                }
            }

            if (results.albums.isNotEmpty()) {
                item(key = "albums_sec") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = "Albums")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing)) {
                            items(results.albums, key = { it.id }) { album ->
                                SonoraMediaCard(
                                    title = album.name,
                                    subtitle = album.artists,
                                    coverModel = album.cover,
                                    onClick = { onOpenAlbum(album.provider, album.id) },
                                    modifier = Modifier.width(layout.cardWidth),
                                )
                            }
                        }
                    }
                }
            }

            if (results.artists.isNotEmpty()) {
                item(key = "artists_sec") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = "Artists")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing)) {
                            items(results.artists, key = { it.id }) { artist ->
                                SonoraMediaCard(
                                    title = artist.name,
                                    subtitle = "Artist",
                                    coverModel = artist.cover,
                                    circular = true,
                                    onClick = { onOpenArtist(artist.provider, artist.id) },
                                    modifier = Modifier.width(layout.cardWidth),
                                )
                            }
                        }
                    }
                }
            }

            if (results.playlists.isNotEmpty()) {
                item(key = "playlists_sec") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = "Playlists")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing)) {
                            items(results.playlists, key = { it.id }) { playlist ->
                                SonoraMediaCard(
                                    title = playlist.name,
                                    subtitle = playlist.owner,
                                    coverModel = playlist.cover,
                                    onClick = { onOpenPlaylist(playlist.provider, playlist.id) },
                                    modifier = Modifier.width(layout.cardWidth),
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
            title = tr.name,
            subtitle = tr.artists,
            isLiked = likedIds.contains(tr.id),
            onPlayNext = { controller.queueNext(tr.provider, tr.id) },
            onAddToQueue = { controller.queueEnd(tr.provider, tr.id) },
            onAddToPlaylist = { addToPlTrack = tr },
            onToggleLike = { controller.toggleLikeTrack(tr.provider, tr.id) },
            onStartRadio = { controller.startTrackRadio(tr.provider, tr.id) },
            onDismiss = { actionTrack = null },
        )
    }

    addToPlTrack?.let { tr ->
        AddToStreamingPlaylistDialog(
            subtitle = tr.name,
            playlists = flatPlaylists,
            onPick = { pl -> controller.addToStreamingPlaylist(tr.provider, pl.id, pl.name, listOf(tr.id)) },
            onCreateNew = { name -> controller.createStreamingPlaylist(tr.provider, name, listOf(tr.id)) },
            onDismiss = { addToPlTrack = null },
        )
    }
}
