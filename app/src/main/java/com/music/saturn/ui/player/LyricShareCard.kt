package com.music.saturn.ui.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.lyrics.LyricLine
import com.music.saturn.R
import com.music.saturn.domain.model.Song
import com.music.saturn.ui.theme.PoppinsFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class LyricCardTheme(val label: String) {
    COLOR("Color"),
    GLASS("Glass"),
    DARK("Dark"),
    LIGHT("Light"),
}

enum class LyricShareFormat(val label: String) {
    IMAGE("Image"),
    VIDEO("Video"),
}

// True 9:16 vertical Story format matching the clean floating-card reference!
private const val CARD_W = 1080
private const val CARD_H = 1920

/**
 * Clean floating-card Lyric Share Studio (Image PNG 1080×1920 & Video MP4 720×1280 @ 60fps).
 * Uses Saturn's real app logo & name, zero external links, and supports unlimited selected lines!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricShareSheet(
    song: Song,
    lines: List<String>,
    allLines: List<LyricLine> = emptyList(),
    selectedIndices: List<Int> = emptyList(),
    songDurationMs: Long = song.durationSeconds * 1000L,
    isBackgroundPlaying: Boolean = false,
    onPauseBackground: () -> Unit = {},
    onResumeBackground: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val clipWindow = remember(allLines, selectedIndices, songDurationMs, lines) {
        if (allLines.isNotEmpty() && selectedIndices.isNotEmpty()) {
            computeLyricClipWindow(allLines, selectedIndices, songDurationMs)
        } else {
            val synth = lines.mapIndexed { i, t -> LyricLine(timeMs = i * 2_800L, text = t) }
            val ends = synth.mapIndexed { i, _ -> (i + 1) * 2_800L }
            LyricClipWindow(0L, (lines.size * 2_800L).coerceAtLeast(4_000L), synth, ends)
        }
    }
    val canHaveAudio = remember(song) {
        !song.videoId.isNullOrBlank() || !song.localUri.isNullOrBlank()
    }

    var format by remember { mutableStateOf(LyricShareFormat.VIDEO) }
    var theme by remember { mutableStateOf(LyricCardTheme.GLASS) }
    var studioStyle by remember { mutableStateOf(LyricStudioStyle()) }
    var artwork by remember(song.id) { mutableStateOf<Bitmap?>(null) }
    var appLogo by remember { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewPlaying by remember { mutableStateOf(true) }
    var previewMuted by remember { mutableStateOf(false) }
    var previewAudioReady by remember(song.id) { mutableStateOf(false) }
    val previewPosMs = remember(clipWindow) { mutableLongStateOf(clipWindow.startMs) }
    var rendering by remember { mutableStateOf(true) }
    var exporting by remember { mutableStateOf(false) }
    var exportStage by remember { mutableStateOf("") }
    var exportProgress by remember { mutableFloatStateOf(0f) }

    // Pause background music immediately while Lyric Studio is open (zero double audio!)
    // and cleanly restore it when the user closes the studio if it was previously playing.
    val wasBgPlaying = remember { isBackgroundPlaying }
    DisposableEffect(Unit) {
        if (wasBgPlaying) onPauseBackground()
        onDispose {
            if (wasBgPlaying) onResumeBackground()
        }
    }

    // Dedicated lightweight ExoPlayer strictly for live clip audio preview inside Lyric Studio.
    val previewPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }
    DisposableEffect(previewPlayer) {
        onDispose {
            runCatching { previewPlayer.release() }
        }
    }
    LaunchedEffect(song.id, clipWindow.startMs) {
        previewAudioReady = false
        val local = song.localUri?.takeIf { it.startsWith("content://") || it.startsWith("file://") }
        val resolved: Pair<String, Map<String, String>>? = if (local != null) {
            local to emptyMap()
        } else {
            val vid = song.videoId?.takeIf { it.isNotBlank() }
            if (vid != null) {
                withContext(Dispatchers.IO) {
                    val m4a = StreamResolver.resolveM4aForClip(vid)?.url
                    val url = m4a ?: runCatching { StreamResolver.resolve(vid) }.getOrNull()
                    if (url != null) url to StreamResolver.mediaHeadersFor(url) else null
                }
            } else null
        }
        if (resolved != null) {
            val (url, headers) = resolved
            val item = MediaItem.fromUri(url)
            if (headers.isNotEmpty()) {
                val dsFactory = DefaultHttpDataSource.Factory()
                    .setDefaultRequestProperties(headers)
                    .setConnectTimeoutMs(8_000)
                    .setReadTimeoutMs(10_000)
                val source = ProgressiveMediaSource.Factory(dsFactory).createMediaSource(item)
                previewPlayer.setMediaSource(source)
            } else {
                previewPlayer.setMediaItem(item)
            }
            previewPlayer.prepare()
            previewPlayer.seekTo(clipWindow.startMs)
            previewPlayer.volume = if (previewMuted) 0f else 1f
            previewPlayer.playWhenReady = format == LyricShareFormat.VIDEO && previewPlaying && !exporting
            previewAudioReady = true
        }
    }
    LaunchedEffect(previewPlayer, format, previewPlaying, exporting, previewMuted) {
        previewPlayer.volume = if (previewMuted) 0f else 1f
        previewPlayer.playWhenReady = previewAudioReady && format == LyricShareFormat.VIDEO && previewPlaying && !exporting
    }

    val ambientAccent = remember(artwork) {
        val (vibrant, _, _) = extractCardColors(artwork)
        Color(vibrant)
    }

    var cachedVideo by remember(theme, studioStyle, clipWindow.startMs, clipWindow.endMs, song.id) {
        mutableStateOf<LyricVideoResult?>(null)
    }

    LaunchedEffect(Unit) {
        appLogo = loadSaturnAppLogo(context)
    }

    LaunchedEffect(song.id, song.artworkUrl, song.artworkRes) {
        artwork = loadSongArtworkBitmap(context, song)
    }

    LaunchedEffect(song.id, lines, theme, studioStyle, artwork, appLogo, format) {
        if (format != LyricShareFormat.IMAGE) return@LaunchedEffect
        rendering = true
        previewBitmap = withContext(Dispatchers.Default) {
            renderLyricCardBitmap(
                context = context,
                song = song,
                lines = lines,
                theme = theme,
                artwork = artwork,
                appLogo = appLogo,
                style = studioStyle,
            )
        }
        rendering = false
    }

    val previewRenderer = remember(song.id, clipWindow, theme, studioStyle, artwork, appLogo) {
        LyricCardFrameRenderer(context, song, clipWindow, theme, artwork, appLogo, studioStyle)
    }
    DisposableEffect(previewRenderer) {
        onDispose { previewRenderer.release() }
    }

    suspend fun ensureVideo(): LyricVideoResult? {
        cachedVideo?.takeIf { it.file.exists() }?.let { return it }
        exportStage = "Preparing audio..."
        exportProgress = 0.04f
        val result = exportLyricShareVideo(
            context = context,
            song = song,
            window = clipWindow,
            theme = theme,
            artwork = artwork,
            appLogo = appLogo,
            style = studioStyle,
            onProgress = { stage, frac ->
                exportStage = stage
                exportProgress = frac
            },
        )
        if (result != null) cachedVideo = result
        return result
    }

    val totalSec = ((clipWindow.durationMs + 500L) / 1_000L).toInt().coerceAtLeast(1)
    val durLabel = "${totalSec / 60}:${(totalSec % 60).toString().padStart(2, '0')}"
    val lineLabel = if (clipWindow.lines.size == 1) "1 line" else "${clipWindow.lines.size} lines"

    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE

    ModalBottomSheet(
        onDismissRequest = { if (!exporting) onDismiss() },
        sheetState = sheetState,
        sheetMaxWidth = if (isLandscape) 660.dp else 640.dp,
        containerColor = Color(0xFF0E0E13),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        scrimColor = Color.Black.copy(alpha = 0.72f),
        dragHandle = null,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0.00f to ambientAccent.copy(alpha = 0.24f),
                        0.42f to Color(0xFF101016),
                        1.00f to Color(0xFF0B0B0F),
                    ),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp)
                    .padding(top = 12.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Sheet drag pill
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f)),
                )
                Spacer(Modifier.height(14.dp))

                // Redesigned Lyric Studio Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lyric Studio",
                            fontFamily = PoppinsFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = (-0.3).sp,
                        )
                        Text(
                            text = "${song.title} · $lineLabel · $durLabel",
                            fontFamily = PoppinsFamily,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.60f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(enabled = !exporting, role = Role.Button) { onDismiss() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Centered 9:16 Live Stage with soft artwork ambient halo + tap-to-play/pause!
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .height(if (isLandscape) 256.dp else 336.dp)
                            .aspectRatio(CARD_W.toFloat() / CARD_H.toFloat())
                            .shadow(
                                elevation = 28.dp,
                                shape = RoundedCornerShape(24.dp),
                                ambientColor = ambientAccent.copy(alpha = 0.55f),
                                spotColor = ambientAccent.copy(alpha = 0.65f),
                            )
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF1A1A22))
                            .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                            .clickable(enabled = format == LyricShareFormat.VIDEO && !exporting) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                previewPlaying = !previewPlaying
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (format == LyricShareFormat.VIDEO) {
                            LyricVideoLivePreview(
                                renderer = previewRenderer,
                                window = clipWindow,
                                posMs = previewPosMs,
                                previewPlayer = if (previewAudioReady) previewPlayer else null,
                                running = previewPlaying && !exporting,
                                modifier = Modifier.fillMaxSize(),
                            )
                            androidx.compose.animation.AnimatedVisibility(
                                visible = !previewPlaying && !exporting,
                                enter = fadeIn(tween(150)),
                                exit = fadeOut(tween(150)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.52f))
                                        .border(0.75.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Resume preview",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                        } else {
                            val bmp = previewBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Lyric share card preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            if (rendering && bmp == null) {
                                CircularProgressIndicator(
                                    color = Color.White.copy(alpha = 0.7f),
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }
                }

                // Live interactive scrubber bar for Video mode (verify exact letter-by-letter sync!)
                if (format == LyricShareFormat.VIDEO) {
                    val elapsedSec = ((previewPosMs.longValue - clipWindow.startMs).coerceAtLeast(0L) / 1_000L).toInt()
                    val elapsedLabel = "${elapsedSec / 60}:${(elapsedSec % 60).toString().padStart(2, '0')}"
                    val frac = ((previewPosMs.longValue - clipWindow.startMs).toFloat() / clipWindow.durationMs.toFloat()).coerceIn(0f, 1f)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = elapsedLabel,
                            fontFamily = PoppinsFamily,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            color = Color.White.copy(alpha = 0.65f),
                        )
                        Slider(
                            value = frac,
                            onValueChange = { next ->
                                val target = clipWindow.startMs + (next * clipWindow.durationMs).toLong()
                                previewPosMs.longValue = target
                                if (previewAudioReady) previewPlayer.seekTo(target)
                            },
                            enabled = !exporting,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.20f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(22.dp),
                        )
                        Text(
                            text = durLabel,
                            fontFamily = PoppinsFamily,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            color = Color.White.copy(alpha = 0.65f),
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable(enabled = previewAudioReady, role = Role.Button) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    previewMuted = !previewMuted
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (previewMuted || !previewAudioReady) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = if (previewMuted) "Unmute preview" else "Mute preview",
                                tint = Color.White.copy(alpha = if (previewAudioReady) 0.92f else 0.42f),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    Text(
                        text = when {
                            previewAudioReady && !previewMuted -> "Live audio preview · 60fps MP4"
                            canHaveAudio -> "Loading preview audio… · 60fps MP4"
                            else -> "Tap preview to pause · 60fps animated MP4"
                        },
                        fontFamily = PoppinsFamily,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.50f),
                    )
                } else {
                    Spacer(Modifier.height(16.dp))
                }

                Spacer(Modifier.height(12.dp))

                // Format toggle: Video · Image
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    LyricShareFormat.entries.forEach { option ->
                        val selected = option == format
                        val bg by animateColorAsState(
                            targetValue = if (selected) Color.White else Color.Transparent,
                            animationSpec = tween(180),
                            label = "shareFmtBg",
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) Color.Black else Color.White.copy(alpha = 0.78f),
                            animationSpec = tween(180),
                            label = "shareFmtFg",
                        )
                        Row(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .clickable(enabled = !exporting, role = Role.RadioButton) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    format = option
                                }
                                .padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (option == LyricShareFormat.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Image,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = option.label,
                                fontFamily = PoppinsFamily,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = fg,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Swatch-dot theme pills: Color · Glass · Dark · Light
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LyricCardTheme.entries.forEach { option ->
                        val selected = option == theme
                        val bg by animateColorAsState(
                            targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.09f),
                            animationSpec = tween(180),
                            label = "cardThemeBg",
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) Color.Black else Color.White.copy(alpha = 0.86f),
                            animationSpec = tween(180),
                            label = "cardThemeFg",
                        )
                        Row(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .then(
                                    if (!selected) Modifier.border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                    else Modifier,
                                )
                                .clickable(enabled = !exporting, role = Role.RadioButton) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    theme = option
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // Live swatch dot representing each theme!
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .then(
                                        when (option) {
                                            LyricCardTheme.COLOR -> Modifier.background(ambientAccent)
                                            LyricCardTheme.GLASS -> Modifier
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(
                                                            Color.White.copy(alpha = 0.85f),
                                                            ambientAccent.copy(alpha = 0.72f),
                                                        ),
                                                    ),
                                                )
                                                .border(0.75.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                                            LyricCardTheme.DARK -> Modifier
                                                .background(Color(0xFF1A1A20))
                                                .border(0.75.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                            LyricCardTheme.LIGHT -> Modifier
                                                .background(Color.White)
                                                .border(0.75.dp, Color.Black.copy(alpha = 0.18f), CircleShape)
                                        },
                                    ),
                            )
                            Text(
                                text = option.label,
                                fontFamily = PoppinsFamily,
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = fg,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Lyric Studio Editor strip: Single/All · Align · Size · Header · Logo · Progress bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (format == LyricShareFormat.VIDEO) {
                        LyricVideoLayout.entries.forEach { layoutOpt ->
                            StudioToggleChip(
                                label = layoutOpt.label,
                                selected = studioStyle.layout == layoutOpt,
                                enabled = !exporting,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    studioStyle = studioStyle.copy(layout = layoutOpt)
                                },
                            )
                        }
                    }
                    StudioIconChip(
                        icon = if (studioStyle.align == LyricTextAlign.CENTER) Icons.Rounded.FormatAlignCenter else Icons.Rounded.FormatAlignLeft,
                        label = studioStyle.align.label,
                        selected = true,
                        enabled = !exporting,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val next = if (studioStyle.align == LyricTextAlign.CENTER) LyricTextAlign.LEFT else LyricTextAlign.CENTER
                            studioStyle = studioStyle.copy(align = next)
                        },
                    )
                    StudioToggleChip(
                        label = "A−",
                        selected = false,
                        enabled = !exporting && studioStyle.textScale > 0.80f,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            studioStyle = studioStyle.copy(textScale = (studioStyle.textScale - 0.10f).coerceAtLeast(0.80f))
                        },
                    )
                    StudioToggleChip(
                        label = "A+",
                        selected = false,
                        enabled = !exporting && studioStyle.textScale < 1.30f,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            studioStyle = studioStyle.copy(textScale = (studioStyle.textScale + 0.10f).coerceAtLeast(0.80f))
                        },
                    )
                    StudioToggleChip(
                        label = "Header",
                        selected = studioStyle.showHeader,
                        enabled = !exporting,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            studioStyle = studioStyle.copy(showHeader = !studioStyle.showHeader)
                        },
                    )
                    StudioToggleChip(
                        label = "Logo",
                        selected = studioStyle.showBrand,
                        enabled = !exporting,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            studioStyle = studioStyle.copy(showBrand = !studioStyle.showBrand)
                        },
                    )
                    if (format == LyricShareFormat.VIDEO) {
                        StudioToggleChip(
                            label = "Bar",
                            selected = studioStyle.showProgressBar,
                            enabled = !exporting,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                studioStyle = studioStyle.copy(showProgressBar = !studioStyle.showProgressBar)
                            },
                        )
                    }
                }

                if (exporting && format == LyricShareFormat.VIDEO) {
                    Spacer(Modifier.height(14.dp))
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LinearProgressIndicator(
                            progress = { exportProgress.coerceIn(0f, 1f) },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "$exportStage ${(exportProgress * 100).toInt()}%",
                            fontFamily = PoppinsFamily,
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.75f),
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Primary actions: Save · Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.11f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                            .clickable(
                                enabled = !exporting && (format == LyricShareFormat.VIDEO || previewBitmap != null),
                                role = Role.Button,
                            ) {
                                exporting = true
                                scope.launch {
                                    if (format == LyricShareFormat.VIDEO) {
                                        val res = ensureVideo()
                                        val ok = if (res != null) saveVideoToGallery(context, res.file, song.title) else false
                                        exporting = false
                                        Toast.makeText(
                                            context,
                                            when {
                                                res == null -> "Couldn't create video clip"
                                                ok && res.hasAudio -> "Saved video with audio to Movies/Saturn"
                                                ok -> "Saved video to Movies/Saturn"
                                                else -> "Couldn't save video"
                                            },
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    } else {
                                        val bmp = previewBitmap
                                        val ok = if (bmp != null) saveCardToGallery(context, bmp, song.title) else false
                                        exporting = false
                                        Toast.makeText(
                                            context,
                                            if (ok) "Saved to Pictures/Saturn" else "Couldn't save image",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "Save",
                            fontFamily = PoppinsFamily,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .clickable(
                                enabled = !exporting && (format == LyricShareFormat.VIDEO || previewBitmap != null),
                                role = Role.Button,
                            ) {
                                exporting = true
                                scope.launch {
                                    if (format == LyricShareFormat.VIDEO) {
                                        val res = ensureVideo()
                                        exporting = false
                                        if (res != null) {
                                            if (!res.hasAudio && canHaveAudio) {
                                                Toast.makeText(context, "Audio unavailable — sharing animated video", Toast.LENGTH_SHORT).show()
                                            }
                                            shareVideoFile(context, res.file, song)
                                        } else {
                                            Toast.makeText(context, "Couldn't create video clip", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        val bmp = previewBitmap
                                        if (bmp != null) shareCardBitmap(context, bmp, song)
                                        exporting = false
                                    }
                                }
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (exporting) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = if (format == LyricShareFormat.VIDEO) "Share Video" else "Share Card",
                                fontFamily = PoppinsFamily,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioToggleChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
            .border(
                0.75.dp,
                if (selected) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f),
                CircleShape,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = PoppinsFamily,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (enabled) Color.White.copy(alpha = if (selected) 1f else 0.78f) else Color.White.copy(alpha = 0.35f),
        )
    }
}

@Composable
private fun StudioIconChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f))
            .border(0.75.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(13.5.dp),
        )
        Text(
            text = label,
            fontFamily = PoppinsFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.90f),
        )
    }
}

/**
 * Draw-phase-only animated preview:
 * - Syncs 1:1 with the dedicated preview [ExoPlayer] when audio is ready!
 * - Loops cleanly over `window.startMs .. window.endMs`
 * - Zero recomposition of the surrounding sheet for locked device-native refresh rate smoothness
 */
