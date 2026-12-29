package org.sonorahq.sonora

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.sonorahq.sonora.core.Service
import org.sonorahq.sonora.model.ActiveNowPlaying
import org.sonorahq.sonora.model.SonoraController
import org.sonorahq.sonora.ui.components.CoverArt
import org.sonorahq.sonora.ui.components.SonoraLogo
import org.sonorahq.sonora.ui.components.WebSignInDialog
import org.sonorahq.sonora.ui.layout.LocalSonoraLayout
import org.sonorahq.sonora.ui.layout.autoScaleForViewport
import org.sonorahq.sonora.ui.layout.classifyScreenForm
import org.sonorahq.sonora.ui.layout.computeLayoutMetrics
import org.sonorahq.sonora.ui.screens.AlbumDetailScreen
import org.sonorahq.sonora.ui.screens.ArtistDetailScreen
import org.sonorahq.sonora.ui.screens.HomeScreen
import org.sonorahq.sonora.ui.screens.LibraryScreen
import org.sonorahq.sonora.ui.screens.LocalMusicScreen
import org.sonorahq.sonora.ui.screens.NowPlayingScreen
import org.sonorahq.sonora.ui.screens.PendingSignInOverlay
import org.sonorahq.sonora.ui.screens.PlaylistDetailScreen
import org.sonorahq.sonora.ui.screens.SearchScreen
import org.sonorahq.sonora.ui.screens.ServiceSignInChooserDialog
import org.sonorahq.sonora.ui.screens.SettingsScreen
import org.sonorahq.sonora.ui.screens.SleepTimerDialog
import org.sonorahq.sonora.ui.theme.LocalSonoraPalette
import org.sonorahq.sonora.ui.theme.SonoraTheme

enum class NavTab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Rounded.Home),
    Search("Search", Icons.Rounded.Search),
    Library("Library", Icons.Rounded.LibraryMusic),
    Local("Local", Icons.Rounded.FolderOpen),
    Settings("Settings", Icons.Rounded.Settings),
}

sealed class DetailRoute {
    data class Album(val provider: String, val id: String) : DetailRoute()
    data class Artist(val provider: String, val id: String) : DetailRoute()
    data class Playlist(val provider: String, val id: String) : DetailRoute()
}

