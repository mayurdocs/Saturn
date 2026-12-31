package com.music.saturn.settings

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    DYNAMIC("Dynamic"),
}

enum class ArtworkLayout(val label: String, val summary: String) {
    FULL_SCREEN("Full Screen", "Immersive edge-to-edge blended artwork"),
    SQUARE("Square", "Classic 1:1 album cover with rounded corners"),
}

/**
 * Streaming quality preference. YouTube Music only serves lossy Opus/AAC streams, so there is
 * deliberately no "lossless" option and none of these labels claim lossless audio.
 */
enum class AudioQuality(val label: String, val summary: String) {
    AUTO("Auto", "Adapts to Wi-Fi, mobile data and Data Saver"),
    DATA_SAVER("Data Saver", "Lowest bitrate, prefers Opus"),
    NORMAL("Normal", "Balanced bitrate, prefers Opus"),
    HIGH("High", "Highest bitrate genuinely available, prefers Opus"),
}

enum class PlaybackSpeedOption(val label: String, val multiplier: Float) {
    SLOW("0.75×", 0.75f),
    NORMAL("1×", 1.0f),
    FAST("1.25×", 1.25f),
    FASTER("1.5×", 1.5f),
}

enum class CrossfadeOption(val label: String, val seconds: Int) {
    OFF("Off", 0),
    S2("2s", 2),
    S4("4s", 4),
    S6("6s", 6),
    S8("8s", 8),
    S10("10s", 10),
}

enum class CacheLimitOption(val label: String, val maxBytes: Long) {
    MB_250("250 MB", 250L * 1024 * 1024),
    MB_500("500 MB", 500L * 1024 * 1024),
    GB_1("1 GB", 1024L * 1024 * 1024),
    GB_2("2 GB", 2L * 1024 * 1024 * 1024),
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val glassMode: Boolean = true,
    val artworkLayout: ArtworkLayout = ArtworkLayout.FULL_SCREEN,
    val keepScreenOn: Boolean = false,
    val audioQuality: AudioQuality = AudioQuality.AUTO,
    val preloadNextTrack: Boolean = true,
    val spatialAudio: Boolean = false,
    val crossfade: CrossfadeOption = CrossfadeOption.OFF,
    val gaplessPlayback: Boolean = true,
    val normalizeVolume: Boolean = false,
    val autoplaySimilar: Boolean = true,
    val streamOnWifiOnly: Boolean = false,
    val preferVideoMode: Boolean = true,
    val playbackSpeed: PlaybackSpeedOption = PlaybackSpeedOption.NORMAL,
    val cacheLimit: CacheLimitOption = CacheLimitOption.GB_1,
)

interface SettingsRepository {
    val settings: kotlinx.coroutines.flow.Flow<UserSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setGlassMode(enabled: Boolean)
    suspend fun setArtworkLayout(layout: ArtworkLayout)
    suspend fun setKeepScreenOn(enabled: Boolean)
    suspend fun setAudioQuality(quality: AudioQuality)
    suspend fun setPreloadNextTrack(enabled: Boolean)
    suspend fun setSpatialAudio(enabled: Boolean)
    suspend fun setCrossfade(option: CrossfadeOption)
    suspend fun setGaplessPlayback(enabled: Boolean)
    suspend fun setNormalizeVolume(enabled: Boolean)
    suspend fun setAutoplaySimilar(enabled: Boolean)
    suspend fun setStreamOnWifiOnly(enabled: Boolean)
    suspend fun setPreferVideoMode(enabled: Boolean)
    suspend fun setPlaybackSpeed(speed: PlaybackSpeedOption)
    suspend fun setCacheLimit(limit: CacheLimitOption)
    suspend fun resetToDefaults()
}
