# sonora-android-port

Fork of [sonorahq/sonora](https://github.com/sonorahq/sonora) adding a native **arm64-v8a Android** client (`android/`) backed by `sonora-core`'s Rust mobile library (`libsonora_core.so`, direct AAudio output) and Jetpack Compose.

For upstream desktop Rust/GPUI conventions, see [AGENTS.md](./AGENTS.md).

## Repository Layout

```
android/                                    Native Kotlin + Jetpack Compose Android app (minSdk 26, targetSdk 35, arm64-v8a)
  app/src/main/
    java/org/sonorahq/sonora/
      SonoraApp.kt                          Application entry point; attaches NativeHost before starting Sonora
      MainActivity.kt                       Edge-to-edge shell, adaptive density scaling, gamepad/media keys, navigation
      core/sonora_core.kt                   Generated UniFFI Kotlin bindings for sonora-core/crates/mobile
      model/
        NativeHost.kt                       JNI bridge (`Java_org_sonorahq_sonora_model_NativeHost_attach`)
        SonoraController.kt                 Central state holder bridging sonora-core and LocalAudioEngine via StateFlow
        PoTokenMinter.kt                    Hidden WebView minter for YouTube Music proof-of-origin tokens
      service/MediaPlaybackService.kt       Foreground MediaSessionCompat service, notification controls, sole owner of AudioFocus
      data/
        LocalMusicRepository.kt             MediaStore audio scanner & non-album folder-to-playlist detector
        LocalAudioEngine.kt                 Media3 ExoPlayer wrapper for local device/SD audio
        LocalPlaylistStore.kt               JSON persistence for local & auto-synced folder playlists
        AppPreferences.kt                   Theme, adaptive tint, gamepad shortcuts, per-aspect-ratio UI scale prefs
      ui/
        theme/SonoraTheme.kt                Inter typography, all 9 desktop Sonora palettes, cover-art adaptive tinting
        layout/AdaptiveLayout.kt            ScreenForm ladder (CompactLandscape4x3, WideLandscape16x9, PortraitPhone)
        components/                         Shared UI primitives, WebView sign-in/check dialog, playlist & track action dialogs
        screens/                            Home, Search, Library, Local, Album/Artist/Playlist details, NowPlaying, Settings
    res/                                    Adaptive vector launcher icon, notification icon, bundled Inter fonts
  app/src/test/                             JVM unit tests (AdaptiveLayoutTest, FolderPlaylistDetectionTest)
scripts/build-android.sh                    End-to-end build script: cross-compiles libsonora_core.so, runs uniffi-bindgen, builds APK
vendor/sonora-core/                         Gitignored checkout of sonorahq/sonora-core pinned to Cargo.toml's rev
```

## Architecture & Invariants

- **Single AudioFocus owner**: `MediaPlaybackService` centrally owns Android `AudioFocus`. Keep `handleAudioFocus = false` in `LocalAudioEngine` (`ExoPlayer`) so the service and ExoPlayer never steal focus from each other.
- **Native initialization order**: `NativeHost.attach(context, filesDir, cacheDir)` must run once in `SonoraApp.onCreate()` before `Sonora.start(...)` so `ndk-context`, `SSL_CERT_DIR`, and `XDG_*` paths are initialized for AAudio/cpal and rustls.
- **Adaptive layouts & scaling**:
  - `MainActivity` declares `resizeableActivity="true"` and handles `orientation|screenSize|screenLayout|smallestScreenSize|density|uiMode` in `configChanges` so multi-window and multi-display transitions never restart playback.
  - `AdaptiveLayout.kt` classifies viewports into `CompactLandscape4x3` (60 dp compact icon rail, 3–4 col grids, side-by-side Now Playing), `WideLandscape16x9` (labeled desktop-style sidebar, 4–5 col grids, wide Now Playing), and `PortraitPhone` (bottom nav bar, tabbed Now Playing).
  - UI scale multipliers (75%–135%) are persisted independently per `ScreenForm` in `AppPreferences`.
- **Local folder playlists**: `detectFolderPlaylists` in `LocalMusicRepository.kt` turns non-album `Music/` subfolders into naturally sorted playlists while skipping `Album - …` folders and respecting user-deleted playlists via `LocalPlaylistStore`.
- **Opaque overlays**: Full-screen overlays like `NowPlayingScreen` must paint an opaque base (`palette.background` + `lerp` gradient) and consume pointer events so underlying screens do not bleed through.

## Building & Testing

### Full build (Rust `libsonora_core.so` + UniFFI bindings + signed arm64 APK)
Requires Rust with `aarch64-linux-android`, Android SDK (API 35), Android NDK `27.2.12479018`, `libclang` (for `rquickjs` bindgen), JDK 17+, and Gradle 8.11+:

```sh
./scripts/build-android.sh
```

Output APK: `sonora-0.55.2-arm64-v8a.apk` (gitignored).

### Android-only rebuild & unit tests (when `libsonora_core.so` is already built)
```sh
cd android
gradle assembleRelease testReleaseUnitTest --no-daemon
```

### Installing & verifying over ADB
```sh
adb install -r sonora-0.55.2-arm64-v8a.apk
adb shell dumpsys audio | grep -A 15 -i "PlaybackActivityMonitor"
```

## Git & Release Conventions

- Never commit build outputs (`android/build/`, `android/app/build/`, `android/.gradle/`), `android/local.properties`, compiled native libraries (`android/app/src/main/jniLibs/`), `.apk` files, or signing keystores (`android/*.jks`). Distribute compiled APKs via GitHub Releases.
- `android/app/build.gradle.kts` uses `android/sonora-sideload.jks` when present and falls back to debug signing on fresh clones.
- Keep `origin` pointed at the fork (`CharlieKulak/sonora-android-port`) and `upstream` at `sonorahq/sonora`.
- Follow Conventional Commits (`type(scope): description`, lowercase, imperative, no trailing period), using `android` as the scope for Android port changes.