class MainActivity : ComponentActivity() {
    private lateinit var controller: SonoraController
    private var toggleNowPlayingCallback: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controller = (application as SonoraApp).controller

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    100,
                )
            }
        }

        setContent {
            SonoraRoot(
                controller = controller,
                registerToggleNowPlaying = { cb -> toggleNowPlayingCallback = cb },
            )
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val shortcutsOn = controller.uiSettings.value.gamepadShortcuts
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                controller.togglePlayPause()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                controller.resume()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                controller.pause()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                controller.next()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                controller.previous()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L1 -> if (shortcutsOn) {
                controller.previous()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R1 -> if (shortcutsOn) {
                controller.next()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_Y -> if (shortcutsOn) {
                controller.togglePlayPause()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_X -> if (shortcutsOn) {
                toggleNowPlayingCallback?.invoke()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}

@Composable
private fun SonoraRoot(
    controller: SonoraController,
    registerToggleNowPlaying: (() -> Unit) -> Unit,
) {
    val uiSettings by controller.uiSettings.collectAsState()
    val adaptiveAccent by controller.adaptiveAccent.collectAsState()
    val nowPlaying by controller.nowPlaying.collectAsState()
    val pendingSignIn by controller.pendingSignIn.collectAsState()
    val browserCheck by controller.browserCheck.collectAsState()

    val baseDensity = LocalDensity.current

    SonoraTheme(
        themeId = uiSettings.themeId,
        adaptiveTint = if (uiSettings.adaptiveTint) adaptiveAccent else null,
    ) {
        val palette = LocalSonoraPalette.current

        // Measure raw physical window in dp, compute screen form & effective scale,
        // and re-provide LocalDensity + LocalSonoraLayout seamlessly on screen switch!
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .safeDrawingPadding(),
        ) {
            val rawWidthDp = maxWidth.value
            val rawHeightDp = maxHeight.value
            val form = classifyScreenForm(rawWidthDp, rawHeightDp)
            val autoScale = if (uiSettings.autoScaleHandheld) {
                autoScaleForViewport(rawWidthDp, rawHeightDp, form)
            } else 1.0f
            val effectiveScale = (autoScale * uiSettings.manualScaleFor(form)).coerceIn(0.65f, 1.45f)

            val scaledDensity = remember(baseDensity, effectiveScale) {
                Density(
                    density = baseDensity.density * effectiveScale,
                    fontScale = baseDensity.fontScale * effectiveScale,
                )
            }
            val layoutMetrics = remember(rawWidthDp, rawHeightDp, effectiveScale) {
                computeLayoutMetrics(
                    widthDp = rawWidthDp / effectiveScale,
                    heightDp = rawHeightDp / effectiveScale,
                )
            }

            CompositionLocalProvider(
                LocalDensity provides scaledDensity,
                LocalSonoraLayout provides layoutMetrics,
            ) {
                SonoraShell(
                    controller = controller,
                    nowPlaying = nowPlaying,
                    pendingSignIn = pendingSignIn,
                    browserCheck = browserCheck,
                    registerToggleNowPlaying = registerToggleNowPlaying,
                )
            }
        }
    }
}

@Composable
private fun SonoraShell(
    controller: SonoraController,
    nowPlaying: ActiveNowPlaying,
    pendingSignIn: org.sonorahq.sonora.model.PendingSignIn?,
    browserCheck: org.sonorahq.sonora.ui.components.WebAuthSpec?,
    registerToggleNowPlaying: (() -> Unit) -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current
    val accounts by controller.accounts.collectAsState()
    val activeSlug by controller.activeAccountSlug.collectAsState()
    val activeAccount = accounts.firstOrNull { it.slug == activeSlug }

    var activeTab by rememberSaveable { mutableStateOf(NavTab.Home) }
    val detailStack = remember { mutableStateListOf<DetailRoute>() }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var chooserService by remember { mutableStateOf<Service?>(null) }
    var showSleepDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        registerToggleNowPlaying {
            if (controller.nowPlaying.value.hasTrack) {
                showNowPlaying = !showNowPlaying
            }
        }
        controller.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = showNowPlaying || detailStack.isNotEmpty() || activeTab != NavTab.Home) {
        when {
            showNowPlaying -> showNowPlaying = false
            detailStack.isNotEmpty() -> detailStack.removeAt(detailStack.lastIndex)
            activeTab != NavTab.Home -> activeTab = NavTab.Home
        }
    }

    val openAlbum: (String, String) -> Unit = { p, id -> detailStack += DetailRoute.Album(p, id) }
    val openArtist: (String, String) -> Unit = { p, id -> detailStack += DetailRoute.Artist(p, id) }
    val openPlaylist: (String, String) -> Unit = { p, id -> detailStack += DetailRoute.Playlist(p, id) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (layout.useSidebar) {
            // Retroid Pocket Duo 4:3 (Compact Rail) & 16:9 (Labeled Desktop Sidebar)
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationSidebar(
                    activeTab = activeTab,
                    compact = layout.useCompactRail,
                    width = layout.sidebarWidth,
                    accountLabel = activeAccount?.service,
                    onSelectTab = { tab ->
                        detailStack.clear()
                        activeTab = tab
                    },
                )
                VerticalDivider(thickness = 0.75.dp, color = palette.sidebarBorder)
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        MainContentRouter(
                            activeTab = activeTab,
                            currentDetail = detailStack.lastOrNull(),
                            controller = controller,
                            onPopDetail = { if (detailStack.isNotEmpty()) detailStack.removeAt(detailStack.lastIndex) },
                            onOpenAlbum = openAlbum,
                            onOpenArtist = openArtist,
                            onOpenPlaylist = openPlaylist,
                            onOpenAccounts = {
                                detailStack.clear()
                                activeTab = NavTab.Settings
                            },
                            onOpenLocal = {
                                detailStack.clear()
                                activeTab = NavTab.Local
                            },
                            onPickService = { chooserService = it },
                        )
                    }
                    if (nowPlaying.hasTrack) {
                        MiniPlayerBar(
                            nowPlaying = nowPlaying,
                            controller = controller,
                            onExpand = { showNowPlaying = true },
                        )
                    }
                }
            }
        } else {
            // Portrait phone layout
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    MainContentRouter(
                        activeTab = activeTab,
                        currentDetail = detailStack.lastOrNull(),
                        controller = controller,
                        onPopDetail = { if (detailStack.isNotEmpty()) detailStack.removeAt(detailStack.lastIndex) },
                        onOpenAlbum = openAlbum,
                        onOpenArtist = openArtist,
                        onOpenPlaylist = openPlaylist,
                        onOpenAccounts = {
                            detailStack.clear()
                            activeTab = NavTab.Settings
                        },
                        onOpenLocal = {
                            detailStack.clear()
                            activeTab = NavTab.Local
                        },
                        onPickService = { chooserService = it },
                    )
                }
                if (nowPlaying.hasTrack) {
                    MiniPlayerBar(
                        nowPlaying = nowPlaying,
                        controller = controller,
                        onExpand = { showNowPlaying = true },
                    )
                }
                HorizontalDivider(thickness = 0.75.dp, color = palette.sidebarBorder)
                BottomNavBar(
                    activeTab = activeTab,
                    onSelectTab = { tab ->
                        detailStack.clear()
                        activeTab = tab
                    },
                )
            }
        }

        // Fullscreen Now Playing overlay
        AnimatedVisibility(
            visible = showNowPlaying && nowPlaying.hasTrack,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        ) {
            NowPlayingScreen(
                controller = controller,
                onClose = { showNowPlaying = false },
                onOpenSleepTimer = { showSleepDialog = true },
            )
        }

        // Toast / Snackbar host
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (nowPlaying.hasTrack && !showNowPlaying) 68.dp else 14.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = palette.popover,
                contentColor = palette.foreground,
            )
        }
    }

    chooserService?.let { svc ->
        ServiceSignInChooserDialog(
            service = svc,
            onDismiss = { chooserService = null },
            onSubmit = { req ->
                chooserService = null
                controller.startSignIn(svc, req)
            },
        )
    }

    pendingSignIn?.let { pending ->
        PendingSignInOverlay(
            pending = pending,
            onAnswer = { controller.answerSignIn(it) },
            onCancel = { controller.cancelSignIn() },
        )
    }

    browserCheck?.let { spec ->
        WebSignInDialog(
            spec = spec,
            onCaptured = { cookies -> controller.submitBrowserCheck(cookies) },
            onDismiss = { controller.submitBrowserCheck(null) },
        )
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            active = nowPlaying.sleepTimer,
            onSelectMinutes = { controller.setSleepMinutes(it) },
            onDismiss = { showSleepDialog = false },
        )
    }
}

