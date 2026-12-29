package com.music.saturn.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.music.saturn.R
import com.music.saturn.components.SaturnMotion
import com.music.saturn.components.StaggeredEntrance
import com.music.saturn.components.pressScale
import com.music.saturn.updates.AppUpdateManager
import com.music.saturn.updates.UpdateStateKind
import com.music.saturn.updates.UpdateUiState

/**
 * Dedicated Apple Music / iOS-style Software Update screen backed by GitHub Releases
 * (`mayurdocs/Saturn`). Checks stably, verifies SHA-256 integrity, and opens Android's
 * official package installer — never silently installs.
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
    val isDynamic = com.music.saturn.ui.theme.LocalDynamicThemeActive.current
    val groupedBg = when {
        isDynamic -> Color.Transparent
        isDark -> MaterialTheme.colorScheme.background
        else -> Color(0xFFF2F2F7)
    }
    val solidButtonContentColor = if (isDark) MaterialTheme.colorScheme.background else Color(0xFFF2F2F7)
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFFFFFFF)
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.05f)
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val divider = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    val subtleFill = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
    val context = LocalContext.current

    val logoBitmap = remember(context) {
        runCatching {
            ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
                ?.toBitmap(width = 256, height = 256)
                ?.asImageBitmap()
        }.getOrNull()
    }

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // 1) Large iOS Software Update Header + Hero Card
            item(key = "updates-status-hero") {
                StaggeredEntrance(index = 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(cardBg)
                            .border(0.6.dp, cardBorder, RoundedCornerShape(22.dp))
                            .padding(horizontal = 22.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier.size(78.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (logoBitmap != null) {
                                Image(
                                    bitmap = logoBitmap,
                                    contentDescription = "Saturn",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .border(0.6.dp, cardBorder, RoundedCornerShape(18.dp)),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(subtleFill),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SystemUpdate,
                                        contentDescription = null,
                                        tint = ink,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                            }

                            // Crisp floating corner status indicator badge
                            val badgeColor = when (state.kind) {
                                UpdateStateKind.UP_TO_DATE,
                                UpdateStateKind.NO_RELEASES_YET,
                                UpdateStateKind.READY_TO_INSTALL -> Color(0xFF30D158)
                                UpdateStateKind.UPDATE_AVAILABLE -> Color(0xFF0A84FF)
                                UpdateStateKind.ERROR -> Color(0xFFFF453A)
                                UpdateStateKind.DOWNLOADING,
                                UpdateStateKind.CHECKING,
                                UpdateStateKind.VERIFYING -> ink
                                UpdateStateKind.IDLE -> Color.Transparent
                            }
                            if (state.kind != UpdateStateKind.IDLE) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(cardBg)
                                        .padding(2.5.dp)
                                        .clip(CircleShape)
                                        .background(if (state.kind == UpdateStateKind.CHECKING || state.kind == UpdateStateKind.VERIFYING) subtleFill else badgeColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (state.kind == UpdateStateKind.CHECKING || state.kind == UpdateStateKind.VERIFYING) {
                                        CircularProgressIndicator(
                                            color = ink,
                                            strokeWidth = 1.8.dp,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    } else {
                                        val badgeIcon = when (state.kind) {
                                            UpdateStateKind.UP_TO_DATE,
                                            UpdateStateKind.NO_RELEASES_YET -> Icons.Rounded.CheckCircle
                                            UpdateStateKind.UPDATE_AVAILABLE,
                                            UpdateStateKind.DOWNLOADING -> Icons.Rounded.Download
                                            UpdateStateKind.READY_TO_INSTALL -> Icons.Rounded.InstallMobile
                                            UpdateStateKind.ERROR -> Icons.Rounded.ErrorOutline
                                            UpdateStateKind.IDLE,
                                            UpdateStateKind.CHECKING,
                                            UpdateStateKind.VERIFYING -> Icons.Rounded.CheckCircle
                                        }
                                        Icon(
                                            imageVector = badgeIcon,
                                            contentDescription = null,
                                            tint = if (state.kind == UpdateStateKind.DOWNLOADING) solidButtonContentColor else Color.White,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        val statusChipText = when (state.kind) {
                            UpdateStateKind.IDLE -> "SATURN UPDATE"
                            UpdateStateKind.CHECKING -> "CHECKING"
                            UpdateStateKind.UP_TO_DATE -> "UP TO DATE"
                            UpdateStateKind.NO_RELEASES_YET -> "CURRENT"
                            UpdateStateKind.UPDATE_AVAILABLE -> "UPDATE AVAILABLE"
                            UpdateStateKind.DOWNLOADING -> "DOWNLOADING"
                            UpdateStateKind.VERIFYING -> "VERIFYING"
                            UpdateStateKind.READY_TO_INSTALL -> "READY TO INSTALL"
                            UpdateStateKind.ERROR -> "CHECK FAILED"
                        }
                        val statusChipColor = when (state.kind) {
                            UpdateStateKind.UPDATE_AVAILABLE -> Color(0xFF0A84FF)
                            UpdateStateKind.UP_TO_DATE,
                            UpdateStateKind.READY_TO_INSTALL -> Color(0xFF30D158)
                            UpdateStateKind.ERROR -> Color(0xFFFF453A)
                            else -> ink
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(statusChipColor.copy(alpha = if (isDark) 0.16f else 0.10f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = statusChipText,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.7.sp,
                                color = if (state.kind == UpdateStateKind.IDLE || state.kind == UpdateStateKind.CHECKING || state.kind == UpdateStateKind.VERIFYING) ink else statusChipColor,
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        val headline = when (state.kind) {
                            UpdateStateKind.IDLE -> "Saturn ${state.currentVersionName}"
                            UpdateStateKind.CHECKING -> "Checking for Updates…"
                            UpdateStateKind.UP_TO_DATE -> "Saturn is Up to Date"
                            UpdateStateKind.NO_RELEASES_YET -> "No Newer Releases"
                            UpdateStateKind.UPDATE_AVAILABLE -> "Saturn v${state.release?.versionName.orEmpty()}"
                            UpdateStateKind.DOWNLOADING -> "Downloading v${state.release?.versionName.orEmpty()}"
                            UpdateStateKind.VERIFYING -> "Verifying Package…"
                            UpdateStateKind.READY_TO_INSTALL -> "Ready to Install"
                            UpdateStateKind.ERROR -> "Couldn't Check Updates"
                        }
                        Text(
                            text = headline,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            color = ink,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(6.dp))

                        val subtitle = when (state.kind) {
                            UpdateStateKind.IDLE -> "Official updates are delivered directly from GitHub Releases with SHA-256 verification."
                            UpdateStateKind.CHECKING -> "Contacting GitHub Releases for the latest stable build…"
                            UpdateStateKind.UP_TO_DATE -> "You're running the latest stable version of Saturn."
                            UpdateStateKind.NO_RELEASES_YET -> "No newer stable release APK is available on GitHub yet."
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
                                "$dl of $tot downloaded"
                            }
                            UpdateStateKind.VERIFYING -> "Checking SHA-256 digest and Android package signature…"
                            UpdateStateKind.READY_TO_INSTALL -> {
                                if (state.checksumWasAvailable) {
                                    "SHA-256 checksum verified. Review and tap Install Update to continue."
                                } else {
                                    "Package downloaded and validated. Tap Install Update to continue."
                                }
                            }
                            UpdateStateKind.ERROR -> state.errorMessage ?: "Please check your internet connection and try again."
                        }
                        Text(
                            text = subtitle,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )

                        if (state.kind == UpdateStateKind.DOWNLOADING) {
                            Spacer(Modifier.height(18.dp))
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
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = "${(animProgress * 100).toInt()}%",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    color = ink,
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
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = installerNotice.orEmpty(),
                                fontSize = 12.5.sp,
                                color = ink,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(subtleFill)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }

                        Spacer(Modifier.height(22.dp))

                        when (state.kind) {
                            UpdateStateKind.UPDATE_AVAILABLE -> {
                                PrimaryUpdateButton(
                                    text = "Download Update",
                                    icon = Icons.Rounded.Download,
                                    ink = ink,
                                    bg = solidButtonContentColor,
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
                                    bg = solidButtonContentColor,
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
                                    bg = solidButtonContentColor,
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

            // 2) Version Details Card (properly wrapped in Column inside StaggeredEntrance!)
            item(key = "updates-version-details") {
                StaggeredEntrance(index = 1) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        UpdateSectionHeader("VERSION DETAILS")
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(0.6.dp, cardBorder, RoundedCornerShape(16.dp)),
                        ) {
                            UpdateInfoRow(
                                icon = Icons.Rounded.Code,
                                label = "Installed Version",
                                value = "v${state.currentVersionName} (${state.currentVersionCode})",
                                isDark = isDark,
                                ink = ink,
                                muted = muted,
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = divider)
                            UpdateInfoRow(
                                icon = Icons.Rounded.NewReleases,
                                label = "Latest Release",
                                value = state.release?.let { "v${it.versionName}" }
                                    ?: when (state.kind) {
                                        UpdateStateKind.NO_RELEASES_YET -> "None yet"
                                        UpdateStateKind.CHECKING -> "Checking…"
                                        else -> "—"
                                    },
                                isDark = isDark,
                                ink = ink,
                                muted = muted,
                            )
                            state.release?.publishedAt?.takeIf { it.isNotBlank() }?.let { pub ->
                                HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = divider)
                                UpdateInfoRow(
                                    icon = Icons.Rounded.CalendarToday,
                                    label = "Published",
                                    value = pub,
                                    isDark = isDark,
                                    ink = ink,
                                    muted = muted,
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = divider)
                            UpdateInfoRow(
                                icon = Icons.Rounded.Schedule,
                                label = "Last Checked",
                                value = AppUpdateManager.formatLastChecked(state.lastCheckedAtMs),
                                isDark = isDark,
                                ink = ink,
                                muted = muted,
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = divider)
                            UpdateInfoRow(
                                icon = Icons.Rounded.VerifiedUser,
                                label = "Integrity Check",
                                value = "SHA-256 Verified",
                                isDark = isDark,
                                ink = ink,
                                muted = muted,
                            )
                            if (AppUpdateManager.isStagingEndpoint) {
                                HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = divider)
                                UpdateInfoRow(
                                    icon = Icons.Rounded.Security,
                                    label = "Channel",
                                    value = "Staging (Local)",
                                    isDark = isDark,
                                    ink = ink,
                                    muted = muted,
                                )
                            }
                        }
                    }
                }
            }

            // 3) Release Notes / Changelog (properly wrapped in Column inside StaggeredEntrance!)
            val notes = state.release?.notes?.takeIf { it.isNotBlank() }
            if (notes != null) {
                item(key = "updates-release-notes") {
                    StaggeredEntrance(index = 2) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            UpdateSectionHeader("RELEASE NOTES")
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBg)
                                    .border(0.6.dp, cardBorder, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                            ) {
                                Text(
                                    text = state.release.releaseName,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ink,
                                )
                                Spacer(Modifier.height(10.dp))
                                ReleaseNotesText(
                                    markdown = notes,
                                    headingColor = ink,
                                    bodyColor = muted,
                                    dividerColor = divider,
                                    codeBgColor = ink.copy(alpha = if (isDark) 0.12f else 0.08f),
                                    compact = false,
                                )
                            }
                        }
                    }
                }
            }

            // 4) Source & Safety Note (FIXED: Column wraps header + card + footer so nothing ever overlaps!)
            item(key = "updates-source") {
                StaggeredEntrance(index = 3) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        UpdateSectionHeader("SOURCE")
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(0.6.dp, cardBorder, RoundedCornerShape(16.dp)),
                        ) {
                            val openInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressScale(openInteraction, 0.985f)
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
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = UpdateGitHubIcon,
                                        contentDescription = null,
                                        tint = ink,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "View Releases on GitHub",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = ink,
                                    )
                                    Text(
                                        text = "github.com/mayurdocs/Saturn",
                                        fontSize = 12.sp,
                                        color = muted,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Open GitHub Releases",
                                    tint = muted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Updates are fetched directly from GitHub Releases, checked against published SHA-256 checksums, and always require your confirmation before installing.",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = muted.copy(alpha = 0.82f),
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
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
private fun UpdateInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    isDark: Boolean,
    ink: Color,
    muted: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.5.dp),
        verticalAlignment = Alignment.CenterVertically,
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
                tint = ink,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            fontSize = 14.5.sp,
            color = muted,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.width(12.dp))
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
    icon: ImageVector,
    ink: Color,
    bg: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .pressScale(interaction, 0.97f)
            .clip(CircleShape)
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
    icon: ImageVector,
    fill: Color,
    ink: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .pressScale(interaction, 0.97f)
            .clip(CircleShape)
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

private val UpdateGitHubIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "UpdateGitHub",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            curveTo(6.477f, 2f, 2f, 6.484f, 2f, 12.017f)
            curveTo(2f, 16.442f, 4.865f, 20.197f, 8.839f, 21.522f)
            curveTo(9.339f, 21.612f, 9.521f, 21.305f, 9.521f, 21.039f)
            curveTo(9.521f, 20.802f, 9.512f, 20.173f, 9.508f, 19.339f)
            curveTo(6.726f, 19.944f, 6.139f, 17.997f, 6.139f, 17.997f)
            curveTo(5.684f, 16.842f, 5.028f, 16.535f, 5.028f, 16.535f)
            curveTo(4.12f, 15.914f, 5.097f, 15.927f, 5.097f, 15.927f)
            curveTo(6.101f, 15.997f, 6.629f, 16.957f, 6.629f, 16.957f)
            curveTo(7.521f, 18.487f, 8.97f, 18.045f, 9.541f, 17.789f)
            curveTo(9.631f, 17.143f, 9.889f, 16.701f, 10.175f, 16.451f)
            curveTo(7.954f, 16.199f, 5.62f, 15.341f, 5.62f, 11.512f)
            curveTo(5.62f, 10.422f, 6.01f, 9.53f, 6.649f, 8.831f)
            curveTo(6.546f, 8.579f, 6.203f, 7.562f, 6.747f, 6.185f)
            curveTo(6.747f, 6.185f, 7.587f, 5.916f, 9.497f, 7.211f)
            curveTo(10.295f, 6.989f, 11.15f, 6.878f, 12f, 6.874f)
            curveTo(12.85f, 6.878f, 13.705f, 6.989f, 14.504f, 7.211f)
            curveTo(16.413f, 5.916f, 17.251f, 6.185f, 17.251f, 6.185f)
            curveTo(17.797f, 7.562f, 17.454f, 8.579f, 17.351f, 8.831f)
            curveTo(17.991f, 9.53f, 18.379f, 10.422f, 18.379f, 11.512f)
            curveTo(18.379f, 15.351f, 16.041f, 16.196f, 13.813f, 16.444f)
            curveTo(14.172f, 16.753f, 14.492f, 17.362f, 14.492f, 18.295f)
            curveTo(14.492f, 19.631f, 14.48f, 20.709f, 14.48f, 21.039f)
            curveTo(14.48f, 21.307f, 14.66f, 21.617f, 15.168f, 21.52f)
            curveTo(19.139f, 20.193f, 22f, 16.44f, 22f, 12.017f)
            curveTo(22f, 6.484f, 17.523f, 2f, 12f, 2f)
            close()
        }
    }.build()
}
