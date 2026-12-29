package org.sonorahq.sonora.model

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.sonorahq.sonora.core.*
import org.sonorahq.sonora.data.AppPreferences
import org.sonorahq.sonora.data.LocalAudioEngine
import org.sonorahq.sonora.data.LocalAudioTrack
import org.sonorahq.sonora.data.LocalMusicRepository
import org.sonorahq.sonora.data.LocalPlaybackSnapshot
import org.sonorahq.sonora.data.LocalPlaylist
import org.sonorahq.sonora.data.LocalPlaylistStore
import org.sonorahq.sonora.data.UiSettings
import org.sonorahq.sonora.data.detectFolderPlaylists
import org.sonorahq.sonora.service.MediaPlaybackService
import org.sonorahq.sonora.ui.components.WebAuthSpec
import java.io.File

/**
 * Unified playback model displayed by the Mini Player, Now Playing screen, and Android
 * lockscreen/notification media session — seamlessly supporting both `sonora-core` streaming
 * playback and local device/SD card playback.
 */
data class ActiveNowPlaying(
    val isLocal: Boolean = false,
    val provider: String = "",
    val trackId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val coverModel: Any? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeat: Repeat = Repeat.OFF,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val quality: String? = null,
    val lossless: Boolean = false,
    val sleepTimer: SleepTimer? = null,
    val albumId: String? = null,
) {
    val hasTrack: Boolean get() = title.isNotEmpty()
}