@Composable
private fun MainContentRouter(
    activeTab: NavTab,
    currentDetail: DetailRoute?,
    controller: SonoraController,
    onPopDetail: () -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onOpenPlaylist: (String, String) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenLocal: () -> Unit,
    onPickService: (Service) -> Unit,
) {
    when (currentDetail) {
        is DetailRoute.Album -> AlbumDetailScreen(
            provider = currentDetail.provider,
            albumId = currentDetail.id,
            controller = controller,
            onBack = onPopDetail,
        )
        is DetailRoute.Artist -> ArtistDetailScreen(
            provider = currentDetail.provider,
            artistId = currentDetail.id,
            controller = controller,
            onBack = onPopDetail,
            onOpenAlbum = onOpenAlbum,
        )
        is DetailRoute.Playlist -> PlaylistDetailScreen(
            provider = currentDetail.provider,
            playlistId = currentDetail.id,
            controller = controller,
            onBack = onPopDetail,
        )
        null -> when (activeTab) {
            NavTab.Home -> HomeScreen(
                controller = controller,
                onOpenAlbum = onOpenAlbum,
                onOpenArtist = onOpenArtist,
                onOpenPlaylist = onOpenPlaylist,
                onOpenAccounts = onOpenAccounts,
                onOpenLocal = onOpenLocal,
            )
            NavTab.Search -> SearchScreen(
                controller = controller,
                onOpenAlbum = onOpenAlbum,
                onOpenArtist = onOpenArtist,
                onOpenPlaylist = onOpenPlaylist,
            )
            NavTab.Library -> LibraryScreen(
                controller = controller,
                onOpenAlbum = onOpenAlbum,
                onOpenArtist = onOpenArtist,
                onOpenPlaylist = onOpenPlaylist,
            )
            NavTab.Local -> LocalMusicScreen(controller = controller)
            NavTab.Settings -> SettingsScreen(
                controller = controller,
                onPickService = onPickService,
            )
        }
    }
}

