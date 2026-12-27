package com.music.saturn.provider

import com.music.saturn.backend.BitChordMusicRepository
import com.music.saturn.backend.SaturnAccountStore
import com.music.saturn.data.integration.HomeFeed
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.repository.RadioQueuePage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Supported and planned music catalog providers for SATURN.
 * [SPOTIFY] is intentionally reserved as a descriptor only — no Spotify integration is implemented yet.
 */
enum class ProviderKind(
    val displayName: String,
    val supportsAccountSync: Boolean,
    val isImplemented: Boolean,
) {
    GUEST(displayName = "Guest", supportsAccountSync = false, isImplemented = true),
    YOUTUBE_MUSIC(displayName = "YouTube Music", supportsAccountSync = true, isImplemented = true),
    SPOTIFY(displayName = "Spotify", supportsAccountSync = true, isImplemented = false),
}

data class AccountSyncSummary(
    val provider: ProviderKind,
    val likedSongsSynced: Int = 0,
    val playlistsSynced: Int = 0,
    val historySynced: Int = 0,
    val usedFallbackToGuest: Boolean = false,
    val syncedAtMs: Long = System.currentTimeMillis(),
    val message: String? = null,
)

/**
 * Extensible provider contract enabling seamless switching between Guest discovery,
 * signed-in YouTube Music personalization, and future providers (e.g. Spotify).
 */
interface MusicProvider {
    val kind: ProviderKind

    suspend fun homeFeed(forceRefresh: Boolean = false): HomeFeed
    suspend fun homeFeedForMood(mood: String, forceRefresh: Boolean = false): HomeFeed
    suspend fun radioPage(seed: Song): RadioQueuePage
    suspend fun syncAccount(): AccountSyncSummary
}

class GuestMusicProvider(
    private val repository: BitChordMusicRepository,
) : MusicProvider {
    override val kind: ProviderKind = ProviderKind.GUEST

    override suspend fun homeFeed(forceRefresh: Boolean): HomeFeed =
        repository.homeFeed(forceRefresh = forceRefresh)

    override suspend fun homeFeedForMood(mood: String, forceRefresh: Boolean): HomeFeed =
        repository.homeFeedForMood(mood = mood, forceRefresh = forceRefresh)

    override suspend fun radioPage(seed: Song): RadioQueuePage =
        repository.radioPage(seed)

    override suspend fun syncAccount(): AccountSyncSummary = AccountSyncSummary(
        provider = ProviderKind.GUEST,
        usedFallbackToGuest = true,
        message = "Browsing in Guest mode",
    )
}

class YouTubeMusicProvider(
    private val repository: BitChordMusicRepository,
) : MusicProvider {
    override val kind: ProviderKind = ProviderKind.YOUTUBE_MUSIC

    override suspend fun homeFeed(forceRefresh: Boolean): HomeFeed =
        repository.homeFeed(forceRefresh = forceRefresh)

    override suspend fun homeFeedForMood(mood: String, forceRefresh: Boolean): HomeFeed =
        repository.homeFeedForMood(mood = mood, forceRefresh = forceRefresh)

    override suspend fun radioPage(seed: Song): RadioQueuePage =
        repository.radioPage(seed)

    override suspend fun syncAccount(): AccountSyncSummary =
        repository.syncAccountLibrary()
}

/**
 * Holds active catalog provider state without duplicating repository instances or rewriting UI flows.
 * Automatically switches between [GuestMusicProvider] and [YouTubeMusicProvider] as sign-in changes.
 */
class MusicProviderRegistry(
    private val repository: BitChordMusicRepository,
    private val accountStore: SaturnAccountStore,
) {
    val guestProvider: MusicProvider = GuestMusicProvider(repository)
    val youtubeMusicProvider: MusicProvider = YouTubeMusicProvider(repository)

    private val _activeKind = MutableStateFlow(
        if (accountStore.account.value.isSignedIn) ProviderKind.YOUTUBE_MUSIC else ProviderKind.GUEST
    )
    val activeKind: StateFlow<ProviderKind> = _activeKind.asStateFlow()

    val availableKinds: List<ProviderKind> = ProviderKind.entries.filter { it.isImplemented }

    fun activeProvider(): MusicProvider {
        val signedIn = accountStore.account.value.isSignedIn
        val next = if (signedIn) ProviderKind.YOUTUBE_MUSIC else ProviderKind.GUEST
        if (_activeKind.value != next) _activeKind.value = next
        return if (signedIn) youtubeMusicProvider else guestProvider
    }

    fun onAccountChanged(isSignedIn: Boolean) {
        _activeKind.value = if (isSignedIn) ProviderKind.YOUTUBE_MUSIC else ProviderKind.GUEST
    }

    suspend fun syncActiveAccount(): AccountSyncSummary = activeProvider().syncAccount()
}
