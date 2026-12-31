# Changelog

All notable changes to Saturn are documented in this file.

## [1.0.4] — Cinematic Music Videos, Live Video Backdrop, Smart Lyrics Engine, Landscape Mode & Instant Auto-Updates

### Added
- **Rectangular Music Video Player & Persistent Queue Mode:** Videos render in their natural rectangular aspect ratio (`16:9` default, zero cropping/distortion) across Portrait and Landscape. Audio/Video preference persists across the entire queue and app restarts (`prefer_video_mode` in DataStore) via an Apple Music–inspired monochrome pill toggle.
- **Official Music Video Matching & Graceful Artwork Fallback:** Uses `YtMusicRepository.resolveVideo()` (official pairing + `SearchFilter.VIDEOS` `TrackMatcher`) to find real Official Music Videos for album/Topic tracks, falling back smoothly to crisp album artwork (`No video · Playing audio`) when unavailable.
- **Live Video-Reactive Full-Screen Background:** Samples the playing video frame (`32×18` reused bitmap every `800 ms`) to crossfade 3 drifting ambient color orbs across the entire player behind controls.
- **Video Crossfade & Next-Track Preloading:** Crossfade now works smoothly in Video mode, and next-track preloading stays active during video playback (audio stream + opening bytes + video URL pre-resolution).
- **Responsive Portrait & Landscape Layouts:** Apple Music–style two-pane Landscape Full Player (`42%` media/controls left pane, `58%` direct full-height lyrics right pane), centered `560.dp` MiniPlayer/capsule nav, and smooth `configChanges` rotation handling.
- **Upgraded Audio & Output Sheet + Full Player Download Action:** Replaced `Info` with Apple Music's `AirPlay` / Audio Output icon showing live connected earbuds/Bluetooth/wired/speaker devices, hardware-synced volume slider & mute, system media output switcher, and stream diagnostics. Wired real `OfflineDownloadStore` **Download / Downloading % / Remove Download** into the Full Player `•••` menu.
- **Lyric Video Studio Redesign & Animated Lyrics Backdrop:** One-line-at-a-time spotlight slide transitions, frosted **Glass** card theme, animated 3-orb background, studio editor controls, live clip preview scrubber/mute, auto-pause/resume, and pre-synced AAC audio alignment.
- **Smart Lyrics Provider Engine (`SmartLyricsSelector`):** Completion-order racing, 0–1000 multi-factor scoring, adaptive circuit breaker, consensus bonus, keyless `LyricsOvh` fallback, and removal of 5 dead `LyricsPlus` mirrors.
- **Instant On-Open Update Checker:** Checks GitHub Releases on every app open / foreground return (`ON_START`, `60s` guard + `ETag` `304 Not Modified`) and shows the update dialog immediately when a newer stable release is published.

### Fixed
- Reset `ChunkedDataSource.closed`, `chunkOpen`, and `chunkRemaining` inside `open(dataSpec)` (fixing `InterruptedIOException: DataSource closed` rebuffer loops during video playback & seeks).
- Added post-`STATE_READY` exact-timestamp resume verification on Song ↔ Video switches and fixed `play()` restarting at `0:00` after a playback error.
- Removed top drag handle pill line above the Audio/Video toggle in Full Screen Player.
- Fixed Light Mode white-on-white contrast in Full Player sheets (`Audio & Output`, `•••`, `Sleep Timer`, `Comments`, `Save to Playlist`).
- Fixed Hindi/Indic "tukde" rendering cuts and upgraded lyrics sweep to a 5-stop cubic smoothstep `BlendMode.DstIn` mask.

## [1.0.3] — Silky Lyrics Engine, 9:16 Video Lyric Cards, Offline Downloads & Now Playing Widget

### Added
- **9:16 Floating Lyric Share Card & Video Export:** Spotify-style floating rounded card on a harmonious `9:16` Story canvas (`1080×1920` PNG and `720×1280` H.264 MP4 @ `60 fps` with `30 fps` fallback and matching AAC audio). Includes real Saturn logo & wordmark, unlimited lyric line selection with smooth internal auto-scroll, live zero-allocation draw-phase preview, and clean share output with zero external link clutter.
- **Offline Downloads & Smart Storage Manager:** Dedicated `filesDir/offline_downloads/` folder isolated from **Clear Cache**, `2 MB` ranged downloads, `250 MB` free safety buffer, configurable limits (`500 MB / 1 GB / 2 GB / 5 GB`), one-tap **Download for Offline / Remove Download** in song actions, and instant offline playback (bypasses Wi-Fi-only).
- **Home Screen Now Playing Widget (`4×1`):** Resizable dark frosted widget with rounded album artwork and live Prev / Play-Pause / Next controls.
- **Library YouTube Music History & Playlist Sync:** Non-destructive remote history merge into **Recently Played**, synced playlist refresh button, and status indicator.
- **Adaptive Display Refresh Rate & Battery Polish:** Automatically selects the highest supported display mode matching native resolution (90/120/144 Hz) and reduces idle position polling when paused.
- **One-Time New Year 2027 Welcome Animation:** Minimal welcome moment shown strictly on `2027-01-01` (automatically hidden from `2027-01-02`).

