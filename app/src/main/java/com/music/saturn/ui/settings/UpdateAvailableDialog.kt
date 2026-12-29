package com.music.saturn.ui.settings


import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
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
import com.music.saturn.components.pressScale
import com.music.saturn.updates.AppUpdateManager
import com.music.saturn.updates.UpdateStateKind
import com.music.saturn.updates.UpdateUiState

/**
 * Premium SATURN startup update overlay (AMOLED black/white, Poppins typography, zero neon/purple).
 * Shows real release metadata, live download progress, SHA-256 verification status, and
 * user-approved Android package installation without interrupting playback.
 */
@Composable
fun UpdateAvailableDialog(
    visible: Boolean,
    state: UpdateUiState,
    onDownloadUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallUpdate: () -> String?,
    onLater: () -> Unit,
    onRemindLater: () -> Unit,
    onRetry: () -> Unit,
    onCloseAfterError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scrimColor = if (isDark) Color.Black.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.46f)
    val surface = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFFFFFFF)
    val well = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color(0xFFF2F2F7)
    val border = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
    val ink = if (isDark) Color.White else Color.Black
    val muted = if (isDark) Color.White.copy(alpha = 0.66f) else Color.Black.copy(alpha = 0.60f)
    val onPrimary = if (isDark) Color.Black else Color.White

    val context = LocalContext.current
    val logoBitmap = remember(context) {
        runCatching {
            ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
                ?.toBitmap(width = 192, height = 192)
                ?.asImageBitmap()
        }.getOrNull()
    }
    var installerNotice by remember(state.release?.tagName) { mutableStateOf<String?>(null) }

    AnimatedVisibility(
        visible = visible && state.release != null,
        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(170, easing = FastOutLinearInEasing)),
        modifier = modifier.fillMaxSize(),
    ) {
        val release = state.release ?: return@AnimatedVisibility
        val dismissInteraction = remember { MutableInteractionSource() }
        val cardInteraction = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = dismissInteraction,
                    indication = null,
                    enabled = state.kind != UpdateStateKind.DOWNLOADING && state.kind != UpdateStateKind.VERIFYING,
                    onClick = {
                        if (state.kind == UpdateStateKind.ERROR) onCloseAfterError() else onLater()
                    },
                )
                .padding(horizontal = 22.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(
                    initialScale = 0.90f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                ) + fadeIn(tween(220)),
                exit = scaleOut(
                    targetScale = 0.94f,
                    animationSpec = tween(160, easing = FastOutLinearInEasing),
                ) + fadeOut(tween(140)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 400.dp)
                        .shadow(28.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black.copy(alpha = 0.55f))
                        .clip(RoundedCornerShape(28.dp))
                        .background(surface)
                        .border(0.6.dp, border, RoundedCornerShape(28.dp))
                        .clickable(
                            interactionSource = cardInteraction,
                            indication = null,
                            onClick = {},
                        )
                        .padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Top close button for quick dismissal (hidden while actively verifying).
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (state.kind != UpdateStateKind.VERIFYING && state.kind != UpdateStateKind.DOWNLOADING) {
                            val closeInt = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .size(30.dp)
                                    .pressScale(closeInt, 0.88f)
                                    .clip(CircleShape)
                                    .background(well)
                                    .clickable(
                                        interactionSource = closeInt,
                                        indication = ripple(bounded = true),
                                        role = Role.Button,
                                    ) {
                                        if (state.kind == UpdateStateKind.ERROR) onCloseAfterError() else onLater()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = muted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Saturn app logo hero with crisp monochrome update badge.
                    Box(contentAlignment = Alignment.BottomEnd) {
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap,
                                contentDescription = "Saturn",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(0.5.dp, border, RoundedCornerShape(18.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(ink),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(ink)
                                .border(2.dp, surface, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.kind == UpdateStateKind.READY_TO_INSTALL) {
                                    Icons.Rounded.Verified
                                } else {
                                    Icons.Rounded.Download
                                },
                                contentDescription = null,
                                tint = onPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    val title = when (state.kind) {
                        UpdateStateKind.DOWNLOADING -> "Downloading Update…"
                        UpdateStateKind.VERIFYING -> "Verifying Integrity…"
                        UpdateStateKind.READY_TO_INSTALL -> "Ready to Install"
                        UpdateStateKind.ERROR -> "Update Failed"
                        else -> "Update Available"
                    }
                    Text(
                        text = title,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                        color = ink,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(10.dp))

                    // Version transition pill (`v1.0.2 -> v1.0.3`).
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(well)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text(
                            text = "v${state.currentVersionName}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = muted,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = muted,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "v${release.versionName}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }

                    // Release meta line (published date · APK size · Staging tag when active).
                    val metaParts = buildList {
                        if (release.publishedAt.isNotBlank()) add(release.publishedAt)
                        if (release.apkSizeBytes > 0L) add(AppUpdateManager.formatBytes(release.apkSizeBytes))
                        if (AppUpdateManager.isStagingEndpoint) add("Staging")
                    }
                    if (metaParts.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = metaParts.joinToString(" · "),
                            fontSize = 12.sp,
                            color = muted,
                            textAlign = TextAlign.Center,
                        )
                    }

                    // Release notes card (real metadata only — hidden when absent).
                    if (release.notes.isNotBlank() &&
                        state.kind != UpdateStateKind.DOWNLOADING &&
                        state.kind != UpdateStateKind.VERIFYING
                    ) {
                        Spacer(Modifier.height(16.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 164.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(well)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = "WHAT'S NEW",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.7.sp,
                                color = muted,
                            )
                            Spacer(Modifier.height(6.dp))
                            ReleaseNotesText(
                                markdown = release.notes,
                                headingColor = ink,
                                bodyColor = ink.copy(alpha = 0.86f),
                                dividerColor = border,
                                codeBgColor = ink.copy(alpha = if (isDark) 0.12f else 0.08f),
                                compact = true,
                            )
                        }
                    }

                    // Live download & SHA-256 verification progress card.
                    if (state.kind == UpdateStateKind.DOWNLOADING || state.kind == UpdateStateKind.VERIFYING) {
                        Spacer(Modifier.height(20.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(well)
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (state.kind == UpdateStateKind.VERIFYING) {
                                CircularProgressIndicator(
                                    color = ink,
                                    strokeWidth = 2.6.dp,
                                    modifier = Modifier.size(26.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Verifying SHA-256 checksum & package ID…",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ink,
                                    textAlign = TextAlign.Center,
                                )
                            } else {
                                val prog by animateFloatAsState(
                                    targetValue = state.downloadProgress,
                                    animationSpec = SaturnMotion.GentleFloat,
                                    label = "dialogDownloadProg",
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (state.totalBytes > 0L) {
                                            "${AppUpdateManager.formatBytes(state.downloadedBytes)} of ${AppUpdateManager.formatBytes(state.totalBytes)}"
                                        } else {
                                            AppUpdateManager.formatBytes(state.downloadedBytes)
                                        },
                                        fontSize = 12.5.sp,
                                        color = muted,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (state.totalBytes > 0L) {
                                        Text(
                                            text = "${(prog * 100).toInt()}%",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ink,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                if (state.totalBytes > 0L) {
                                    LinearProgressIndicator(
                                        progress = { prog },
                                        color = ink,
                                        trackColor = ink.copy(alpha = 0.14f),
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        color = ink,
                                        trackColor = ink.copy(alpha = 0.14f),
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                    )
                                }
                            }
                        }
                    }

                    // Verification badge when ready to install.
                    if (state.kind == UpdateStateKind.READY_TO_INSTALL) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (state.checksumWasAvailable) {
                                "SHA-256 verified · Safe to install"
                            } else {
                                "Downloaded · Package check passed"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = ink.copy(alpha = 0.82f),
                            textAlign = TextAlign.Center,
                        )
                    }

                    // Error notice.
                    val err = if (state.kind == UpdateStateKind.ERROR) state.errorMessage else installerNotice
                    if (!err.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = err,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            color = ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(well)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    // Action buttons
                    when (state.kind) {
                        UpdateStateKind.DOWNLOADING -> {
                            DialogSecondaryButton(
                                text = "Cancel Download",
                                well = well,
                                ink = ink,
                                onClick = onCancelDownload,
                            )
                        }
                        UpdateStateKind.VERIFYING -> Unit
                        UpdateStateKind.READY_TO_INSTALL -> {
                            DialogPrimaryButton(
                                text = "Install Update",
                                icon = Icons.Rounded.InstallMobile,
                                ink = ink,
                                onPrimary = onPrimary,
                                onClick = { installerNotice = onInstallUpdate() },
                            )
                            Spacer(Modifier.height(10.dp))
                            DialogSecondaryButton(
                                text = "Later",
                                well = well,
                                ink = muted,
                                onClick = onLater,
                            )
                        }
                        UpdateStateKind.ERROR -> {
                            DialogPrimaryButton(
                                text = "Try Again",
                                icon = Icons.Rounded.Refresh,
                                ink = ink,
                                onPrimary = onPrimary,
                                onClick = {
                                    installerNotice = null
                                    onRetry()
                                },
                            )
                            Spacer(Modifier.height(10.dp))
                            DialogSecondaryButton(
                                text = "Close",
                                well = well,
                                ink = muted,
                                onClick = onCloseAfterError,
                            )
                        }
                        else -> {
                            DialogPrimaryButton(
                                text = "Download Update",
                                icon = Icons.Rounded.Download,
                                ink = ink,
                                onPrimary = onPrimary,
                                onClick = {
                                    installerNotice = null
                                    onDownloadUpdate()
                                },
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                DialogSecondaryButton(
                                    text = "Later",
                                    well = well,
                                    ink = ink,
                                    onClick = onLater,
                                    modifier = Modifier.weight(1f),
                                )
                                DialogSecondaryButton(
                                    text = "Remind Me",
                                    well = well,
                                    ink = muted,
                                    onClick = onRemindLater,
                                    modifier = Modifier.weight(1f),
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
private fun DialogPrimaryButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    ink: Color,
    onPrimary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .pressScale(interaction, 0.97f)
            .clip(RoundedCornerShape(14.dp))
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
        Icon(icon, contentDescription = null, tint = onPrimary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = onPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DialogSecondaryButton(
    text: String,
    well: Color,
    ink: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .pressScale(interaction, 0.97f)
            .clip(RoundedCornerShape(13.dp))
            .background(well)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
