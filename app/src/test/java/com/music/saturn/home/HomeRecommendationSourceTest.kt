package com.music.saturn.home

import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.ShelfItem
import com.music.saturn.backend.HomeSourcePolicy
import com.music.saturn.data.integration.HomeFeed
import com.music.saturn.data.integration.RecommendationSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRecommendationSourceTest {

    @Test
    fun `default HomeFeed source is SATURN_GUEST`() {
        val feed = HomeFeed()
        assertEquals(RecommendationSource.SATURN_GUEST, feed.source)
        assertEquals(null, feed.notice)
        assertEquals(3, RecommendationSource.entries.size)
    }

    @Test
    fun `shouldLoadSnapshotForMode rejects cross-mode disk caches`() {
        assertTrue(HomeSourcePolicy.shouldLoadSnapshotForMode(snapshotIsSignedIn = false, currentlySignedIn = false))
        assertTrue(HomeSourcePolicy.shouldLoadSnapshotForMode(snapshotIsSignedIn = true, currentlySignedIn = true))
        assertFalse(HomeSourcePolicy.shouldLoadSnapshotForMode(snapshotIsSignedIn = true, currentlySignedIn = false))
        assertFalse(HomeSourcePolicy.shouldLoadSnapshotForMode(snapshotIsSignedIn = false, currentlySignedIn = true))
    }

    @Test
    fun `shouldUseCachedHome enforces mode match signature forceRefresh and TTL`() {
        val now = 1_000_000L

        // Signed-in fresh cache hit within 5 min
        assertTrue(
            HomeSourcePolicy.shouldUseCachedHome(
                hasCachedFeed = true,
                cachedIsSignedIn = true,
                currentlySignedIn = true,
                cachedSignature = "yt",
                currentSignature = "yt",
                cachedAtMs = now - 60_000L,
                nowMs = now,
                forceRefresh = false,
            ),
        )

        // Signed-in cache expires at 5 min
        assertFalse(
            HomeSourcePolicy.shouldUseCachedHome(
                hasCachedFeed = true,
                cachedIsSignedIn = true,
                currentlySignedIn = true,
                cachedSignature = "yt",
                currentSignature = "yt",
                cachedAtMs = now - HomeSourcePolicy.SIGNED_IN_CACHE_TTL_MS,
                nowMs = now,
                forceRefresh = false,
            ),
        )

        // Guest cache stays valid at 6 min (TTL is 10 min)
        assertTrue(
            HomeSourcePolicy.shouldUseCachedHome(
                hasCachedFeed = true,
                cachedIsSignedIn = false,
                currentlySignedIn = false,
                cachedSignature = "sig-a",
                currentSignature = "sig-a",
                cachedAtMs = now - 6 * 60_000L,
                nowMs = now,
                forceRefresh = false,
            ),
        )

        // Guest cache expires at 10 min
        assertFalse(
            HomeSourcePolicy.shouldUseCachedHome(
                hasCachedFeed = true,
                cachedIsSignedIn = false,
                currentlySignedIn = false,
                cachedSignature = "sig-a",
                currentSignature = "sig-a",
                cachedAtMs = now - HomeSourcePolicy.GUEST_CACHE_TTL_MS,
                nowMs = now,
                forceRefresh = false,
            ),
        )

        // Mode mismatch never reuses cache
        assertFalse(
            HomeSourcePolicy.shouldUseCachedHome(
                hasCachedFeed = true,
                cachedIsSignedIn = false,
                currentlySignedIn = true,
                cachedSignature = "yt",
                currentSignature = "yt",
                cachedAtMs = now - 1_000L,
                nowMs = now,
                forceRefresh = false,
            ),
        )

        // Signature mismatch invalidates cache
        assertFalse(
            HomeSourcePolicy.shouldUseCachedHome(
                hasCachedFeed = true,
                cachedIsSignedIn = false,
                currentlySignedIn = false,
                cachedSignature = "sig-a",
                currentSignature = "sig-b",
                cachedAtMs = now - 1_000L,
                nowMs = now,
                forceRefresh = false,
            ),
        )

        // Fallback cached feed must never block live retries
        assertFalse(
            HomeSourcePolicy.shouldUseCachedHome(
                hasCachedFeed = true,
                cachedIsSignedIn = true,
                currentlySignedIn = true,
                cachedSignature = "yt",
                currentSignature = "yt",
                cachedAtMs = now - 1_000L,
                nowMs = now,
                forceRefresh = false,
                cachedIsFallback = true,
            ),
        )

        // forceRefresh always bypasses cache
        assertFalse(
            HomeSourcePolicy.shouldUseCachedHome(
                hasCachedFeed = true,
                cachedIsSignedIn = true,
                currentlySignedIn = true,
                cachedSignature = "yt",
                currentSignature = "yt",
                cachedAtMs = now - 1_000L,
                nowMs = now,
                forceRefresh = true,
            ),
        )
    }

    @Test
    fun `shouldRefreshOnResume respects 3 minute cooldown`() {
        val t0 = 500_000L
        assertTrue(HomeSourcePolicy.shouldRefreshOnResume(lastRefreshAtMs = 0L, nowMs = t0))
        assertFalse(
            HomeSourcePolicy.shouldRefreshOnResume(
                lastRefreshAtMs = t0,
                nowMs = t0 + HomeSourcePolicy.RESUME_REFRESH_COOLDOWN_MS - 1L,
            ),
        )
        assertTrue(
            HomeSourcePolicy.shouldRefreshOnResume(
                lastRefreshAtMs = t0,
                nowMs = t0 + HomeSourcePolicy.RESUME_REFRESH_COOLDOWN_MS,
            ),
        )
    }

    @Test
    fun `quickPicksFromHome preserves YouTube Music order and excludes excluded IDs`() {
        val shelves = listOf(
            HomeShelf(
                title = "Listen again",
                items = listOf(
                    ShelfItem("History Song", "Artist H • 2024", null, "hist1", null),
                ),
            ),
            HomeShelf(
                title = "Quick picks",
                items = listOf(
                    ShelfItem("Track 1", "Artist 1", null, "vid1", null),
                    ShelfItem("Track 2", "Artist 2", null, "vid2", null),
                    ShelfItem("Track 3", "Artist 3", null, "vid3", null),
                    ShelfItem("Excluded", "Artist X", null, "hist1", null),
                    ShelfItem("Track 4", "Artist 4", null, "vid4", null),
                    ShelfItem("Track 5", "Artist 5", null, "vid5", null),
                ),
            ),
        )
        val picks = YtMusicRepository.quickPicksFromHome(shelves, excludeSongIds = setOf("hist1"))
        assertEquals(listOf("vid1", "vid2", "vid3", "vid4", "vid5"), picks.map { it.videoId })
    }

    @Test
    fun `quickPicksFromHome falls back past Listen again when no Quick picks shelf exists`() {
        val shelves = listOf(
            HomeShelf(
                title = "Listen again",
                items = listOf(
                    ShelfItem("Recent A", "Artist A", null, "recA", null),
                ),
            ),
            HomeShelf(
                title = "Forgotten favourites",
                items = listOf(
                    ShelfItem("Fav 1", "Artist 1", null, "fav1", null),
                    ShelfItem("Fav 2", "Artist 2", null, "fav2", null),
                ),
            ),
            HomeShelf(
                title = "Recently played",
                items = listOf(
                    ShelfItem("Recent B", "Artist B", null, "recB", null),
                ),
            ),
        )
        val picks = YtMusicRepository.quickPicksFromHome(shelves, excludeSongIds = emptySet())
        assertEquals(listOf("fav1", "fav2"), picks.map { it.videoId })
    }
}
