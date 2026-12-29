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
    val selectedChannelPageId: String? = null,
    val selectedChannelDataSyncId: String? = null,
    val selectedChannelName: String = "",
    val selectedChannelKey: String = "",
    val rootKey: String = "",
    val email: String = "",
) {
    /** Real Gmail / Google account email if known, never overwritten by channel @handles. */
    val resolvedEmail: String
        get() = email.trim().takeIf { looksLikeEmail(it) }
            ?: handle.trim().takeIf { looksLikeEmail(it) }
            ?: ""

    /** Label shown in the GOOGLE ACCOUNTS list (Gmail-only when available). */
    val googleAccountLabel: String
        get() = resolvedEmail.ifBlank {
            displayName.trim().ifBlank { "Google Account" }
        }

    /** Stable identity key for keeping multiple saved Google accounts side-by-side without duplicating on channel switch. */
    val accountKey: String
        get() = resolvedEmail.lowercase().takeIf { it.isNotBlank() }
            ?: cookieFingerprint(cookie).takeIf { it.isNotBlank() }
            ?: rootKey.trim().lowercase().takeIf { it.isNotBlank() }
            ?: handle.trim().lowercase().takeIf { it.isNotBlank() }
            ?: displayName.trim().lowercase().takeIf { it.isNotBlank() }
            ?: "acc_${connectedAt}"

    companion object {
        private val AUTH_KEYS = listOf("SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID")

        fun looksLikeEmail(value: String): Boolean {
            val at = value.indexOf('@')
            return at > 0 && value.indexOf('.', at + 1) > at + 1 && !value.contains(' ')
        }

        /** Deterministic hash of the Google login cookie (shared by all brand channels under 1 Gmail). */
        fun cookieFingerprint(cookieHeader: String?): String {
            if (cookieHeader.isNullOrBlank()) return ""
            val map = cookieHeader.split(';')
                .mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx <= 0) null else part.substring(0, idx).trim() to part.substring(idx + 1).trim()
                }
                .toMap()
            val secret = AUTH_KEYS.firstNotNullOfOrNull { map[it]?.takeIf(String::isNotBlank) } ?: return ""
            return runCatching {
                val md = java.security.MessageDigest.getInstance("SHA-256")
                val digest = md.digest(secret.toByteArray(Charsets.UTF_8))
                "sid_" + digest.take(6).joinToString("") { "%02x".format(it) }
            }.getOrDefault("")
        }
    }
}

/**
 * Lightweight persistent store for first-launch onboarding preferences and optional
 * YouTube Music account sign-in cookie (restored automatically into [Innertube.cookie]).
 */
