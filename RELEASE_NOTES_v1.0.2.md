## Saturn v1.0.2 — Dynamic Theme, Liquid Glass, Local Songs & Account Polish

Saturn `v1.0.2` introduces an artwork-reactive **Dynamic** theme, optional GPU-accelerated **Liquid Glass** floating controls, automatic **Local Songs** device scanning and playback, a completely rebuilt **Account / Profile** switcher, **Full Player Song Info** sheet, **Software Update** screen, and styled Markdown release notes.

### New Features
- **Dynamic Theme Mode (`Light`, `Dark`, `Dynamic`):** Deep, velvety jewel-toned backgrounds smoothly react to the currently playing track's artwork across the entire app, while keeping monochrome covers sleek obsidian-graphite with crisp hairline-rimmed cards.
- **Liquid Glass (Opt-in):** Creamy `26 dp` GPU-accelerated frosted blur (`HazeBlur`) with dual-stop specular rims on the floating mini player, capsule navigation bar, and player controls. Toggle anytime in **Settings → Appearance**.
- **Local Songs (`Library → Local`):** Automatically scans device-stored audio files (`MediaStore`: MP3, M4A, FLAC, etc.) on app open and resume, with runtime permission handling, `Play` / `Shuffle` / `Rescan` controls, and instant offline Media3 playback.
- **Full Player Artwork Layout:** Choose between **Full Screen** edge-to-edge artwork and **Square** `1:1` rounded cover art in **Settings → Appearance**.
- **Icon-Only Floating Capsule Navigation:** Larger crisp icons with GPU-translated fluid spring gliding and a detached circular Search button; removed progress bar clutter from the mini player.
- **YouTube Music Playback History Reporting:** Reports real playback tracking pings (`playbackTracking`, `watchtime`, `atr`) when signed into YouTube Music so your listening history informs recommendations.
- **Manual-Only Home Feed Refresh:** Home feed refreshes only when you pull/swipe to refresh (zero surprise mid-session feed swaps).

### Improvements & Redesigns
- **Account / Profile Screen:** Dedicated Apple Music–style account switcher with real Gmail resolution (`googleAccountHeaderRenderer`), automatic `SAPISID` cookie-fingerprint deduplication (no duplicate rows for brand channels under the same Gmail), crisp Google `G` badges, and reliable round-trip brand channel switching.
- **Rebuilt Full Player Song Info Sheet:** Verified runtime spec badges (`OPUS`, bitrate, sample rate, channels, cache state, live Spatial Audio status), monochrome icon badges on every metadata row, animated quick-action tiles, and a nested-scroll dismiss guard so scrolling never accidentally closes the sheet.
- **Upgraded Software Update Screen:** App icon hero with corner status badge, clean `VERSION DETAILS`, hairline cards, GitHub source row, and fixed overlapping header/footer layout.
- **Styled Markdown Release Notes:** Added a shared Compose Markdown renderer in both the automatic **Update Available** dialog and **Software Update** screen supporting headings, **bold**, *italic*, `` `inline code` ``, bullet lists, numbered lists, dividers, and proper spacing.
- **Full Player Controls:** Single-line marquee song title and scrollable clickable artist row, redesigned Apple Music–style Sleep Timer sheet with live countdown pill, Playback Speed selector (`0.75×`–`1.5×`), and removed redundant Night Mode and About's duplicate Update row.
- **Dependency Cleanup:** Removed unused `haze-glass` dependency and eliminated compiler warnings across `HomeViewModel`, `UpdatesScreen`, and `ReplayScreen`.

### Release & Compatibility
- **Version:** `1.0.2` (`versionCode 3`)
- **Package:** `com.music.saturn` (same original signing certificate — safe in-place upgrade over `v1.0.0` / `v1.0.1`)
- **Integrity:** Verify downloads using the attached `SHA256SUMS.txt` or `.sha256` sidecar.