@Composable
private fun LyricVideoLivePreview(
    renderer: LyricCardFrameRenderer,
    window: LyricClipWindow,
    posMs: androidx.compose.runtime.MutableLongState,
    previewPlayer: ExoPlayer?,
    running: Boolean,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(window, running, previewPlayer) {
        if (!running) return@LaunchedEffect
        val offsetAtStart = (posMs.longValue - window.startMs).coerceIn(0L, window.durationMs)
        var startNanos = 0L
        val dur = window.durationMs
        while (true) {
            withFrameNanos { nanos ->
                if (previewPlayer != null && previewPlayer.isPlaying) {
                    val p = previewPlayer.currentPosition
                    if (p >= window.endMs - 20L || p < window.startMs - 500L) {
                        previewPlayer.seekTo(window.startMs)
                        posMs.longValue = window.startMs
                    } else {
                        posMs.longValue = p.coerceIn(window.startMs, window.endMs)
                    }
                    startNanos = 0L
                } else {
                    if (startNanos == 0L) startNanos = nanos
                    val elapsed = (offsetAtStart + (nanos - startNanos) / 1_000_000L) % dur
                    posMs.longValue = window.startMs + elapsed
                }
            }
        }
    }
    ComposeCanvas(modifier = modifier) {
        renderer.draw(
            canvas = drawContext.canvas.nativeCanvas,
            width = size.width.toInt().coerceAtLeast(1),
            height = size.height.toInt().coerceAtLeast(1),
            songPosMs = posMs.longValue,
        )
    }
}