@Composable
private fun NavigationSidebar(
    activeTab: NavTab,
    compact: Boolean,
    width: androidx.compose.ui.unit.Dp,
    accountLabel: String?,
    onSelectTab: (NavTab) -> Unit,
) {
    val palette = LocalSonoraPalette.current
    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(palette.sidebar)
            .padding(vertical = 10.dp, horizontal = if (compact) 6.dp else 10.dp),
        horizontalAlignment = if (compact) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = if (compact) 0.dp else 6.dp, vertical = 4.dp),
        ) {
            SonoraLogo(modifier = Modifier.size(24.dp), color = palette.primary)
            if (!compact) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Sonora",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.foreground,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            NavTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val interaction = remember { MutableInteractionSource() }
                val focused by interaction.collectIsFocusedAsState()
                val shape = RoundedCornerShape(8.dp)

                if (compact) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(
                                when {
                                    selected -> palette.sidebarAccent
                                    focused -> palette.secondaryHover
                                    else -> Color.Transparent
                                }
                            )
                            .then(
                                if (focused) Modifier.border(1.25.dp, palette.primary, shape)
                                else Modifier
                            )
                            .focusable(interactionSource = interaction)
                            .clickable(interactionSource = interaction, indication = null) {
                                onSelectTab(tab)
                            }
                            .padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) palette.foreground else palette.mutedForeground,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.foreground else palette.mutedForeground,
                            maxLines = 1,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(
                                when {
                                    selected -> palette.sidebarAccent
                                    focused -> palette.secondaryHover
                                    else -> Color.Transparent
                                }
                            )
                            .then(
                                if (focused) Modifier.border(1.25.dp, palette.primary, shape)
                                else Modifier
                            )
                            .focusable(interactionSource = interaction)
                            .clickable(interactionSource = interaction, indication = null) {
                                onSelectTab(tab)
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) palette.foreground else palette.mutedForeground,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) palette.foreground else palette.mutedForeground,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        if (!compact && accountLabel != null) {
            Text(
                text = accountLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedForeground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun BottomNavBar(
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
) {
    val palette = LocalSonoraPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(palette.sidebar)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavTab.entries.forEach { tab ->
            val selected = tab == activeTab
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (selected) palette.primary else palette.mutedForeground,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) palette.primary else palette.mutedForeground,
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerBar(
    nowPlaying: ActiveNowPlaying,
    controller: SonoraController,
    onExpand: () -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val layout = LocalSonoraLayout.current
    val progress = if (nowPlaying.durationMs > 0L) {
        (nowPlaying.positionMs.toFloat() / nowPlaying.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.popover),
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
            color = palette.progressBar,
            trackColor = palette.muted,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(layout.miniPlayerHeight)
                .clickable(onClick = onExpand)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(
                model = nowPlaying.coverModel,
                contentDescription = nowPlaying.title,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.size(38.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = nowPlaying.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = nowPlaying.artist.ifBlank { nowPlaying.album },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = { controller.previous() },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = palette.foreground,
                    modifier = Modifier.size(20.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.primary)
                    .clickable { controller.togglePlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                if (nowPlaying.isLoading) {
                    CircularProgressIndicator(
                        color = palette.primaryForeground,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (nowPlaying.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (nowPlaying.isPlaying) "Pause" else "Play",
                        tint = palette.primaryForeground,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            IconButton(
                onClick = { controller.next() },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = palette.foreground,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
