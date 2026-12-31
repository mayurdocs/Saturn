package com.music.saturn.data

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.room.Room
import com.music.saturn.backend.SaturnAudioCache
import com.music.saturn.backend.SaturnBridge
import com.music.saturn.backend.SaturnDatabase
import com.music.saturn.backend.SaturnMedia3Engine
import com.music.saturn.backend.SaturnMusicRepository
import com.music.saturn.backend.LocalMusicStore
import com.music.saturn.backend.SaturnRecommendationBrain
import com.music.saturn.backend.SubscribedArtistsStore
import com.music.saturn.backend.UserPlaylistStore
import com.music.saturn.domain.repository.MusicRepository
import com.music.saturn.player.PlaybackEngine
import com.music.saturn.provider.AccountSyncSummary
import com.music.saturn.provider.MusicProviderRegistry
import com.music.saturn.settings.DataStoreSettingsRepository
import com.music.saturn.settings.SettingsRepository
import com.music.saturn.updates.AppUpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Dependency container wiring Saturn's audio engine, storage, and recommendation brain. */
@OptIn(UnstableApi::class)
class AppContainer(context: Context) {

    private val appContext = context.applicationContext
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        SaturnBridge.init(appContext)
    }

    val database: SaturnDatabase = Room.databaseBuilder(
        appContext,
        SaturnDatabase::class.java,
        "saturn_bitchord.db",
    ).fallbackToDestructiveMigration(true).build()

    val recommendationBrain = SaturnRecommendationBrain(appContext)
    val accountStore = com.music.saturn.backend.SaturnAccountStore(appContext)
    val userPlaylistStore = UserPlaylistStore(appContext)
    val subscribedArtistsStore = SubscribedArtistsStore(appContext)
    private val repositoryImpl = SaturnMusicRepository(
        database = database,
        playlistStore = userPlaylistStore,
        subscribedArtistsStore = subscribedArtistsStore,
        brain = recommendationBrain,
        cacheDir = appContext.filesDir,
    )
    val musicRepository: MusicRepository = repositoryImpl
    val providerRegistry = MusicProviderRegistry(repositoryImpl, accountStore)
    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(appContext)

    val audioCache = SaturnAudioCache(appContext)
    val offlineDownloadStore = com.music.saturn.backend.OfflineDownloadStore(appContext)
    val updateManager = AppUpdateManager(appContext)
    val localMusicStore = LocalMusicStore(appContext)

    val playbackEngine: PlaybackEngine = SaturnMedia3Engine(
        context = appContext,
        repository = repositoryImpl,
        settingsRepository = settingsRepository,
        audioCache = audioCache,
        brain = recommendationBrain,
        offlineDownloadStore = offlineDownloadStore,
    )

    init {
        subscribedArtistsStore.onRemoteSubscribeChange = { channelId, subscribed ->
            if (!com.music.bitchord.data.innertube.Innertube.cookie.isNullOrBlank()) {
                com.music.bitchord.data.innertube.Innertube.setSubscribed(channelId, subscribed)
            }
        }
        userPlaylistStore.onRemoteCreate = { title, description, videoIds ->
            if (!com.music.bitchord.data.innertube.Innertube.cookie.isNullOrBlank()) {
                com.music.bitchord.data.innertube.Innertube.createPlaylist(
                    title = title,
                    privacy = com.music.bitchord.data.model.PlaylistPrivacy.PRIVATE,
                    description = description,
                    videoIds = videoIds,
                )
            } else null
        }
        userPlaylistStore.onRemoteRename = { remoteId, title ->
            if (!com.music.bitchord.data.innertube.Innertube.cookie.isNullOrBlank()) {
                com.music.bitchord.data.innertube.Innertube.renamePlaylist(remoteId, title)
            }
        }
        userPlaylistStore.onRemoteDelete = { remoteId ->
            if (!com.music.bitchord.data.innertube.Innertube.cookie.isNullOrBlank()) {
                com.music.bitchord.data.innertube.Innertube.deletePlaylist(remoteId)
            }
        }
        userPlaylistStore.onRemoteAddSong = { remoteId, videoId ->
            if (!com.music.bitchord.data.innertube.Innertube.cookie.isNullOrBlank()) {
                com.music.bitchord.data.innertube.Innertube.addToPlaylist(remoteId, listOf(videoId))[videoId]
            } else null
        }
        userPlaylistStore.onRemoteRemoveSong = { remoteId, videoId, setVideoId ->
            if (!com.music.bitchord.data.innertube.Innertube.cookie.isNullOrBlank()) {
                com.music.bitchord.data.innertube.Innertube.removeFromPlaylist(remoteId, listOf(videoId to setVideoId))
            }
        }

        applicationScope.launch {
            repositoryImpl.warmUp()
            // Silently sync liked songs, playlists & history when a YouTube Music account is connected.
            if (accountStore.account.value.isSignedIn) {
                providerRegistry.onAccountChanged(true)
                runCatching { providerRegistry.syncActiveAccount() }
            }
        }
        // Pre-warm SimpleCache off the main thread so cold launch renders Frame 1 immediately.
        audioCache.warmCacheAsync()
        // Auto-scan device-stored local songs off the main thread when permission is granted.
        localMusicStore.scanIfPermitted(force = true)
        // Non-blocking, rate-limited background update check (once every 6 hours).
        updateManager.checkIfDue()
    }

    fun onAccountSessionChanged(isSignedIn: Boolean) {
        (playbackEngine as? SaturnMedia3Engine)?.onAccountSessionChanged()
        repositoryImpl.onAccountSessionChanged()
        providerRegistry.onAccountChanged(isSignedIn)
    }

    suspend fun syncAccountNow(): AccountSyncSummary {
        providerRegistry.onAccountChanged(accountStore.account.value.isSignedIn)
        return providerRegistry.syncActiveAccount()
    }

    fun totalCacheSizeBytes(): Long {
        val appCache = runCatching {
            appContext.cacheDir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
        }.getOrDefault(0L)
        return appCache + audioCache.totalSizeBytes()
    }

    suspend fun clearAllCaches() {
        audioCache.clearAll()
        repositoryImpl.clearLyricsCache()
        runCatching {
            appContext.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            appContext.externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() }
        }
    }
}