internal suspend fun loadSaturnAppLogo(context: Context): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        ResourcesCompat.getDrawable(context.resources, R.mipmap.ic_launcher_round, null)
            ?.toBitmap(128, 128)
    }.getOrNull()
}

private suspend fun loadSongArtworkBitmap(context: Context, song: Song): Bitmap? = withContext(Dispatchers.IO) {
    val model: Any? = song.artworkUrl?.takeIf { it.isNotBlank() } ?: song.artworkRes
    if (model != null) {
        val req = ImageRequest.Builder(context)
            .data(model)
            .size(512, 512)
            .allowHardware(false)
            .build()
        val img = runCatching { SingletonImageLoader.get(context).execute(req).image }.getOrNull()
        val bmp = runCatching { img?.toBitmap() }.getOrNull()
        if (bmp != null) return@withContext bmp
    }
    song.artworkRes.let { res ->
        runCatching { ResourcesCompat.getDrawable(context.resources, res, null)?.toBitmap(512, 512) }.getOrNull()
    }
}

/**
 * Renders the crisp 1080×1920 floating-card PNG matching the minimalist reference layout:
 * - Solid rich artwork-colored full-bleed Story background
 * - Centered floating rounded card with realistic soft shadow
 * - Center-cropped 1:1 artwork + vertically centered Title & Artist
 * - Auto-sized bold lyric lines (supports unlimited selected lines!)
 * - Real Saturn app logo + "Saturn" wordmark at bottom-left
 */
