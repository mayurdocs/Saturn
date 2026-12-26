# Saturn v1.0.0

Welcome to the first official stable release of **Saturn** — a minimal, fast, Apple Music–inspired music streaming app for Android.

## Highlights
- **Fast Adaptive Streaming & Deep Buffering:** Media3/ExoPlayer engine with Opus/AAC selection, `1 MB` ranged chunk caching, retry backoff, and smart preloading.
- **Zero-Restart Crossfade & Gapless Playback:** Equal-power dual-deck crossfade (`Off / 2s / 4s / 6s / 8s / 10s`) with synced artwork crossfade — works on natural song endings and manual **Next** taps.
- **Headphone Spatial Audio:** Single ON/OFF binaural DSP toggle with live mid-song switching and clean bypass when OFF.
- **Synced Lyrics & Translation:** Smooth word/letter-synced animations with inline translation and romanization.
- **Instant Home Launch:** Persisted local Home snapshot paints immediately on launch and refreshes silently in the background.
- **Playlists, Search Categories & Your Replay:** Create/edit playlists with smart related-song suggestions, browse gradient category pages, and explore listening insights in the dedicated Replay activity.
- **Built-In GitHub Releases Updater:** Check, download, SHA-256 verify, and install future stable updates safely from **Settings → About → Updates**.

## Installation
1. Download `Saturn-v1.0.0-universal.apk` from the release assets below.
2. Verify its SHA-256 checksum against `SHA256SUMS.txt`.
3. Install the APK on any device running **Android 8.0 (API 26)** or newer.

> Future updates use the same `applicationId` (`com.music.saturn`) and release signing key so upgrades install smoothly in place without losing your library, playlists, or settings.

## Integrity Verification
```powershell
Get-FileHash -Algorithm SHA256 .\Saturn-v1.0.0-universal.apk
```
Compare the output against the attached `SHA256SUMS.txt` file.

## Notes & Compatibility
- **Minimum Android:** Android 8.0 (API `26`)
- **Application ID:** `com.music.saturn`
- **Version:** `1.0.0` (`versionCode 1`)
- Spatial Audio is tuned for stereo headphones/earbuds and is not Dolby Atmos.
- Licensed under **GNU General Public License v3.0 (`GPL-3.0-only`)** — see `LICENSE` and `THIRD_PARTY_NOTICES.md` for full license terms and upstream attributions (`BitChord`, `InnerTubeX`, `NewPipeExtractor`).
