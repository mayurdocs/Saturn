# Saturn v1.0.1

**Saturn v1.0.1** brings a dedicated two-engine Home recommendation system, automatic in-app update notifications, crossfade and buffering fixes, storage-aware caching, and a **33.9% smaller universal APK** (`9.20 MB` vs `13.91 MB` in v1.0.0).

## Highlights

### Two-Engine Home Recommendation System
- **Guest Mode (`SATURN_GUEST`):** Continues using SATURN's on-device `SaturnRecommendationBrain` engine with official-audio filtering — no sign-in required.
- **Connected YouTube Music Mode (`YOUTUBE_MUSIC`):** Uses YouTube Music directly as the sole source for every recommendation-driven Home section (Hero/Top Picks, Quick Picks, Playlists/Mixes, Albums, and Artists) without mixing or re-ranking with `SaturnRecommendationBrain`.
- **Mode-Isolated Caching & Switching:** Memory and disk snapshots are tagged by account mode with separate TTLs (`5 min` signed-in, `10 min` guest), clear immediately on sign-in/sign-out, and refresh on Home entry, pull-to-refresh, listening-activity updates, and app resume (`3 min` cooldown).
- **Honest Outage Fallback (`YOUTUBE_MUSIC_CACHED`):** If YouTube Music recommendations are temporarily unavailable while signed in, SATURN keeps saved signed-in recommendations with a subtle notice instead of silently substituting Guest recommendations.
- **Account Library Sync:** Added **Sync Account Library** in Settings to merge liked songs, accessible playlists, saved albums, and saved artists without touching local user playlists.

> **Verification note:** Guest mode, cache isolation policy, Quick Picks ordering, and unit tests (`27/27` passed) are verified. **Live signed-in YouTube Music account behaviour has not yet been independently verified** because it requires signing into a real Google/YouTube Music account. YouTube Music does not provide a real-time push API, so recommendation refreshes occur on launch, pull-to-refresh, resume, and activity changes.

### Automatic Startup Update Experience
- Non-blocking, rate-limited update check on launch (every 6 hours) with a polished AMOLED **Update Available** dialog on Home.
- Shows release version, notes, date, and APK size with **Download Update**, **Later** (persisted per version), and **Remind Me** (24-hour snooze).
- Inline download progress, SHA-256 verification, and Android package installer handoff — never forces or silently installs updates.
- Manual checks remain available in **Settings → About → Updates**.

### Playback & Reliability Fixes
- Fixed dual-deck crossfade occasionally pausing the incoming song by releasing outgoing audio focus before starting the incoming deck with post-swap resume guards.
- Improved the buffering watchdog (`9 s` stall threshold checking live `player.isPlaying`) and added a `4 s` video resolution timeout so tracks don't spin indefinitely.

### Intelligent Storage-Aware Cache & Provider Architecture
- `StorageAwareCachePolicy` automatically scales disk cache limits based on available device storage and cleans stale `.tmp`/`.part` files without touching user playlists, likes, history, or settings.
- Added extensible `MusicProvider` abstraction (`Guest`, `YouTube Music`, and reserved unimplemented `Spotify` descriptor).

### APK Size Optimization (−33.9%)
- Universal APK reduced from **`14,589,577 bytes` (`13.91 MB`)** to **`9,645,200 bytes` (`9.20 MB`)** — saving **`4.72 MB`** (`4,944,377 bytes`) across all 4 ABIs.
- Achieved via full-scope R8 shrinking & optimization, WebP artwork conversion (25 bundled drawables), Coil cache caps (`128 MB` disk / `20%` RAM), and removing unused `ktor-client-websockets`.

## Installation & Upgrade
1. Download `Saturn-v1.0.1-universal.apk` from the release assets below.
2. Verify its SHA-256 checksum against `SHA256SUMS.txt`.
3. Install over `v1.0.0` (or fresh) on **Android 8.0 (API 26)** or newer.

> Signed with the same release certificate (`094585a7…770b1`) and `applicationId` (`com.music.saturn`) as v1.0.0 so upgrades install cleanly in place without losing your library, playlists, or settings.

## Integrity Verification
- **SHA-256 (`Saturn-v1.0.1-universal.apk`):** `6a2634294b37804fd342a46dce8fc14a7053ce80fdb57a68213676a84055954a`

```powershell
Get-FileHash -Algorithm SHA256 .\Saturn-v1.0.1-universal.apk
```
Compare the output against the attached `SHA256SUMS.txt`.

## Notes & Compatibility
- **Version:** `1.0.1` (`versionCode 2`)
- **Application ID:** `com.music.saturn`
- **Minimum Android:** Android 8.0 (API `26`)
- Licensed under **GNU General Public License v3.0 (`GPL-3.0-only`)** — see `LICENSE` and `THIRD_PARTY_NOTICES.md`.
