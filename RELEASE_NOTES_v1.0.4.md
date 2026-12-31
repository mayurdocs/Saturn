## Saturn v1.0.4 — Cinematic Music Videos, Live Video Backdrop, Smart Lyrics Engine, Landscape Mode & Instant Auto-Updates

Saturn `v1.0.4` brings a completely upgraded **Music Video experience**, **live video-reactive full-screen backgrounds**, **automatic Official Music Video matching**, **video crossfade & next-track preloading**, **Apple Music–style landscape layout**, **one-line frosted glass Lyric Video Studio**, **Smart Lyrics Provider Selector**, upgraded **Audio & Output device controls**, and **instant on-open GitHub update detection**.

### What's New
- **Rectangular Music Video Player & Persistent Queue Mode:** Videos now render cleanly in their true rectangular aspect ratio (`16:9` default, zero cropping or distortion) across Portrait and Landscape. Your **Audio / Video** choice persists across the entire queue and app restarts via DataStore (`prefer_video_mode`), with a clean Apple Music–inspired monochrome top pill toggle.
- **Official Music Video Matching & Graceful Artwork Fallback:** Switching any official album/Topic song to Video automatically queries YouTube Music's official Song ↔ Video pairing and `SearchFilter.VIDEOS` matcher to load its real Official Music Video, falling back gracefully to crisp `1:1` album artwork (`No video · Playing audio`) when no video exists.
- **Live Video-Reactive Full-Screen Background:** Samples the playing video frame (`32×18`, reused buffer every `800 ms`) and smoothly crossfades 3 drifting ambient color orbs across the entire player behind controls and video.
- **Video Crossfade & Next-Track Preloading:** Crossfade now works smoothly in Video mode (pre-warming `MergingMediaSource` when cached or seamlessly attaching video post-swap). Preloading now also warms the next track's audio stream and pre-resolves its video URL during video playback.
- **Apple Music–Style Landscape Layout:** Full Player switches seamlessly between Portrait and two-pane Landscape (`42%` media/controls left pane, `58%` direct full-height lyrics right pane with no duplicate header), with centered `560.dp` floating MiniPlayer/capsule nav and `configChanges` handling so rotation stays fluid.
- **Upgraded Audio & Output Sheet + Full Player Download Action:** Replaced the Full Player `Info` icon with Apple Music's **`AirPlay` / Audio Output** icon, showing live connected earbuds/Bluetooth/wired/speaker routes, live hardware-synced volume slider & mute, system media output switcher, and stream diagnostics. Added real **`Download` / `Downloading %` / `Remove Download`** right inside the Full Player `•••` menu.
- **One-Line Spotlight Lyric Video Studio & Animated Lyrics Backdrop:** Added frosted **Glass** card theme, animated 3-orb background (in both Lyrics screen and exported MP4 videos), strictly one-line-at-a-time spotlight slide transitions, expanded studio controls, live preview scrubber + mute, auto-pause/resume of main playback while editing, and pre-synced AAC audio alignment.
- **Smart Lyrics Provider Decision Engine (`SmartLyricsSelector`):** Completion-order racing with 0–1000 multi-factor scoring, adaptive circuit breaker (`3` misses → `60s` cooldown), multi-source consensus bonus, symbol-only noise rejection, new `LyricsOvh` keyless fallback, and cleanup of 5 dead `LyricsPlus` mirrors.
- **Instant On-Open Update Checker:** Checks GitHub Releases automatically on every app open / foreground return (`ON_START`, `60s` guard + conditional `ETag` `304 Not Modified` so zero rate-limit waste) and displays the update dialog immediately whenever a newer stable release is published.

### Bug Fixes
- **Fixed Video Rebuffer / `DataSource closed` Crash:** Reset `closed = false`, `chunkOpen = false`, and `chunkRemaining = 0L` inside `ChunkedDataSource.open()` (and marked `closed` `@Volatile`), resolving `InterruptedIOException: DataSource closed` during `MergingMediaSource` re-opens and seeks.
- **Fixed Song ↔ Video Exact-Timestamp Resume & Error Restart:** Added post-`STATE_READY` resume seek verification so switching between Song and Video keeps the exact timestamp (never jumps to `0:00`). Fixed `play()` resetting to `0:00` after a playback error.
- **Fixed Light Mode Sheet Contrast:** Kept Full Player control sheets (`Audio & Output`, `•••`, `Sleep Timer`, `Comments`, `Save to Playlist`) dark charcoal (`#141418`) with crisp white text in Light Mode.
- **Fixed Hindi / Indic Lyrics Shaping & Sweeps:** Native `SansSerif` (`NotoSansDevanagari` metrics), `includeFontPadding = true`, `letterSpacing = 0.sp`, horizontal overhang padding, and 5-stop cubic smoothstep `BlendMode.DstIn` sweep.

### Release & Compatibility
- **Version:** `1.0.4` (`versionCode 5`)
- **Package:** `com.music.saturn` (same original signing certificate — safe in-place upgrade over `v1.0.0`–`v1.0.3`)
- **Integrity:** Verify downloads using the attached `SHA256SUMS.txt` or `.sha256` sidecar.