data class PendingSignIn(
    val service: Service,
    val prompt: SignInPrompt? = null,
    val webSpec: WebAuthSpec? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

class SonoraController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val preferences = AppPreferences(context)
    val uiSettings: StateFlow<UiSettings> = preferences.settings

    val localRepo = LocalMusicRepository(context)
    val localPlaylistStore = LocalPlaylistStore(context)
    val localPlaylists: StateFlow<List<LocalPlaylist>> = localPlaylistStore.playlists
    val localEngine = LocalAudioEngine(context) { err -> emitMessage(err) }

    private val imageLoader = ImageLoader(context)

    private val _corePlayback = MutableStateFlow(
        Playback(
            track = null,
            origin = null,
            status = Status.IDLE,
            positionMs = 0UL,
            durationMs = 0UL,
            shuffle = false,
            repeat = Repeat.OFF,
            hasNext = false,
            hasPrevious = false,
            autoplay = false,
            quality = null,
            lossless = false,
            sleep = null,
            skipped = emptyList(),
            tap = 0UL,
            device = null,
        )
    )
    private val _coreQueue = MutableStateFlow(
        Queue(past = emptyList(), current = null, upcoming = emptyList(), source = null)
    )
    val coreQueue: StateFlow<Queue> = _coreQueue.asStateFlow()

    private val _nowPlaying = MutableStateFlow(ActiveNowPlaying())
    val nowPlaying: StateFlow<ActiveNowPlaying> = _nowPlaying.asStateFlow()

    private val _adaptiveAccent = MutableStateFlow<Color?>(null)
    val adaptiveAccent: StateFlow<Color?> = _adaptiveAccent.asStateFlow()
    private var lastExtractedCover: Any? = null

    private val _services = MutableStateFlow<List<Service>>(emptyList())
    val services: StateFlow<List<Service>> = _services.asStateFlow()

    private val _accounts = MutableStateFlow<List<Account>>(emptyList())
    val accounts: StateFlow<List<Account>> = _accounts.asStateFlow()

    private val _activeAccountSlug = MutableStateFlow<String?>(null)
    val activeAccountSlug: StateFlow<String?> = _activeAccountSlug.asStateFlow()

    private val _homeFeed = MutableStateFlow<HomeFeed?>(null)
    val homeFeed: StateFlow<HomeFeed?> = _homeFeed.asStateFlow()

    private val _homeLoading = MutableStateFlow(false)
    val homeLoading: StateFlow<Boolean> = _homeLoading.asStateFlow()

    private val _searchResults = MutableStateFlow(
        SearchResults(best = null, tracks = emptyList(), albums = emptyList(), artists = emptyList(), playlists = emptyList())
    )
    val searchResults: StateFlow<SearchResults> = _searchResults.asStateFlow()

    private val _searchLoading = MutableStateFlow(false)
    val searchLoading: StateFlow<Boolean> = _searchLoading.asStateFlow()

    private val _librarySongs = MutableStateFlow<SongList?>(null)
    val librarySongs: StateFlow<SongList?> = _librarySongs.asStateFlow()

    private val _libraryAlbums = MutableStateFlow<AlbumList?>(null)
    val libraryAlbums: StateFlow<AlbumList?> = _libraryAlbums.asStateFlow()

    private val _libraryArtists = MutableStateFlow<ArtistList?>(null)
    val libraryArtists: StateFlow<ArtistList?> = _libraryArtists.asStateFlow()

    private val _libraryPlaylists = MutableStateFlow<PlaylistList?>(null)
    val libraryPlaylists: StateFlow<PlaylistList?> = _libraryPlaylists.asStateFlow()

    private val _likedTrackIds = MutableStateFlow<Set<String>>(emptySet())
    val likedTrackIds: StateFlow<Set<String>> = _likedTrackIds.asStateFlow()

    private val _downloads = MutableStateFlow<DownloadList?>(null)
    val downloads: StateFlow<DownloadList?> = _downloads.asStateFlow()

    private val _lyrics = MutableStateFlow<LyricsAnswer?>(null)
    val lyrics: StateFlow<LyricsAnswer?> = _lyrics.asStateFlow()
    private var lyricsTrackKey: String? = null
    private var lyricsJob: Job? = null

    private val _corePreferences = MutableStateFlow<Preferences?>(null)
    val corePreferences: StateFlow<Preferences?> = _corePreferences.asStateFlow()

    private val _localTracks = MutableStateFlow<List<LocalAudioTrack>>(emptyList())
    val localTracks: StateFlow<List<LocalAudioTrack>> = _localTracks.asStateFlow()

    private val _localScanning = MutableStateFlow(false)
    val localScanning: StateFlow<Boolean> = _localScanning.asStateFlow()

    private val _pendingSignIn = MutableStateFlow<PendingSignIn?>(null)
    val pendingSignIn: StateFlow<PendingSignIn?> = _pendingSignIn.asStateFlow()

    private val _browserCheck = MutableStateFlow<WebAuthSpec?>(null)
    val browserCheck: StateFlow<WebAuthSpec?> = _browserCheck.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var core: Sonora? = null
    private var searchJob: Job? = null
    private var homeJob: Job? = null
    private var lastServiceStarted = false

    val defaultArrangement = Arrangement(
        sorting = null,
        sieve = Sieve(
            duration = null,
            years = null,
            tracks = null,
            hideExplicit = false,
            favorites = false,
            byYou = false,
        ),
        seed = 0UL,
    )

    init {
        startCore()
        observeLocalPlayback()
        observeNetwork()
    }

    private fun startCore() {
        val logFile = File(context.cacheDir, "sonora.log").absolutePath
        val dataDir = File(context.filesDir, "sonora_data").apply { mkdirs() }.absolutePath

        val listener = object : Listener {
            override fun playback(playback: Playback) {
                _corePlayback.value = playback
                if (playback.status == Status.PLAYING || playback.status == Status.LOADING) {
                    localEngine.deactivate()
                }
                publishUnifiedPlayback()
                val track = playback.track
                if (track != null && track.id.isNotEmpty()) {
                    val key = "${track.provider}:${track.id}"
                    if (key != lyricsTrackKey) {
                        fetchLyrics(track.provider, track.id)
                        runCatching { core?.lyricsAhead() }
                    }
                }
            }

            override fun progress(positionMs: ULong, durationMs: ULong) {
                _corePlayback.update { it.copy(positionMs = positionMs, durationMs = durationMs) }
                if (!localEngine.state.value.active) {
                    _nowPlaying.update {
                        it.copy(
                            positionMs = positionMs.toLong(),
                            durationMs = durationMs.toLong().coerceAtLeast(it.durationMs),
                        )
                    }
                }
            }

            override fun queue(queue: Queue) {
                _coreQueue.value = queue
            }

            override fun problem(problem: Problem) {
                val msg = when (problem) {
                    is Problem.Unavailable -> "Track unavailable on this service"
                    is Problem.TimedOut -> "Playback request timed out"
                    is Problem.Throttled -> "Rate-limited by service, retrying…"
                    is Problem.Refused -> "Service refused playback"
                    is Problem.Denied -> "This account cannot stream directly in Sonora"
                    is Problem.DeviceLost -> "Device ${problem.device} disconnected"
                    is Problem.Gated -> "Sign in required to play this track"
                    is Problem.Unsubscribed -> "A paid subscription is required to stream full tracks"
                    is Problem.Blocked -> "Service blocked this network"
                    is Problem.Offline -> "Offline — waiting for network"
                    is Problem.Stopped -> if (problem.timedOut) "Playback timed out" else "Several tracks failed to load"
                    is Problem.NoRadio -> "No radio tracks found for ${problem.name}"
                    is Problem.Failed -> problem.message.ifBlank { "Playback error" }
                }
                emitMessage(msg)
            }

            override fun notice(notice: PlayerNotice) {
                when (notice) {
                    is PlayerNotice.SleepEnded -> emitMessage("Sleep timer stopped playback")
                    is PlayerNotice.QueueRemoved -> emitMessage("Removed ${notice.count} from queue")
                    is PlayerNotice.QueueCleared -> emitMessage("Cleared upcoming queue")
                    is PlayerNotice.KeyRefused -> emitMessage("${notice.service} API key was rejected")
                }
            }

            override fun session(together: Together) {}
            override fun sessionNotice(notice: SessionNotice) {}
            override fun sessionFollows(slug: String) {
                selectAccount(slug)
            }
        }

        try {
            val instance = Sonora.start(logFile, dataDir, listener)
            core = instance
            _services.value = instance.services()
            _corePreferences.value = instance.preferences()

            instance.watchAccounts(object : AccountWatcher {
                override fun returned(slug: String) {
                    refreshAccounts()
                    if (_activeAccountSlug.value == slug) {
                        loadHome(slug)
                        loadLibrary(slug, refresh = false)
                    }
                }

                override fun lapsed(slug: String, problem: SignInProblem) {
                    refreshAccounts()
                    emitMessage("Account $slug needs sign-in again")
                }
            })

            instance.watchLibrary(object : LibraryListener {
                override fun changed(provider: String) {
                    if (_activeAccountSlug.value == provider) {
                        scope.launch { refreshLibraryLists(provider) }
                    }
                }
            })

            instance.watchDownloads(object : DownloadsListener {
                override fun changed() {
                    _activeAccountSlug.value?.let { slug ->
                        _downloads.value = runCatching { instance.downloads(slug) }.getOrNull()
                    }
                }

                override fun progressed() {
                    _activeAccountSlug.value?.let { slug ->
                        _downloads.value = runCatching { instance.downloads(slug) }.getOrNull()
                    }
                }
            })

            restoreSavedAccounts(instance)
            watchBrowserChecks(instance)
            PoTokenMinter(context, instance, scope).start()
        } catch (t: Throwable) {
            Log.e("SonoraController", "Failed to start Sonora core", t)
            emitMessage("Core init failed: ${t.message}")
        }
    }

    private fun restoreSavedAccounts(instance: Sonora) {
        scope.launch {
            val kept = withContext(Dispatchers.IO) {
                runCatching { instance.keptAccounts() }.getOrDefault(emptyList())
            }
            val preferred = preferences.settings.value.activeAccountSlug
            val restoredList = mutableListOf<Account>()
            for (account in kept) {
                val restored = withContext(Dispatchers.IO) {
                    runCatching { instance.restore(account.slug) }.getOrNull()
                }
                if (restored != null) {
                    restoredList += restored
                }
            }
            refreshAccounts()
            val all = _accounts.value
            val chosen = all.firstOrNull { it.slug == preferred }?.slug
                ?: all.firstOrNull()?.slug
            if (chosen != null) {
                selectAccount(chosen)
            }
        }
    }

    private fun watchBrowserChecks(instance: Sonora) {
        scope.launch(Dispatchers.IO) {
            while (true) {
                try {
                    instance.checkAsked()
                    val check = instance.checkWanted() ?: continue
                    _browserCheck.value = WebAuthSpec(
                        title = "${check.service} Verification",
                        url = check.web.url,
                        domain = check.web.domain,
                        proofCookieNames = check.web.proof,
                        userAgent = check.web.agent,
                        injectScript = check.script,
                        captureCookies = true,
                    )
                } catch (_: Throwable) {
                    break
                }
            }
        }
    }

    fun submitBrowserCheck(cookies: String?) {
        _browserCheck.value = null
        runCatching { core?.checkAnswer(cookies) }
    }

    private fun observeLocalPlayback() {
        scope.launch {
            localEngine.state.collect { local ->
                if (local.active) {
                    publishUnifiedPlayback()
                }
            }
        }
    }

    private fun observeNetwork() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        fun reportCurrent() {
            val net = cm.activeNetwork
            val caps = net?.let { cm.getNetworkCapabilities(it) }
            val reachable = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val metered = cm.isActiveNetworkMetered
            runCatching { core?.setNetwork(reachable, metered) }
        }
        reportCurrent()
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            cm.registerNetworkCallback(req, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = reportCurrent()
                override fun onLost(network: Network) = reportCurrent()
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = reportCurrent()
            })
        }
    }

    private fun publishUnifiedPlayback() {
        val local: LocalPlaybackSnapshot = localEngine.state.value
        val unified = if (local.active && local.currentTrack != null) {
            val t = local.currentTrack!!
            val repeat = when (local.repeatMode) {
                Player.REPEAT_MODE_ALL -> Repeat.ALL
                Player.REPEAT_MODE_ONE -> Repeat.ONE
                else -> Repeat.OFF
            }
            ActiveNowPlaying(
                isLocal = true,
                provider = "local",
                trackId = t.id.toString(),
                title = t.title,
                artist = t.artist,
                album = t.album,
                coverModel = t.albumArtUri,
                isPlaying = local.isPlaying,
                isLoading = local.isLoading,
                positionMs = local.positionMs,
                durationMs = local.durationMs,
                shuffle = local.shuffle,
                repeat = repeat,
                hasNext = local.currentIndex < local.queue.lastIndex,
                hasPrevious = local.currentIndex > 0 || local.positionMs > 3000L,
                quality = t.mimeType.substringAfter('/').uppercase().ifBlank { "LOCAL" },
                lossless = t.mimeType.contains("flac", ignoreCase = true) ||
                    t.mimeType.contains("wav", ignoreCase = true),
            )
        } else {
            val p = _corePlayback.value
            val t = p.track
            ActiveNowPlaying(
                isLocal = false,
                provider = t?.provider ?: "",
                trackId = t?.id ?: "",
                title = t?.name ?: "",
                artist = t?.artists ?: "",
                album = t?.album ?: "",
                coverModel = t?.cover?.let { cover ->
                    runCatching { core?.offlineCover(cover) }.getOrNull()?.let { File(it) }
                        ?: runCatching { core?.coverLarge(t.provider, cover) }.getOrNull()
                        ?: cover
                },
                isPlaying = p.status == Status.PLAYING,
                isLoading = p.status == Status.LOADING,
                positionMs = p.positionMs.toLong(),
                durationMs = p.durationMs.toLong(),
                shuffle = p.shuffle,
                repeat = p.repeat,
                hasNext = p.hasNext,
                hasPrevious = p.hasPrevious,
                quality = p.quality,
                lossless = p.lossless,
                sleepTimer = p.sleep,
                albumId = t?.albumId,
            )
        }

        _nowPlaying.value = unified
        updateMediaService(unified)
        extractCoverAccent(unified.coverModel)
    }

    private fun updateMediaService(state: ActiveNowPlaying) {
        if (state.hasTrack && (state.isPlaying || lastServiceStarted)) {
            lastServiceStarted = true
            val intent = Intent(context, MediaPlaybackService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && state.isPlaying) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }

    private fun extractCoverAccent(coverModel: Any?) {
        if (coverModel == null) {
            if (lastExtractedCover != null) {
                lastExtractedCover = null
                _adaptiveAccent.value = null
            }
            return
        }
        if (coverModel == lastExtractedCover) return
        lastExtractedCover = coverModel
        scope.launch(Dispatchers.IO) {
            val req = ImageRequest.Builder(context)
                .data(coverModel)
                .allowHardware(false)
                .size(128)
                .build()
            val result = runCatching { imageLoader.execute(req) }.getOrNull()
            val bmp: Bitmap? = (result as? SuccessResult)?.drawable?.let {
                (it as? BitmapDrawable)?.bitmap
            }
            if (bmp != null) {
                val palette = Palette.from(bmp).generate()
                val swatch = palette.vibrantSwatch
                    ?: palette.lightVibrantSwatch
                    ?: palette.mutedSwatch
                    ?: palette.dominantSwatch
                _adaptiveAccent.value = swatch?.rgb?.let { Color(it) }
            }
        }
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    fun refreshAccounts() {
        val instance = core ?: return
        _accounts.value = runCatching { instance.accounts() }.getOrDefault(emptyList())
        _services.value = runCatching { instance.services() }.getOrDefault(emptyList())
        _corePreferences.value = runCatching { instance.preferences() }.getOrNull()
    }

    fun selectAccount(slug: String) {
        val instance = core ?: return
        _activeAccountSlug.value = slug
        preferences.setActiveAccountSlug(slug)
        runCatching { instance.showAccount(slug) }
        _corePreferences.value = runCatching { instance.preferences() }.getOrNull()
        loadHome(slug)
        loadLibrary(slug, refresh = false)
        _downloads.value = runCatching { instance.downloads(slug) }.getOrNull()
    }

    fun startSignIn(service: Service, request: SignInRequest) {
        val instance = core ?: return
        _pendingSignIn.value = PendingSignIn(service = service, loading = true)

        val prompts = object : SignInPrompts {
            override fun prompt(prompt: SignInPrompt) {
                val web = if (prompt is SignInPrompt.Secret && service.web != null) {
                    val w = service.web!!
                    WebAuthSpec(
                        title = "Sign in to ${service.name}",
                        url = w.url,
                        domain = w.domain,
                        proofCookieNames = w.proof,
                        userAgent = w.agent,
                        captureCookies = true,
                    )
                } else if (prompt is SignInPrompt.Window) {
                    WebAuthSpec(
                        title = "Sign in to ${service.name}",
                        url = prompt.url,
                        domain = "",
                        proofCookieNames = emptyList(),
                        captureCookies = false,
                    )
                } else null

                _pendingSignIn.update {
                    it?.copy(prompt = prompt, webSpec = web, loading = false)
                }
            }
        }

        scope.launch {
            try {
                val account = withContext(Dispatchers.IO) {
                    instance.signIn(service.slug, request, prompts)
                }
                _pendingSignIn.value = null
                refreshAccounts()
                selectAccount(account.slug)
                emitMessage("Signed in to ${account.service}")
            } catch (e: CoreException.SignIn) {
                _pendingSignIn.update {
                    it?.copy(loading = false, error = "Sign-in failed (${e.problem}): ${e.detail}")
                }
            } catch (t: Throwable) {
                _pendingSignIn.update {
                    it?.copy(loading = false, error = t.message ?: "Sign-in failed")
                }
            }
        }
    }

    fun answerSignIn(input: String) {
        val slug = _pendingSignIn.value?.service?.slug ?: return
        _pendingSignIn.update { it?.copy(loading = true, webSpec = null) }
        runCatching { core?.answerSignIn(slug, input) }
    }

    fun cancelSignIn() {
        val slug = _pendingSignIn.value?.service?.slug
        _pendingSignIn.value = null
        if (slug != null) {
            runCatching { core?.cancelSignIn(slug) }
        }
    }

    fun signOut(slug: String) {
        val instance = core ?: return
        runCatching { instance.signOut(slug) }
        refreshAccounts()
        if (_activeAccountSlug.value == slug) {
            val next = _accounts.value.firstOrNull()?.slug
            _activeAccountSlug.value = next
            preferences.setActiveAccountSlug(next)
            _homeFeed.value = null
            _librarySongs.value = null
            _libraryAlbums.value = null
            _libraryArtists.value = null
            _libraryPlaylists.value = null
            if (next != null) selectAccount(next)
        }
        emitMessage("Signed out")
    }

    fun loadHome(slug: String = _activeAccountSlug.value ?: "") {
        val instance = core ?: return
        if (slug.isBlank()) return
        homeJob?.cancel()
        homeJob = scope.launch {
            _homeLoading.value = true
            val sink = object : HomeSink {
                override fun feed(feed: HomeFeed) {
                    _homeFeed.value = feed
                }

                override fun settled(feed: HomeFeed) {
                    _homeFeed.value = feed
                }
            }
            try {
                withContext(Dispatchers.IO) {
                    instance.home(slug, sink)
                }
            } catch (t: Throwable) {
                Log.w("SonoraController", "home failed: ${t.message}")
            } finally {
                _homeLoading.value = false
            }
        }
    }

    fun search(query: String) {
        val instance = core ?: return
        val slug = _activeAccountSlug.value ?: return
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchResults.value = SearchResults(null, emptyList(), emptyList(), emptyList(), emptyList())
            _searchLoading.value = false
            return
        }
        searchJob = scope.launch {
            _searchLoading.value = true
            val sink = object : SearchSink {
                override fun results(results: SearchResults) {
                    _searchResults.value = results
                }
            }
            try {
                withContext(Dispatchers.IO) {
                    instance.search(slug, query, sink)
                }
            } catch (_: Throwable) {
                // Cancelled by next keystroke or transient error
            } finally {
                _searchLoading.value = false
            }
        }
    }

    fun loadLibrary(slug: String = _activeAccountSlug.value ?: "", refresh: Boolean = false) {
        val instance = core ?: return
        if (slug.isBlank()) return
        scope.launch(Dispatchers.IO) {
            runCatching { instance.openLibrary(slug, refresh) }
            refreshLibraryLists(slug)
        }
    }

    private suspend fun refreshLibraryLists(slug: String) = withContext(Dispatchers.IO) {
        val instance = core ?: return@withContext
        runCatching { instance.librarySongs(slug, defaultArrangement) }.getOrNull()?.let {
            _librarySongs.value = it
        }
        runCatching { instance.libraryAlbums(slug, defaultArrangement) }.getOrNull()?.let {
            _libraryAlbums.value = it
        }
        runCatching { instance.libraryArtists(slug, defaultArrangement) }.getOrNull()?.let {
            _libraryArtists.value = it
        }
        runCatching { instance.libraryPlaylists(slug, defaultArrangement) }.getOrNull()?.let {
            _libraryPlaylists.value = it
        }
        runCatching { instance.likedTracks(slug, false) }.getOrNull()?.let { list ->
            _likedTrackIds.value = list.map { it.id }.toSet()
        }
        runCatching { instance.downloads(slug) }.getOrNull()?.let {
            _downloads.value = it
        }
    }

    suspend fun loadAlbum(provider: String, id: String): AlbumDetail? = withContext(Dispatchers.IO) {
        val instance = core ?: return@withContext null
        runCatching { instance.album(provider, id) }.getOrNull()
    }

    suspend fun loadArtist(provider: String, id: String): ArtistDetail? = withContext(Dispatchers.IO) {
        val instance = core ?: return@withContext null
        runCatching { instance.artist(provider, id) }.getOrNull()
    }

    suspend fun loadPlaylist(provider: String, id: String): PlaylistDetail? = withContext(Dispatchers.IO) {
        val instance = core ?: return@withContext null
        val detail = runCatching { instance.playlist(provider, id) }.getOrNull()
        scope.launch(Dispatchers.IO) { runCatching { instance.finishPlaylist(provider, id) } }
        detail
    }

    fun playTracks(provider: String, trackIds: List<String>, index: Int, origin: Origin? = null) {
        val instance = core ?: return
        if (trackIds.isEmpty()) return
        localEngine.deactivate()
        val p = runCatching {
            instance.play(provider, trackIds, index.coerceAtLeast(0).toUInt(), origin)
        }.getOrNull()
        if (p != null) {
            _corePlayback.value = p
            publishUnifiedPlayback()
        }
    }

    fun playAll(provider: String, trackIds: List<String>, shuffled: Boolean, origin: Origin? = null) {
        val instance = core ?: return
        if (trackIds.isEmpty()) return
        localEngine.deactivate()
        val p = runCatching {
            instance.playAll(provider, trackIds, shuffled, origin)
        }.getOrNull()
        if (p != null) {
            _corePlayback.value = p
            publishUnifiedPlayback()
        }
    }

    fun playCollection(provider: String, origin: Origin, shuffled: Boolean = false) {
        val instance = core ?: return
        localEngine.deactivate()
        scope.launch(Dispatchers.IO) {
            runCatching { instance.playCollection(provider, origin, shuffled) }
                .onFailure { emitMessage("Could not play ${origin.name}") }
        }
    }

    fun startStation(provider: String, station: Station) {
        val instance = core ?: return
        localEngine.deactivate()
        scope.launch(Dispatchers.IO) {
            runCatching {
                instance.startCollectionRadio(
                    provider,
                    Origin(OriginKind.STATION, station.id, station.name),
                )
            }.onFailure { emitMessage("Could not start ${station.name}") }
        }
    }

    fun queueNext(provider: String, trackId: String) {
        val instance = core ?: return
        runCatching { instance.queueTracks(provider, listOf(trackId), QueuePlace.NEXT) }
        emitMessage("Added to Play Next")
    }

    fun queueEnd(provider: String, trackId: String) {
        val instance = core ?: return
        runCatching { instance.queueTracks(provider, listOf(trackId), QueuePlace.END) }
        emitMessage("Added to Queue")
    }

    fun startTrackRadio(provider: String, trackId: String) {
        val instance = core ?: return
        localEngine.deactivate()
        runCatching { instance.startRadio(provider, trackId) }
            .onSuccess { p ->
                if (p != null) {
                    _corePlayback.value = p
                    publishUnifiedPlayback()
                    emitMessage("Started track radio")
                } else {
                    emitMessage("Radio unavailable for this track")
                }
            }
    }

    // --- Streaming Playlist Management ---

    fun createStreamingPlaylist(
        provider: String,
        name: String,
        trackIds: List<String> = emptyList(),
        onCreated: ((Playlist) -> Unit)? = null,
    ) {
        val instance = core ?: return
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    instance.createPlaylist(provider, cleanName, trackIds)
                }
            }.onSuccess { pl ->
                emitMessage("Created playlist \"${pl.name}\"")
                refreshLibraryLists(provider)
                onCreated?.invoke(pl)
            }.onFailure { err ->
                emitMessage("Could not create playlist: ${err.message ?: "error"}")
            }
        }
    }

    fun addToStreamingPlaylist(provider: String, playlistId: String, playlistName: String, trackIds: List<String>) {
        val instance = core ?: return
        if (trackIds.isEmpty()) return
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    instance.addToPlaylist(provider, playlistId, trackIds)
                }
            }.onSuccess {
                emitMessage("Added to \"$playlistName\"")
                refreshLibraryLists(provider)
            }.onFailure { err ->
                emitMessage("Could not add to playlist: ${err.message ?: "error"}")
            }
        }
    }

    fun removeFromStreamingPlaylist(
        provider: String,
        playlistId: String,
        trackIds: List<String>,
        onDone: (() -> Unit)? = null,
    ) {
        val instance = core ?: return
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    instance.removeFromPlaylist(provider, playlistId, trackIds)
                }
            }.onSuccess {
                emitMessage("Removed from playlist")
                refreshLibraryLists(provider)
                onDone?.invoke()
            }.onFailure { err ->
                emitMessage("Could not remove track: ${err.message ?: "error"}")
            }
        }
    }

    fun renameStreamingPlaylist(
        provider: String,
        playlistId: String,
        newName: String,
        onDone: (() -> Unit)? = null,
    ) {
        val instance = core ?: return
        val clean = newName.trim()
        if (clean.isBlank()) return
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    instance.editPlaylist(provider, playlistId, clean, CoverChange.Keep)
                }
            }.onSuccess {
                emitMessage("Renamed playlist to \"$clean\"")
                refreshLibraryLists(provider)
                onDone?.invoke()
            }.onFailure { err ->
                emitMessage("Could not rename playlist: ${err.message ?: "error"}")
            }
        }
    }

    fun deleteStreamingPlaylist(provider: String, playlistId: String, onDone: (() -> Unit)? = null) {
        val instance = core ?: return
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    instance.deletePlaylist(provider, playlistId)
                }
            }.onSuccess {
                emitMessage("Deleted playlist")
                refreshLibraryLists(provider)
                onDone?.invoke()
            }.onFailure { err ->
                emitMessage("Could not delete playlist: ${err.message ?: "error"}")
            }
        }
    }

    suspend fun loadPlaylistFolder(provider: String, folderId: String): List<PlaylistRow> =
        withContext(Dispatchers.IO) {
            val instance = core ?: return@withContext emptyList()
            runCatching { instance.folderPlaylists(provider, folderId) }.getOrNull().orEmpty()
        }

    // --- Local Playlist Management ---

    fun createLocalPlaylist(name: String, trackIds: List<Long> = emptyList()): LocalPlaylist {
        val pl = localPlaylistStore.create(name, trackIds)
        emitMessage("Created playlist \"${pl.name}\"")
        return pl
    }

    fun renameLocalPlaylist(playlistId: String, newName: String) {
        localPlaylistStore.rename(playlistId, newName)
        emitMessage("Renamed playlist")
    }

    fun deleteLocalPlaylist(playlistId: String) {
        localPlaylistStore.delete(playlistId)
        emitMessage("Deleted playlist")
    }

    fun addTracksToLocalPlaylist(playlistId: String, playlistName: String, trackIds: List<Long>) {
        localPlaylistStore.addTracks(playlistId, trackIds)
        emitMessage("Added to \"$playlistName\"")
    }

    fun removeTrackFromLocalPlaylist(playlistId: String, index: Int) {
        localPlaylistStore.removeTrackAt(playlistId, index)
        emitMessage("Removed from playlist")
    }

    fun moveTrackInLocalPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        localPlaylistStore.moveTrack(playlistId, fromIndex, toIndex)
    }

    fun resolveLocalPlaylistTracks(playlist: LocalPlaylist): List<LocalAudioTrack> {
        val byId = _localTracks.value.associateBy { it.id }
        return playlist.trackIds.mapNotNull { byId[it] }
    }

    fun queueLocalNext(track: LocalAudioTrack) {
        runCatching { core?.pause() }
        localEngine.queueNext(track)
        emitMessage("Added \"${track.title}\" to Play Next")
    }

    fun queueLocalEnd(track: LocalAudioTrack) {
        runCatching { core?.pause() }
        localEngine.queueEnd(track)
        emitMessage("Added \"${track.title}\" to Queue")
    }

    fun toggleLikeCurrentTrack() {
        val cur = _nowPlaying.value
        if (cur.isLocal || cur.provider.isBlank() || cur.trackId.isBlank()) return
        toggleLikeTrack(cur.provider, cur.trackId)
    }

    fun toggleLikeTrack(provider: String, trackId: String) {
        val instance = core ?: return
        val currentlyLiked = _likedTrackIds.value.contains(trackId)
        val next = !currentlyLiked
        _likedTrackIds.update { if (next) it + trackId else it - trackId }
        scope.launch(Dispatchers.IO) {
            runCatching { instance.setTrackLiked(provider, trackId, next) }
                .onFailure {
                    _likedTrackIds.update { if (currentlyLiked) it + trackId else it - trackId }
                }
        }
    }

    fun downloadCollection(provider: String, kind: CollectionKind, id: String, label: String) {
        val instance = core ?: return
        scope.launch(Dispatchers.IO) {
            runCatching { instance.downloadCollection(provider, kind, id) }
                .onSuccess { emitMessage("Downloading $label…") }
                .onFailure { emitMessage("Download not supported by this provider") }
        }
    }

    fun playLocalTracks(tracks: List<LocalAudioTrack>, startIndex: Int) {
        runCatching { core?.pause() }
        localEngine.playTracks(tracks, startIndex)
        _lyrics.value = null
        lyricsTrackKey = null
    }

    fun scanLocalMusic() {
        scope.launch {
            _localScanning.value = true
            val scanned = localRepo.scanDeviceMusic()
            _localTracks.value = scanned
            val folderPlaylists = detectFolderPlaylists(scanned)
            localPlaylistStore.syncFolderPlaylists(folderPlaylists)
            _localScanning.value = false
        }
    }

    fun togglePlayPause() {
        if (localEngine.state.value.active) {
            localEngine.togglePlayPause()
        } else {
            core?.togglePlay()?.let {
                _corePlayback.value = it
                publishUnifiedPlayback()
            }
        }
    }

    fun pause() {
        if (localEngine.state.value.active) {
            localEngine.pause()
        } else {
            core?.pause()?.let {
                _corePlayback.value = it
                publishUnifiedPlayback()
            }
        }
    }

    fun standAside() {
        if (localEngine.state.value.active) {
            localEngine.pause()
        } else {
            core?.standAside()?.let {
                _corePlayback.value = it
                publishUnifiedPlayback()
            }
        }
    }

    fun resume() {
        if (localEngine.state.value.active) {
            localEngine.resume()
        } else {
            core?.resume()?.let {
                _corePlayback.value = it
                publishUnifiedPlayback()
            }
        }
    }

    fun next() {
        if (localEngine.state.value.active) {
            localEngine.next()
        } else {
            core?.next()?.let {
                _corePlayback.value = it
                publishUnifiedPlayback()
            }
        }
    }

    fun previous() {
        if (localEngine.state.value.active) {
            localEngine.previous()
        } else {
            core?.previous()?.let {
                _corePlayback.value = it
                publishUnifiedPlayback()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        if (localEngine.state.value.active) {
            localEngine.seekTo(clamped)
        } else {
            core?.seek(clamped.toULong())
            _nowPlaying.update { it.copy(positionMs = clamped) }
        }
    }

    fun toggleShuffle() {
        if (localEngine.state.value.active) {
            localEngine.setShuffle(!localEngine.state.value.shuffle)
        } else {
            val next = !_corePlayback.value.shuffle
            core?.setShuffle(next)?.let {
                _corePlayback.value = it
                publishUnifiedPlayback()
            }
        }
    }

    fun cycleRepeat() {
        if (localEngine.state.value.active) {
            localEngine.cycleRepeat()
        } else {
            val next = when (_corePlayback.value.repeat) {
                Repeat.OFF -> Repeat.ALL
                Repeat.ALL -> Repeat.ONE
                Repeat.ONE -> Repeat.OFF
            }
            core?.setRepeat(next)?.let {
                _corePlayback.value = it
                publishUnifiedPlayback()
            }
        }
    }

    fun jumpQueue(uid: String) {
        core?.jump(uid)?.let {
            _corePlayback.value = it
            publishUnifiedPlayback()
        }
    }

    fun removeFromQueue(uid: String) {
        core?.removeQueued(uid)
    }

    fun clearQueue() {
        core?.clearUpcoming()
    }

    fun setSleepMinutes(minutes: Int?) {
        val instance = core ?: return
        val p = if (minutes == null) {
            instance.cancelSleep()
        } else if (minutes == 0) {
            instance.sleepAtEndOfTrack()
        } else {
            instance.sleepAfter(minutes.toUInt())
        }
        _corePlayback.value = p
        publishUnifiedPlayback()
    }

    private fun fetchLyrics(provider: String, trackId: String) {
        val instance = core ?: return
        lyricsTrackKey = "$provider:$trackId"
        _lyrics.value = null
        lyricsJob?.cancel()
        lyricsJob = scope.launch(Dispatchers.IO) {
            val early = object : LyricsListener {
                override fun early(answer: LyricsAnswer) {
                    if (lyricsTrackKey == "$provider:$trackId") {
                        _lyrics.value = answer
                    }
                }
            }
            runCatching { instance.lyrics(provider, trackId, early) }
                .getOrNull()
                ?.let { ans ->
                    if (lyricsTrackKey == "$provider:$trackId") {
                        _lyrics.value = ans
                    }
                }
        }
    }

    // --- Core audio / lyrics preferences ---

    fun refreshPreferences() {
        _corePreferences.value = runCatching { core?.preferences() }.getOrNull()
    }

    fun setNormalisation(on: Boolean) {
        core?.setNormalisation(on)
        refreshPreferences()
    }

    fun setGapless(on: Boolean) {
        core?.setGapless(on)
        refreshPreferences()
    }

    fun setSponsorblock(on: Boolean) {
        core?.setSponsorblock(on)
        refreshPreferences()
    }

    fun setBlockAi(on: Boolean) {
        core?.setBlockAi(on)
        refreshPreferences()
    }

    fun setEqualizer(on: Boolean) {
        core?.setEqualizer(on)
        refreshPreferences()
    }

    fun setLimiter(on: Boolean) {
        core?.setLimiter(on)
        refreshPreferences()
    }

    fun playEqPreset(preset: EqualizerPreset) {
        core?.playPreset(preset)
        refreshPreferences()
    }

    fun setEqTone(bass: Double, treble: Double, settled: Boolean = true) {
        core?.setTone(bass, treble, settled)
        refreshPreferences()
    }

    fun setLyricsEnabled(on: Boolean) {
        core?.setLyrics(on)
        refreshPreferences()
    }

    fun setKaraoke(on: Boolean) {
        core?.setKaraoke(on)
        refreshPreferences()
    }

    fun setRomanizedLyrics(on: Boolean) {
        core?.setRomanizedLyrics(on)
        refreshPreferences()
    }
}