private fun renderLyricCardBitmap(
    context: Context,
    song: Song,
    lines: List<String>,
    theme: LyricCardTheme,
    artwork: Bitmap?,
    appLogo: Bitmap?,
    style: LyricStudioStyle = LyricStudioStyle(),
): Bitmap {
    val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val isGlass = theme == LyricCardTheme.GLASS
    val (outerBg, cardBg, primaryText, secondaryText) = cardThemeColors(theme, artwork)
    val orbPalette = buildCardOrbPalette(artwork, theme)

    // 1) Rich multi-orb gradient Story canvas
    canvas.drawColor(outerBg)
    val orbRadius = maxOf(CARD_W, CARD_H) * 0.72f
    val orbPositions = listOf(
        0.24f * CARD_W to 0.18f * CARD_H,
        0.78f * CARD_W to 0.50f * CARD_H,
        0.48f * CARD_W to 0.84f * CARD_H,
    )
    orbPalette.take(3).forEachIndexed { i, orbColor ->
        val (ox, oy) = orbPositions[i]
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                ox, oy, orbRadius,
                intArrayOf(
                    ColorUtils.setAlphaComponent(orbColor, if (theme == LyricCardTheme.LIGHT) 95 else if (isGlass) 225 else 150),
                    ColorUtils.setAlphaComponent(orbColor, if (theme == LyricCardTheme.LIGHT) 36 else if (isGlass) 110 else 60),
                    ColorUtils.setAlphaComponent(orbColor, 0),
                ),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(), orbPaint)
    }

    val cardMarginX = 90f
    val cardW = CARD_W - cardMarginX * 2f
    val padX = 76f
    val artSize = if (style.showHeader) 148f else 0f
    val topPad = 76f
    val headerToLyrics = if (style.showHeader) 68f else 24f
    val lyricsToLogo = if (style.showBrand) 72f else 24f
    val logoSize = if (style.showBrand) 54f else 0f
    val bottomPad = 68f
    val maxCardH = CARD_H * 0.72f
    val contentW = (cardW - padX * 2f).toInt().coerceAtLeast(120)
    val layoutAlign = if (style.align == LyricTextAlign.CENTER) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL

    val poppinsBold = runCatching { ResourcesCompat.getFont(context, R.font.poppins_bold) }.getOrNull()
        ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    val poppinsSemi = runCatching { ResourcesCompat.getFont(context, R.font.poppins_semibold) }.getOrNull()
        ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    val poppinsMed = runCatching { ResourcesCompat.getFont(context, R.font.poppins_medium) }.getOrNull()
        ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    // 2) Auto-size lyric lines smoothly to fit ANY number of selected lines cleanly!
    val cleanLines = lines.map { it.trim() }.filter { it.isNotEmpty() }
    val fixedVertical = topPad + artSize + headerToLyrics + lyricsToLogo + logoSize + bottomPad
    val maxLyricsH = (maxCardH - fixedVertical).coerceAtLeast(220f)
    val joined = cleanLines.joinToString("\n")
    var chosenSize = (54f * style.textScale.coerceIn(0.75f, 1.35f)).coerceAtLeast(28f)
    var chosenGap = 14f
    var layout: StaticLayout? = null
    while (chosenSize >= 24f) {
        val isJoining = joined.any { ch ->
            val code = ch.code
            code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x0900..0x0D7F
        }
        val lp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = chosenSize
            typeface = poppinsBold
            letterSpacing = if (isJoining) 0f else -0.02f
        }
        chosenGap = (chosenSize * 0.24f).coerceAtLeast(4f)
        val built = StaticLayout.Builder.obtain(joined, 0, joined.length, lp, contentW)
            .setAlignment(layoutAlign)
            .setLineSpacing(chosenGap, if (isJoining) 1.12f else 1.0f)
            .setIncludePad(false)
            .build()
        layout = built
        if (built.height <= maxLyricsH) break
        chosenSize -= 2f
    }

    val lyricsH = (layout?.height?.toFloat() ?: 80f).coerceAtMost(maxLyricsH)
    val cardH = (fixedVertical + lyricsH).coerceIn(580f, maxCardH)
    val cardTop = (CARD_H - cardH) / 2f
    val cardRect = RectF(cardMarginX, cardTop, cardMarginX + cardW, cardTop + cardH)
    val cardRadius = 32f

    // 3) Soft floating card drop shadow + rounded card fill (with Glassmorphism sheen & specular rim!)
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(
            AColor.BLACK,
            when (theme) {
                LyricCardTheme.LIGHT -> 28
                LyricCardTheme.GLASS -> 95
                else -> 72
            },
        )
        setShadowLayer(44f, 0f, 18f, color)
    }
    canvas.drawRoundRect(cardRect, cardRadius, cardRadius, shadowPaint)

    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        if (isGlass) {
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                intArrayOf(
                    ColorUtils.setAlphaComponent(AColor.WHITE, 56),
                    ColorUtils.setAlphaComponent(AColor.WHITE, 28),
                    ColorUtils.setAlphaComponent(AColor.BLACK, 42),
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
        } else {
            color = cardBg
        }
    }
    canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardPaint)
    if (isGlass) {
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.left, cardRect.top + cardRect.height() * 0.42f,
                intArrayOf(
                    ColorUtils.setAlphaComponent(AColor.WHITE, 46),
                    ColorUtils.setAlphaComponent(AColor.WHITE, 0),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, sheenPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = 2.2f
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                intArrayOf(
                    ColorUtils.setAlphaComponent(AColor.WHITE, 145),
                    ColorUtils.setAlphaComponent(AColor.WHITE, 38),
                    ColorUtils.setAlphaComponent(AColor.WHITE, 78),
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, borderPaint)
    }

    // 4) Optional center-cropped 1:1 album artwork + vertically centered Title & Artist
    val artLeft = cardRect.left + padX
    val artTop = cardRect.top + topPad
    val artRect = RectF(artLeft, artTop, artLeft + artSize, artTop + artSize)
    if (style.showHeader) {
        if (artwork != null) {
            val cropped = centerCropSquare(artwork, artSize.toInt())
            val shader = BitmapShader(cropped, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            shader.setLocalMatrix(Matrix().apply { setTranslate(artRect.left, artRect.top) })
            val artPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
            canvas.drawRoundRect(artRect, 14f, 14f, artPaint)
            if (cropped !== artwork) cropped.recycle()
        } else {
            val placeholder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorUtils.setAlphaComponent(primaryText, 30)
            }
            canvas.drawRoundRect(artRect, 14f, 14f, placeholder)
        }

        val textLeft = artRect.right + 34f
        val maxHeaderW = (cardRect.right - padX - textLeft).coerceAtLeast(80f)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = 40f
            typeface = poppinsBold
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 33f
            typeface = poppinsMed
        }
        val tFm = titlePaint.fontMetrics
        val aFm = artistPaint.fontMetrics
        val rowGap = 6f
        val blockH = (tFm.descent - tFm.ascent) + (aFm.descent - aFm.ascent) + rowGap
        val titleBase = artRect.centerY() - blockH / 2f - tFm.ascent
        val artistBase = titleBase + tFm.descent + rowGap - aFm.ascent
        canvas.drawText(
            TextUtils.ellipsize(song.title, titlePaint, maxHeaderW, TextUtils.TruncateAt.END).toString(),
            textLeft,
            titleBase,
            titlePaint,
        )
        canvas.drawText(
            TextUtils.ellipsize(song.artistName, artistPaint, maxHeaderW, TextUtils.TruncateAt.END).toString(),
            textLeft,
            artistBase,
            artistPaint,
        )
    }

    // 5) Crisp bold lyric lines
    val lyricsTop = if (style.showHeader) artRect.bottom + headerToLyrics else cardRect.top + topPad
    layout?.let { l ->
        canvas.save()
        canvas.clipRect(cardRect.left + padX, lyricsTop, cardRect.right - padX, lyricsTop + maxLyricsH)
        canvas.translate(cardRect.left + padX, lyricsTop)
        l.draw(canvas)
        canvas.restore()
    }

    // 6) Optional Saturn app logo + "Saturn" wordmark at bottom-left
    if (style.showBrand) {
        val logoLeft = cardRect.left + padX
        val logoTop = cardRect.bottom - bottomPad - logoSize
        val logoRect = RectF(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize)
        if (appLogo != null) {
            val scaledLogo = centerCropSquare(appLogo, logoSize.toInt())
            val shader = BitmapShader(scaledLogo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            shader.setLocalMatrix(Matrix().apply { setTranslate(logoRect.left, logoRect.top) })
            val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
            canvas.drawRoundRect(logoRect, logoSize / 2f, logoSize / 2f, logoPaint)
            if (scaledLogo !== appLogo) scaledLogo.recycle()
        } else {
            val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryText }
            canvas.drawCircle(logoRect.centerX(), logoRect.centerY(), logoSize * 0.42f, disc)
        }

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = 31f
            typeface = poppinsSemi
        }
        val bFm = brandPaint.fontMetrics
        val brandBase = logoRect.centerY() - (bFm.ascent + bFm.descent) / 2f
        canvas.drawText("Saturn", logoRect.right + 16f, brandBase, brandPaint)
    }

    return bmp
}

