package com.music.saturn

import com.music.saturn.components.formatDuration
import com.music.saturn.components.formatRemaining
import com.music.saturn.components.formatTotalDuration
import com.music.saturn.data.sample.SampleCatalog
import com.music.saturn.domain.model.Song
import com.music.saturn.player.PreviewPlaybackEngine
import com.music.saturn.player.RepeatMode
import com.music.saturn.ui.settings.formatCacheSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoundationTest {

    @Test
    fun durationFormattingHandlesEdges() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:07", formatDuration(7))
        assertEquals("3:42", formatDuration(222))
        assertEquals("60:00", formatDuration(3600))
        assertEquals("0:00", formatDuration(-5))
        assertEquals("-3:42", formatRemaining(222))
        assertEquals("0 min", formatTotalDuration(0))
        assertEquals("1 min", formatTotalDuration(40))
        assertEquals("48 min", formatTotalDuration(48 * 60))
        assertEquals("1 hr", formatTotalDuration(3600))
        assertEquals("1 hr 14 min", formatTotalDuration(74 * 60))
    }

    @Test
    fun cacheSizeFormattingMatchesUnits() {
        assertEquals("0 KB", formatCacheSize(0))
        assertEquals("12 B", formatCacheSize(12))
        assertEquals("3 KB", formatCacheSize(3500))
        assertEquals("1.5 MB", formatCacheSize(1572864))
    }

    @Test
    fun sampleCatalogIsConsistent() {
        val songIds = SampleCatalog.songs.map { it.id }
        assertEquals("song ids must be unique", songIds.size, songIds.toSet().size)
        val songIdSet = songIds.toSet()

        assertEquals(43, SampleCatalog.songs.size)
        assertEquals(12, SampleCatalog.albums.size)
        assertEquals(12, SampleCatalog.artists.size)
        assertEquals(5, SampleCatalog.playlists.size)

        assertTrue("hero needs at least 20 songs", SampleCatalog.heroSongIds.size >= 20)
        assertEquals("hero ids must be unique", SampleCatalog.heroSongIds.size, SampleCatalog.heroSongIds.toSet().size)
        assertTrue(SampleCatalog.heroSongIds.all { it in songIdSet })

        assertTrue("quick picks need 24-28 songs", SampleCatalog.quickPickIds.size in 24..28)
        assertEquals("quick pick ids must be unique", SampleCatalog.quickPickIds.size, SampleCatalog.quickPickIds.toSet().size)
        assertTrue(SampleCatalog.quickPickIds.all { it in songIdSet })

        SampleCatalog.albums.forEach { album -> assertTrue(album.songIds.all { it in songIdSet }) }
        SampleCatalog.artists.forEach { artist -> assertTrue(artist.songIds.all { it in songIdSet }) }
        SampleCatalog.playlists.forEach { playlist -> assertTrue(playlist.songIds.all { it in songIdSet }) }
        SampleCatalog.radioStations.forEach { station -> assertTrue(station.songIds.all { it in songIdSet }) }
        SampleCatalog.editorialMixes.forEach { mix -> assertTrue(mix.songIds.all { it in songIdSet }) }
        assertTrue(SampleCatalog.sampleRecentlyPlayedIds.all { it in songIdSet })
        assertTrue(SampleCatalog.artistMixIds.all { id -> SampleCatalog.artists.any { it.id == id } })

        SampleCatalog.songs.forEach { song ->
            assertTrue("artwork must exist for ${song.id}", song.artworkRes != 0)
            assertTrue("duration must be positive for ${song.id}", song.durationSeconds > 0)
        }
        assertTrue("sample lyrics should be populated", SampleCatalog.songs.count { !it.lyrics.isNullOrBlank() } >= 4)
    }

    @Test
    fun previewEngineNeverInventsProgressOrAudio() {
        val songs = listOf(song("a"), song("b"), song("c"))
        val engine = PreviewPlaybackEngine()
        engine.setQueue(songs, 7)
        var state = engine.state.value
        assertEquals(2, state.currentIndex)
        assertFalse(state.isPlaying)
        assertEquals(0L, state.positionMs)

        engine.togglePlayPause()
        assertTrue(engine.state.value.isPlaying)
        engine.skipNext()
        assertEquals(0, engine.state.value.currentIndex)
        engine.skipPrevious()
        assertEquals(2, engine.state.value.currentIndex)
    }

    @Test
    fun previewEngineRespectsRepeatAndShuffle() {
        val songs = listOf(song("a"), song("b"), song("c"))
        val engine = PreviewPlaybackEngine()
        engine.setQueue(songs, 0)

        engine.cycleRepeatMode()
        assertEquals(RepeatMode.ALL, engine.state.value.repeatMode)
        engine.cycleRepeatMode()
        assertEquals(RepeatMode.ONE, engine.state.value.repeatMode)
        engine.skipNext()
        assertEquals(0, engine.state.value.currentIndex)
        engine.skipPrevious()
        assertEquals(0, engine.state.value.currentIndex)

        engine.cycleRepeatMode()
        assertEquals(RepeatMode.OFF, engine.state.value.repeatMode)

        engine.setShuffle(true)
        assertTrue(engine.state.value.shuffle)
        repeat(10) {
            val before = engine.state.value.currentIndex
            engine.skipNext()
            val after = engine.state.value.currentIndex
            assertTrue(after in songs.indices)
            assertFalse("shuffle should avoid the same track twice", after == before)
        }

        engine.seekTo(Long.MAX_VALUE)
        assertEquals(engine.state.value.currentSong!!.durationSeconds * 1000L, engine.state.value.positionMs)
        engine.seekTo(-10L)
        assertEquals(0L, engine.state.value.positionMs)
    }

    private fun song(id: String) = Song(
        id = id,
        title = "Title $id",
        artistId = "ar",
        artistName = "Artist",
        albumId = "al",
        albumTitle = "Album",
        artworkRes = 1,
        durationSeconds = 180,
        trackNumber = 1,
        year = 2026,
        genre = "Pop",
    )
}
