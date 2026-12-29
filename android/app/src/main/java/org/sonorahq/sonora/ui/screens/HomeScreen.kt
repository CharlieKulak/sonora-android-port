package org.sonorahq.sonora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.sonorahq.sonora.core.*
import org.sonorahq.sonora.model.SonoraController
import org.sonorahq.sonora.ui.components.CoverArt
import org.sonorahq.sonora.ui.components.SectionHeader
import org.sonorahq.sonora.ui.components.SonoraLogo
import org.sonorahq.sonora.ui.components.SonoraMediaCard
import org.sonorahq.sonora.ui.layout.LocalSonoraLayout
import org.sonorahq.sonora.ui.theme.LocalSonoraPalette

@Composable
fun HomeScreen(
    controller: SonoraController,
    onOpenAlbum: (String, String) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onOpenPlaylist: (String, String) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenLocal: () -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current
    val activeSlug by controller.activeAccountSlug.collectAsState()
    val accounts by controller.accounts.collectAsState()
    val services by controller.services.collectAsState()
    val homeFeed by controller.homeFeed.collectAsState()
    val loading by controller.homeLoading.collectAsState()

    val activeAccount = accounts.firstOrNull { it.slug == activeSlug }

    if (activeAccount == null) {
        WelcomeOnboarding(
            services = services,
            onQuickGuestYouTube = {
                val yt = services.firstOrNull { it.kind == "youtube" }
                if (yt != null) {
                    controller.startSignIn(yt, SignInRequest.Anonymous)
                } else {
                    onOpenAccounts()
                }
            },
            onOpenAccounts = onOpenAccounts,
            onOpenLocal = onOpenLocal,
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = layout.horizontalPadding,
            vertical = 10.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Home",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.foreground,
                    )
                    Text(
                        text = "${activeAccount.service} · ${activeAccount.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { controller.loadHome(activeAccount.slug) }) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh home",
                        tint = palette.mutedForeground,
                    )
                }
            }
        }

        if (loading && homeFeed == null) {
            item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = palette.primary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }

        val feed = homeFeed
        if (feed != null) {
            if (feed.quickPicks.isNotEmpty()) {
                item(key = "quick_picks") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = "Quick Picks")
                        val cols = if (layout.gridColumns >= 4) 3 else 2
                        val rows = feed.quickPicks.take(cols * 3).chunked(cols)
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowItems.forEach { item ->
                                    QuickPickTile(
                                        item = item,
                                        onClick = {
                                            handleItemClick(
                                                item = item,
                                                controller = controller,
                                                onOpenAlbum = onOpenAlbum,
                                                onOpenArtist = onOpenArtist,
                                                onOpenPlaylist = onOpenPlaylist,
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(cols - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            items(feed.shelves, key = { "${it.title}_${it.items.size}" }) { shelf ->
                if (shelf.items.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = shelf.title)
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(layout.itemSpacing),
                        ) {
                            items(shelf.items) { item ->
                                ItemShelfCard(
                                    item = item,
                                    width = layout.cardWidth,
                                    onClick = {
                                        handleItemClick(
                                            item = item,
                                            controller = controller,
                                            onOpenAlbum = onOpenAlbum,
                                            onOpenArtist = onOpenArtist,
                                            onOpenPlaylist = onOpenPlaylist,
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
}

@Composable
private fun QuickPickTile(
    item: Item,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSonoraPalette.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(8.dp)
    val (title, subtitle, cover) = itemSummary(item)

    Row(
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .background(if (focused) palette.secondaryHover else palette.secondary)
            .border(
                width = if (focused) 1.5.dp else 0.75.dp,
                color = if (focused) palette.primary else palette.border.copy(alpha = 0.22f),
                shape = shape,
            )
            .focusable(interactionSource = interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            model = cover,
            contentDescription = title,
            shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp),
            modifier = Modifier.size(50.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ItemShelfCard(
    item: Item,
    width: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val (title, subtitle, cover) = itemSummary(item)
    val circular = item is Item.Artist || item is Item.Account
    SonoraMediaCard(
        title = title,
        subtitle = subtitle,
        coverModel = cover,
        circular = circular,
        onClick = onClick,
        modifier = Modifier.width(width),
    )
}

fun itemSummary(item: Item): Triple<String, String, String?> = when (item) {
    is Item.Track -> Triple(item.track.name, item.track.artists, item.track.cover)
    is Item.Album -> Triple(
        item.album.name,
        buildString {
            append(item.album.artists)
            if (item.album.year > 0) append(" · ${item.album.year}")
        },
        item.album.cover,
    )
    is Item.Playlist -> Triple(item.playlist.name, item.playlist.owner, item.playlist.cover)
    is Item.Artist -> Triple(item.artist.name, "Artist", item.artist.cover)
    is Item.Genre -> Triple(item.genre.name, "Genre", item.genre.cover)
    is Item.Station -> Triple(item.station.name, "Radio Station", item.station.cover)
    is Item.Account -> Triple(item.account.name, "Profile", item.account.cover)
}

fun handleItemClick(
    item: Item,
    controller: SonoraController,
    onOpenAlbum: (String, String) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onOpenPlaylist: (String, String) -> Unit,
) {
    when (item) {
        is Item.Track -> {
            if (item.track.id.isNotEmpty()) {
                controller.playTracks(
                    provider = item.track.provider,
                    trackIds = listOf(item.track.id),
                    index = 0,
                    origin = Origin(OriginKind.HOME, item.track.id, item.track.name),
                )
            }
        }
        is Item.Album -> onOpenAlbum(item.album.provider, item.album.id)
        is Item.Artist -> onOpenArtist(item.artist.provider, item.artist.id)
        is Item.Playlist -> onOpenPlaylist(item.playlist.provider, item.playlist.id)
        is Item.Station -> controller.startStation(item.station.provider, item.station)
        is Item.Genre -> controller.emitMessage("Genre: ${item.genre.name}")
        is Item.Account -> controller.emitMessage("Profile: ${item.account.name}")
    }
}

@Composable
private fun WelcomeOnboarding(
    services: List<Service>,
    onQuickGuestYouTube: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenLocal: () -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val hasYoutubeGuest = services.any {
        it.kind == "youtube" && it.methods.contains(SignInMethod.ANONYMOUS)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.secondary)
                .border(1.dp, palette.border.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SonoraLogo(
                modifier = Modifier.size(44.dp),
                color = palette.primary,
            )
            Text(
                text = "Welcome to Sonora",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.foreground,
            )
            Text(
                text = "Stream from YouTube Music, Spotify, Tidal, Apple Music, Deezer, SoundCloud, Jellyfin, Plex, or Subsonic — or play local files from your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedForeground,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onOpenAccounts,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.primaryForeground,
                    ),
                ) {
                    Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign In to a Service")
                }
                if (hasYoutubeGuest) {
                    OutlinedButton(onClick = onQuickGuestYouTube) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("YouTube Guest")
                    }
                }
                OutlinedButton(onClick = onOpenLocal) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Local Music")
                }
            }
        }
    }
}