internal data class CardPalette(
    val outerBg: Int,
    val cardBg: Int,
    val primaryText: Int,
    val secondaryText: Int,
)

/** Clean reference-matched color scheme: rich artwork amber/teal/rose card on harmonious Story canvas. */
internal fun cardThemeColors(theme: LyricCardTheme, artwork: Bitmap?): CardPalette {
    val (vibrant, _, _) = extractCardColors(artwork)
    return when (theme) {
        LyricCardTheme.COLOR -> {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(vibrant, hsl)
            hsl[1] = hsl[1].coerceIn(0.45f, 0.78f)
            hsl[2] = hsl[2].coerceIn(0.32f, 0.44f)
            val card = ColorUtils.HSLToColor(hsl)
            val outer = ColorUtils.blendARGB(card, AColor.BLACK, 0.22f)
            CardPalette(
                outerBg = outer,
                cardBg = card,
                primaryText = AColor.WHITE,
                secondaryText = ColorUtils.setAlphaComponent(AColor.WHITE, 200),
            )
        }
        LyricCardTheme.GLASS -> {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(vibrant, hsl)
            hsl[1] = hsl[1].coerceIn(0.55f, 0.88f)
            hsl[2] = hsl[2].coerceIn(0.18f, 0.28f)
            val outer = ColorUtils.HSLToColor(hsl)
            CardPalette(
                outerBg = outer,
                cardBg = ColorUtils.setAlphaComponent(AColor.WHITE, 42),
                primaryText = AColor.WHITE,
                secondaryText = ColorUtils.setAlphaComponent(AColor.WHITE, 210),
            )
        }
        LyricCardTheme.DARK -> CardPalette(
            outerBg = 0xFF0A0A0D.toInt(),
            cardBg = 0xFF1A1A20.toInt(),
            primaryText = AColor.WHITE,
            secondaryText = ColorUtils.setAlphaComponent(AColor.WHITE, 185),
        )
        LyricCardTheme.LIGHT -> CardPalette(
            outerBg = 0xFFEAEAEF.toInt(),
            cardBg = 0xFFFFFFFF.toInt(),
            primaryText = 0xFF0E0E12.toInt(),
            secondaryText = ColorUtils.setAlphaComponent(0xFF0E0E12.toInt(), 165),
        )
    }
}

