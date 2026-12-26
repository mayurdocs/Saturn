# Third-Party Notices & Attributions

Saturn is licensed under **GNU General Public License v3.0 (`GPL-3.0-only`)**. See [LICENSE](LICENSE) for the full license text.

This project incorporates or depends on the following third-party software and assets:

## Copyleft (`GPL-3.0`) Components

| Project | Role in Saturn | License | Source |
| :--- | :--- | :--- | :--- |
| **BitChord** (`TeamBitChord/BitChord`) | Ported streaming, InnerTube, lyrics, and cache backend (`com.music.bitchord`) | `GPL-3.0` | https://github.com/TeamBitChord/BitChord |
| **InnerTubeX** (`MetrolistGroup/innertubex` `v0.14.0`) | Extended Kotlin InnerTube API client library | `GPL-3.0` | https://github.com/MetrolistGroup/innertubex |
| **NewPipeExtractor** (`TeamNewPipe/NewPipeExtractor` `v0.26.3`) | Fallback stream metadata/URL extractor | `GPL-3.0-or-later` | https://github.com/TeamNewPipe/NewPipeExtractor |

## Permissive Libraries

| Library / Group | License |
| :--- | :--- |
| **AndroidX / Jetpack Compose / Material 3 / Navigation / Lifecycle / Room / DataStore / Media3** | `Apache-2.0` |
| **Kotlin / Kotlinx Coroutines / Kotlinx Serialization / Ktor** (`JetBrains`) | `Apache-2.0` |
| **OkHttp** (`Square`) | `Apache-2.0` |
| **Coil 3** (`io.coil-kt.coil3`) | `Apache-2.0` |
| **quickjs-kt** (`dokar3/quickjs-kt` `1.0.14`) | `Apache-2.0` |
| **Jsoup** (`org.jsoup` `1.22.2`) | `MIT` |
| **JUnit / Espresso** (test dependencies) | `EPL-1.0` / `Apache-2.0` |

## Typography

- **Poppins** (`app/src/main/res/font/poppins_{regular,medium,semibold,bold}.ttf`)
  - Designed by Indian Type Foundry (ITF)
  - Licensed under the **SIL Open Font License, Version 1.1** (`OFL-1.1`).
  - Bundled strictly for UI typography within Saturn; not sold standalone.

## Bundled Visual Assets

- **Saturn App Logo & Launcher Icons** (`app/src/main/ic_launcher-playstore.png`, `app/src/main/res/mipmap-*`, `docs/images/saturn-logo.png`): Original Saturn branding assets.
- **Fallback / Sample Catalog Images** (`app/src/main/res/drawable-nodpi/art_*.jpg`, `artist_*.jpg`): **26 static JPEG images** used by `SampleCatalog.kt` and artwork fallbacks. No audio or video media files are bundled. Before redistributing modified builds commercially or outside this repository, confirm source rights for any fallback images you choose to keep or replace.

## Source Availability

Corresponding source code for **Saturn `v1.0.0`** (including modifications to ported `com.music.bitchord` components) is published in the public repository: https://github.com/mayurdocs/Saturn.
