package com.music.saturn.data.sample

import com.music.saturn.R
import com.music.saturn.domain.model.Album
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.ContinueListeningItem
import com.music.saturn.domain.model.EditorialMix
import com.music.saturn.domain.model.Playlist
import com.music.saturn.domain.model.RadioStation
import com.music.saturn.domain.model.SearchCategory
import com.music.saturn.domain.model.Song

/**
 * Phase 1 local sample metadata. Every title, artist and lyric here is original demo content;
 * artwork is bundled and loaded through Coil. Replace via [MusicRepository] in Phase 2.
 */
object SampleCatalog {

    val heroSongIds: List<String> = listOf(
        "s02", "s21", "s30", "s12", "s36", "s01", "s18", "s08", "s15", "s32", "s28",
        "s06", "s25", "s13", "s22", "s40", "s34", "s16", "s09", "s37", "s26", "s23",
    )

    val quickPickIds: List<String> = listOf(
        "s01", "s03", "s04", "s05", "s07", "s08", "s10", "s11", "s14", "s17", "s19",
        "s20", "s24", "s27", "s29", "s31", "s33", "s35", "s38", "s39", "s41", "s42",
        "s43", "s02", "s21", "s30", "s40", "s18",
    )

    val continueListening: List<ContinueListeningItem> = listOf(
        ContinueListeningItem("s22", 0.62f),
        ContinueListeningItem("s30", 0.34f),
        ContinueListeningItem("s13", 0.47f),
        ContinueListeningItem("s06", 0.71f),
        ContinueListeningItem("s31", 0.21f),
        ContinueListeningItem("s07", 0.55f),
    )

    val heavyRotationAlbumIds: List<String> = listOf(
        "al01", "al07", "al09", "al11", "al03", "al12",
    )

    val trendingSearches: List<String> = listOf(
        "Midnight Arcade", "Amara Wren", "Night Drive", "Lo-Fi", "Gold & Smoke", "Low Orbit",
    )

    val searchCategories: List<SearchCategory> = listOf(
        SearchCategory("c1", "Pop", "Pop", "pop"),
        SearchCategory("c2", "R&B & Soul", "Soul", "soul"),
        SearchCategory("c3", "Electronic", "Electronic", "electronic"),
        SearchCategory("c4", "Indie & Folk", "Folk", "indie"),
        SearchCategory("c5", "Lo-Fi & Chill", "Lo-Fi", "lofi"),
        SearchCategory("c6", "Jazz", "Jazz", "jazz"),
        SearchCategory("c7", "Ambient", "Ambient", "ambient"),
        SearchCategory("c8", "Rock", "Rock", "rock"),
    )

    private val sampleLyrics: Map<String, String> = mapOf(
        "s01" to "Streetlights hum in a minor key\nTwo sparks in a quiet city\nHold the moment, let it glow\nWe stay golden in the afterglow",
        "s02" to "Midnight arcade, coins in the rain\nEvery light is calling out your name\nWe run the machines until morning comes\nChasing the echo of a thousand drums",
        "s12" to "Velvet static on the radio line\nYour voice comes through like a glass of wine\nSlow down, baby, let the record spin\nI hear the whole night in the space between",
        "s21" to "Satellite hearts in a low, low sky\nTurning in circles, wondering why\nSend me a signal, soft and slow\nI'll meet you where the starlight goes",
        "s30" to "Night drive, windows down\nEmpty streets on the edge of town\nKeep the headlights on the dashed white line\nEvery red light is a friend of mine",
        "s36" to "Gold and smoke in the amber light\nWe dance like shadows on a saturday night\nRaise it up until the morning breaks\nWe carry the rhythm that the river makes",
    )