/** Harmonious 3-orb palette powering animated Story backgrounds across all themes. */
internal fun buildCardOrbPalette(artwork: Bitmap?, theme: LyricCardTheme): List<Int> {
    val (vibrant, _, _) = extractCardColors(artwork)
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(vibrant, hsl)
    val baseHue = hsl[0]
    return when (theme) {
        LyricCardTheme.LIGHT -> {
            val s = hsl[1].coerceIn(0.28f, 0.56f)
            listOf(
                ColorUtils.HSLToColor(floatArrayOf(baseHue, s, 0.80f)),
                ColorUtils.HSLToColor(floatArrayOf((baseHue + 36f) % 360f, s * 0.85f, 0.84f)),
                ColorUtils.HSLToColor(floatArrayOf((baseHue + 328f) % 360f, s * 0.80f, 0.78f)),
            )
        }
        LyricCardTheme.DARK -> {
            val s = hsl[1].coerceIn(0.32f, 0.65f)
            listOf(
                ColorUtils.HSLToColor(floatArrayOf(baseHue, s, 0.30f)),
                ColorUtils.HSLToColor(floatArrayOf((baseHue + 38f) % 360f, s * 0.90f, 0.24f)),
                ColorUtils.HSLToColor(floatArrayOf((baseHue + 326f) % 360f, s * 0.82f, 0.22f)),
            )
        }
        LyricCardTheme.COLOR, LyricCardTheme.GLASS -> {
            val s = hsl[1].coerceIn(0.55f, 0.88f)
            val l = if (theme == LyricCardTheme.GLASS) hsl[2].coerceIn(0.38f, 0.54f) else hsl[2].coerceIn(0.34f, 0.48f)
            listOf(
                ColorUtils.HSLToColor(floatArrayOf(baseHue, s, l)),
                ColorUtils.HSLToColor(floatArrayOf((baseHue + 42f) % 360f, (s * 0.95f).coerceIn(0.45f, 0.88f), (l * 0.94f).coerceIn(0.30f, 0.50f))),
                ColorUtils.HSLToColor(floatArrayOf((baseHue + 322f) % 360f, (s * 0.92f).coerceIn(0.42f, 0.85f), (l * 0.86f).coerceIn(0.26f, 0.46f))),
            )
        }
    }
}

