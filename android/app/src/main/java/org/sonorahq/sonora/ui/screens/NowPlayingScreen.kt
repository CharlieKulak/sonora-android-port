package org.sonorahq.sonora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.sonorahq.sonora.core.*
import org.sonorahq.sonora.model.ActiveNowPlaying
import org.sonorahq.sonora.model.SonoraController
import org.sonorahq.sonora.ui.components.AddToLocalPlaylistDialog
import org.sonorahq.sonora.ui.components.AddToStreamingPlaylistDialog
import org.sonorahq.sonora.ui.components.CoverArt
import org.sonorahq.sonora.ui.components.SonoraTrackRow
import org.sonorahq.sonora.ui.components.formatDuration
import org.sonorahq.sonora.ui.layout.LocalSonoraLayout
import org.sonorahq.sonora.ui.theme.LocalSonoraPalette

/**
 * Full-screen Now Playing view, layout-aware for the Retroid Pocket Duo:
 * - On 4:3 (Duo bottom) & 16:9 (Duo top): clean side-by-side split with dynamic album art +
 *   transport controls on the left, and live auto-scrolling Synced Lyrics / Queue on the right.
 * - On Portrait: stacked view with Art / Lyrics / Queue switcher.
 */
@Composable
fun NowPlayingScreen(
    controller: SonoraController,
    onClose: () -> Unit,
    onOpenSleepTimer: () -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current
    val nowPlaying by controller.nowPlaying.collectAsState()
    val lyrics by controller.lyrics.collectAsState()
    val queue by controller.coreQueue.collectAsState()
    val localState by controller.localEngine.state.collectAsState()
    val likedIds by controller.likedTrackIds.collectAsState()
    val localPlaylists by controller.localPlaylists.collectAsState()
    val libraryPlaylists by controller.libraryPlaylists.collectAsState()
    val flatPlaylists = remember(libraryPlaylists) {
        libraryPlaylists?.rows.orEmpty().mapNotNull { (it as? PlaylistRow.Playlist)?.playlist }
    }
    val accent by controller.adaptiveAccent.collectAsState()

    val isLiked = !nowPlaying.isLocal && likedIds.contains(nowPlaying.trackId)
    var rightTab by rememberSaveable(nowPlaying.isLocal) { mutableIntStateOf(if (nowPlaying.isLocal) 1 else 0) } // 0 = Lyrics, 1 = Queue
    var portraitTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Player, 1 = Lyrics, 2 = Queue
    var showAddToPlaylist by remember { mutableStateOf(false) }

    val bgBrush = remember(palette.background, palette.secondary, accent) {
        val topColor = if (accent != null) {
            lerp(palette.background, accent!!, if (palette.isDark) 0.26f else 0.16f)
        } else {
            palette.secondary
        }
        Brush.verticalGradient(listOf(topColor, palette.background))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .background(bgBrush)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .padding(horizontal = layout.horizontalPadding, vertical = 6.dp),
    ) {
        // Slim header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize Now Playing",
                    tint = palette.foreground,
                )
            }

            if (nowPlaying.quality != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (nowPlaying.lossless) palette.primary.copy(alpha = 0.18f)
                            else palette.secondary
                        )
                        .border(
                            0.75.dp,
                            if (nowPlaying.lossless) palette.primary.copy(alpha = 0.5f) else palette.border,
                            RoundedCornerShape(6.dp),
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = nowPlaying.quality!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (nowPlaying.lossless) palette.primary else palette.mutedForeground,
                    )
                }
            } else {
                Text(
                    text = "Now Playing",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.mutedForeground,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (nowPlaying.hasTrack) {
                    IconButton(
                        onClick = { showAddToPlaylist = true },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = "Add to playlist",
                            tint = palette.mutedForeground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (!nowPlaying.isLocal) {
                    IconButton(onClick = onOpenSleepTimer, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "Sleep timer",
                            tint = if (nowPlaying.sleepTimer != null) palette.primary else palette.mutedForeground,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { controller.toggleLikeCurrentTrack() },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like track",
                            tint = if (isLiked) palette.statusError else palette.mutedForeground,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        if (layout.nowPlayingSideBySide) {
            // Retroid Pocket Duo 4:3 bottom screen & 16:9 top screen split!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 4.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PlayerControlsPane(
                    nowPlaying = nowPlaying,
                    controller = controller,
                    modifier = Modifier
                        .weight(layout.nowPlayingArtFraction)
                        .fillMaxHeight(),
                )

                // Right pane: Lyrics & Queue
                Column(
                    modifier = Modifier
                        .weight(1f - layout.nowPlayingArtFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.secondary.copy(alpha = 0.55f))
                        .border(0.75.dp, palette.border.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PaneTabChip(
                                label = "Lyrics",
                                icon = Icons.Rounded.Lyrics,
                                selected = rightTab == 0,
                                onClick = { rightTab = 0 },
                            )
                            PaneTabChip(
                                label = "Queue",
                                icon = Icons.Rounded.QueueMusic,
                                selected = rightTab == 1,
                                onClick = { rightTab = 1 },
                            )
                        }
                        if (rightTab == 1 && !nowPlaying.isLocal && queue.upcoming.isNotEmpty()) {
                            IconButton(
                                onClick = { controller.clearQueue() },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Clear upcoming",
                                    tint = palette.mutedForeground,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (rightTab == 0) {
                            SyncedLyricsView(
                                isLocal = nowPlaying.isLocal,
                                lyricsAnswer = lyrics,
                                positionMs = nowPlaying.positionMs,
                                onSeek = { controller.seekTo(it) },
                            )
                        } else {
                            QueueListView(
                                isLocal = nowPlaying.isLocal,
                                coreQueue = queue,
                                localQueue = localState.queue,
                                localCurrentIndex = localState.currentIndex,
                                onJumpCore = { controller.jumpQueue(it) },
                                onRemoveCore = { controller.removeFromQueue(it) },
                                onJumpLocal = { controller.localEngine.jumpTo(it) },
                            )
                        }
                    }
                }
            }
        } else {
            // Portrait phone layout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaneTabChip("Player", Icons.Rounded.PlayArrow, portraitTab == 0) { portraitTab = 0 }
                    PaneTabChip("Lyrics", Icons.Rounded.Lyrics, portraitTab == 1) { portraitTab = 1 }
                    PaneTabChip("Queue", Icons.Rounded.QueueMusic, portraitTab == 2) { portraitTab = 2 }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 6.dp),
            ) {
                when (portraitTab) {
                    0 -> PlayerControlsPane(
                        nowPlaying = nowPlaying,
                        controller = controller,
                        modifier = Modifier.fillMaxSize(),
                    )
                    1 -> SyncedLyricsView(
                        isLocal = nowPlaying.isLocal,
                        lyricsAnswer = lyrics,
                        positionMs = nowPlaying.positionMs,
                        onSeek = { controller.seekTo(it) },
                    )
                    2 -> QueueListView(
                        isLocal = nowPlaying.isLocal,
                        coreQueue = queue,
                        localQueue = localState.queue,
                        localCurrentIndex = localState.currentIndex,
                        onJumpCore = { controller.jumpQueue(it) },
                        onRemoveCore = { controller.removeFromQueue(it) },
                        onJumpLocal = { controller.localEngine.jumpTo(it) },
                    )
                }
            }
        }
    }

    if (showAddToPlaylist && nowPlaying.hasTrack) {
        if (nowPlaying.isLocal) {
            val localId = nowPlaying.trackId.toLongOrNull()
            if (localId != null) {
                AddToLocalPlaylistDialog(
                    subtitle = nowPlaying.title,
                    playlists = localPlaylists,
                    onPick = { pl -> controller.addTracksToLocalPlaylist(pl.id, pl.name, listOf(localId)) },
                    onCreateNew = { name -> controller.createLocalPlaylist(name, listOf(localId)) },
                    onDismiss = { showAddToPlaylist = false },
                )
            }
        } else if (nowPlaying.provider.isNotBlank() && nowPlaying.trackId.isNotBlank()) {
            AddToStreamingPlaylistDialog(
                subtitle = nowPlaying.title,
                playlists = flatPlaylists,
                onPick = { pl ->
                    controller.addToStreamingPlaylist(nowPlaying.provider, pl.id, pl.name, listOf(nowPlaying.trackId))
                },
                onCreateNew = { name ->
                    controller.createStreamingPlaylist(nowPlaying.provider, name, listOf(nowPlaying.trackId))
                },
                onDismiss = { showAddToPlaylist = false },
            )
        }
    }
}

@Composable
private fun PlayerControlsPane(
    nowPlaying: ActiveNowPlaying,
    controller: SonoraController,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSonoraPalette.current
    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(0f) }

    val duration = nowPlaying.durationMs.coerceAtLeast(1L).toFloat()
    val shownPos = if (dragging) dragPos else nowPlaying.positionMs.toFloat().coerceIn(0f, duration)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Dynamically sized square cover art so it NEVER clips on 4:3 screens
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            val artSize = minOf(maxWidth, maxHeight).coerceIn(88.dp, 260.dp)
            CoverArt(
                model = nowPlaying.coverModel,
                contentDescription = nowPlaying.title,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .size(artSize)
                    .aspectRatio(1f),
            )
        }

        Spacer(Modifier.height(8.dp))

        // Track title & artist
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = nowPlaying.title.ifBlank { "Nothing Playing" },
                style = MaterialTheme.typography.titleLarge,
                color = palette.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (nowPlaying.artist.isNotBlank()) {
                Text(
                    text = nowPlaying.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Scrubber
        Column(modifier = Modifier.fillMaxWidth()) {
            Slider(
                value = shownPos,
                onValueChange = {
                    dragging = true
                    dragPos = it
                },
                onValueChangeFinished = {
                    dragging = false
                    controller.seekTo(dragPos.toLong())
                },
                valueRange = 0f..duration,
                colors = SliderDefaults.colors(
                    thumbColor = palette.primary,
                    activeTrackColor = palette.progressBar,
                    inactiveTrackColor = palette.muted,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDuration(shownPos.toLong()),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedForeground,
                )
                Text(
                    text = formatDuration(nowPlaying.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedForeground,
                )
            }
        }

        // Transport controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { controller.toggleShuffle() },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (nowPlaying.shuffle) palette.primary else palette.mutedForeground,
                    modifier = Modifier.size(19.dp),
                )
            }

            IconButton(
                onClick = { controller.previous() },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = palette.foreground,
                    modifier = Modifier.size(28.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(palette.primary)
                    .clickable { controller.togglePlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                if (nowPlaying.isLoading) {
                    CircularProgressIndicator(
                        color = palette.primaryForeground,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (nowPlaying.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (nowPlaying.isPlaying) "Pause" else "Play",
                        tint = palette.primaryForeground,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            IconButton(
                onClick = { controller.next() },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = palette.foreground,
                    modifier = Modifier.size(28.dp),
                )
            }

            IconButton(
                onClick = { controller.cycleRepeat() },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = if (nowPlaying.repeat == Repeat.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    tint = if (nowPlaying.repeat != Repeat.OFF) palette.primary else palette.mutedForeground,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun SyncedLyricsView(
    isLocal: Boolean,
    lyricsAnswer: LyricsAnswer?,
    positionMs: Long,
    onSeek: (Long) -> Unit,
) {
    val palette = LocalSonoraPalette.current

    if (isLocal) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Synced lyrics are fetched for streaming tracks.\nSwitch to Queue to view your local playback queue.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedForeground,
            )
        }
        return
    }

    when (lyricsAnswer) {
        null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Looking up lyrics…",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedForeground,
            )
        }
        is LyricsAnswer.Instrumental -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Instrumental",
                style = MaterialTheme.typography.titleMedium,
                color = palette.mutedForeground,
            )
        }
        is LyricsAnswer.Missing -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No lyrics available for this track",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedForeground,
            )
        }
        is LyricsAnswer.Found -> {
            val sheet = lyricsAnswer.lyrics
            val listState = rememberLazyListState()
            val activeIndex = remember(sheet.lines, positionMs) {
                if (!sheet.synced) -1
                else sheet.lines.indexOfLast { it.startMs.toLong() <= positionMs }
            }

            LaunchedEffect(activeIndex) {
                if (activeIndex >= 0) {
                    val target = (activeIndex - 2).coerceAtLeast(0)
                    listState.animateScrollToItem(target)
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(sheet.lines, key = { idx, line -> "${idx}_${line.startMs}" }) { idx, line ->
                    val isActive = idx == activeIndex
                    val isPast = sheet.synced && idx < activeIndex
                    val activeColor = palette.foreground
                    val dimColor = palette.mutedForeground.copy(alpha = if (isPast) 0.45f else 0.7f)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = sheet.synced) { onSeek(line.startMs.toLong()) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        if (isActive && line.words.isNotEmpty()) {
                            val annotated = buildAnnotatedString {
                                line.words.forEach { w ->
                                    val sung = positionMs >= w.startMs.toLong()
                                    withStyle(
                                        SpanStyle(
                                            color = if (sung) palette.primary else activeColor.copy(alpha = 0.72f),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    ) {
                                        append(w.text)
                                    }
                                }
                            }
                            Text(
                                text = annotated,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp,
                                ),
                            )
                        } else {
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = if (isActive) 16.sp else 14.sp,
                                    lineHeight = if (isActive) 22.sp else 20.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (isActive) activeColor else dimColor,
                            )
                        }
                        line.under?.text?.takeIf { it.isNotBlank() }?.let { sub ->
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = dimColor,
                            )
                        }
                    }
                }
                item(key = "credit") {
                    Text(
                        text = "Lyrics via ${sheet.source}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedForeground.copy(alpha = 0.6f),
                        modifier = Modifier.padding(top = 8.dp, start = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueListView(
    isLocal: Boolean,
    coreQueue: Queue,
    localQueue: List<org.sonorahq.sonora.data.LocalAudioTrack>,
    localCurrentIndex: Int,
    onJumpCore: (String) -> Unit,
    onRemoveCore: (String) -> Unit,
    onJumpLocal: (Int) -> Unit,
) {
    val palette = LocalSonoraPalette.current

    if (isLocal) {
        if (localQueue.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Queue is empty", color = palette.mutedForeground)
            }
            return
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(localQueue, key = { idx, t -> "lq_${idx}_${t.id}" }) { idx, track ->
                SonoraTrackRow(
                    title = track.title,
                    subtitle = track.artist,
                    coverModel = track.albumArtUri,
                    durationMs = track.durationMs,
                    isPlaying = idx == localCurrentIndex,
                    onClick = { onJumpLocal(idx) },
                )
            }
        }
        return
    }

    if (coreQueue.upcoming.isEmpty() && coreQueue.current == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Up Next is empty", color = palette.mutedForeground)
        }
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        coreQueue.current?.let { cur ->
            item(key = "q_cur_hdr") {
                Text(
                    text = "Now Playing",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.mutedForeground,
                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 6.dp),
                )
            }
            item(key = "q_cur") {
                SonoraTrackRow(
                    title = cur.name,
                    subtitle = cur.artists,
                    coverModel = cur.cover,
                    durationMs = cur.durationMs.toLong(),
                    isPlaying = true,
                    onClick = {},
                )
            }
        }
        if (coreQueue.upcoming.isNotEmpty()) {
            item(key = "q_up_hdr") {
                Text(
                    text = "Up Next (${coreQueue.upcoming.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.mutedForeground,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 6.dp),
                )
            }
            itemsIndexed(coreQueue.upcoming, key = { _, q -> q.uid }) { _, item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SonoraTrackRow(
                        title = item.track.name,
                        subtitle = item.track.artists,
                        coverModel = item.track.cover,
                        durationMs = item.track.durationMs.toLong(),
                        isPlaying = false,
                        onClick = { onJumpCore(item.uid) },
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { onRemoveCore(item.uid) },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove from queue",
                            tint = palette.mutedForeground,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaneTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalSonoraPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) palette.primary else palette.muted.copy(alpha = 0.6f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.primaryForeground else palette.foreground,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.primaryForeground else palette.foreground,
        )
    }
}
