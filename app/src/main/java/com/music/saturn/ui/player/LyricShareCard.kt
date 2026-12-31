package com.music.saturn.ui.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.Matrix
import android.graphics.Paint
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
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
    var theme by remember { mutableStateOf(LyricCardTheme.COLOR) }
    var artwork by remember(song.id) { mutableStateOf<Bitmap?>(null) }
    var appLogo by remember { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rendering by remember { mutableStateOf(true) }
    var exporting by remember { mutableStateOf(false) }
    var exportStage by remember { mutableStateOf("") }
    var exportProgress by remember { mutableFloatStateOf(0f) }

    var cachedVideo by remember(theme, clipWindow.startMs, clipWindow.endMs, song.id) {
        mutableStateOf<LyricVideoResult?>(null)
    }

    LaunchedEffect(Unit) {
        appLogo = loadSaturnAppLogo(context)
    }

    LaunchedEffect(song.id, song.artworkUrl, song.artworkRes) {
        artwork = loadSongArtworkBitmap(context, song)
    }

    LaunchedEffect(song.id, lines, theme, artwork, appLogo, format) {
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
            )
        }
        rendering = false
    }

    val previewRenderer = remember(song.id, clipWindow, theme, artwork, appLogo) {
        LyricCardFrameRenderer(context, song, clipWindow, theme, artwork, appLogo)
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
            onProgress = { stage, frac ->
                exportStage = stage
                exportProgress = frac
            },
        )
        if (result != null) cachedVideo = result
        return result
    }

    ModalBottomSheet(
        onDismissRequest = { if (!exporting) onDismiss() },
        sheetState = sheetState,
        containerColor = Color(0xFF141418),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        scrimColor = Color.Black.copy(alpha = 0.65f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Segmented format toggle: Video · Image
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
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
                            .padding(horizontal = 16.dp),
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

            Spacer(Modifier.height(14.dp))

            // Live 9:16 Story Preview
            Box(
                modifier = Modifier
                    .height(390.dp)
                    .aspectRatio(CARD_W.toFloat() / CARD_H.toFloat())
                    .shadow(22.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF1E1E24)),
                contentAlignment = Alignment.Center,
            ) {
                if (format == LyricShareFormat.VIDEO) {
                    LyricVideoLivePreview(
                        renderer = previewRenderer,
                        window = clipWindow,
                        running = !exporting,
                        modifier = Modifier.fillMaxSize(),
                    )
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

            if (format == LyricShareFormat.VIDEO) {
                val totalSec = ((clipWindow.durationMs + 500L) / 1_000L).toInt()
                val mm = totalSec / 60
                val ss = totalSec % 60
                val durLabel = "$mm:${ss.toString().padStart(2, '0')}"
                val lineLabel = if (clipWindow.lines.size == 1) "1 line" else "${clipWindow.lines.size} lines"
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (canHaveAudio) "$durLabel · $lineLabel · Synced video with audio"
                    else "$durLabel · $lineLabel · Synced lyric video",
                    fontFamily = PoppinsFamily,
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.62f),
                )
            } else {
                Spacer(Modifier.height(14.dp))
            }

            Spacer(Modifier.height(12.dp))

            // Theme selector pills: Color · Dark · Light
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LyricCardTheme.entries.forEach { option ->
                    val selected = option == theme
                    val bg by animateColorAsState(
                        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.12f),
                        animationSpec = tween(180),
                        label = "cardThemeBg",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                        animationSpec = tween(180),
                        label = "cardThemeFg",
                    )
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .clickable(enabled = !exporting, role = Role.RadioButton) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                theme = option
                            }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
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
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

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
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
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

/**
 * Draw-phase-only animated preview: reads the frame clock ONLY inside `Canvas {}`,
 * preventing any recomposition of the surrounding sheet for locked device-native refresh rate smoothness.
 */
@Composable
private fun LyricVideoLivePreview(
    renderer: LyricCardFrameRenderer,
    window: LyricClipWindow,
    running: Boolean,
    modifier: Modifier = Modifier,
) {
    val posMs = remember(window) { mutableLongStateOf(window.startMs) }
    LaunchedEffect(window, running) {
        if (!running) return@LaunchedEffect
        var startNanos = 0L
        val dur = window.durationMs
        while (true) {
            withFrameNanos { nanos ->
                if (startNanos == 0L) startNanos = nanos
                val elapsed = ((nanos - startNanos) / 1_000_000L) % dur
                posMs.longValue = window.startMs + elapsed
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
): Bitmap {
    val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val (outerBg, cardBg, primaryText, secondaryText) = cardThemeColors(theme, artwork)

    // 1) Solid 9:16 outer Story canvas
    canvas.drawColor(outerBg)

    val cardMarginX = 90f
    val cardW = CARD_W - cardMarginX * 2f
    val padX = 76f
    val artSize = 148f
    val topPad = 76f
    val headerToLyrics = 68f
    val lyricsToLogo = 72f
    val logoSize = 54f
    val bottomPad = 68f
    val maxCardH = CARD_H * 0.72f
    val contentW = (cardW - padX * 2f).toInt().coerceAtLeast(120)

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
    var chosenSize = 54f
    var chosenGap = 14f
    var layout: StaticLayout? = null
    while (chosenSize >= 24f) {
        val lp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = chosenSize
            typeface = poppinsBold
            letterSpacing = -0.02f
        }
        chosenGap = (chosenSize * 0.24f).coerceAtLeast(4f)
        val built = StaticLayout.Builder.obtain(joined, 0, joined.length, lp, contentW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(chosenGap, 1.0f)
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

    // 3) Soft floating card drop shadow + rounded card fill
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(AColor.BLACK, if (theme == LyricCardTheme.LIGHT) 28 else 72)
        setShadowLayer(44f, 0f, 18f, color)
    }
    canvas.drawRoundRect(cardRect, cardRadius, cardRadius, shadowPaint)

    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg }
    canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardPaint)

    // 4) Center-cropped 1:1 album artwork + vertically centered Title & Artist
    val artLeft = cardRect.left + padX
    val artTop = cardRect.top + topPad
    val artRect = RectF(artLeft, artTop, artLeft + artSize, artTop + artSize)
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

    // 5) Crisp bold lyric lines
    val lyricsTop = artRect.bottom + headerToLyrics
    layout?.let { l ->
        canvas.save()
        canvas.clipRect(cardRect.left + padX, lyricsTop, cardRect.right - padX, lyricsTop + maxLyricsH)
        canvas.translate(cardRect.left + padX, lyricsTop)
        l.draw(canvas)
        canvas.restore()
    }

    // 6) Real Saturn app logo + "Saturn" wordmark at bottom-left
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
            val outer = ColorUtils.blendARGB(card, AColor.BLACK, 0.14f)
            CardPalette(
                outerBg = outer,
                cardBg = card,
                primaryText = AColor.WHITE,
                secondaryText = ColorUtils.setAlphaComponent(AColor.WHITE, 200),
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