class SaturnAccountStore(context: Context) {
    private val appContext = context.applicationContext
    private val profileFile = File(appContext.filesDir, "saturn_user_profile.json")
    private val accountFile = File(appContext.filesDir, "saturn_account.json")
    private val savedAccountsFile = File(appContext.filesDir, "saturn_saved_accounts.json")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = false }
    private val lock = Any()

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _account = MutableStateFlow(loadAccount())
    val account: StateFlow<ConnectedAccount> = _account.asStateFlow()

    private val _savedAccounts = MutableStateFlow(loadSavedAccounts())
    val savedAccounts: StateFlow<List<ConnectedAccount>> = _savedAccounts.asStateFlow()

    init {
        // Restore YouTube Music session immediately on app start so Home/Library/Radio stay personalized.
        val current = _account.value
        val savedCookie = current.cookie?.takeIf { hasAuthCookie(it) }
        if (savedCookie != null) {
            Innertube.cookie = savedCookie
            val pid = current.selectedChannelPageId
            val dsid = current.selectedChannelDataSyncId
            if (pid != null || dsid != null) {
                Innertube.selectChannel(pid, dsid)
            }
            // Migrate existing single signed-in account or collapse duplicate brand-channel rows
            // that share the same Google login cookie (SAPISID fingerprint).
            val deduped = deduplicateAccounts(_savedAccounts.value, preferActive = current)
            if (current.isSignedIn && deduped.isEmpty()) {
                val migrated = listOf(current)
                _savedAccounts.value = migrated
                saveSavedAccountsDisk(migrated)
            } else if (deduped.size != _savedAccounts.value.size) {
                _savedAccounts.value = deduped
                saveSavedAccountsDisk(deduped)
            }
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

    private fun loadSavedAccounts(): List<ConnectedAccount> = synchronized(lock) {
        if (!savedAccountsFile.exists()) return emptyList()
        runCatching { json.decodeFromString<List<ConnectedAccount>>(savedAccountsFile.readText()) }
            .getOrDefault(emptyList())
            .filter { it.isSignedIn && hasAuthCookie(it.cookie) }
    }

    private fun saveSavedAccountsDisk(list: List<ConnectedAccount>) {
        synchronized(lock) {
            runCatching {
                val tmp = File(savedAccountsFile.parentFile, "${savedAccountsFile.name}.tmp")
                tmp.writeText(json.encodeToString(list))
                tmp.renameTo(savedAccountsFile)
            }
        }
    }

    private fun deduplicateAccounts(
        list: List<ConnectedAccount>,
        preferActive: ConnectedAccount? = null,
    ): List<ConnectedAccount> {
        val grouped = LinkedHashMap<String, ConnectedAccount>()
        for (acc in list) {
            val key = acc.accountKey
            val prev = grouped[key]
            if (prev == null) {
                grouped[key] = acc
            } else {
                // Prefer the currently active channel entry or whichever has a resolved real email.
                val preferNew = (preferActive != null &&
                    acc.cookie == preferActive.cookie &&
                    acc.selectedChannelKey == preferActive.selectedChannelKey &&
                    acc.displayName == preferActive.displayName) ||
                    (acc.resolvedEmail.isNotBlank() && prev.resolvedEmail.isBlank())
                val mergedEmail = acc.resolvedEmail.ifBlank { prev.resolvedEmail }
                val winner = if (preferNew) acc else prev
                grouped[key] = winner.copy(
                    email = mergedEmail,
                    rootKey = mergedEmail.lowercase().ifBlank { winner.accountKey },
                )
            }
        }
        return grouped.values.toList()
    }

    private fun upsertSavedAccount(account: ConnectedAccount) {
        val currentList = _savedAccounts.value.toMutableList()
        val fp = ConnectedAccount.cookieFingerprint(account.cookie)
        val existingIdx = currentList.indexOfFirst {
            it.accountKey == account.accountKey ||
                (fp.isNotBlank() && ConnectedAccount.cookieFingerprint(it.cookie) == fp)
        }
        if (existingIdx >= 0) {
            val prev = currentList[existingIdx]
            val mergedEmail = account.resolvedEmail.ifBlank { prev.resolvedEmail }
            currentList[existingIdx] = account.copy(
                email = mergedEmail,
                rootKey = mergedEmail.lowercase().ifBlank { fp.ifBlank { account.accountKey } },
            )
        } else {
            currentList.add(account)
        }
        val cleaned = deduplicateAccounts(currentList, preferActive = account)
        _savedAccounts.value = cleaned
        saveSavedAccountsDisk(cleaned)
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
        // Reset any previous account's channel override before querying the new account.
        Innertube.selectChannel(null, null)
        Innertube.cookie = cookieHeader
        runCatching { Innertube.ensureVisitorData() }
        val info = runCatching { YtMusicRepository.account().getOrNull() }.getOrNull()
        val realEmail = info?.email?.trim().orEmpty()
            .takeIf { ConnectedAccount.looksLikeEmail(it) }
            ?: runCatching { YtMusicRepository.accountEmail().getOrNull() }.getOrNull()
                ?.trim().takeIf { !it.isNullOrBlank() && ConnectedAccount.looksLikeEmail(it) }.orEmpty()
        val baseKey = realEmail.lowercase().ifBlank {
            ConnectedAccount.cookieFingerprint(cookieHeader)
        }.ifBlank {
            info?.name?.trim()?.lowercase().orEmpty()
        }
        val connected = ConnectedAccount(
            isSignedIn = true,
            displayName = info?.name?.takeIf { it.isNotBlank() }
                ?: "YouTube Music Account",
            handle = info?.email.orEmpty(),
            avatarUrl = info?.thumbnailUrl,
            cookie = cookieHeader,
            connectedAt = System.currentTimeMillis(),
            rootKey = baseKey,
            email = realEmail,
        )
        upsertSavedAccount(connected)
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

    /**
     * Backfills real Gmail addresses for accounts saved before [ConnectedAccount.email] existed
     * (or whose `handle` was overwritten by a brand channel `@handle`).
     * Always restores the active session cookie and channel override cleanly.
     */
    suspend fun ensureEmailsPopulated() = withContext(Dispatchers.IO) {
        val currentList = _savedAccounts.value
        if (currentList.isEmpty()) return@withContext
        val missing = currentList.any { it.resolvedEmail.isBlank() }
        if (!missing && _account.value.resolvedEmail.isNotBlank()) return@withContext

        val prevCookie = Innertube.cookie
        val prevPageId = _account.value.selectedChannelPageId
        val prevDsid = _account.value.selectedChannelDataSyncId
        var updatedAny = false
        val updatedList = try {
            currentList.map { acc ->
                if (acc.resolvedEmail.isNotBlank() || acc.cookie.isNullOrBlank()) {
                    acc
                } else {
                    Innertube.selectChannel(null, null)
                    Innertube.cookie = acc.cookie
                    val foundEmail = runCatching { YtMusicRepository.accountEmail().getOrNull() }
                        .getOrNull()
                        ?.trim()
                        ?.takeIf { ConnectedAccount.looksLikeEmail(it) }
                        .orEmpty()
                    if (foundEmail.isNotBlank()) {
                        updatedAny = true
                        acc.copy(
                            email = foundEmail,
                            rootKey = foundEmail.lowercase(),
                        )
                    } else {
                        acc
                    }
                }
            }
        } finally {
            Innertube.cookie = prevCookie
            if (prevCookie != null && (prevPageId != null || prevDsid != null)) {
                Innertube.selectChannel(prevPageId, prevDsid)
            } else {
                Innertube.selectChannel(null, null)
            }
        }

        val cleaned = deduplicateAccounts(updatedList, preferActive = _account.value)
        if (updatedAny || cleaned.size != currentList.size) {
            _savedAccounts.value = cleaned
            saveSavedAccountsDisk(cleaned)
            val activeFp = ConnectedAccount.cookieFingerprint(_account.value.cookie)
            val match = cleaned.firstOrNull {
                activeFp.isNotBlank() && ConnectedAccount.cookieFingerprint(it.cookie) == activeFp
            } ?: cleaned.firstOrNull { it.accountKey == _account.value.accountKey }
            if (match != null && _account.value.resolvedEmail.isBlank() && match.resolvedEmail.isNotBlank()) {
                val fixed = _account.value.copy(
                    email = match.email,
                    rootKey = match.rootKey,
                )
                _account.value = fixed
                saveAccountDisk(fixed)
            }
        }
    }

    suspend fun switchSavedAccount(target: ConnectedAccount) = withContext(Dispatchers.IO) {
        val cookie = target.cookie?.takeIf { hasAuthCookie(it) } ?: return@withContext
        Innertube.cookie = cookie
        Innertube.selectChannel(
            pageId = target.selectedChannelPageId,
            dataSyncId = target.selectedChannelDataSyncId,
        )
        YtMusicRepository.invalidateHistoryCache()
        runCatching { Innertube.ensureVisitorData() }
        _account.value = target
        saveAccountDisk(target)
    }

    suspend fun loadAccountChannels(): List<com.music.bitchord.data.model.AccountChannel> =
        withContext(Dispatchers.IO) {
            if (Innertube.cookie.isNullOrBlank()) return@withContext emptyList()
            runCatching { YtMusicRepository.accountChannels().getOrDefault(emptyList()) }
                .getOrDefault(emptyList())
        }

    suspend fun switchChannel(channel: com.music.bitchord.data.model.AccountChannel) =
        withContext(Dispatchers.IO) {
            Innertube.selectChannel(
                pageId = channel.pageId,
                dataSyncId = channel.dataSyncId,
            )
            YtMusicRepository.invalidateHistoryCache()
            val cur = _account.value
            val preservedEmail = cur.resolvedEmail
            val baseKey = preservedEmail.lowercase()
                .ifBlank { cur.rootKey }
                .ifBlank { cur.accountKey }
            val updated = cur.copy(
                displayName = channel.name.ifBlank { cur.displayName },
                handle = channel.subtitle.ifBlank { cur.handle },
                avatarUrl = channel.thumbnailUrl ?: cur.avatarUrl,
                selectedChannelPageId = channel.pageId,
                selectedChannelDataSyncId = channel.dataSyncId,
                selectedChannelName = channel.name,
                selectedChannelKey = channel.key,
                rootKey = baseKey,
                email = preservedEmail,
            )
            upsertSavedAccount(updated)
            _account.value = updated
            saveAccountDisk(updated)
        }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        val currentKey = _account.value.accountKey
        val remaining = _savedAccounts.value.filterNot { it.accountKey == currentKey }
        _savedAccounts.value = remaining
        saveSavedAccountsDisk(remaining)

        if (remaining.isNotEmpty()) {
            // Switch seamlessly to another saved account if one is available.
            val next = remaining.first()
            Innertube.cookie = next.cookie
            Innertube.selectChannel(next.selectedChannelPageId, next.selectedChannelDataSyncId)
            YtMusicRepository.invalidateHistoryCache()
            _account.value = next
            saveAccountDisk(next)
            return@withContext
        }

        Innertube.cookie = null
        Innertube.selectChannel(null, null)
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
