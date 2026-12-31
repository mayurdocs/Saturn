<div align="center">
  <img src="docs/images/saturn-logo.png" alt="Saturn Logo" width="124" height="124" />
  <h1>Saturn</h1>
  <p><strong>Music, refined for speed, clarity, and pure immersion.</strong></p>
  <p>
    <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-black?style=flat-square&logo=android" alt="Platform" />
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-1c1c1e?style=flat-square&logo=jetpackcompose" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/Audio-Media3%20%2F%20ExoPlayer-1c1c1e?style=flat-square" alt="Media3" />
    <img src="https://img.shields.io/badge/Version-v1.0.4-007aff?style=flat-square" alt="Version 1.0.4" />
    <a href="https://saturn-website.saturn-music.workers.dev/#stats"><img src="https://img.shields.io/github/downloads/mayurdocs/Saturn/total?style=flat-square&label=Downloads&color=1c1c1e" alt="Total GitHub Release Downloads" /></a>
    <img src="https://img.shields.io/badge/License-GPL--3.0--only-1c1c1e?style=flat-square" alt="License: GPL-3.0-only" />
  </p>
</div>

<p align="center">
  <img src="docs/images/social-preview.png" alt="Saturn Preview" width="100%" />
</p>

Saturn is an Android music streaming app built with Kotlin, Jetpack Compose, and Media3/ExoPlayer. It pairs a minimal, Apple Music–inspired dark/light interface with fast adaptive streaming, ranged disk caching, zero-restart crossfade, headphone-focused spatial audio processing, synced lyrics, playlists, listening analytics, and optional YouTube Music sign-in.

> **Current Release:** **v1.0.4** (`versionCode 5`) · **Application ID:** `com.music.saturn`  
> Official stable Android release with built-in GitHub Releases update checking and SHA-256 verification.

---

## Live Downloads