/** Fast zero-dependency artwork color extractor tuned for clean floating-card palettes. */
internal fun extractCardColors(artwork: Bitmap?): Triple<Int, Int, Int> {
    if (artwork == null) {
        val base = 0xFFA56D24.toInt()
        return Triple(base, 0xFF6B4414.toInt(), ColorUtils.blendARGB(base, AColor.WHITE, 0.25f))
    }
    val sample = Bitmap.createScaledBitmap(artwork, 24, 24, true)
    val pixels = IntArray(24 * 24)
    sample.getPixels(pixels, 0, 24, 0, 0, 24, 24)
    if (sample !== artwork) sample.recycle()

    val hsl = FloatArray(3)
    var bestScore = -1f
    var bestColor = 0xFFA56D24.toInt()
    var rSum = 0L; var gSum = 0L; var bSum = 0L; var count = 0

    for (px in pixels) {
        if (AColor.alpha(px) < 180) continue
        rSum += AColor.red(px)
        gSum += AColor.green(px)
        bSum += AColor.blue(px)
        count++
        ColorUtils.colorToHSL(px, hsl)
        val sat = hsl[1]
        val lum = hsl[2]
        val lumWeight = 1f - kotlin.math.abs(lum - 0.45f) * 1.8f
        val score = sat * 2.2f + lumWeight.coerceAtLeast(0f)
        if (score > bestScore && lum in 0.14f..0.82f) {
            bestScore = score
            bestColor = px
        }
    }

    val avgColor = if (count > 0) {
        AColor.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
    } else {
        bestColor
    }
    val vibrant = if (bestScore > 0.35f) {
        ColorUtils.colorToHSL(bestColor, hsl)
        hsl[1] = hsl[1].coerceIn(0.45f, 0.80f)
        hsl[2] = hsl[2].coerceIn(0.32f, 0.46f)
        ColorUtils.HSLToColor(hsl)
    } else {
        avgColor
    }
    val deep = ColorUtils.blendARGB(vibrant, AColor.BLACK, 0.35f)
    val lightPop = ColorUtils.blendARGB(vibrant, AColor.WHITE, 0.25f)
    return Triple(vibrant, deep, lightPop)
}