    private fun s(
        id: String,
        title: String,
        artistId: String,
        artistName: String,
        albumId: String,
        albumTitle: String,
        artworkRes: Int,
        durationSeconds: Int,
        trackNumber: Int,
        year: Int,
        genre: String,
        moods: List<String>,
        explicit: Boolean = false,
    ) = Song(
        id = id,
        title = title,
        artistId = artistId,
        artistName = artistName,
        albumId = albumId,
        albumTitle = albumTitle,
        artworkRes = artworkRes,
        durationSeconds = durationSeconds,
        trackNumber = trackNumber,
        year = year,
        genre = genre,
        moods = moods,
        explicit = explicit,
        lyrics = sampleLyrics[id],
    )

    val songs: List<Song> = listOf(
        // Midnight Arcade — Nova Reyes
        s("s01", "Afterglow", "ar01", "Nova Reyes", "al01", "Midnight Arcade", R.drawable.art_live_decks, 222, 1, 2025, "Pop", listOf("Night", "Energy")),
        s("s02", "Midnight Arcade", "ar01", "Nova Reyes", "al01", "Midnight Arcade", R.drawable.art_live_decks, 198, 2, 2025, "Pop", listOf("Night", "Energy")),
        s("s03", "Neon Quiet", "ar01", "Nova Reyes", "al01", "Midnight Arcade", R.drawable.art_live_decks, 176, 3, 2025, "Pop", listOf("Night", "Calm")),
        s("s04", "Paper Moons", "ar01", "Nova Reyes", "al01", "Midnight Arcade", R.drawable.art_live_decks, 207, 4, 2025, "Pop", listOf("Hope", "Calm")),

        // The Long Way Home — Elias Voss
        s("s05", "The Long Way Home", "ar02", "Elias Voss", "al02", "The Long Way Home", R.drawable.art_forest, 246, 1, 2024, "Indie Folk", listOf("Calm", "Road")),
        s("s06", "Pine & Smoke", "ar02", "Elias Voss", "al02", "The Long Way Home", R.drawable.art_forest, 211, 2, 2024, "Indie Folk", listOf("Calm", "Nature")),
        s("s07", "Carry the Light", "ar02", "Elias Voss", "al02", "The Long Way Home", R.drawable.art_forest, 228, 3, 2024, "Indie Folk", listOf("Hope", "Calm")),

        // Low Orbit — Mireille Sato
        s("s08", "Low Orbit", "ar03", "Mireille Sato", "al03", "Low Orbit", R.drawable.art_cosmos, 264, 1, 2026, "Ambient", listOf("Focus", "Night")),
        s("s09", "Blue Hour Signal", "ar03", "Mireille Sato", "al03", "Low Orbit", R.drawable.art_cosmos, 232, 2, 2026, "Ambient", listOf("Focus", "Calm")),
        s("s10", "Tidal Memory", "ar03", "Mireille Sato", "al03", "Low Orbit", R.drawable.art_cosmos, 252, 3, 2026, "Ambient", listOf("Focus", "Night")),
        s("s11", "Weightless", "ar03", "Mireille Sato", "al03", "Low Orbit", R.drawable.art_cosmos, 220, 4, 2026, "Ambient", listOf("Focus", "Calm")),

        // Velvet Static — Dario Flint
        s("s12", "Velvet Static", "ar04", "Dario Flint", "al04", "Velvet Static", R.drawable.art_guitar, 216, 1, 2025, "R&B", listOf("Night", "Soul")),
        s("s13", "Slow Burn", "ar04", "Dario Flint", "al04", "Velvet Static", R.drawable.art_guitar, 238, 2, 2025, "R&B", listOf("Night", "Soul")),
        s("s14", "Gold on the Floor", "ar04", "Dario Flint", "al04", "Velvet Static", R.drawable.art_guitar, 202, 3, 2025, "R&B", listOf("Energy", "Soul")),

        // Open Windows — June Halloway
        s("s15", "Open Windows", "ar05", "June Halloway", "al05", "Open Windows", R.drawable.art_stage_lights, 224, 1, 2024, "Indie Rock", listOf("Road", "Energy")),
        s("s16", "Runaway Season", "ar05", "June Halloway", "al05", "Open Windows", R.drawable.art_stage_lights, 199, 2, 2024, "Indie Rock", listOf("Energy", "Road")),
        s("s17", "Static Bloom", "ar05", "June Halloway", "al05", "Open Windows", R.drawable.art_stage_lights, 237, 3, 2024, "Indie Rock", listOf("Night", "Energy")),

        // Blue Note Sunday — Cassian Cole
        s("s18", "Blue Note Sunday", "ar06", "Cassian Cole", "al06", "Blue Note Sunday", R.drawable.art_studio_mic, 255, 1, 2023, "Jazz", listOf("Calm", "Soul")),
        s("s19", "Late Checkout", "ar06", "Cassian Cole", "al06", "Blue Note Sunday", R.drawable.art_studio_mic, 229, 2, 2023, "Jazz", listOf("Night", "Calm")),
        s("s20", "Rain on 5th", "ar06", "Cassian Cole", "al06", "Blue Note Sunday", R.drawable.art_studio_mic, 242, 3, 2023, "Jazz", listOf("Calm", "Focus")),

        // Satellite Hearts — Amara Wren
        s("s21", "Satellite Hearts", "ar07", "Amara Wren", "al07", "Satellite Hearts", R.drawable.art_mountain, 230, 1, 2025, "Dream Pop", listOf("Night", "Calm")),
        s("s22", "Soft Focus", "ar07", "Amara Wren", "al07", "Satellite Hearts", R.drawable.art_mountain, 209, 2, 2025, "Dream Pop", listOf("Calm", "Focus")),
        s("s23", "Tangerine Sky", "ar07", "Amara Wren", "al07", "Satellite Hearts", R.drawable.art_mountain, 213, 3, 2025, "Dream Pop", listOf("Hope", "Calm")),
        s("s24", "Hush", "ar07", "Amara Wren", "al07", "Satellite Hearts", R.drawable.art_mountain, 192, 4, 2025, "Dream Pop", listOf("Calm", "Night")),

        // Harbor Lights — Theo Marlowe
        s("s25", "Harbor Lights", "ar08", "Theo Marlowe", "al08", "Harbor Lights", R.drawable.art_shore, 227, 1, 2024, "Acoustic", listOf("Calm", "Nature")),
        s("s26", "Old Maps", "ar08", "Theo Marlowe", "al08", "Harbor Lights", R.drawable.art_shore, 238, 2, 2024, "Acoustic", listOf("Road", "Calm")),
        s("s27", "Saltwater Hymn", "ar08", "Theo Marlowe", "al08", "Harbor Lights", R.drawable.art_shore, 251, 3, 2024, "Acoustic", listOf("Calm", "Hope")),

        // Signal / Noise — Kenji Arlo
        s("s28", "Signal / Noise", "ar09", "Kenji Arlo", "al09", "Signal / Noise", R.drawable.art_wave, 206, 1, 2026, "Electronic", listOf("Energy", "Night")),
        s("s29", "Pulse Theory", "ar09", "Kenji Arlo", "al09", "Signal / Noise", R.drawable.art_wave, 218, 2, 2026, "Electronic", listOf("Energy", "Focus")),
        s("s30", "Night Drive", "ar09", "Kenji Arlo", "al09", "Signal / Noise", R.drawable.art_wave, 244, 3, 2026, "Electronic", listOf("Night", "Road", "Energy")),
        s("s31", "Analog Rain", "ar09", "Kenji Arlo", "al09", "Signal / Noise", R.drawable.art_wave, 234, 4, 2026, "Electronic", listOf("Focus", "Night")),

        // Wildflower Season — Selene Hart
        s("s32", "Wildflower Season", "ar10", "Selene Hart", "al10", "Wildflower Season", R.drawable.art_desert, 194, 1, 2025, "Pop", listOf("Hope", "Energy")),
        s("s33", "Golden Hour", "ar10", "Selene Hart", "al10", "Wildflower Season", R.drawable.art_desert, 203, 2, 2025, "Pop", listOf("Calm", "Hope")),
        s("s34", "Fever Dream", "ar10", "Selene Hart", "al10", "Wildflower Season", R.drawable.art_desert, 187, 3, 2025, "Pop", listOf("Night", "Energy")),
        s("s35", "Dancing Alone", "ar10", "Selene Hart", "al10", "Wildflower Season", R.drawable.art_desert, 211, 4, 2025, "Pop", listOf("Energy", "Night")),

        // Gold & Smoke — Zuri Vale
        s("s36", "Gold & Smoke", "ar11", "Zuri Vale", "al11", "Gold & Smoke", R.drawable.art_crowd, 232, 1, 2024, "Soul", listOf("Soul", "Energy")),
        s("s37", "Higher Ground", "ar11", "Zuri Vale", "al11", "Gold & Smoke", R.drawable.art_crowd, 223, 2, 2024, "Soul", listOf("Hope", "Energy")),
        s("s38", "River Stone", "ar11", "Zuri Vale", "al11", "Gold & Smoke", R.drawable.art_crowd, 241, 3, 2024, "Soul", listOf("Calm", "Soul")),
        s("s39", "Say It Twice", "ar11", "Zuri Vale", "al11", "Gold & Smoke", R.drawable.art_crowd, 208, 4, 2024, "Soul", listOf("Night", "Soul")),

        // Slow Tape — Owen Pike
        s("s40", "Slow Tape", "ar12", "Owen Pike", "al12", "Slow Tape", R.drawable.art_night_peak, 168, 1, 2026, "Lo-Fi", listOf("Focus", "Calm")),
        s("s41", "Window Seat", "ar12", "Owen Pike", "al12", "Slow Tape", R.drawable.art_night_peak, 175, 2, 2026, "Lo-Fi", listOf("Focus", "Road")),
        s("s42", "3AM Study", "ar12", "Owen Pike", "al12", "Slow Tape", R.drawable.art_night_peak, 186, 3, 2026, "Lo-Fi", listOf("Focus", "Night")),
        s("s43", "Dusty Keys", "ar12", "Owen Pike", "al12", "Slow Tape", R.drawable.art_night_peak, 171, 4, 2026, "Lo-Fi", listOf("Focus", "Calm")),
    )