### Fixed & Improved
- **Silky Lyrics Sync & Edge-to-Edge Dynamic Gradient:** Direct ExoPlayer frame-synced monotonic clock with PLL phase-lock and playback-speed scaling, restored BitChord `34.dp` pure-alpha `BlendMode.DstIn` feathered sweep with per-word rise lift and held-word glow halo, and edge-to-edge Dynamic artwork-color gradient extending seamlessly behind status bar and navigation bar.
- **Translated & Romanized Lyrics Sync + Indic Shaping:** Synced `subText` lines 1:1 with the lead vocal (`timingSource = line`), added `letterSpacing = 0.sp`, native `FontWeight.Bold`, `LineBreak.Paragraph`, extra vertical row breathing room, and safe word-boundary X mapping for Hindi, Malayalam, Punjabi, Arabic, and other joining scripts.
- **Best-Provider Lyrics Racing & Scoring:** Parallel `BiniLyrics.identify()` race with `SyncTier` scoring (`SYLLABLE_FULL` → `WORD_FULL` → `WORD_PARTIAL` → `LINE_SYNC` → `PLAIN`) so songs get the finest available sync timing faster.
- **YouTube Music Playback Tracking Fix:** Live lazy `signatureTimestamp` resolution so signed-in `playback`, `atr`, and `watchtime` pings succeed (`HTTP 204`).
- **Lyric Video Duration Fix:** Enforced monotonic output PTS starting at `0 µs` with `KEY_MAX_B_FRAMES = 0`, fixing inflated video durations.
- **Queue / Radio Transitions & Saturn Rebrand:** Cleared stale crossfade state on radio/track loads, fixed Library header wrap and duplicate `"Listen Again"` heading, and completed internal `com.music.saturn.*` file rebranding (preserving existing database schema & user data).

## [1.0.2] — Dynamic Theme, Liquid Glass, Local Songs & Account Polish

### Added
- **Dynamic Theme Mode:** Artwork-driven deep jewel-toned background and hairline-rimmed elevated cards across the entire app (keeps `Light` and `Dark` unchanged).
- **Liquid Glass Toggle:** Opt-in `26 dp` GPU-accelerated frosted blur (`HazeBlur`) with dual-stop specular rims on floating controls.
- **Local Songs (`Library → Local`):** Background `MediaStore` auto-scan on app open and resume, runtime permission flow, `Play` / `Shuffle` / `Rescan`, and direct `content://` Media3 playback.
- **Full Player Artwork Layout:** Switchable **Full Screen** vs **Square** `1:1` rounded cover art persisted in DataStore.
- **Icon-Only Floating Capsule Navigation:** Fluid GPU-translated spring pill with detached circular Search button; cleaned mini player.
- **YouTube Music Playback History Reporting:** Sends real playback tracking pings when signed in (`YouTubeHistoryReporter`).
- **Styled Markdown Release Notes Renderer:** Shared `ReleaseNotesText` component rendering headings, **bold**, *italic*, `` `inline code` ``, bullets, numbered lists, and dividers in both `UpdateAvailableDialog` and `UpdatesScreen`.

### Fixed & Improved
- Fixed **Google Accounts** displaying duplicate rows for brand channels sharing 1 Gmail via `SAPISID` fingerprint deduplication and real Gmail extraction (`googleAccountHeaderRenderer.email`).
- Fixed round-trip brand channel switching (`Channel A ↔ Channel B`) using exact `selectedChannelKey` matching.
- Fixed overlapping text glitch above **View Releases on GitHub** in `UpdatesScreen` and `AboutScreen` (`StaggeredEntrance` `Box` wrappers).
- Enforced **manual-only swipe-to-refresh** for Home feed (removed automatic `ON_RESUME`, history/like observer, and post-play refresh triggers).
- Rebuilt **Full Player Song Info** sheet with verified live spec badges, monochrome icon rows, and nested-scroll dismiss guard.
- Removed redundant Update row from **About Saturn**, removed Night Mode from Full Player menu, added live Sleep Timer countdown pill, marquee titles, and clickable horizontal scrolling artist credits.
- Removed unused `haze-glass` dependency and cleaned compiler warnings.

## [1.0.1] — Two-Engine Home Recommendations, Auto-Update Dialog & APK Optimization