/** Center-crops any rectangular/16:9 artwork into a distortion-free square bitmap. */
internal fun centerCropSquare(source: Bitmap, sizePx: Int): Bitmap {
    val target = sizePx.coerceAtLeast(1)
    val w = source.width
    val h = source.height
    val side = minOf(w, h).coerceAtLeast(1)
    val x = (w - side) / 2
    val y = (h - side) / 2
    val cropped = if (w == h) source else Bitmap.createBitmap(source, x, y, side, side)
    val scaled = if (cropped.width == target && cropped.height == target) cropped
    else Bitmap.createScaledBitmap(cropped, target, target, true)
    if (cropped !== source && cropped !== scaled) cropped.recycle()
    return scaled
}

private suspend fun shareCardBitmap(context: Context, bitmap: Bitmap, song: Song) = withContext(Dispatchers.IO) {
    val file = runCatching {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val out = File(dir, "saturn_lyric_card.png")
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        out
    }.getOrNull() ?: return@withContext

    val uri = runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull() ?: return@withContext

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "${song.title} — ${song.artistName}")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    withContext(Dispatchers.Main) {
        runCatching {
            context.startActivity(
                Intent.createChooser(intent, "Share lyric card")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

private suspend fun saveCardToGallery(context: Context, bitmap: Bitmap, title: String): Boolean =
    withContext(Dispatchers.IO) {
        val safeName = title.replace(Regex("""[^a-zA-Z0-9_-]+"""), "_").take(32).ifBlank { "track" }
        val fileName = "Saturn_${safeName}_${System.currentTimeMillis()}.png"
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Saturn")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                } ?: return@runCatching false
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "Saturn",
                ).apply { mkdirs() }
                FileOutputStream(File(dir, fileName)).use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                true
            }
        }.getOrDefault(false)
    }