| Release | Downloads | Link |
| :--- | :---: | :--- |
| **All Releases** | <img src="https://img.shields.io/github/downloads/mayurdocs/Saturn/total?style=flat-square&label=Total&color=1c1c1e" alt="Total Downloads" /> | [Live APK Stats](https://saturn-website.saturn-music.workers.dev/#stats) |
| **Latest Stable** | <img src="https://img.shields.io/github/downloads/mayurdocs/Saturn/latest/total?style=flat-square&label=Latest&color=1c1c1e" alt="Latest Release Downloads" /> | [Download Latest](https://github.com/mayurdocs/Saturn/releases/latest) |
| `v1.0.4` | <img src="https://img.shields.io/github/downloads/mayurdocs/Saturn/v1.0.4/total?style=flat-square&label=v1.0.4&color=1c1c1e" alt="v1.0.4 Downloads" /> | [Release Notes](https://github.com/mayurdocs/Saturn/releases/tag/v1.0.4) |
| `v1.0.3` | <img src="https://img.shields.io/github/downloads/mayurdocs/Saturn/v1.0.3/total?style=flat-square&label=v1.0.3&color=1c1c1e" alt="v1.0.3 Downloads" /> | [Release Notes](https://github.com/mayurdocs/Saturn/releases/tag/v1.0.3) |
| `v1.0.2` | <img src="https://img.shields.io/github/downloads/mayurdocs/Saturn/v1.0.2/total?style=flat-square&label=v1.0.2&color=1c1c1e" alt="v1.0.2 Downloads" /> | [Release Notes](https://github.com/mayurdocs/Saturn/releases/tag/v1.0.2) |
| `v1.0.1` | <img src="https://img.shields.io/github/downloads/mayurdocs/Saturn/v1.0.1/total?style=flat-square&label=v1.0.1&color=1c1c1e" alt="v1.0.1 Downloads" /> | [Release Notes](https://github.com/mayurdocs/Saturn/releases/tag/v1.0.1) |
| `v1.0.0` | <img src="https://img.shields.io/github/downloads/mayurdocs/Saturn/v1.0.0/total?style=flat-square&label=v1.0.0&color=1c1c1e" alt="v1.0.0 Downloads" /> | [Release Notes](https://github.com/mayurdocs/Saturn/releases/tag/v1.0.0) |

> **Note:** GitHub badges count all downloaded release assets (including checksum files) — not unique installs. For **exact APK-only counts** with automatic future-release tracking, view the [Saturn Live Download Statistics](https://saturn-website.saturn-music.workers.dev/#stats).

---

## Screenshots

Captured directly from Saturn running on Android and presented in iPhone 17 Pro–style frames.

| Home | Full Player | Synced Lyrics | Queue |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/home.png" alt="Saturn Home" width="210" /> | <img src="docs/screenshots/player.png" alt="Saturn Full Player" width="210" /> | <img src="docs/screenshots/lyrics.png" alt="Saturn Lyrics" width="210" /> | <img src="docs/screenshots/queue.png" alt="Saturn Queue" width="210" /> |

| Search & Categories | Library | Your Replay | About |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/search.png" alt="Saturn Search" width="210" /> | <img src="docs/screenshots/library.png" alt="Saturn Library" width="210" /> | <img src="docs/screenshots/replay.png" alt="Saturn Replay" width="210" /> | <img src="docs/screenshots/about.png" alt="Saturn About" width="210" /> |

---

## Key Features

### Playback & Audio Engine
- **Media3 / ExoPlayer pipeline** running inside a foreground `MediaSessionService` (`PlaybackService`) for reliable background and lock-screen playback.
- **Fast adaptive streaming** with Opus/AAC selection, in-flight request deduplication, 15-minute stream URL caching, and adaptive fallback resolution.
- **Chunked disk caching & deep buffering** (`1 MB` ranged chunks, configurable LRU cache limit of `250 MB / 500 MB / 1 GB / 2 GB`, retry backoff on transient chunk drops, and up to `8 MB` lookahead buffer).
- **Gapless preloading & dual-deck Crossfade** (`Off / 2s / 4s / 6s / 8s / 10s`) with equal-power sine/cosine volume automation, synced artwork crossfade, and zero-restart deck swapping (including smooth crossfade on manual **Next** taps).
- **Headphone Spatial Audio** — single ON/OFF toggle in Settings powered by a live PCM binaural DSP processor (`BinauralSpatialDsp` + `SpatialAudioProcessor`) with Android Spatializer compatibility checks and clean bypass when OFF.
- **In-App Updates (`Settings > About > Updates`)** — automatically checks `mayurdocs/Saturn` GitHub Releases (rate-limited and non-blocking), downloads compatible APKs with live progress, verifies published SHA-256 checksums and package ID, and opens Android's official package installer for user approval.
- **Playback controls:** variable speed (`0.75× / 1× / 1.25× / 1.5×`), sleep timer, volume normalization (`LoudnessEnhancer`), shuffle, repeat modes, and optional music video mode.

### Interface & Experience
- **Apple Music–inspired Material 3 UI** with pure AMOLED dark mode (`#000000`) and clean light mode (`#F2F2F7`).
- **Full-screen player** with dynamic artwork backdrop mesh, live seekable playback info panel (source vs decoded format, sample rate, cache state, and spatial status), comments sheet, copy/share actions, and clickable multi-artist credits.
- **Synced lyrics & translation** with smooth animated lyric lines and quick translation controls.
- **Queue management** with drag-to-reorder handles, swipe-to-remove, radio continuation, and song context menus.
- **Search & Browse Categories** with instant search results (songs, albums, playlists, artists, videos) and dedicated gradient category screens.
- **Library & Playlists** supporting create, rename, delete, reorder, remove track, and smart related-song suggestions inside playlists.
- **Home Discovery & Onboarding** with first-run preference setup, optional YouTube Music sign-in, and an on-device listening brain (`SaturnRecommendationBrain`).
- **Your Replay** dedicated activity (`ReplayActivity`) featuring animated circular completion, daily rhythm, artist share, and mood spectrum charts based on local listening history.
- **Settings & About** with cache limit control, Wi-Fi-only streaming, preload/gapless toggles, crossfade, spatial audio, keep screen on, reset settings, and creator links.

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Language** | Kotlin `2.4.21` (Java `17` target) |
| **UI** | Jetpack Compose (`2026.02.01` BOM), Material 3, Material Icons Extended, Navigation Compose |
| **Media & Audio** | AndroidX Media3 / ExoPlayer `1.11.2` (Core, HLS, DASH, Session, DataSource, OkHttp) |
| **Persistence** | Room `2.8.5` (KSP), DataStore Preferences `1.3.0` |
| **Networking & Parsing** | OkHttp `4.12.1`, Ktor Client `3.5.2`, Jsoup `1.22.2`, Kotlinx Serialization `1.11.0`, Coroutines `1.11.0` |
| **Streaming Extraction** | `innertubex-android` (`v0.14.0`), `NewPipeExtractor` (`v0.26.3`), `quickjs-kt-android` (`1.0.14`) |
| **Images** | Coil 3 (`3.7.0`) with OkHttp network fetcher |
| **Build System** | Gradle `9.6.0`, Android Gradle Plugin `9.4.1`, KSP `2.3.16`, Configuration Cache |

---

## Architecture

Saturn follows a single-app modular package structure separating UI screens, Media3 playback control, local storage, and streaming backend components:

```text
app/src/main/java/com/music/
├── saturn/
│   ├── backend/        # BitChordMedia3Engine, BitChordAudioCache, SpatialAudioProcessor,
│   │                   # BinauralSpatialDsp, SaturnRecommendationBrain, account/playlist stores
│   ├── components/     # Reusable Compose UI (artwork, song rows, context menus, motion)
│   ├── data/           # AppContainer, contracts, fallback/sample catalog
│   ├── domain/         # Core domain models & MusicRepository interface
│   ├── lyrics/         # LRC parsing helpers
│   ├── navigation/     # Destinations, bottom nav bar, SaturnNavHost
│   ├── player/         # PlaybackEngine interface, PlaybackService, PlayerViewModel
│   ├── settings/       # UserSettings & DataStoreSettingsRepository
│   ├── ui/             # home, search, library, player, onboarding, replay, settings, theme
│   ├── MainActivity.kt
│   └── SaturnApplication.kt
└── bitchord/
    ├── auth/           # Session data sync helpers
    ├── data/           # InnerTube client, stream resolvers, lyrics providers, HTTP, proxy
    └── playback/       # ChunkedDataSource, DynamicLruCacheEvictor, SleepTimer, EQ/limiter utils
```

- **UI state flow:** Compose screens observe immutable `StateFlow` state exposed by ViewModels and `PlaybackEngine` (`BitChordMedia3Engine`).
- **Playback lifecycle:** Owned by `PlaybackService` (`MediaSessionService`), independent of Activity/screen lifecycle.
- **Audio DSP:** `SpatialAudioProcessor` sits directly inside ExoPlayer's audio renderer sink chain so Spatial Audio processes decoded PCM frames live with zero restart.
- **Debug instrumentation:** `SaturnPerf` timings are gated behind `BuildConfig.DEBUG` and never exposed in the UI.

---

## Requirements & Build Instructions

### Prerequisites
- **Android Studio** with support for **AGP `9.4.1`** and **Compile SDK `37`** (minor API level `2`).
- **JDK `17`** (configured automatically via Gradle / Android Studio).
- **Android device or emulator** running **Android 8.0 (API `26`)** or higher.
- Internet connection to resolve dependencies from Google Maven, Maven Central, and JitPack.

### Build & Run
1. Clone the repository:
   ```bash
   git clone https://github.com/mayurdocs/Saturn.git
   cd Saturn
   ```
2. Open the project in Android Studio and let Gradle sync, **or** build from the command line:
   - **Windows (PowerShell):**
     ```powershell
     .\gradlew.bat :app:assembleDebug
     ```
   - **macOS / Linux:**
     ```bash
     ./gradlew :app:assembleDebug
     ```
3. Run unit tests:
   ```powershell
   .\gradlew.bat :app:testDebugUnitTest
   ```
4. Install onto a connected Android device:
   ```powershell
   .\gradlew.bat :app:installDebug
   ```

> **Note:** `local.properties` and `keystore.properties` are intentionally excluded via `.gitignore`. Copy `keystore.properties.example` to `keystore.properties` (or set `SATURN_KEYSTORE_*` environment variables) to produce signed release builds.

### Signed Release Packaging & Checksums
Use the included PowerShell script to test, build, and generate SHA-256 checksums under `release-assets/`:
```powershell
.\scripts\prepare-release.ps1 -Version 1.0.0
```
**Important:** Back up your release keystore safely outside the repository and keep the same signing key for all future releases so in-app updates upgrade in place. See [CHANGELOG.md](CHANGELOG.md) and [RELEASE_NOTES_v1.0.0.md](RELEASE_NOTES_v1.0.0.md) for v1.0.0 details.

---

## Planned Features & Roadmap

- [x] Official release signing configuration and packaging workflow (`scripts/prepare-release.ps1`, `.github/workflows/android-release.yml`)
- [x] In-app GitHub Releases updater with SHA-256 verification (`Settings > About > Updates`)
- [x] Real device screenshots and branding assets in `docs/`
- [ ] Offline downloads manager for playlists and albums
- [ ] Enhanced playlist import/export and richer library sorting/filtering
- [ ] Broader cross-device and Bluetooth codec/spatial testing
- [ ] Automated instrumentation (UI) tests for core playback and crossfade flows

---

## Known Limitations

- **Third-party endpoints:** Streaming resolution, lyrics availability, and video playback depend on external upstream sources and may change without notice.
- **Signing key required for signed APKs:** Debug builds compile out of the box; signed release APKs require your own `keystore.properties` or CI secrets.
- **Spatial Audio:** Tuned for stereo headphones/earbuds; it is a custom stereo-to-binaural DSP enhancement and **not** Dolby Atmos or multichannel object decoding.
- **Crossfade:** Disabled automatically when Video Mode or Repeat One is active, or when a track is shorter than twice the configured fade duration plus lead margin.
- **Bundled sample/fallback artwork:** See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for details on fallback images under `app/src/main/res/drawable-nodpi/`.
- **Lyrics & metadata:** Availability depends on external providers; fields unavailable for a given track are omitted rather than fabricated.

---

## Credits & Acknowledgements

- **Design & Development:** [Mayur Mahajan](https://github.com/mayurdocs/Saturn) · [Instagram](https://www.instagram.com/mxyur_exe/)
- **Backend & Core Libraries:**
  - [TeamBitChord/BitChord](https://github.com/TeamBitChord/BitChord) — streaming/caching/backend components and design inspiration (`GPL-3.0`)
  - [MetrolistGroup/innertubex](https://github.com/MetrolistGroup/innertubex) — InnerTubeX Android library (`GPL-3.0`)
  - [TeamNewPipe/NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) — fallback stream extraction (`GPL-3.0`)
  - [dokar3/quickjs-kt](https://github.com/dokar3/quickjs-kt) — QuickJS runtime for Android (`Apache-2.0`)
  - [AndroidX / Jetpack Compose / Media3](https://developer.android.com/jetpack) (`Apache-2.0`)
  - [Coil](https://coil-kt.github.io/coil/) (`Apache-2.0`), [OkHttp](https://square.github.io/okhttp/) (`Apache-2.0`), [Ktor](https://ktor.io/) (`Apache-2.0`), [Jsoup](https://jsoup.org/) (`MIT`)
  - **Poppins** typeface bundled under `app/src/main/res/font/` (`SIL Open Font License 1.1`)

---

## License

Saturn is licensed under the **GNU General Public License v3.0 (`GPL-3.0-only`)**. See [LICENSE](LICENSE) for the full text and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for dependency licenses and upstream attributions (`BitChord`, `InnerTubeX`, `NewPipeExtractor`, `quickjs-kt`, `AndroidX / Media3`, `Poppins`, and others).

---

## Disclaimer

Saturn is an independent project created for personal and educational use. It is not affiliated with, endorsed by, or sponsored by Apple, Google, or YouTube. All trademarks, artist names, and streaming content belong to their respective owners.
