package com.music.saturn.ui.settings

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.music.saturn.SaturnApplication
import com.music.saturn.settings.ArtworkLayout
import com.music.saturn.settings.AudioQuality
import com.music.saturn.settings.CacheLimitOption
import com.music.saturn.settings.CrossfadeOption
import com.music.saturn.settings.PlaybackSpeedOption
import com.music.saturn.settings.SettingsRepository
import com.music.saturn.settings.ThemeMode
import com.music.saturn.settings.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class SettingsViewModel(
    private val application: Application,
    private val settingsRepository: SettingsRepository,
    private val totalCacheBytes: () -> Long,
    private val clearCaches: suspend () -> Unit,
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    private val _cacheSizeLabel = MutableStateFlow("…")
    val cacheSizeLabel: StateFlow<String> = _cacheSizeLabel.asStateFlow()

    private val _isClearingCache = MutableStateFlow(false)
    val isClearingCache: StateFlow<Boolean> = _isClearingCache.asStateFlow()

    init {
        refreshCacheInfo()
    }

    fun setThemeMode(mode: ThemeMode) = launchSetting { settingsRepository.setThemeMode(mode) }

    fun setGlassMode(enabled: Boolean) = launchSetting { settingsRepository.setGlassMode(enabled) }

    fun setArtworkLayout(layout: ArtworkLayout) = launchSetting { settingsRepository.setArtworkLayout(layout) }

    fun setKeepScreenOn(enabled: Boolean) = launchSetting { settingsRepository.setKeepScreenOn(enabled) }

    fun setAudioQuality(quality: AudioQuality) = launchSetting { settingsRepository.setAudioQuality(quality) }

    fun setPreloadNextTrack(enabled: Boolean) = launchSetting { settingsRepository.setPreloadNextTrack(enabled) }

    fun setSpatialAudio(enabled: Boolean) = launchSetting { settingsRepository.setSpatialAudio(enabled) }

    fun setCrossfade(option: CrossfadeOption) = launchSetting { settingsRepository.setCrossfade(option) }

    fun setGaplessPlayback(enabled: Boolean) = launchSetting { settingsRepository.setGaplessPlayback(enabled) }

    fun setNormalizeVolume(enabled: Boolean) = launchSetting { settingsRepository.setNormalizeVolume(enabled) }

    fun setAutoplaySimilar(enabled: Boolean) = launchSetting { settingsRepository.setAutoplaySimilar(enabled) }

    fun setStreamOnWifiOnly(enabled: Boolean) = launchSetting { settingsRepository.setStreamOnWifiOnly(enabled) }

    fun setPlaybackSpeed(speed: PlaybackSpeedOption) = launchSetting { settingsRepository.setPlaybackSpeed(speed) }

    fun setCacheLimit(limit: CacheLimitOption) = launchSetting {
        settingsRepository.setCacheLimit(limit)
        refreshCacheInfo()
    }

    fun resetSettings() = launchSetting {
        settingsRepository.resetToDefaults()
        refreshCacheInfo()
    }

    fun clearCache() {
        if (_isClearingCache.value) return
        viewModelScope.launch {
            _isClearingCache.value = true
            withContext(Dispatchers.IO) {
                clearCaches()
            }
            _cacheSizeLabel.value = withContext(Dispatchers.IO) {
                formatCacheSize(totalCacheBytes())
            }
            _isClearingCache.value = false
        }
    }

    fun refreshCacheInfo() {
        viewModelScope.launch {
            _cacheSizeLabel.value = withContext(Dispatchers.IO) {
                formatCacheSize(totalCacheBytes())
            }
        }
    }

    private fun launchSetting(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SaturnApplication
                SettingsViewModel(
                    application = app,
                    settingsRepository = app.container.settingsRepository,
                    totalCacheBytes = app.container::totalCacheSizeBytes,
                    clearCaches = app.container::clearAllCaches,
                )
            }
        }
    }
}

internal fun formatCacheSize(bytes: Long): String = when {
    bytes <= 0L -> "0 KB"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

private fun File.directorySize(): Long =
    if (!exists()) 0L else walkBottomUp().filter { it.isFile }.sumOf { it.length() }
