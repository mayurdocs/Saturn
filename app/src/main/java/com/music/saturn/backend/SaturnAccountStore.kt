package com.music.saturn.backend

import android.content.Context
import android.webkit.CookieManager
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.innertube.Innertube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class UserProfile(
    val name: String = "",
    val favoriteMoods: List<String> = emptyList(),
    val favoriteGenres: List<String> = emptyList(),
    val favoriteLanguages: List<String> = emptyList(),
    val favoriteArtistNames: List<String> = emptyList(),
    val hasCompletedOnboarding: Boolean = false,
)

@Serializable
data class ConnectedAccount(
    val isSignedIn: Boolean = false,
    val displayName: String = "",
    val handle: String = "",
    val avatarUrl: String? = null,
    val cookie: String? = null,
    val connectedAt: Long = 0L,
)

/**
 * Lightweight persistent store for first-launch onboarding preferences and optional
 * YouTube Music account sign-in cookie (restored automatically into [Innertube.cookie]).
 */
class SaturnAccountStore(context: Context) {
    private val appContext = context.applicationContext
    private val profileFile = File(appContext.filesDir, "saturn_user_profile.json")
    private val accountFile = File(appContext.filesDir, "saturn_account.json")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = false }
    private val lock = Any()

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _account = MutableStateFlow(loadAccount())
    val account: StateFlow<ConnectedAccount> = _account.asStateFlow()

    init {
        // Restore YouTube Music session immediately on app start so Home/Library/Radio stay personalized.
        val savedCookie = _account.value.cookie?.takeIf { hasAuthCookie(it) }
        if (savedCookie != null) {
            Innertube.cookie = savedCookie
        }
    }

    private fun loadProfile(): UserProfile = synchronized(lock) {
        if (!profileFile.exists()) return UserProfile()
        runCatching { json.decodeFromString<UserProfile>(profileFile.readText()) }
            .getOrDefault(UserProfile())
    }

    private fun loadAccount(): ConnectedAccount = synchronized(lock) {
        if (!accountFile.exists()) return ConnectedAccount()
        runCatching { json.decodeFromString<ConnectedAccount>(accountFile.readText()) }
            .getOrDefault(ConnectedAccount())
    }

    private fun saveProfileDisk(value: UserProfile) {
        synchronized(lock) {
            runCatching {
                val tmp = File(profileFile.parentFile, "${profileFile.name}.tmp")
                tmp.writeText(json.encodeToString(value))
                tmp.renameTo(profileFile)
            }
        }
    }

    private fun saveAccountDisk(value: ConnectedAccount) {
        synchronized(lock) {
            runCatching {
                val tmp = File(accountFile.parentFile, "${accountFile.name}.tmp")
                tmp.writeText(json.encodeToString(value))
                tmp.renameTo(accountFile)
            }
        }
    }

    suspend fun completeOnboarding(
        name: String,
        moods: List<String>,
        genres: List<String>,
        languages: List<String>,
        artistNames: List<String>,
    ) = withContext(Dispatchers.IO) {
        val updated = UserProfile(
            name = name.trim(),
            favoriteMoods = moods.distinct(),
            favoriteGenres = genres.distinct(),
            favoriteLanguages = languages.distinct(),
            favoriteArtistNames = artistNames.distinct(),
            hasCompletedOnboarding = true,
        )
        _profile.value = updated
        saveProfileDisk(updated)
    }

    suspend fun reopenOnboarding() = withContext(Dispatchers.IO) {
        val updated = _profile.value.copy(hasCompletedOnboarding = false)
        _profile.value = updated
        saveProfileDisk(updated)
    }

    suspend fun saveSignedInCookie(cookieHeader: String): ConnectedAccount = withContext(Dispatchers.IO) {
        Innertube.cookie = cookieHeader
        runCatching { Innertube.ensureVisitorData() }
        val info = runCatching { YtMusicRepository.account().getOrNull() }.getOrNull()
        val connected = ConnectedAccount(
            isSignedIn = true,
            displayName = info?.name?.takeIf { it.isNotBlank() }
                ?: _profile.value.name.ifBlank { "YouTube Music Account" },
            handle = info?.email.orEmpty(),
            avatarUrl = info?.thumbnailUrl,
            cookie = cookieHeader,
            connectedAt = System.currentTimeMillis(),
        )
        _account.value = connected
        saveAccountDisk(connected)
        // If user hasn't set a custom display name yet, borrow their account name.
        if (_profile.value.name.isBlank() && info != null && info.name.isNotBlank()) {
            val named = _profile.value.copy(name = info.name.substringBefore(" "))
            _profile.value = named
            saveProfileDisk(named)
        }
        connected
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        Innertube.cookie = null
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        val cleared = ConnectedAccount()
        _account.value = cleared
        saveAccountDisk(cleared)
    }

    /** Seeds the local recommendation brain with the signed-in account's real listening history. */
    suspend fun syncAccountHistoryIntoBrain(brain: SaturnRecommendationBrain): Int = withContext(Dispatchers.IO) {
        if (Innertube.cookie.isNullOrBlank()) return@withContext 0
        val history = runCatching { YtMusicRepository.history().getOrDefault(emptyList()) }.getOrDefault(emptyList())
        val mapped = history.mapNotNull { BitChordMappers.toSaturnSong(it) }
        brain.seedFromHistory(mapped)
        mapped.size
    }

    companion object {
        private val AUTH_COOKIE_NAMES = listOf("SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID")

        fun hasAuthCookie(cookieHeader: String?): Boolean {
            if (cookieHeader.isNullOrBlank()) return false
            val keys = cookieHeader.split(';')
                .map { it.substringBefore('=').trim() }
                .toSet()
            return AUTH_COOKIE_NAMES.any { it in keys }
        }
    }
}
