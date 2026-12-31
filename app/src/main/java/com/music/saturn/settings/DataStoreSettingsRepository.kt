package com.music.saturn.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.saturnDataStore: DataStore<Preferences> by preferencesDataStore(name = "saturn_settings")

class DataStoreSettingsRepository(
    private val context: Context,
) : SettingsRepository {

    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val glassMode = booleanPreferencesKey("glass_mode")
        val artworkLayout = stringPreferencesKey("artwork_layout")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val audioQuality = stringPreferencesKey("audio_quality")
        val preloadNextTrack = booleanPreferencesKey("preload_next_track")
        val spatialAudio = booleanPreferencesKey("spatial_audio")
        val crossfade = stringPreferencesKey("crossfade_option")
        val gapless = booleanPreferencesKey("gapless_playback")
        val normalize = booleanPreferencesKey("normalize_volume")
        val autoplay = booleanPreferencesKey("autoplay_similar")
        val wifiOnly = booleanPreferencesKey("stream_on_wifi_only")
        val preferVideoMode = booleanPreferencesKey("prefer_video_mode")
        val playbackSpeed = stringPreferencesKey("playback_speed")
        val cacheLimit = stringPreferencesKey("cache_limit")
    }

    override val settings: Flow<UserSettings> = context.saturnDataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { prefs ->
            val defaults = UserSettings()
            UserSettings(
                themeMode = prefs[Keys.themeMode].toEnum(defaults.themeMode),
                glassMode = prefs[Keys.glassMode] ?: defaults.glassMode,
                artworkLayout = prefs[Keys.artworkLayout].toEnum(defaults.artworkLayout),
                keepScreenOn = prefs[Keys.keepScreenOn] ?: defaults.keepScreenOn,
                audioQuality = prefs[Keys.audioQuality].toEnum(defaults.audioQuality),
                preloadNextTrack = prefs[Keys.preloadNextTrack] ?: defaults.preloadNextTrack,
                spatialAudio = prefs[Keys.spatialAudio] ?: defaults.spatialAudio,
                crossfade = prefs[Keys.crossfade].toEnum(defaults.crossfade),
                gaplessPlayback = prefs[Keys.gapless] ?: defaults.gaplessPlayback,
                normalizeVolume = prefs[Keys.normalize] ?: defaults.normalizeVolume,
                autoplaySimilar = prefs[Keys.autoplay] ?: defaults.autoplaySimilar,
                streamOnWifiOnly = prefs[Keys.wifiOnly] ?: defaults.streamOnWifiOnly,
                preferVideoMode = prefs[Keys.preferVideoMode] ?: defaults.preferVideoMode,
                playbackSpeed = prefs[Keys.playbackSpeed].toEnum(defaults.playbackSpeed),
                cacheLimit = prefs[Keys.cacheLimit].toEnum(defaults.cacheLimit),
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.saturnDataStore.edit { it[Keys.themeMode] = mode.name }
    }

    override suspend fun setGlassMode(enabled: Boolean) {
        context.saturnDataStore.edit { it[Keys.glassMode] = enabled }
    }

    override suspend fun setArtworkLayout(layout: ArtworkLayout) {
        context.saturnDataStore.edit { it[Keys.artworkLayout] = layout.name }
    }

    override suspend fun setKeepScreenOn(enabled: Boolean) {
        context.saturnDataStore.edit { it[Keys.keepScreenOn] = enabled }
    }

    override suspend fun setAudioQuality(quality: AudioQuality) {
        context.saturnDataStore.edit { it[Keys.audioQuality] = quality.name }
    }

    override suspend fun setPreloadNextTrack(enabled: Boolean) {
        context.saturnDataStore.edit { it[Keys.preloadNextTrack] = enabled }
    }

    override suspend fun setSpatialAudio(enabled: Boolean) {
        context.saturnDataStore.edit { it[Keys.spatialAudio] = enabled }
    }

    override suspend fun setCrossfade(option: CrossfadeOption) {
        context.saturnDataStore.edit { it[Keys.crossfade] = option.name }
    }

    override suspend fun setGaplessPlayback(enabled: Boolean) {
        context.saturnDataStore.edit { it[Keys.gapless] = enabled }
    }

    override suspend fun setNormalizeVolume(enabled: Boolean) {
        context.saturnDataStore.edit { it[Keys.normalize] = enabled }
    }

    override suspend fun setAutoplaySimilar(enabled: Boolean) {
        context.saturnDataStore.edit { it[Keys.autoplay] = enabled }
    }

    override suspend fun setStreamOnWifiOnly(enabled: Boolean) {
        context.saturnDataStore.edit { it[Keys.wifiOnly] = enabled }
    }

    override suspend fun setPreferVideoMode(enabled: Boolean) {
        context.saturnDataStore.edit { it[Keys.preferVideoMode] = enabled }
    }

    override suspend fun setPlaybackSpeed(speed: PlaybackSpeedOption) {
        context.saturnDataStore.edit { it[Keys.playbackSpeed] = speed.name }
    }

    override suspend fun setCacheLimit(limit: CacheLimitOption) {
        context.saturnDataStore.edit { it[Keys.cacheLimit] = limit.name }
    }

    override suspend fun resetToDefaults() {
        context.saturnDataStore.edit { it.clear() }
    }
}

/** Keeps an unknown persisted value from crashing the app; falls back to the default. */
private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T {
    if (this == null) return default
    return enumValues<T>().firstOrNull { it.name == this } ?: default
}