### Added
- **Two-Engine Home Recommendation System** (`RecommendationSource`, `HomeSourcePolicy`):
  - **Guest mode (`SATURN_GUEST`):** Keeps SATURN's on-device `SaturnRecommendationBrain` engine and official-audio filtering unchanged.
  - **Connected YouTube Music mode (`YOUTUBE_MUSIC`):** Uses YouTube Music directly as the sole source for Hero/Top Picks, Quick Picks, Playlists/Mixes, Albums, and Artists without mixing or re-ranking with `SaturnRecommendationBrain`.
  - **Mode-isolated caching & instant switching:** Mode-tagged memory/disk snapshots (`5 min` TTL signed-in, `10 min` guest), immediate cache clear on sign-in/sign-out, cooldown-gated `ON_RESUME` refresh (`3 min`), and honest `YOUTUBE_MUSIC_CACHED` outage fallback notice.
  - **Account Library Sync:** Added **Sync Account Library** in Settings to merge liked songs, playlists, saved albums, and saved artists without touching local playlists.
  - *Note:* Live signed-in YouTube Music account behaviour has not yet been independently verified without a real Google account login.
- **Automatic Startup Update Dialog** (`UpdateAvailableDialog`): AMOLED popup on Home when a newer release exists, with Download Update, Later (persisted per version), 24h Remind Me snooze, inline download progress, and SHA-256 verification.
- **Storage-Aware Cache Policy** (`StorageAwareCachePolicy`): Scales LRU disk cache ceiling with free device storage and cleans stale `.part`/`.tmp` files safely.
- **Extensible Provider Abstraction** (`MusicProviderRegistry`): Clean `GUEST` / `YOUTUBE_MUSIC` provider switching with `SPOTIFY` reserved (unimplemented).
- **Unit Test Coverage:** Added `HomeRecommendationSourceTest` and `SaturnV101Test` plus startup prompt tests (`27/27` passing).

### Fixed & Optimized
- Fixed crossfade occasionally pausing the incoming song by releasing outgoing audio focus prior to starting incoming playback with post-swap resume guards.
- Shortened buffering watchdog to `9 s` using live `player.isPlaying` and capped video resolution at `4 s`.
- Reduced universal APK size by **−33.9%** (`13.91 MB → 9.20 MB`) via full-scope R8 shrinking, WebP conversion of 25 bundled drawables, Coil cache caps (`128 MB` disk / `20%` RAM), and removing unused `ktor-client-websockets`.
- Added opt-in loopback-only staging update test configuration (`STAGING_UPDATE_URL` is empty in all production builds).

## [1.0.0] — Initial Public Release

### Added
- **In-app GitHub Releases Update System** (`Settings > About > Updates`):
  - Automatic, non-blocking, rate-limited checks against `mayurdocs/Saturn` releases API.
  - Compatible APK selection, live download progress, SHA-256 integrity verification, package identity validation, and user-approved installation via Android's official package installer.
- **Release Signing & Packaging Setup:** configurable `keystore.properties` / environment variable signing, `scripts/prepare-release.ps1` checksum generator, and manual `workflow_dispatch` GitHub Actions release build workflow.
- **Media3 / ExoPlayer Playback Engine:** foreground `MediaSessionService`, adaptive Opus/AAC selection, `1 MB` chunked disk caching, deep lookahead buffering, and retry recovery on transient chunk drops.
- **Dual-Deck Crossfade & Gapless Preloading:** equal-power sine/cosine volume ramp with synced artwork crossfade and zero-restart deck swapping (including smooth crossfade on manual **Next** taps).
- **Live Headphone Spatial Audio:** single ON/OFF toggle powered by `BinauralSpatialDsp` and `SpatialAudioProcessor` with clean bypass when OFF.
- **Full-Screen Player & Song Info Panel:** dynamic artwork mesh backdrop, tabular playback timestamps, clickable multi-artist credits, comments sheet, and live runtime audio/decoder/cache diagnostics.
- **Synced Lyrics & Translation:** frame-interpolated letter/word-synced lyrics with translation and romanization controls.
- **Library, Playlists & Search Categories:** full playlist management (create, rename, delete, reorder, related-song suggestions), instant search across songs/albums/playlists/artists/videos, and dedicated gradient category screens.
- **Your Replay Activity:** animated circular completion ring, daily rhythm donut, artist share, and mood spectrum charts from local listening history.
- **Home Discovery & Onboarding:** first-run preference cards, optional YouTube Music sign-in, and disk-persisted `HomeFeed` snapshot for instant cold paint.
- **About & Branding:** Saturn `v1.0.0` details, GitHub and Instagram creator links, updated social preview banner, and real iPhone 17 Pro–framed screenshots.

### Fixed & Polished
- Fixed crossfade double-play / restart and duplicate artwork fade on natural transitions and manual Next taps.
- Preserved audio focus across dual-deck swaps and handled early outgoing track completion cleanly.
- Deferred `SimpleCache` initialization off the main thread and added Home feed disk caching (measured hot start `1,290 ms → 543 ms`, memory `369 MB → 344 MB PSS`).
- Fixed `About` row wrapping/truncation and refined `Home` Top Picks proportions, `Full Player` timestamp contrast/tabular alignment, and `Mini Player` border contrast.