    val albums: List<Album> = listOf(
        Album("al01", "Midnight Arcade", "ar01", "Nova Reyes", R.drawable.art_live_decks, year = 2025, genre = "Pop", songIds = listOf("s01", "s02", "s03", "s04"), description = "Bright synth-pop for the long way home."),
        Album("al02", "The Long Way Home", "ar02", "Elias Voss", R.drawable.art_forest, year = 2024, genre = "Indie Folk", songIds = listOf("s05", "s06", "s07"), description = "Acoustic sketches from backroads and front porches."),
        Album("al03", "Low Orbit", "ar03", "Mireille Sato", R.drawable.art_cosmos, year = 2026, genre = "Ambient", songIds = listOf("s08", "s09", "s10", "s11"), description = "Weightless synth meditations recorded at dawn."),
        Album("al04", "Velvet Static", "ar04", "Dario Flint", R.drawable.art_guitar, year = 2025, genre = "R&B", songIds = listOf("s12", "s13", "s14"), description = "Slow-burning soul with a late-night pulse."),
        Album("al05", "Open Windows", "ar05", "June Halloway", R.drawable.art_stage_lights, year = 2024, genre = "Indie Rock", songIds = listOf("s15", "s16", "s17"), description = "Guitar-forward songs about leaving town."),
        Album("al06", "Blue Note Sunday", "ar06", "Cassian Cole", R.drawable.art_studio_mic, year = 2023, genre = "Jazz", songIds = listOf("s18", "s19", "s20"), description = "A warm quartet session for slow afternoons."),
        Album("al07", "Satellite Hearts", "ar07", "Amara Wren", R.drawable.art_mountain, year = 2025, genre = "Dream Pop", songIds = listOf("s21", "s22", "s23", "s24"), description = "Widescreen dream pop with a soft landing."),
        Album("al08", "Harbor Lights", "ar08", "Theo Marlowe", R.drawable.art_shore, year = 2024, genre = "Acoustic", songIds = listOf("s25", "s26", "s27"), description = "Hand-built folk songs from the coast."),
        Album("al09", "Signal / Noise", "ar09", "Kenji Arlo", R.drawable.art_wave, year = 2026, genre = "Electronic", songIds = listOf("s28", "s29", "s30", "s31"), description = "Kinetic electronics built for night drives."),
        Album("al10", "Wildflower Season", "ar10", "Selene Hart", R.drawable.art_desert, year = 2025, genre = "Pop", songIds = listOf("s32", "s33", "s34", "s35"), description = "Sun-soaked pop with a sharp modern edge."),
        Album("al11", "Gold & Smoke", "ar11", "Zuri Vale", R.drawable.art_crowd, year = 2024, genre = "Soul", songIds = listOf("s36", "s37", "s38", "s39"), description = "Big-voiced soul with brass and heart."),
        Album("al12", "Slow Tape", "ar12", "Owen Pike", R.drawable.art_night_peak, year = 2026, genre = "Lo-Fi", songIds = listOf("s40", "s41", "s42", "s43"), description = "Dusty loops for late study sessions."),
    )

