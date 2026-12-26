package com.music.saturn.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.music.saturn.BuildConfig
import com.music.saturn.R
import com.music.saturn.components.StaggeredEntrance
import com.music.saturn.components.pressScale

/** Dedicated Apple Music-style About screen showcasing Saturn's original logo and creator credits. */
@Composable
fun AboutScreen(
    updateAvailable: Boolean = false,
    onOpenUpdates: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val groupedBg = if (isDark) Color(0xFF000000) else Color(0xFFF2F2F7)
    val cardBg = if (isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val divider = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)

    val context = LocalContext.current
    val logoBitmap = remember(context) {
        runCatching {
            ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
                ?.toBitmap(width = 256, height = 256)
                ?.asImageBitmap()
        }.getOrNull()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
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
                text = "About",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = ink,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 44.dp),
        ) {
            item(key = "about-hero") {
                StaggeredEntrance(index = 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap,
                                contentDescription = "Saturn App Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(22.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(if (isDark) Color.White else Color.Black),
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = "Saturn",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.8).sp,
                            color = ink,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME}",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = muted,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Music, refined for speed, clarity, and pure immersion.",
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                            color = muted,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }
                }
            }

            item(key = "about-updates") {
                StaggeredEntrance(index = 1) {
                    AboutSectionHeader("VERSION & UPDATES")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg),
                    ) {
                        val updInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = updInteraction,
                                    indication = ripple(),
                                    role = Role.Button,
                                    onClick = onOpenUpdates,
                                )
                                .padding(horizontal = 16.dp, vertical = 13.dp),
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
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = ink,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Updates",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ink,
                                )
                                Text(
                                    text = if (updateAvailable) {
                                        "A new version is available"
                                    } else {
                                        "v${BuildConfig.VERSION_NAME} · Check for updates"
                                    },
                                    fontSize = 12.5.sp,
                                    color = if (updateAvailable) ink else muted,
                                )
                            }
                            if (updateAvailable) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(ink),
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = muted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            item(key = "about-app-info") {
                StaggeredEntrance(index = 2) {
                    AboutSectionHeader("APPLICATION")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg),
                    ) {
                        AboutInfoRow("App Name", "Saturn", ink, muted)
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = divider)
                        AboutInfoRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", ink, muted)
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = divider)
                        AboutInfoRow("Developer", "Mayur Mahajan", ink, muted)
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = divider)
                        AboutInfoRow("Platform", "Android", ink, muted)
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = divider)
                        AboutInfoRow("Audio Engine", "Media3 · Opus / AAC", ink, muted)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            item(key = "about-highlights") {
                StaggeredEntrance(index = 2) {
                    AboutSectionHeader("HIGHLIGHTS")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg),
                    ) {
                        AboutFeatureRow(
                            icon = Icons.Rounded.Bolt,
                            title = "Fast Adaptive Streaming",
                            subtitle = "Instant playback with smart preloading & ranged caching",
                            isDark = isDark,
                            ink = ink,
                            muted = muted,
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = divider)
                        AboutFeatureRow(
                            icon = Icons.Rounded.SurroundSound,
                            title = "Spatial Audio & Crossfade",
                            subtitle = "Immersive headphone soundstage and seamless transitions",
                            isDark = isDark,
                            ink = ink,
                            muted = muted,
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = divider)
                        AboutFeatureRow(
                            icon = Icons.Rounded.Lyrics,
                            title = "Synced Lyrics",
                            subtitle = "Time-aligned lyrics with smooth animations & translation",
                            isDark = isDark,
                            ink = ink,
                            muted = muted,
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = divider)
                        AboutFeatureRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Personalized Discovery",
                            subtitle = "Tailored home recommendations that learn from your listening",
                            isDark = isDark,
                            ink = ink,
                            muted = muted,
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))
            }

            item(key = "about-footer") {
                StaggeredEntrance(index = 3) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AboutSocialIconButton(
                                icon = GitHubIcon,
                                contentDescription = "GitHub",
                                cardBg = cardBg,
                                tint = ink,
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL))
                                        )
                                    }
                                },
                            )
                            AboutSocialIconButton(
                                icon = InstagramIcon,
                                contentDescription = "Instagram",
                                cardBg = cardBg,
                                tint = ink,
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(INSTAGRAM_URL))
                                        )
                                    }
                                },
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Designed & Developed by Mayur Mahajan",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = muted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "© 2026 Saturn",
                            fontSize = 11.5.sp,
                            color = muted.copy(alpha = 0.65f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutSectionHeader(title: String) {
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
private fun AboutInfoRow(label: String, value: String, ink: Color, muted: Color) {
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
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AboutFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDark: Boolean,
    ink: Color,
    muted: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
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
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink)
            Text(text = subtitle, fontSize = 12.5.sp, color = muted)
        }
    }
}

private const val GITHUB_URL = "https://github.com/mayurdocs/Saturn"
private const val INSTAGRAM_URL = "https://www.instagram.com/mxyur_exe/"

@Composable
private fun AboutSocialIconButton(
    icon: ImageVector,
    contentDescription: String,
    cardBg: Color,
    tint: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(46.dp)
            .pressScale(interaction, 0.9f)
            .clip(CircleShape)
            .background(cardBg)
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
    }
}

private val GitHubIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "GitHub",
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

private val InstagramIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Instagram",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        // Rounded outer square frame.
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(7.5f, 3f)
            lineTo(16.5f, 3f)
            curveTo(18.985f, 3f, 21f, 5.015f, 21f, 7.5f)
            lineTo(21f, 16.5f)
            curveTo(21f, 18.985f, 18.985f, 21f, 16.5f, 21f)
            lineTo(7.5f, 21f)
            curveTo(5.015f, 21f, 3f, 18.985f, 3f, 16.5f)
            lineTo(3f, 7.5f)
            curveTo(3f, 5.015f, 5.015f, 3f, 7.5f, 3f)
            close()
        }
        // Inner lens circle.
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
        ) {
            moveTo(16f, 12f)
            curveTo(16f, 14.209f, 14.209f, 16f, 12f, 16f)
            curveTo(9.791f, 16f, 8f, 14.209f, 8f, 12f)
            curveTo(8f, 9.791f, 9.791f, 8f, 12f, 8f)
            curveTo(14.209f, 8f, 16f, 9.791f, 16f, 12f)
            close()
        }
        // Flash dot.
        path(fill = SolidColor(Color.Black)) {
            moveTo(18.3f, 6.7f)
            curveTo(18.3f, 7.252f, 17.852f, 7.7f, 17.3f, 7.7f)
            curveTo(16.748f, 7.7f, 16.3f, 7.252f, 16.3f, 6.7f)
            curveTo(16.3f, 6.148f, 16.748f, 5.7f, 17.3f, 5.7f)
            curveTo(17.852f, 5.7f, 18.3f, 6.148f, 18.3f, 6.7f)
            close()
        }
    }.build()
}
