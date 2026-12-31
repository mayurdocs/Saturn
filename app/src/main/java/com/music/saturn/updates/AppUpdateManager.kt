package com.music.saturn.updates

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.music.bitchord.data.Http
import com.music.saturn.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SemVer(val major: Int, val minor: Int, val patch: Int) : Comparable<SemVer> {
    override fun compareTo(other: SemVer): Int =
        compareValuesBy(this, other, SemVer::major, SemVer::minor, SemVer::patch)

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val regex = Regex("""^v?(\d+)\.(\d+)(?:\.(\d+))?(?:[-+].*)?$""", RegexOption.IGNORE_CASE)

        fun parse(raw: String?): SemVer? {
            val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val m = regex.matchEntire(trimmed) ?: return null
            return SemVer(
                major = m.groupValues[1].toIntOrNull() ?: return null,
                minor = m.groupValues[2].toIntOrNull() ?: return null,
                patch = m.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0,
            )
        }
    }
}

data class AvailableRelease(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val notes: String,
    val publishedAt: String,
    val htmlUrl: String,
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val expectedSha256: String?,
)

enum class UpdateStateKind {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    NO_RELEASES_YET,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    ERROR,
}

data class UpdateUiState(
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val kind: UpdateStateKind = UpdateStateKind.IDLE,
    val release: AvailableRelease? = null,
    val lastCheckedAtMs: Long = 0L,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val verifiedSha256: String? = null,
    val checksumWasAvailable: Boolean = false,
    val readyApkPath: String? = null,
    val errorMessage: String? = null,
    val showStartupPrompt: Boolean = false,
) {
    val downloadProgress: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val hasUpdateBadge: Boolean
        get() = kind == UpdateStateKind.UPDATE_AVAILABLE ||
            kind == UpdateStateKind.DOWNLOADING ||
            kind == UpdateStateKind.VERIFYING ||
            kind == UpdateStateKind.READY_TO_INSTALL
}

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
internal data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val downloadUrl: String = "",
    @SerialName("content_type") val contentType: String = "",
    val digest: String? = null,
)

/**
 * Official GitHub Releases in-app updater for SATURN (`mayurdocs/Saturn`).
 * - Never blocks app startup (runs on IO, rate-limited to once per 6 hours automatically).
 * - Never installs silently (always launches Android's official package installer).
 * - Verifies downloaded APK integrity via published SHA-256 checksum & package ID check.
 */
class AppUpdateManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val updatesDir = File(appContext.cacheDir, UPDATES_FOLDER)

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    private fun loadInitialState(): UpdateUiState {
        val lastChecked = prefs.getLong(KEY_LAST_CHECKED, 0L)
        val savedPath = prefs.getString(KEY_READY_APK_PATH, null)
        val savedTag = prefs.getString(KEY_READY_APK_TAG, null)
        val savedSha = prefs.getString(KEY_READY_APK_SHA, null)
        val savedChecksumAvail = prefs.getBoolean(KEY_READY_CHECKSUM_AVAIL, false)

        if (!savedPath.isNullOrBlank() && !savedTag.isNullOrBlank()) {
            val file = File(savedPath)
            val savedVer = SemVer.parse(savedTag)
            val curVer = SemVer.parse(BuildConfig.VERSION_NAME)
            if (file.exists() && file.length() > 100_000L && savedVer != null && curVer != null && savedVer > curVer) {
                return UpdateUiState(
                    kind = UpdateStateKind.READY_TO_INSTALL,
                    lastCheckedAtMs = lastChecked,
                    readyApkPath = savedPath,
                    verifiedSha256 = savedSha,
                    checksumWasAvailable = savedChecksumAvail,
                    showStartupPrompt = computeShouldAutoPrompt(
                        kind = UpdateStateKind.READY_TO_INSTALL,
                        releaseTag = savedTag,
                        dismissedTag = prefs.getString(KEY_DISMISSED_TAG, null),
                        snoozedTag = prefs.getString(KEY_SNOOZED_TAG, null),
                        snoozedUntilMs = prefs.getLong(KEY_SNOOZED_UNTIL_MS, 0L),
                        nowMs = System.currentTimeMillis(),
                    ),
                    release = AvailableRelease(
                        tagName = savedTag,
                        versionName = savedVer.toString(),
                        releaseName = "Saturn v$savedVer",
                        notes = prefs.getString(KEY_READY_NOTES, "").orEmpty(),
                        publishedAt = prefs.getString(KEY_READY_PUBLISHED, "").orEmpty(),
                        htmlUrl = prefs.getString(KEY_READY_URL, RELEASES_PAGE_URL).orEmpty(),
                        apkUrl = "",
                        apkName = file.name,
                        apkSizeBytes = file.length(),
                        expectedSha256 = savedSha,
                    ),
                )
            } else {
                // Already installed this version or file gone — clean stale state.
                clearSavedApkPrefs(deleteFile = file.exists())
            }
        }
        return UpdateUiState(lastCheckedAtMs = lastChecked)
    }

    /**
     * Non-blocking automatic check on every app open / foreground return.
     * Uses a short 60-second guard + conditional HTTP ETag (304 Not Modified) so updates
     * appear right as soon as they're published on GitHub without burning rate limits.
     */
    fun checkIfDue() {
        if (!isStagingEndpoint) {
            val last = prefs.getLong(KEY_LAST_CHECKED, 0L)
            if (System.currentTimeMillis() - last < AUTO_CHECK_COOLDOWN_MS) return
        }
        checkForUpdates(manual = false)
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (_state.value.kind == UpdateStateKind.DOWNLOADING || _state.value.kind == UpdateStateKind.VERIFYING) {
            return
        }
        if (checkJob?.isActive == true) return
        checkJob = scope.launch {
            if (manual || _state.value.kind == UpdateStateKind.IDLE) {
                _state.update { it.copy(kind = UpdateStateKind.CHECKING, errorMessage = null) }
            }
            val now = System.currentTimeMillis()
            try {
                val cachedEtag = if (!manual) prefs.getString(KEY_LAST_ETAG, null) else null
                val request = Request.Builder()
                    .url(activeReleaseApiUrl())
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Saturn-Android/${BuildConfig.VERSION_NAME}")
                    .apply {
                        if (!cachedEtag.isNullOrBlank()) {
                            header("If-None-Match", cachedEtag)
                        }
                    }
                    .build()

                val response = Http.transportClient.newCall(request).execute()
                response.use { res ->
                    when (res.code) {
                        304 -> {
                            saveLastChecked(now)
                            _state.update { cur ->
                                val rel = cur.release
                                val prompt = if (rel != null) {
                                    computeShouldAutoPrompt(
                                        kind = cur.kind,
                                        releaseTag = rel.tagName,
                                        dismissedTag = prefs.getString(KEY_DISMISSED_TAG, null),
                                        snoozedTag = prefs.getString(KEY_SNOOZED_TAG, null),
                                        snoozedUntilMs = prefs.getLong(KEY_SNOOZED_UNTIL_MS, 0L),
                                        nowMs = now,
                                    )
                                } else {
                                    cur.showStartupPrompt
                                }
                                cur.copy(
                                    lastCheckedAtMs = now,
                                    showStartupPrompt = prompt,
                                    errorMessage = null,
                                )
                            }
                            return@launch
                        }
                        404 -> {
                            saveLastChecked(now)
                            _state.update {
                                it.copy(
                                    kind = UpdateStateKind.NO_RELEASES_YET,
                                    release = null,
                                    lastCheckedAtMs = now,
                                    errorMessage = null,
                                )
                            }
                            return@launch
                        }
                        403, 429 -> {
                            if (manual) {
                                _state.update {
                                    it.copy(
                                        kind = UpdateStateKind.ERROR,
                                        errorMessage = "GitHub rate limit reached. Please try again in a few minutes.",
                                    )
                                }
                            }
                            return@launch
                        }
                        !in 200..299 -> {
                            if (manual) {
                                _state.update {
                                    it.copy(
                                        kind = UpdateStateKind.ERROR,
                                        errorMessage = "Couldn't check for updates (HTTP ${res.code}).",
                                    )
                                }
                            }
                            return@launch
                        }
                    }

                    val body = res.body?.string().orEmpty()
                    val dto = json.decodeFromString<GitHubReleaseDto>(body)
                    res.header("ETag")?.takeIf { it.isNotBlank() }?.let { etag ->
                        prefs.edit().putString(KEY_LAST_ETAG, etag).apply()
                    }
                    saveLastChecked(now)

                    if (dto.draft || dto.prerelease) {
                        _state.update {
                            it.copy(
                                kind = UpdateStateKind.UP_TO_DATE,
                                release = null,
                                lastCheckedAtMs = now,
                                errorMessage = null,
                            )
                        }
                        return@launch
                    }

                    val latestVer = SemVer.parse(dto.tagName) ?: SemVer.parse(dto.name)
                    val currentVer = SemVer.parse(BuildConfig.VERSION_NAME) ?: SemVer(1, 0, 0)
                    val apkAsset = selectCompatibleApk(dto.assets)

                    if (latestVer == null || apkAsset == null) {
                        _state.update {
                            it.copy(
                                kind = if (latestVer != null && latestVer <= currentVer) {
                                    UpdateStateKind.UP_TO_DATE
                                } else {
                                    UpdateStateKind.NO_RELEASES_YET
                                },
                                release = null,
                                lastCheckedAtMs = now,
                                errorMessage = null,
                            )
                        }
                        return@launch
                    }

                    val expectedSha = resolveExpectedSha256(apkAsset, dto.assets, dto.body.orEmpty())
                    val release = AvailableRelease(
                        tagName = dto.tagName.ifBlank { "v$latestVer" },
                        versionName = latestVer.toString(),
                        releaseName = dto.name.ifBlank { "Saturn v$latestVer" },
                        notes = dto.body.orEmpty().trim(),
                        publishedAt = formatPublishedDate(dto.publishedAt),
                        htmlUrl = dto.htmlUrl.ifBlank { RELEASES_PAGE_URL },
                        apkUrl = apkAsset.downloadUrl,
                        apkName = sanitizeFileName(apkAsset.name),
                        apkSizeBytes = apkAsset.size,
                        expectedSha256 = expectedSha,
                    )

                    if (latestVer > currentVer) {
                        val existingReady = _state.value.readyApkPath?.let { File(it) }
                        val alreadyDownloaded = existingReady != null &&
                            existingReady.exists() &&
                            prefs.getString(KEY_READY_APK_TAG, null) == release.tagName

                        val targetKind = if (alreadyDownloaded) UpdateStateKind.READY_TO_INSTALL else UpdateStateKind.UPDATE_AVAILABLE
                        val prompt = computeShouldAutoPrompt(
                            kind = targetKind,
                            releaseTag = release.tagName,
                            dismissedTag = prefs.getString(KEY_DISMISSED_TAG, null),
                            snoozedTag = prefs.getString(KEY_SNOOZED_TAG, null),
                            snoozedUntilMs = prefs.getLong(KEY_SNOOZED_UNTIL_MS, 0L),
                            nowMs = now,
                        )
                        _state.update {
                            it.copy(
                                kind = targetKind,
                                release = release,
                                lastCheckedAtMs = now,
                                errorMessage = null,
                                showStartupPrompt = prompt,
                            )
                        }
                    } else {
                        clearSavedApkPrefs(deleteFile = true)
                        _state.update {
                            it.copy(
                                kind = UpdateStateKind.UP_TO_DATE,
                                release = release,
                                lastCheckedAtMs = now,
                                readyApkPath = null,
                                verifiedSha256 = null,
                                errorMessage = null,
                                showStartupPrompt = false,
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (manual) {
                    _state.update {
                        it.copy(
                            kind = UpdateStateKind.ERROR,
                            errorMessage = "Couldn't reach GitHub. Check your internet connection and try again.",
                        )
                    }
                }
            }
        }
    }

    fun downloadUpdate() {
        val target = _state.value.release ?: return
        if (target.apkUrl.isBlank()) return
        if (downloadJob?.isActive == true) return

        downloadJob = scope.launch {
            if (!updatesDir.exists()) updatesDir.mkdirs()
            val finalFile = File(updatesDir, target.apkName)
            val partFile = File(updatesDir, "${target.apkName}.part")
            runCatching { if (partFile.exists()) partFile.delete() }

            _state.update {
                it.copy(
                    kind = UpdateStateKind.DOWNLOADING,
                    downloadedBytes = 0L,
                    totalBytes = target.apkSizeBytes,
                    errorMessage = null,
                )
            }

            try {
                val request = Request.Builder()
                    .url(target.apkUrl)
                    .header("User-Agent", "Saturn-Android/${BuildConfig.VERSION_NAME}")
                    .build()

                val response = Http.transportClient.newCall(request).execute()
                response.use { res ->
                    if (!res.isSuccessful) {
                        throw IllegalStateException("Download failed (HTTP ${res.code}).")
                    }
                    val body = res.body ?: throw IllegalStateException("Empty download response.")
                    val contentLength = if (body.contentLength() > 0L) body.contentLength() else target.apkSizeBytes
                    _state.update { it.copy(totalBytes = contentLength) }

                    val digest = MessageDigest.getInstance("SHA-256")
                    var totalRead = 0L
                    var lastPush = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                totalRead += read
                                val now = System.currentTimeMillis()
                                if (now - lastPush >= 80L) {
                                    lastPush = now
                                    _state.update {
                                        it.copy(downloadedBytes = totalRead, totalBytes = contentLength)
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    _state.update {
                        it.copy(
                            kind = UpdateStateKind.VERIFYING,
                            downloadedBytes = totalRead,
                            totalBytes = contentLength.takeIf { c -> c > 0L } ?: totalRead,
                        )
                    }

                    // 1) Verify SHA-256 integrity whenever a published checksum exists.
                    val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                    val expectedSha = target.expectedSha256?.lowercase()
                    if (expectedSha != null && actualSha != expectedSha) {
                        runCatching { partFile.delete() }
                        throw IllegalStateException("Checksum verification failed. The downloaded APK was discarded for safety.")
                    }

                    // 2) Verify ZIP header and Android package identity match Saturn!
                    if (!hasApkZipMagic(partFile)) {
                        runCatching { partFile.delete() }
                        throw IllegalStateException("Downloaded file is not a valid APK package.")
                    }

                    val archiveInfo = readPackageArchiveInfo(partFile)
                        ?: run {
                            runCatching { partFile.delete() }
                            throw IllegalStateException("Couldn't verify APK package info. Try downloading again.")
                        }
                    if (archiveInfo.packageName != appContext.packageName) {
                        runCatching { partFile.delete() }
                        throw IllegalStateException("APK package name mismatch (${archiveInfo.packageName}). Update blocked.")
                    }

                    if (finalFile.exists()) finalFile.delete()
                    if (!partFile.renameTo(finalFile)) {
                        throw IllegalStateException("Couldn't save downloaded update file.")
                    }

                    // Clean older APKs from cache dir.
                    updatesDir.listFiles()?.forEach { f ->
                        if (f.name != finalFile.name) runCatching { f.delete() }
                    }

                    prefs.edit()
                        .putString(KEY_READY_APK_PATH, finalFile.absolutePath)
                        .putString(KEY_READY_APK_TAG, target.tagName)
                        .putString(KEY_READY_APK_SHA, actualSha)
                        .putBoolean(KEY_READY_CHECKSUM_AVAIL, expectedSha != null)
                        .putString(KEY_READY_NOTES, target.notes)
                        .putString(KEY_READY_PUBLISHED, target.publishedAt)
                        .putString(KEY_READY_URL, target.htmlUrl)
                        .apply()

                    _state.update {
                        it.copy(
                            kind = UpdateStateKind.READY_TO_INSTALL,
                            readyApkPath = finalFile.absolutePath,
                            verifiedSha256 = actualSha,
                            checksumWasAvailable = expectedSha != null,
                            errorMessage = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                runCatching { if (partFile.exists()) partFile.delete() }
                _state.update {
                    it.copy(
                        kind = UpdateStateKind.UPDATE_AVAILABLE,
                        downloadedBytes = 0L,
                        errorMessage = null,
                    )
                }
                throw e
            } catch (e: Throwable) {
                runCatching { if (partFile.exists()) partFile.delete() }
                _state.update {
                    it.copy(
                        kind = UpdateStateKind.ERROR,
                        downloadedBytes = 0L,
                        errorMessage = e.message ?: "Download interrupted. Please try again.",
                    )
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    fun deleteDownloadedUpdate() {
        clearSavedApkPrefs(deleteFile = true)
        val hasRel = _state.value.release?.let {
            val rv = SemVer.parse(it.versionName)
            val cv = SemVer.parse(BuildConfig.VERSION_NAME)
            rv != null && cv != null && rv > cv
        } == true
        _state.update {
            it.copy(
                kind = if (hasRel) UpdateStateKind.UPDATE_AVAILABLE else UpdateStateKind.IDLE,
                readyApkPath = null,
                verifiedSha256 = null,
                downloadedBytes = 0L,
                checksumWasAvailable = false,
                errorMessage = null,
            )
        }
    }

    /** Dismisses the startup update dialog for the current available version until a newer release ships. */
    fun dismissUpdateForCurrentVersion() {
        val tag = _state.value.release?.tagName
        if (!tag.isNullOrBlank()) {
            prefs.edit()
                .putString(KEY_DISMISSED_TAG, tag)
                .remove(KEY_SNOOZED_TAG)
                .remove(KEY_SNOOZED_UNTIL_MS)
                .apply()
        }
        _state.update { it.copy(showStartupPrompt = false) }
    }

    /** Snoozes the startup update dialog for 24 hours without permanently dismissing this version. */
    fun remindMeLater() {
        val tag = _state.value.release?.tagName
        if (!tag.isNullOrBlank()) {
            prefs.edit()
                .putString(KEY_SNOOZED_TAG, tag)
                .putLong(KEY_SNOOZED_UNTIL_MS, System.currentTimeMillis() + REMIND_SNOOZE_MS)
                .apply()
        }
        _state.update { it.copy(showStartupPrompt = false) }
    }

    /** Closes the startup dialog only for the current in-memory error/state without persisting dismissal. */
    fun hideStartupPromptTemporarily() {
        _state.update { it.copy(showStartupPrompt = false) }
    }

    /**
     * Launches Android's official package installer for user-approved installation.
     * Never installs silently!
     * Returns an error message if installation couldn't be started, or null on success.
     */
    fun launchInstaller(context: Context): String? {
        val path = _state.value.readyApkPath ?: return "No downloaded update file found."
        val apkFile = File(path)
        if (!apkFile.exists()) {
            deleteDownloadedUpdate()
            return "Downloaded update file is missing. Please download it again."
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            return runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                "Allow 'Install unknown apps' for Saturn, then tap Install Update again."
            }.getOrElse {
                "Please enable 'Install unknown apps' for Saturn in Android Settings."
            }
        }

        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            null
        }.getOrElse { e ->
            e.message ?: "Couldn't open the Android package installer."
        }
    }

    private fun resolveExpectedSha256(
        apkAsset: GitHubAssetDto,
        allAssets: List<GitHubAssetDto>,
        releaseNotes: String,
    ): String? {
        // 1) GitHub Releases API digest field (`sha256:<hex>`).
        parseDigestField(apkAsset.digest)?.let { return it }

        // 2) Companion checksum file (`<apk>.sha256` or `SHA256SUMS.txt`).
        val checksumAsset = allAssets.firstOrNull { a ->
            val n = a.name.lowercase(Locale.ROOT)
            n == "${apkAsset.name.lowercase(Locale.ROOT)}.sha256" ||
                n == "sha256sums.txt" ||
                n == "sha256sums" ||
                n == "checksums.txt"
        }
        if (checksumAsset != null && checksumAsset.downloadUrl.isNotBlank()) {
            val fetched = runCatching {
                val req = Request.Builder()
                    .url(checksumAsset.downloadUrl)
                    .header("User-Agent", "Saturn-Android/${BuildConfig.VERSION_NAME}")
                    .build()
                Http.transportClient.newCall(req).execute().use { r ->
                    if (r.isSuccessful) r.body?.string() else null
                }
            }.getOrNull()
            if (!fetched.isNullOrBlank()) {
                extractSha256ForAsset(fetched, apkAsset.name)?.let { return it }
            }
        }

        // 3) SHA-256 listed directly in release notes.
        return extractSha256FromNotes(releaseNotes)
    }

    private fun hasApkZipMagic(file: File): Boolean = runCatching {
        if (file.length() < 100_000L) return false
        file.inputStream().use { input ->
            val header = ByteArray(4)
            input.read(header) == 4 &&
                header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
        }
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun readPackageArchiveInfo(file: File) = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.packageManager.getPackageArchiveInfo(
                file.absolutePath,
                PackageManager.PackageInfoFlags.of(0L),
            )
        } else {
            appContext.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        }
    }.getOrNull()

    private fun saveLastChecked(timeMs: Long) {
        prefs.edit().putLong(KEY_LAST_CHECKED, timeMs).apply()
    }

    private fun clearSavedApkPrefs(deleteFile: Boolean) {
        val path = prefs.getString(KEY_READY_APK_PATH, null)
        if (deleteFile && !path.isNullOrBlank()) {
            runCatching { File(path).delete() }
        }
        prefs.edit()
            .remove(KEY_READY_APK_PATH)
            .remove(KEY_READY_APK_TAG)
            .remove(KEY_READY_APK_SHA)
            .remove(KEY_READY_CHECKSUM_AVAIL)
            .remove(KEY_READY_NOTES)
            .remove(KEY_READY_PUBLISHED)
            .remove(KEY_READY_URL)
            .apply()
    }

    companion object {
        const val REPO_URL = "https://github.com/mayurdocs/Saturn"
        const val RELEASES_PAGE_URL = "$REPO_URL/releases"
        internal const val LATEST_RELEASE_API = "https://api.github.com/repos/mayurdocs/Saturn/releases/latest"

        /** True only when explicitly compiled with `-PsaturnStagingUpdateUrl=...`. Always false in production. */
        val isStagingEndpoint: Boolean
            get() = BuildConfig.STAGING_UPDATE_URL.isNotBlank()

        internal fun activeReleaseApiUrl(): String =
            resolveReleaseApiUrl(BuildConfig.STAGING_UPDATE_URL)

        internal fun resolveReleaseApiUrl(stagingOverride: String?): String =
            stagingOverride?.trim()?.takeIf { it.isNotEmpty() } ?: LATEST_RELEASE_API
        private const val AUTO_CHECK_COOLDOWN_MS = 60L * 1000L // 1 min guard + ETag 304
        private const val PREFS_NAME = "saturn_updates"
        private const val UPDATES_FOLDER = "updates"
        private const val KEY_LAST_CHECKED = "last_checked_at_ms"
        private const val KEY_LAST_ETAG = "last_release_etag"
        private const val KEY_READY_APK_PATH = "ready_apk_path"
        private const val KEY_READY_APK_TAG = "ready_apk_tag"
        private const val KEY_READY_APK_SHA = "ready_apk_sha"
        private const val KEY_READY_CHECKSUM_AVAIL = "ready_checksum_avail"
        private const val KEY_READY_NOTES = "ready_notes"
        private const val KEY_READY_PUBLISHED = "ready_published"
        private const val KEY_READY_URL = "ready_url"
        private const val KEY_DISMISSED_TAG = "dismissed_version_tag"
        private const val KEY_SNOOZED_TAG = "snoozed_version_tag"
        private const val KEY_SNOOZED_UNTIL_MS = "snoozed_until_ms"
        internal const val REMIND_SNOOZE_MS = 24L * 60 * 60 * 1000L // 24 hours

        /**
         * Pure decision helper for whether to show the automatic startup update dialog.
         * Never prompts when up-to-date, dismissed for this exact version, or snoozed.
         * Automatically re-enables prompting if a genuinely newer version tag is released.
         */
        internal fun computeShouldAutoPrompt(
            kind: UpdateStateKind,
            releaseTag: String?,
            dismissedTag: String?,
            snoozedTag: String?,
            snoozedUntilMs: Long,
            nowMs: Long,
        ): Boolean {
            if (kind != UpdateStateKind.UPDATE_AVAILABLE && kind != UpdateStateKind.READY_TO_INSTALL) {
                return false
            }
            val relVer = SemVer.parse(releaseTag) ?: return false
            if (!dismissedTag.isNullOrBlank()) {
                val disVer = SemVer.parse(dismissedTag)
                if (disVer != null && relVer <= disVer) return false
                if (disVer == null && dismissedTag.equals(releaseTag, ignoreCase = true)) return false
            }
            if (!snoozedTag.isNullOrBlank() && snoozedUntilMs > nowMs) {
                val snVer = SemVer.parse(snoozedTag)
                if (snVer != null && relVer <= snVer) return false
                if (snVer == null && snoozedTag.equals(releaseTag, ignoreCase = true)) return false
            }
            return true
        }

        private val shaHexRegex = Regex("""\b([a-fA-F0-9]{64})\b""")
        private val shaNotesRegex = Regex("""(?i)sha-?256\s*[:=]\s*`?([a-fA-F0-9]{64})`?""")

        internal fun parseDigestField(digest: String?): String? {
            if (digest.isNullOrBlank()) return null
            val clean = digest.removePrefix("sha256:").removePrefix("SHA256:").trim()
            return clean.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F' } }
                ?.lowercase(Locale.ROOT)
        }

        internal fun extractSha256ForAsset(text: String, assetName: String): String? {
            val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val matchingLine = lines.firstOrNull { it.contains(assetName, ignoreCase = true) }
            if (matchingLine != null) {
                shaHexRegex.find(matchingLine)?.groupValues?.get(1)?.lowercase(Locale.ROOT)?.let { return it }
            }
            if (lines.size == 1) {
                shaHexRegex.find(lines.first())?.groupValues?.get(1)?.lowercase(Locale.ROOT)?.let { return it }
            }
            return null
        }

        internal fun extractSha256FromNotes(notes: String): String? =
            shaNotesRegex.find(notes)?.groupValues?.get(1)?.lowercase(Locale.ROOT)

        internal fun selectCompatibleApk(
            assets: List<GitHubAssetDto>,
            supportedAbis: List<String> = Build.SUPPORTED_ABIS?.toList().orEmpty(),
        ): GitHubAssetDto? {
            val apks = assets.filter {
                it.name.endsWith(".apk", ignoreCase = true) && it.downloadUrl.isNotBlank()
            }
            if (apks.isEmpty()) return null
            if (apks.size == 1) return apks.first()

            // Prefer release APKs over debug APKs.
            val preferred = apks.filterNot { it.name.contains("debug", ignoreCase = true) }.ifEmpty { apks }

            // Prefer universal APK if clearly named.
            preferred.firstOrNull { it.name.contains("universal", ignoreCase = true) }?.let { return it }

            // Match device ABI priority order.
            for (abi in supportedAbis) {
                preferred.firstOrNull { it.name.contains(abi, ignoreCase = true) }?.let { return it }
            }

            // Fallback: APK without any specific ABI tag (usually universal).
            val abiTags = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            preferred.firstOrNull { a -> abiTags.none { t -> a.name.contains(t, ignoreCase = true) } }
                ?.let { return it }

            return preferred.first()
        }

        private fun sanitizeFileName(name: String): String =
            name.replace(Regex("""[^a-zA-Z0-9._-]"""), "_").ifBlank { "saturn-update.apk" }

        private fun formatPublishedDate(iso: String?): String {
            if (iso.isNullOrBlank()) return ""
            return runCatching {
                val instant = Instant.parse(iso)
                DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
                    .withZone(ZoneId.systemDefault())
                    .format(instant)
            }.getOrDefault(iso.take(10))
        }

        fun formatBytes(bytes: Long): String = when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "%.1f KB".format(Locale.US, bytes / 1024.0)
            else -> "%.1f MB".format(Locale.US, bytes / (1024.0 * 1024.0))
        }

        fun formatLastChecked(timeMs: Long): String {
            if (timeMs <= 0L) return "Never checked"
            val diffMs = (System.currentTimeMillis() - timeMs).coerceAtLeast(0L)
            val mins = diffMs / 60_000L
            return when {
                mins < 1L -> "Just now"
                mins < 60L -> "${mins}m ago"
                mins < 24L * 60L -> "${mins / 60L}h ago"
                else -> DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
                    .withZone(ZoneId.systemDefault())
                    .format(Instant.ofEpochMilli(timeMs))
            }
        }
    }
}
