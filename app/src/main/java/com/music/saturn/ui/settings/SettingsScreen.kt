package com.music.saturn.ui.settings


import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.saturn.BuildConfig
import com.music.saturn.backend.ConnectedAccount
import com.music.saturn.components.SaturnBitChordIcons
import com.music.saturn.components.SaturnCapsule
import com.music.saturn.components.SaturnMotion
import com.music.saturn.components.SaturnSegmentedRow
import com.music.saturn.components.SaturnSwitch
import com.music.saturn.components.StaggeredEntrance
import com.music.saturn.components.pressScale
import com.music.saturn.settings.ArtworkLayout
import com.music.saturn.settings.AudioQuality
import com.music.saturn.settings.CacheLimitOption
import com.music.saturn.settings.CrossfadeOption
import com.music.saturn.settings.PlaybackSpeedOption
import com.music.saturn.settings.ThemeMode
import com.music.saturn.settings.UserSettings

/** Apple Music / iOS-style inset grouped Settings screen with clean monochrome Saturn branding. */
@Composable
fun SettingsScreen(
    settings: UserSettings,
    cacheSizeLabel: String,
    isClearingCache: Boolean,
    connectedAccount: ConnectedAccount = ConnectedAccount(),
    onOpenSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onSyncAccount: () -> Unit = {},
    isSyncingAccount: Boolean = false,
    syncStatusMessage: String? = null,
    onRetuneTaste: () -> Unit = {},
    onOpenReplay: () -> Unit = {},
    onOpenUpdates: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onBack: () -> Unit = {},
    showBackButton: Boolean = false,
    updateAvailable: Boolean = false,
    onThemeChange: (ThemeMode) -> Unit,
    onGlassModeChange: (Boolean) -> Unit = {},
    onArtworkLayoutChange: (ArtworkLayout) -> Unit = {},
    onKeepScreenOnChange: (Boolean) -> Unit = {},
    onAudioQualityChange: (AudioQuality) -> Unit,
    onPreloadNextChange: (Boolean) -> Unit = {},
    onSpatialAudioChange: (Boolean) -> Unit = {},
    onCrossfadeChange: (CrossfadeOption) -> Unit = {},
    onGaplessChange: (Boolean) -> Unit,
    onNormalizeChange: (Boolean) -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onPlaybackSpeedChange: (PlaybackSpeedOption) -> Unit = {},
    onCacheLimitChange: (CacheLimitOption) -> Unit = {},
    onResetSettings: () -> Unit = {},
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isDynamic = com.music.saturn.ui.theme.LocalDynamicThemeActive.current
    val groupedBg = when {
        isDynamic -> Color.Transparent
        isDark -> MaterialTheme.colorScheme.background
        else -> Color(0xFFF2F2F7)
    }
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFFFFFFF)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    var showResetConfirm by remember { mutableStateOf(false) }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = cardBg,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Reset Settings?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text("This resets theme, audio quality, playback, and cache preferences to defaults. Your account, likes, and playlists won't be affected.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetSettings()
                    },
                ) {
                    Text("Reset", color = Color(0xFFFF453A), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onBackground)
                }
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(groupedBg)
            .statusBarsPadding(),
    ) {
        if (showBackButton) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val backInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .pressScale(backInteraction, 0.88f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = backInteraction,
                            indication = ripple(bounded = true),
                            role = Role.Button,
                            onClick = onBack,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        } else {
            Spacer(Modifier.height(14.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 164.dp),
        ) {
            item(key = "set-title") {
                Text(
                    text = "Settings",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.7).sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(start = 4.dp, bottom = 18.dp),
                )
            }

            item(key = "set-account") {
                StaggeredEntrance(index = 0) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsSectionHeader("ACCOUNT")
                        InsetCard(color = cardBg) {
                        val accountInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressScale(accountInteraction, 0.985f)
                                .clickable(
                                    enabled = !connectedAccount.isSignedIn,
                                    interactionSource = accountInteraction,
                                    indication = ripple(),
                                    role = Role.Button,
                                    onClick = onOpenSignIn,
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsIconBadge(icon = Icons.Rounded.AccountCircle, isDark = isDark)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (connectedAccount.isSignedIn) "Account" else "Sign in with YouTube Music",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = if (connectedAccount.isSignedIn) {
                                        syncStatusMessage
                                            ?: connectedAccount.handle.ifBlank {
                                                connectedAccount.displayName.ifBlank { "Connected" }
                                            }
                                    } else {
                                        "Not signed in · Guest mode"
                                    },
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (connectedAccount.isSignedIn) {
                                SaturnCapsule(
                                    text = "Sign Out",
                                    onClick = onSignOut,
                                    height = 32.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = SaturnBitChordIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        if (connectedAccount.isSignedIn) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 58.dp),
                                thickness = 0.5.dp,
                                color = dividerColor,
                            )
                            val syncInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressScale(syncInteraction, 0.985f)
                                    .clickable(
                                        enabled = !isSyncingAccount,
                                        interactionSource = syncInteraction,
                                        indication = ripple(),
                                        role = Role.Button,
                                        onClick = onSyncAccount,
                                    )
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SettingsIconBadge(icon = Icons.Rounded.Refresh, isDark = isDark)
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isSyncingAccount) "Syncing Library…" else "Sync Account Library",
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = "Refresh liked songs, playlists & listening history",
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            item(key = "set-personalization") {
                StaggeredEntrance(index = 1) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsSectionHeader("PERSONALIZATION")
                        InsetCard(color = cardBg) {
                        val tuneInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressScale(tuneInteraction, 0.985f)
                                .clickable(
                                    interactionSource = tuneInteraction,
                                    indication = ripple(),
                                    role = Role.Button,
                                    onClick = onRetuneTaste,
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsIconBadge(icon = Icons.Rounded.Tune, isDark = isDark)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Personalize Taste",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "Update moods, genres & favorite artists",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = SaturnBitChordIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 58.dp),
                            thickness = 0.5.dp,
                            color = dividerColor,
                        )
                        val replayInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressScale(replayInteraction, 0.985f)
                                .clickable(
                                    interactionSource = replayInteraction,
                                    indication = ripple(),
                                    role = Role.Button,
                                    onClick = onOpenReplay,
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsIconBadge(icon = SaturnBitChordIcons.Waveform, isDark = isDark)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Your Replay",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "Top artists, listening rhythm & completion insights",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = SaturnBitChordIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            item(key = "set-appearance") {
                StaggeredEntrance(index = 0) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsSectionHeader("APPEARANCE")
                        InsetCard(color = cardBg) {
                        Box(modifier = Modifier.padding(12.dp)) {
                            SaturnSegmentedRow(
                                options = ThemeMode.entries,
                                selected = settings.themeMode,
                                onSelect = onThemeChange,
                                label = { it.label },
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 58.dp),
                            thickness = 0.5.dp,
                            color = dividerColor,
                        )
                        AppleSwitchRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Liquid Glass",
                            subtitle = "Real GPU blur & glass refraction on floating controls",
                            checked = settings.glassMode,
                            isDark = isDark,
                            onCheckedChange = onGlassModeChange,
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 58.dp),
                            thickness = 0.5.dp,
                            color = dividerColor,
                        )
                        AppleSwitchRow(
                            icon = Icons.Rounded.LightMode,
                            title = "Keep Screen On",
                            subtitle = "Prevent sleep while Full Player or Lyrics is open",
                            checked = settings.keepScreenOn,
                            isDark = isDark,
                            onCheckedChange = onKeepScreenOnChange,
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.5.dp,
                            color = dividerColor,
                        )
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Text(
                                text = "Player Artwork",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = settings.artworkLayout.summary,
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            SaturnSegmentedRow(
                                options = ArtworkLayout.entries,
                                selected = settings.artworkLayout,
                                onSelect = onArtworkLayoutChange,
                                label = { it.label },
                            )
                        }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            item(key = "set-quality") {
                StaggeredEntrance(index = 1) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsSectionHeader("AUDIO QUALITY")
                        InsetCard(color = cardBg) {
                        AudioQuality.entries.forEachIndexed { idx, quality ->
                            AppleCheckRow(
                                title = quality.label,
                                subtitle = quality.summary,
                                selected = quality == settings.audioQuality,
                                onClick = { onAudioQualityChange(quality) },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 16.dp),
                                thickness = 0.5.dp,
                                color = dividerColor,
                            )
                        }
                        AppleSwitchRow(
                            icon = Icons.Rounded.Bolt,
                            title = "Preload Next Track",
                            subtitle = "Prepare upcoming songs for instant switching",
                            checked = settings.preloadNextTrack,
                            isDark = isDark,
                            onCheckedChange = onPreloadNextChange,
                        )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            item(key = "set-playback") {
                StaggeredEntrance(index = 2) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsSectionHeader("PLAYBACK")
                        InsetCard(color = cardBg) {
                        AppleSwitchRow(
                            icon = Icons.Rounded.SurroundSound,
                            title = "Spatial Audio",
                            subtitle = "A wider, more immersive listening experience.",
                            checked = settings.spatialAudio,
                            isDark = isDark,
                            onCheckedChange = onSpatialAudioChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = dividerColor)
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Text(
                                text = "Crossfade",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (settings.crossfade == CrossfadeOption.OFF) {
                                    "Off · Tracks play back-to-back"
                                } else {
                                    "Smoothly fades between tracks over ${settings.crossfade.seconds} seconds"
                                },
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            SaturnSegmentedRow(
                                options = CrossfadeOption.entries,
                                selected = settings.crossfade,
                                onSelect = onCrossfadeChange,
                                label = { it.label },
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = dividerColor)
                        AppleSwitchRow(
                            icon = Icons.Rounded.Equalizer,
                            title = "Gapless Playback",
                            subtitle = "Seamless transitions between album tracks",
                            checked = settings.gaplessPlayback,
                            isDark = isDark,
                            onCheckedChange = onGaplessChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = dividerColor)
                        AppleSwitchRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Sound Check",
                            subtitle = "Normalize volume across releases",
                            checked = settings.normalizeVolume,
                            isDark = isDark,
                            onCheckedChange = onNormalizeChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = dividerColor)
                        AppleSwitchRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Autoplay",
                            subtitle = "Keep playing similar music after queue ends",
                            checked = settings.autoplaySimilar,
                            isDark = isDark,
                            onCheckedChange = onAutoplayChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = dividerColor)
                        AppleSwitchRow(
                            icon = Icons.Rounded.Wifi,
                            title = "Wi-Fi Only",
                            subtitle = "Stream audio only when connected to Wi-Fi",
                            checked = settings.streamOnWifiOnly,
                            isDark = isDark,
                            onCheckedChange = onWifiOnlyChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = dividerColor)
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SettingsIconBadge(icon = Icons.Rounded.Speed, isDark = isDark)
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Playback Speed",
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = "Applies instantly during playback",
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            SaturnSegmentedRow(
                                options = PlaybackSpeedOption.entries,
                                selected = settings.playbackSpeed,
                                onSelect = onPlaybackSpeedChange,
                                label = { it.label },
                            )
                        }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            item(key = "set-storage") {
                StaggeredEntrance(index = 3) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsSectionHeader("STORAGE")
                        InsetCard(color = cardBg) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(SaturnMotion.ExpressiveIntSize)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsIconBadge(icon = Icons.Rounded.Storage, isDark = isDark)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Audio Cache",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = if (isClearingCache) "Clearing…" else "$cacheSizeLabel cached",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            AnimatedContent(
                                targetState = isClearingCache,
                                transitionSpec = {
                                    (scaleIn(SaturnMotion.ExpressiveFloat, 0.75f) + fadeIn()) togetherWith
                                        (scaleOut(SaturnMotion.SnappyFloat, 0.75f) + fadeOut())
                                },
                                label = "clearCache",
                            ) { clearing ->
                                if (clearing) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onBackground,
                                        trackColor = dividerColor,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(22.dp),
                                    )
                                } else {
                                    SaturnCapsule(
                                        text = "Clear",
                                        leadingIcon = Icons.Rounded.DeleteOutline,
                                        onClick = onClearCache,
                                        height = 34.dp,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = dividerColor)
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Text(
                                text = "Cache Limit",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Maximum disk space for cached audio",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            SaturnSegmentedRow(
                                options = CacheLimitOption.entries,
                                selected = settings.cacheLimit,
                                onSelect = onCacheLimitChange,
                                label = { it.label },
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = dividerColor)
                        val resetInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressScale(resetInteraction, 0.985f)
                                .clickable(
                                    interactionSource = resetInteraction,
                                    indication = ripple(),
                                    role = Role.Button,
                                    onClick = { showResetConfirm = true },
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsIconBadge(icon = Icons.Rounded.RestartAlt, isDark = isDark)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Reset Settings",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFFF453A),
                                )
                                Text(
                                    text = "Restore defaults without touching library or account",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            item(key = "set-about") {
                StaggeredEntrance(index = 4) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsSectionHeader("ABOUT")
                        InsetCard(color = cardBg) {
                        val updatesInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressScale(updatesInteraction, 0.985f)
                                .clickable(
                                    interactionSource = updatesInteraction,
                                    indication = ripple(),
                                    role = Role.Button,
                                    onClick = onOpenUpdates,
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsIconBadge(icon = Icons.Rounded.SystemUpdate, isDark = isDark)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Software Update",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = if (updateAvailable) "Update available" else "Version ${BuildConfig.VERSION_NAME}",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (updateAvailable) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFF453A)),
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Icon(
                                imageVector = SaturnBitChordIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 58.dp),
                            thickness = 0.5.dp,
                            color = dividerColor,
                        )
                        val aboutInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressScale(aboutInteraction, 0.985f)
                                .clickable(
                                    interactionSource = aboutInteraction,
                                    indication = ripple(),
                                    role = Role.Button,
                                    onClick = onOpenAbout,
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsIconBadge(icon = Icons.Rounded.Info, isDark = isDark)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "About Saturn",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "Version ${BuildConfig.VERSION_NAME}",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = SaturnBitChordIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun InsetCard(
    color: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.05f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(color)
            .border(0.6.dp, borderColor, RoundedCornerShape(16.dp)),
        content = content,
    )
}

@Composable
private fun SettingsIconBadge(
    icon: ImageVector,
    isDark: Boolean,
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun AppleCheckRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (selected) {
            Spacer(Modifier.width(12.dp))
            Icon(
                imageVector = SaturnBitChordIcons.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun AppleSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    isDark: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Switch,
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconBadge(icon = icon, isDark = isDark)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        SaturnSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
