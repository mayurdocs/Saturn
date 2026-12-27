package com.music.saturn.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.saturn.components.SaturnMotion
import com.music.saturn.components.StaggeredEntrance
import com.music.saturn.components.pressScale
import com.music.saturn.updates.AppUpdateManager
import com.music.saturn.updates.UpdateStateKind
import com.music.saturn.updates.UpdateUiState

/**
 * Dedicated Apple Music-inspired Updates screen backed by the official GitHub Releases API
 * (`mayurdocs/Saturn`). Checks stably, verifies SHA-256 integrity, and opens Android's official
 * package installer — never silently installs.
 */
@Composable
fun UpdatesScreen(
    state: UpdateUiState,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallUpdate: () -> String?,
    onDeleteDownload: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val groupedBg = if (isDark) Color(0xFF000000) else Color(0xFFF2F2F7)
    val cardBg = if (isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val divider = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    val subtleFill = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
    val context = LocalContext.current

    var installerNotice by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Minimal iOS top bar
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
                    tint = ink,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Software Update",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = ink,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 1) Status Hero Card
            item(key = "updates-status-hero") {
                StaggeredEntrance(index = 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(cardBg)
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val iconVec = when (state.kind) {
                            UpdateStateKind.UP_TO_DATE,
                            UpdateStateKind.NO_RELEASES_YET -> Icons.Rounded.CheckCircle
                            UpdateStateKind.UPDATE_AVAILABLE -> Icons.Rounded.SystemUpdate
                            UpdateStateKind.DOWNLOADING -> Icons.Rounded.Download
                            UpdateStateKind.VERIFYING -> Icons.Rounded.Security
                            UpdateStateKind.READY_TO_INSTALL -> Icons.Rounded.InstallMobile
                            UpdateStateKind.ERROR -> Icons.Rounded.ErrorOutline
                            UpdateStateKind.IDLE,
                            UpdateStateKind.CHECKING -> Icons.Rounded.SystemUpdate
                        }

                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(subtleFill),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (state.kind == UpdateStateKind.CHECKING || state.kind == UpdateStateKind.VERIFYING) {
                                CircularProgressIndicator(
                                    color = ink,
                                    strokeWidth = 2.6.dp,
                                    modifier = Modifier.size(28.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = iconVec,
                                    contentDescription = null,
                                    tint = ink,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        val headline = when (state.kind) {
                            UpdateStateKind.IDLE -> "Saturn ${state.currentVersionName}"
                            UpdateStateKind.CHECKING -> "Checking for Updates…"
                            UpdateStateKind.UP_TO_DATE -> "Saturn is Up to Date"
                            UpdateStateKind.NO_RELEASES_YET -> "No Published Updates Yet"
                            UpdateStateKind.UPDATE_AVAILABLE -> "Update Available · v${state.release?.versionName.orEmpty()}"
                            UpdateStateKind.DOWNLOADING -> "Downloading v${state.release?.versionName.orEmpty()}…"
                            UpdateStateKind.VERIFYING -> "Verifying Package Integrity…"
                            UpdateStateKind.READY_TO_INSTALL -> "Ready to Install v${state.release?.versionName.orEmpty()}"
                            UpdateStateKind.ERROR -> "Update Check Failed"
                        }
                        Text(
                            text = headline,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            color = ink,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(6.dp))

                        val subtitle = when (state.kind) {
                            UpdateStateKind.IDLE -> "Check GitHub Releases for newer stable builds of Saturn."
                            UpdateStateKind.CHECKING -> "Connecting to GitHub Releases API…"
                            UpdateStateKind.UP_TO_DATE -> "You're running the latest stable release."
                            UpdateStateKind.NO_RELEASES_YET -> "No newer stable release APK has been published on GitHub yet."
                            UpdateStateKind.UPDATE_AVAILABLE -> {
                                val size = state.release?.apkSizeBytes?.takeIf { it > 0L }
                                    ?.let { AppUpdateManager.formatBytes(it) }
                                listOfNotNull(
                                    state.release?.publishedAt?.takeIf { it.isNotBlank() },
                                    size,
                                ).joinToString(" · ").ifBlank { "A newer stable version is ready to download." }
                            }
                            UpdateStateKind.DOWNLOADING -> {
                                val dl = AppUpdateManager.formatBytes(state.downloadedBytes)
                                val tot = if (state.totalBytes > 0L) AppUpdateManager.formatBytes(state.totalBytes) else "…"
                                "$dl of $tot"
                            }
                            UpdateStateKind.VERIFYING -> "Checking SHA-256 digest and package signature compatibility…"
                            UpdateStateKind.READY_TO_INSTALL -> {
                                if (state.checksumWasAvailable) {
                                    "SHA-256 verified. Tap Install Update to review and install."
                                } else {
                                    "Downloaded and package-checked (no published checksum found). Tap Install Update to continue."
                                }
                            }
                            UpdateStateKind.ERROR -> state.errorMessage ?: "Something went wrong. Please try again."
                        }
                        Text(
                            text = subtitle,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )

                        if (state.kind == UpdateStateKind.DOWNLOADING) {
                            Spacer(Modifier.height(16.dp))
                            val animProgress by animateFloatAsState(
                                targetValue = state.downloadProgress,
                                animationSpec = SaturnMotion.GentleFloat,
                                label = "updateProgress",
                            )
                            if (state.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { animProgress },
                                    color = ink,
                                    trackColor = subtleFill,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${(animProgress * 100).toInt()}%",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                                    color = muted,
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = ink,
                                    trackColor = subtleFill,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                )
                            }
                        }

                        if (!installerNotice.isNullOrBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = installerNotice.orEmpty(),
                                fontSize = 12.5.sp,
                                color = ink,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(subtleFill)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        // Primary Action Button
                        when (state.kind) {
                            UpdateStateKind.UPDATE_AVAILABLE -> {
                                PrimaryUpdateButton(
                                    text = "Download Update",
                                    icon = Icons.Rounded.Download,
                                    ink = ink,
                                    bg = groupedBg,
                                    onClick = {
                                        installerNotice = null
                                        onDownloadUpdate()
                                    },
                                )
                            }
                            UpdateStateKind.DOWNLOADING -> {
                                SecondaryUpdateButton(
                                    text = "Cancel Download",
                                    icon = Icons.Rounded.Close,
                                    fill = subtleFill,
                                    ink = ink,
                                    onClick = onCancelDownload,
                                )
                            }
                            UpdateStateKind.READY_TO_INSTALL -> {
                                PrimaryUpdateButton(
                                    text = "Install Update",
                                    icon = Icons.Rounded.InstallMobile,
                                    ink = ink,
                                    bg = groupedBg,
                                    onClick = {
                                        installerNotice = onInstallUpdate()
                                    },
                                )
                                Spacer(Modifier.height(10.dp))
                                SecondaryUpdateButton(
                                    text = "Delete Downloaded APK",
                                    icon = Icons.Rounded.DeleteOutline,
                                    fill = subtleFill,
                                    ink = muted,
                                    onClick = {
                                        installerNotice = null
                                        onDeleteDownload()
                                    },
                                )
                            }
                            UpdateStateKind.CHECKING,
                            UpdateStateKind.VERIFYING -> Unit
                            else -> {
                                PrimaryUpdateButton(
                                    text = "Check for Updates",
                                    icon = Icons.Rounded.Refresh,
                                    ink = ink,
                                    bg = groupedBg,
                                    onClick = {
                                        installerNotice = null
                                        onCheckForUpdates()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 2) Version Details Card
            item(key = "updates-version-details") {
                StaggeredEntrance(index = 1) {
                    UpdateSectionHeader("VERSION DETAILS")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg),
                    ) {
                        UpdateInfoRow(
                            label = "Installed Version",
                            value = "v${state.currentVersionName} (${state.currentVersionCode})",
                            ink = ink,
                            muted = muted,
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = divider)
                        UpdateInfoRow(
                            label = "Latest Release",
                            value = state.release?.let { "v${it.versionName}" }
                                ?: when (state.kind) {
                                    UpdateStateKind.NO_RELEASES_YET -> "None yet"
                                    UpdateStateKind.CHECKING -> "Checking…"
                                    else -> "—"
                                },
                            ink = ink,
                            muted = muted,
                        )
                        state.release?.publishedAt?.takeIf { it.isNotBlank() }?.let { pub ->
                            HorizontalDivider(modifier = Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = divider)
                            UpdateInfoRow("Published", pub, ink, muted)
                        }
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = divider)
                        UpdateInfoRow(
                            label = "Last Checked",
                            value = AppUpdateManager.formatLastChecked(state.lastCheckedAtMs),
                            ink = ink,
                            muted = muted,
                        )
                        if (AppUpdateManager.isStagingEndpoint) {
                            HorizontalDivider(modifier = Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = divider)
                            UpdateInfoRow(
                                label = "Channel",
                                value = "Staging (Local Test)",
                                ink = ink,
                                muted = muted,
                            )
                        }
                    }
                }
            }

            // 3) Release Notes / Changelog (only shown when real GitHub notes exist)
            val notes = state.release?.notes?.takeIf { it.isNotBlank() }
            if (notes != null) {
                item(key = "updates-release-notes") {
                    StaggeredEntrance(index = 2) {
                        UpdateSectionHeader("RELEASE NOTES")
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                        ) {
                            Text(
                                text = state.release.releaseName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ink,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = notes,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                color = muted,
                            )
                        }
                    }
                }
            }

            // 4) Source & Safety Note
            item(key = "updates-source") {
                StaggeredEntrance(index = 3) {
                    UpdateSectionHeader("SOURCE")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg),
                    ) {
                        val openInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = openInteraction,
                                    indication = ripple(),
                                    role = Role.Button,
                                ) {
                                    val url = state.release?.htmlUrl?.takeIf { it.isNotBlank() }
                                        ?: AppUpdateManager.RELEASES_PAGE_URL
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "View Releases on GitHub",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = ink,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open GitHub Releases",
                                tint = muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Updates are fetched directly from github.com/mayurdocs/Saturn, checked against published SHA-256 checksums, and always require your confirmation before installing.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = muted.copy(alpha = 0.8f),
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateSectionHeader(title: String) {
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
private fun UpdateInfoRow(label: String, value: String, ink: Color, muted: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.5.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 14.5.sp,
            color = muted,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = value,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = ink,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PrimaryUpdateButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    ink: Color,
    bg: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .pressScale(interaction, 0.97f)
            .clip(RoundedCornerShape(13.dp))
            .background(ink)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = bg, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(text = text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = bg)
    }
}

@Composable
private fun SecondaryUpdateButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    fill: Color,
    ink: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .pressScale(interaction, 0.97f)
            .clip(RoundedCornerShape(12.dp))
            .background(fill)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(7.dp))
        Text(text = text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ink)
    }
}
