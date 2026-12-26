# Changelog

All notable changes to Saturn are documented in this file.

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
