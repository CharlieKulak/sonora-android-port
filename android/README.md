# Sonora for Android (`arm64-v8a`)

A native Jetpack Compose Android port of [Sonora](https://github.com/sonorahq/sonora), powered by `sonora-core`'s Rust mobile backend (`libsonora_core.so`, direct AAudio output) and tuned for dual-screen handhelds like the **Retroid Pocket Duo** (4.5" 1280×960 4:3 bottom screen & 5.5" 1920×1080 16:9 top screen).

## Features

- **Adaptive Dual-Screen & 4:3 Scaling**
  - **4:3 Compact Handheld mode** (Retroid Pocket Duo bottom screen, 1280×960): compact 60 dp left icon rail to maximize vertical height, 3–4 column grids, slim mini-player bar, and side-by-side Now Playing + Queue/Lyrics split.
  - **16:9 Wide mode** (Retroid Pocket Duo top screen, 1920×1080): desktop-style labeled left sidebar, 4–5 column grids, and wide Now Playing view.
  - **Portrait phone fallback**: bottom navigation bar and stacked Now Playing view.
  - Independent saved UI scale sliders (75%–135%) per aspect ratio in **Settings → Display & Retroid Duo Scaling**, plus seamless resize when moving between screens without interrupting playback.
  - Full D-pad focus navigation and optional gamepad shortcuts (`L1`/`R1` prev/next, `Y` play/pause, `X` Now Playing, `B` back).
- **Streaming Services via `sonora-core`**: YouTube Music (with 1-tap Guest Mode & PO-token minting), Spotify, Apple Music, Tidal, Deezer, SoundCloud, Jellyfin, Plex, and Subsonic — including native WebView sign-in, synced/karaoke lyrics, offline downloads, gapless playback, loudness normalisation, SponsorBlock, sleep timer, and 10-band DSP equalizer.
- **Local & microSD Music**: scans internal and SD card audio (FLAC, MP3, OGG, Opus, M4A, WAV) via MediaStore, browses by Songs / Albums / Artists / Playlists, auto-imports non-album `Music/` subfolders as ordered playlists, and supports creating/renaming/reordering/deleting playlists.
- **Background Playback**: foreground `MediaSessionCompat` service with lockscreen & notification media controls, audio focus, and headphone-unplug pause.
- **Sonora Visual Identity**: bundled Inter typography, Sonora waveform icon, all 9 desktop themes (OLED-friendly Sonora Dark, Light, Catppuccin Mocha/Latte, Dracula, Nord, Gruvbox Dark, Rosé Pine, Solarized Dark), and adaptive cover-art accent tinting.

## Building from Source

Requirements:
- Rust toolchain with `aarch64-linux-android` target (`rustup target add aarch64-linux-android`)
- Android SDK (API 35) and Android NDK `27.2.12479018`
- `libclang` (for `rquickjs` bindgen)
- JDK 17+ and Gradle 8.11+

```sh
./scripts/build-android.sh
```

The signed arm64 APK is written to `sonora-0.55.2-arm64-v8a.apk`.