    val artists: List<Artist> = listOf(
        Artist("ar01", "Nova Reyes", R.drawable.artist_1, "Pop", "Bright synths, cinematic nights", listOf("s01", "s02", "s03", "s04")),
        Artist("ar02", "Elias Voss", R.drawable.artist_2, "Indie Folk", "Quiet songs for open roads", listOf("s05", "s06", "s07")),
        Artist("ar03", "Mireille Sato", R.drawable.artist_3, "Ambient", "Weightless electronic meditations", listOf("s08", "s09", "s10", "s11")),
        Artist("ar04", "Dario Flint", R.drawable.artist_4, "R&B", "Slow-burning late-night soul", listOf("s12", "s13", "s14")),
        Artist("ar05", "June Halloway", R.drawable.artist_5, "Indie Rock", "Guitars, windows down, leaving town", listOf("s15", "s16", "s17")),
        Artist("ar06", "Cassian Cole", R.drawable.artist_6, "Jazz", "Warm quartet afternoons", listOf("s18", "s19", "s20")),
        Artist("ar07", "Amara Wren", R.drawable.artist_7, "Dream Pop", "Widescreen songs with a soft landing", listOf("s21", "s22", "s23", "s24")),
        Artist("ar08", "Theo Marlowe", R.drawable.artist_8, "Acoustic", "Hand-built folk from the coast", listOf("s25", "s26", "s27")),
        Artist("ar09", "Kenji Arlo", R.drawable.artist_9, "Electronic", "Kinetic music for night drives", listOf("s28", "s29", "s30", "s31")),
        Artist("ar10", "Selene Hart", R.drawable.artist_10, "Pop", "Sun-soaked pop with a modern edge", listOf("s32", "s33", "s34", "s35")),
        Artist("ar11", "Zuri Vale", R.drawable.artist_11, "Soul", "Big-voiced soul with brass and heart", listOf("s36", "s37", "s38", "s39")),
        Artist("ar12", "Owen Pike", R.drawable.artist_12, "Lo-Fi", "Dusty loops for late study sessions", listOf("s40", "s41", "s42", "s43")),
    )

