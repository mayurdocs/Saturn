## Saturn v1.0.3 — Silky Lyrics Engine, 9:16 Video Lyric Cards, Offline Downloads & Now Playing Widget

Saturn `v1.0.3` delivers our smoothest lyrics experience yet, **9:16 floating lyric share cards & 60 fps MP4 video clips**, isolated **Offline Downloads** with smart storage management, a **4×1 Now Playing home screen widget**, **YouTube Music History sync** in Library, **adaptive 90/120/144 Hz display refresh rate**, and live **YouTube Music playback tracking**.

### New Features
- **9:16 Floating Lyric Share Card & Video Export:** Share crisp `1080×1920` PNG cards or `720×1280` H.264 MP4 clips (`60 fps`, auto-fallback `30 fps`, muxed AAC audio) featuring the Saturn logo & wordmark, center-cropped artwork, unlimited lyric line selection with smooth auto-scroll, and live draw-phase preview.
- **Offline Downloads & Smart Storage Manager:** Saves songs in an isolated `filesDir/offline_downloads/` folder (safe from **Clear Cache**) with `2 MB` ranged downloads, a `250 MB` free safety buffer, presets (`500 MB / 1 GB / 2 GB / 5 GB`), one-tap **Download for Offline / Remove Download** in the song action sheet, and instant offline playback.
- **4×1 Now Playing Home Screen Widget:** Resizable dark frosted widget with rounded artwork and live **Previous / Play-Pause / Next** controls.
- **Library YouTube Music History Sync:** Merges remote listening history into **Recently Played** (non-destructive) with a clean sync control and status line in Library.
- **Adaptive High Refresh Rate & Battery Optimization:** Automatically requests the highest native-resolution display mode (`90/120/144 Hz`) and slows idle position polling when paused.
- **New Year 2027 Welcome Moment:** One-time minimal welcome animation shown strictly on `2027-01-01` (auto-hidden from `2027-01-02`).

### Lyrics & Playback Improvements
- **Silky Lyrics Renderer & Dynamic Edge-to-Edge Backdrop:** Direct ExoPlayer frame-synced clock (`withFrameNanos` + gentle PLL phase-lock), restored `34.dp` pure-alpha `BlendMode.DstIn` feathered sweep with per-word rise lift and held-word glow halo, and full edge-to-edge artwork-color gradient extending seamlessly behind the status bar and navigation bar.
- **1:1 Translation & Romanization Sync:** Translated and romanized subtitle lines now track the lead vocal's exact syllable timing, pauses, and bursts (`timingSource = line`), with dangling romanization quotes cleaned up while preserving real contractions.
- **Hindi, Malayalam, Punjabi & Indic Script Polish:** `letterSpacing = 0.sp`, native `FontWeight.Bold`, `LineBreak.Paragraph`, extra vertical row breathing room, and grapheme-safe word-boundary X mapping keep shirorekha top bars and matras connected and clean.
- **Faster Best-Sync Lyrics Provider Racing:** Non-blocking parallel `BiniLyrics.identify()` and `SyncTier` scoring (`SYLLABLE_FULL` → `WORD_FULL` → `WORD_PARTIAL` → `LINE_SYNC` → `PLAIN`) deliver the highest-quality sync faster.
- **Live YouTube Music Playback History Reporting:** Added dynamic `signatureTimestamp` extraction so signed-in `playback`, `atr`, and `watchtime` tracking pings succeed reliably (`HTTP 204`).
- **Lyric Video Export Fixes:** Fixed exported MP4 duration inflation using monotonic `0 µs`-based presentation timestamps and `KEY_MAX_B_FRAMES = 0`.
- **UI & Codebase Cleanup:** Fixed Library header wrap, duplicate `"Listen Again"` heading, stale crossfade transitions on Radio/track loads, and renamed internal `com.music.saturn.*` files cleanly while keeping existing user databases intact.

### Release & Compatibility
- **Version:** `1.0.3` (`versionCode 4`)
- **Package:** `com.music.saturn` (same original signing certificate — safe in-place upgrade over `v1.0.0`, `v1.0.1`, and `v1.0.2`)
- **Integrity:** Verify downloads using the attached `SHA256SUMS.txt` or `.sha256` sidecar.