    val playlists: List<Playlist> = listOf(
        Playlist("p01", "Late Night Drive", "City lights, empty roads, steady pulse.", R.drawable.art_night_peak, listOf("s30", "s28", "s34", "s02", "s12", "s03", "s17", "s15", "s39", "s21"), "SATURN"),
        Playlist("p02", "Sunday Slowdown", "Soul, jazz and acoustic ease.", R.drawable.art_studio_mic, listOf("s18", "s19", "s20", "s36", "s38", "s25", "s26", "s33", "s37", "s07"), "SATURN"),
        Playlist("p03", "Deep Focus", "Low-key ambient and lo-fi loops.", R.drawable.art_cosmos, listOf("s08", "s09", "s10", "s11", "s20", "s22", "s29", "s31", "s40", "s41", "s42", "s43"), "SATURN"),
        Playlist("p04", "Golden Hour", "Warm indie pop and folk for the open road.", R.drawable.art_desert, listOf("s32", "s33", "s35", "s01", "s23", "s15", "s16", "s05", "s26", "s27", "s07"), "SATURN"),
        Playlist("p05", "New Releases 2026", "Fresh from the Saturn catalog.", R.drawable.art_earth, listOf("s08", "s09", "s10", "s11", "s28", "s29", "s30", "s31", "s40", "s41", "s42", "s43"), "SATURN"),
    )

    val radioStations: List<RadioStation> = listOf(
        RadioStation("r01", "Saturn Radio", "A continuous orbit of new music.", R.drawable.art_earth, "12.4k listening", listOf("s01", "s21", "s30", "s36", "s28", "s32", "s12", "s08")),
        RadioStation("r02", "Night Shift", "After-hours R&B and slow soul.", R.drawable.art_studio_mic, "4.8k listening", listOf("s12", "s13", "s39", "s18", "s19", "s21", "s24", "s03")),
        RadioStation("r03", "Orbit Ambient", "Deep focus and weightless soundscapes.", R.drawable.art_cosmos, "2.1k listening", listOf("s08", "s09", "s10", "s11", "s40", "s41", "s42", "s43")),
        RadioStation("r04", "Weekend Folk", "Acoustic mornings and open roads.", R.drawable.art_forest, "3.6k listening", listOf("s05", "s06", "s07", "s25", "s26", "s27", "s23", "s33")),
    )

    val editorialMixes: List<EditorialMix> = listOf(
        EditorialMix("m01", "Daily Mix 1", "Nova Reyes, Selene Hart, Amara Wren", R.drawable.art_live_decks, listOf("s01", "s02", "s03", "s04", "s32", "s33", "s34", "s35", "s21", "s22", "s23", "s24")),
        EditorialMix("m02", "Daily Mix 2", "Elias Voss, June Halloway, Theo Marlowe", R.drawable.art_forest, listOf("s05", "s06", "s07", "s15", "s16", "s17", "s25", "s26", "s27", "s23")),
        EditorialMix("m03", "Daily Mix 3", "Mireille Sato, Kenji Arlo, Owen Pike", R.drawable.art_cosmos, listOf("s08", "s09", "s10", "s11", "s28", "s29", "s30", "s31", "s40", "s41", "s42", "s43")),
        EditorialMix("m04", "Discovery Mix", "Fresh voices picked for your orbit", R.drawable.art_piano, listOf("s32", "s36", "s12", "s28", "s21", "s18", "s15", "s08")),
        EditorialMix("m05", "Late Night Mix", "Dario Flint, Zuri Vale, Amara Wren", R.drawable.art_crowd, listOf("s12", "s13", "s14", "s36", "s38", "s39", "s21", "s24", "s19")),
    )

    /** Initial "recently played" rows so the Home section is visible on first launch. */
    val sampleRecentlyPlayedIds: List<String> = listOf("s21", "s30", "s02", "s12", "s08", "s36")

    val artistMixIds: List<String> = listOf("ar01", "ar07", "ar09", "ar11", "ar03", "ar04", "ar05", "ar08", "ar10", "ar02")
}
