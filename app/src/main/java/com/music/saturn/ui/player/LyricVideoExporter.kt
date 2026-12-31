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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import com.music.bitchord.data.Http
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.lyrics.LyricLine
import com.music.saturn.R
import com.music.saturn.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

private const val VIDEO_TAG = "LyricVideoExporter"
// True 9:16 vertical Story ratio matching the floating-card reference!
private const val VIDEO_W = 720
private const val VIDEO_H = 1280
private const val VIDEO_FPS_HIGH = 60
private const val VIDEO_FPS_FALLBACK = 30
private const val VIDEO_BITRATE_60 = 4_200_000
private const val VIDEO_BITRATE_30 = 3_200_000
private const val MAX_CLIP_MS = 90_000L
private const val MIN_CLIP_MS = 2_500L
private const val MAX_DOWNLOAD_BYTES = 32L * 1024L * 1024L
private const val RANGE_CHUNK_BYTES = 2L * 1024L * 1024L

data class LyricClipWindow(
    val startMs: Long,
    val endMs: Long,
    val lines: List<LyricLine>,
    val lineEndMs: List<Long>,
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(1_000L)
}

data class LyricVideoResult(
    val file: File,
    val hasAudio: Boolean,
    val durationMs: Long,
)

/** Computes the exact audio + animation window covering ANY number of selected lyric lines. */
fun computeLyricClipWindow(
    allLines: List<LyricLine>,
    selectedIndices: List<Int>,
    songDurationMs: Long,
): LyricClipWindow {
    val sorted = selectedIndices.distinct().sorted().filter { idx ->
        val line = allLines.getOrNull(idx)
        line != null && !line.isGap && line.text.isNotBlank()
    }
    if (sorted.isEmpty()) {
        return LyricClipWindow(0L, 5_000L, emptyList(), emptyList())
    }
    val lines = sorted.map { allLines[it] }
    val hasTiming = lines.any { it.timeMs > 0L || it.words.isNotEmpty() }

    if (!hasTiming) {
        val perLine = 2_600L
        val total = (lines.size * perLine).coerceIn(5_000L, MAX_CLIP_MS)
        val synthLines = lines.mapIndexed { i, l -> l.copy(timeMs = i * perLine) }
        val ends = synthLines.mapIndexed { i, _ -> (i + 1) * perLine }
        return LyricClipWindow(0L, total, synthLines, ends)
    }

    val ends = sorted.mapIndexed { pos, origIdx ->
        val line = allLines[origIdx]
        val nextAnyMs = allLines.getOrNull(origIdx + 1)?.timeMs
            ?: lines.getOrNull(pos + 1)?.timeMs
        estimateLineEndMs(line, nextAnyMs)
    }

    val startMs = (lines.first().timeMs - 180L).coerceAtLeast(0L)
    val rawEnd = (ends.last() + 380L).coerceAtLeast(startMs + MIN_CLIP_MS)
    val maxCap = if (songDurationMs > 0L) minOf(startMs + MAX_CLIP_MS, songDurationMs) else startMs + MAX_CLIP_MS
    val endMs = rawEnd.coerceAtMost(maxCap.coerceAtLeast(startMs + MIN_CLIP_MS))
    return LyricClipWindow(startMs = startMs, endMs = endMs, lines = lines, lineEndMs = ends)
}

enum class LyricVideoLayout(val label: String) {
    SINGLE("Single"),
    STACK("All Lines"),
}

enum class LyricTextAlign(val label: String) {
    CENTER("Center"),
    LEFT("Left"),
}

data class LyricStudioStyle(
    val layout: LyricVideoLayout = LyricVideoLayout.SINGLE,
    val align: LyricTextAlign = LyricTextAlign.CENTER,
    val textScale: Float = 1.0f,
    val showHeader: Boolean = true,
    val showBrand: Boolean = true,
    val showProgressBar: Boolean = true,
)

/**
 * Zero-allocation-per-frame floating-card frame renderer shared by BOTH the live preview
 * and the hardware 60fps H.264 MP4 exporter!
 *
 * Features:
 * - Animated 3-orb drifting gradient Story backdrop + frosted Glassmorphism option
 * - Single-line cinematic center spotlight (ONLY active line visible; slides UP & fades out on end, next slides UP from below!)
 * - Optional Stack mode (all lines with smooth internal auto-scroll)
 * - Ultra-silky 5-stop cubic smoothstep letter-by-letter sweep
 * - Full WYSIWYG customization via [LyricStudioStyle]
 */
internal class LyricCardFrameRenderer(
    context: Context,
    private val song: Song,
    private val window: LyricClipWindow,
    private val theme: LyricCardTheme,
    private val artwork: Bitmap?,
    private val appLogo: Bitmap?,
    private val style: LyricStudioStyle = LyricStudioStyle(),
) {
    private val poppinsBold: Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.poppins_bold) }.getOrNull()
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val poppinsSemi: Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.poppins_semibold) }.getOrNull()
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val poppinsMed: Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.poppins_medium) }.getOrNull()
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    private val colors = cardThemeColors(theme, artwork)
    private val isGlass = theme == LyricCardTheme.GLASS
    private val dimAlpha = if (theme == LyricCardTheme.LIGHT) 0.34f else 0.42f
    private val sungAlpha = if (theme == LyricCardTheme.LIGHT) 0.80f else 0.90f
    private val orbPalette = buildCardOrbPalette(artwork, theme)

    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.cardBg }
    private val glassBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glassSheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(
            AColor.BLACK,
            when (theme) {
                LyricCardTheme.LIGHT -> 26
                LyricCardTheme.GLASS -> 92
                else -> 72
            },
        )
    }
    private val progressTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(colors.primaryText, 48)
    }
    private val progressFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(colors.primaryText, 215)
    }
    private val artPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val placeholderArtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(colors.primaryText, 30)
    }
    private val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var sweepShader: LinearGradient? = null
    private val sweepMatrix = Matrix()
    private val orbMatrix = Matrix()
    private var orbShaders: List<RadialGradient> = emptyList()
    private var featherPx = 66f
    private var sxScale = 1f
    private var progressRect = RectF()
    private var progressFillRect = RectF()
    private var lyricsAreaTop = 0f
    private var lyricsAreaBottom = 0f
    private var slidePx = 56f

    private var cachedSize = 0 to 0
    private var scaledArt: Bitmap? = null
    private var scaledLogo: Bitmap? = null
    private var cardRect = RectF()
    private var shadowRect = RectF()
    private var artRect = RectF()
    private var logoRect = RectF()
    private var cardRadius = 24f
    private var artRadius = 10f
    private var titleText = ""
    private var artistText = ""
    private var textLeft = 0f
    private var titleBase = 0f
    private var artistBase = 0f
    private var brandBase = 0f
    private var lyricsLeft = 0f
    private var lyricsTop = 0f
    private var lyricsClipH = 0f
    private var lineLayouts: List<StaticLayout> = emptyList()
    private var lineTops: FloatArray = FloatArray(0)
    private var totalLyricsH = 0f
    private var currentScrollY = 0f

    private fun ensureLayout(w: Int, h: Int) {
        if (cachedSize.first == w && cachedSize.second == h) return
        cachedSize = w to h

        val sx = w / 1080f
        sxScale = sx
        slidePx = 58f * sx
        val cardMarginX = 90f * sx
        val cardW = w - cardMarginX * 2f
        val padX = 76f * sx
        val artSize = if (style.showHeader) 140f * sx else 0f
        val topPad = 72f * sx
        val headerToLyrics = if (style.showHeader) 58f * sx else 18f
        val showFooter = style.showBrand || style.showProgressBar
        val lyricsToLogo = if (showFooter) 58f * sx else 18f
        val logoSize = if (showFooter) 52f * sx else 0f
        val bottomPad = 64f * sx
        val maxCardH = h * 0.72f
        val fixedVertical = topPad + artSize + headerToLyrics + lyricsToLogo + logoSize + bottomPad
        val maxLyricsH = (maxCardH - fixedVertical).coerceAtLeast(180f * sx)
        val contentW = (cardW - padX * 2f).toInt().coerceAtLeast(100)
        val layoutAlign = if (style.align == LyricTextAlign.CENTER) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL

        cardRadius = 36f * sx
        artRadius = 16f * sx

        var gapPx = 16f * sx
        if (style.layout == LyricVideoLayout.SINGLE) {
            // Single-line spotlight mode: bold cinematic typography centered in the card!
            val targetMaxSingleH = (h * 0.30f).coerceAtMost(maxLyricsH)
            val baseSingleSize = (68f * sx * style.textScale.coerceIn(0.75f, 1.35f)).coerceAtLeast(38f * sx)
            val minSingleSize = 36f * sx
            val layouts = window.lines.map { line ->
                val isJoining = line.text.any { ch ->
                    val code = ch.code
                    code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x0900..0x0D7F
                }
                var sz = baseSingleSize
                var built: StaticLayout? = null
                while (sz >= minSingleSize) {
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = colors.primaryText
                        textSize = sz
                        typeface = if (isJoining) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else poppinsBold
                        letterSpacing = if (isJoining) 0f else -0.025f
                    }
                    built = StaticLayout.Builder.obtain(line.text, 0, line.text.length, tp, contentW)
                        .setAlignment(layoutAlign)
                        .setLineSpacing(0f, if (isJoining) 1.28f else 1.12f)
                        .setIncludePad(isJoining)
                        .build()
                    if (built.height <= targetMaxSingleH) break
                    sz -= 3f * sx
                }
                built!!
            }
            lineLayouts = layouts
            val tallest = layouts.maxOfOrNull { it.height.toFloat() } ?: (120f * sx)
            totalLyricsH = tallest
            lyricsClipH = tallest.coerceIn(200f * sx, maxLyricsH)
        } else {
            // Stack mode: auto-size cleanly for 1..N lines with smooth internal auto-scroll!
            var chosenSize = (54f * sx * style.textScale.coerceIn(0.75f, 1.30f)).coerceAtLeast(30f * sx)
            val minReadable = 30f * sx
            while (chosenSize >= minReadable) {
                val tpLatin = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colors.primaryText
                    textSize = chosenSize
                    typeface = poppinsBold
                    letterSpacing = -0.02f
                }
                val tpJoining = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colors.primaryText
                    textSize = chosenSize
                    typeface = poppinsBold
                    letterSpacing = 0f
                }
                gapPx = chosenSize * 0.28f
                val layouts = window.lines.map { line ->
                    val isJoining = line.text.any { ch ->
                        val code = ch.code
                        code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x0900..0x0D7F
                    }
                    StaticLayout.Builder.obtain(line.text, 0, line.text.length, if (isJoining) tpJoining else tpLatin, contentW)
                        .setAlignment(layoutAlign)
                        .setLineSpacing(0f, if (isJoining) 1.24f else 1.10f)
                        .setIncludePad(false)
                        .build()
                }
                val sumH = layouts.sumOf { it.height } + (layouts.size - 1).coerceAtLeast(0) * gapPx
                lineLayouts = layouts
                totalLyricsH = sumH
                if (sumH <= maxLyricsH) break
                chosenSize -= 2f * sx
            }
            lyricsClipH = totalLyricsH.coerceAtMost(maxLyricsH)
        }

        val tops = FloatArray(lineLayouts.size)
        var cursor = 0f
        lineLayouts.forEachIndexed { idx, layout ->
            tops[idx] = cursor
            cursor += layout.height + gapPx
        }
        lineTops = tops

        val minCardH = if (style.layout == LyricVideoLayout.SINGLE) 760f * sx else 580f * sx
        val cardH = (fixedVertical + lyricsClipH).coerceIn(minCardH, maxCardH)
        val cardTop = (h - cardH) / 2f
        cardRect.set(cardMarginX, cardTop, cardMarginX + cardW, cardTop + cardH)
        shadowRect.set(cardRect.left + 2f * sx, cardRect.top + 12f * sx, cardRect.right - 2f * sx, cardRect.bottom + 20f * sx)

        val artLeft = cardRect.left + padX
        val artTop = cardRect.top + topPad
        artRect.set(artLeft, artTop, artLeft + artSize, artTop + artSize)
        lyricsLeft = cardRect.left + padX
        lyricsAreaTop = if (style.showHeader) artRect.bottom + 24f * sx else cardRect.top + 48f * sx
        val logoLeft = cardRect.left + padX
        val logoTop = cardRect.bottom - bottomPad - logoSize
        logoRect.set(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize)
        lyricsAreaBottom = if (showFooter) logoRect.top - 24f * sx else cardRect.bottom - 48f * sx
        lyricsTop = if (style.layout == LyricVideoLayout.SINGLE) lyricsAreaTop else artRect.bottom + headerToLyrics

        // Sleek clip progress pill opposite the Saturn brand mark (or centered if brand is hidden)
        val progW = if (style.showBrand) 196f * sx else cardW - padX * 2f
        val progH = 6f * sx
        val progRight = cardRect.right - padX
        val progY = if (showFooter) logoRect.centerY() else cardRect.bottom - 40f * sx
        progressRect.set(progRight - progW, progY - progH / 2f, progRight, progY + progH / 2f)

        // Pre-build Glassmorphism diagonal sheen & specular rim shaders
        if (isGlass) {
            cardPaint.shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                intArrayOf(
                    ColorUtils.setAlphaComponent(AColor.WHITE, 56),
                    ColorUtils.setAlphaComponent(AColor.WHITE, 28),
                    ColorUtils.setAlphaComponent(AColor.BLACK, 42),
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
            glassSheenPaint.shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.left, cardRect.top + cardRect.height() * 0.42f,
                intArrayOf(
                    ColorUtils.setAlphaComponent(AColor.WHITE, 46),
                    ColorUtils.setAlphaComponent(AColor.WHITE, 0),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
            glassBorderPaint.strokeWidth = (2.2f * sx).coerceAtLeast(1.2f)
            glassBorderPaint.shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                intArrayOf(
                    ColorUtils.setAlphaComponent(AColor.WHITE, 145),
                    ColorUtils.setAlphaComponent(AColor.WHITE, 38),
                    ColorUtils.setAlphaComponent(AColor.WHITE, 78),
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
        } else {
            cardPaint.shader = null
            cardPaint.color = colors.cardBg
        }

        // Pre-build reusable radial orb shaders centered at (0,0) for zero-alloc animation!
        val orbRadius = maxOf(w, h) * 0.72f
        orbShaders = orbPalette.map { orbColor ->
            RadialGradient(
                0f, 0f, orbRadius,
                intArrayOf(
                    ColorUtils.setAlphaComponent(orbColor, if (theme == LyricCardTheme.LIGHT) 95 else if (isGlass) 225 else 150),
                    ColorUtils.setAlphaComponent(orbColor, if (theme == LyricCardTheme.LIGHT) 36 else if (isGlass) 110 else 60),
                    ColorUtils.setAlphaComponent(orbColor, 0),
                ),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP,
            )
        }

        // Pre-build center-cropped square artwork & logo shaders
        scaledArt?.recycle()
        scaledArt = artwork?.let {
            val s = centerCropSquare(it, artSize.toInt().coerceAtLeast(1))
            val shader = BitmapShader(s, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            shader.setLocalMatrix(Matrix().apply { setTranslate(artRect.left, artRect.top) })
            artPaint.shader = shader
            s
        }

        scaledLogo?.recycle()
        scaledLogo = appLogo?.let {
            val s = centerCropSquare(it, logoSize.toInt().coerceAtLeast(1))
            val shader = BitmapShader(s, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            shader.setLocalMatrix(Matrix().apply { setTranslate(logoRect.left, logoRect.top) })
            logoPaint.shader = shader
            s
        }

        // Vertically centered Title + Artist beside artwork
        textLeft = artRect.right + 34f * sx
        val maxHeaderW = (cardRect.right - padX - textLeft).coerceAtLeast(60f)
        titlePaint.apply {
            color = colors.primaryText
            textSize = 40f * sx
            typeface = poppinsBold
        }
        artistPaint.apply {
            color = colors.secondaryText
            textSize = 33f * sx
            typeface = poppinsMed
        }
        val tFm = titlePaint.fontMetrics
        val aFm = artistPaint.fontMetrics
        val rowGap = 6f * sx
        val blockH = (tFm.descent - tFm.ascent) + (aFm.descent - aFm.ascent) + rowGap
        titleBase = artRect.centerY() - blockH / 2f - tFm.ascent
        artistBase = titleBase + tFm.descent + rowGap - aFm.ascent
        titleText = TextUtils.ellipsize(song.title, titlePaint, maxHeaderW, TextUtils.TruncateAt.END).toString()
        artistText = TextUtils.ellipsize(song.artistName, artistPaint, maxHeaderW, TextUtils.TruncateAt.END).toString()

        brandPaint.apply {
            color = colors.primaryText
            textSize = 31f * sx
            typeface = poppinsSemi
        }
        val bFm = brandPaint.fontMetrics
        brandBase = logoRect.centerY() - (bFm.ascent + bFm.descent) / 2f

        // Pre-build reusable 5-stop ultra-silky cubic smoothstep horizontal sweep shader!
        featherPx = (78f * sx).coerceAtLeast(26f)
        val dimColor = ColorUtils.setAlphaComponent(colors.primaryText, (dimAlpha * 255f).toInt())
        val p1 = ColorUtils.blendARGB(colors.primaryText, dimColor, 0.12f)
        val p2 = ColorUtils.blendARGB(colors.primaryText, dimColor, 0.50f)
        val p3 = ColorUtils.blendARGB(colors.primaryText, dimColor, 0.84f)
        sweepShader = LinearGradient(
            0f, 0f, featherPx, 0f,
            intArrayOf(colors.primaryText, p1, p2, p3, dimColor),
            floatArrayOf(0f, 0.24f, 0.54f, 0.80f, 1f),
            Shader.TileMode.CLAMP,
        )
        currentScrollY = 0f
    }

    fun draw(canvas: Canvas, width: Int, height: Int, songPosMs: Long) {
        ensureLayout(width, height)
        val sweep = sweepShader

        // 1) Animated drifting 3-orb gradient Story backdrop (never static!)
        canvas.drawColor(colors.outerBg)
        val phase = ((songPosMs - window.startMs) / 1_000.0).toFloat() * 0.62f
        val wf = width.toFloat()
        val hf = height.toFloat()
        if (orbShaders.size >= 3) {
            orbMatrix.setTranslate(wf * (0.24f + 0.36f * sin(phase)), hf * (0.18f + 0.16f * cos(phase * 0.85f)))
            orbShaders[0].setLocalMatrix(orbMatrix)
            orbPaint.shader = orbShaders[0]
            canvas.drawRect(0f, 0f, wf, hf, orbPaint)

            orbMatrix.setTranslate(wf * (0.78f - 0.36f * cos(phase * 0.9f)), hf * (0.50f + 0.22f * sin(phase * 1.1f)))
            orbShaders[1].setLocalMatrix(orbMatrix)
            orbPaint.shader = orbShaders[1]
            canvas.drawRect(0f, 0f, wf, hf, orbPaint)

            orbMatrix.setTranslate(wf * (0.48f + 0.30f * sin(phase * 0.78f + 2.0f)), hf * (0.85f - 0.14f * cos(phase * 0.95f + 1.1f)))
            orbShaders[2].setLocalMatrix(orbMatrix)
            orbPaint.shader = orbShaders[2]
            canvas.drawRect(0f, 0f, wf, hf, orbPaint)
        }

        // 2) Soft shadow + centered rounded floating card (with true frosted Glass sheen & specular rim!)
        canvas.drawRoundRect(shadowRect, cardRadius, cardRadius, shadowPaint)
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardPaint)
        if (isGlass) {
            canvas.drawRoundRect(cardRect, cardRadius, cardRadius, glassSheenPaint)
            canvas.drawRoundRect(cardRect, cardRadius, cardRadius, glassBorderPaint)
        }

        // 3) Optional header: center-cropped 1:1 album artwork + vertically centered Title & Artist
        if (style.showHeader) {
            if (scaledArt != null) {
                canvas.drawRoundRect(artRect, artRadius, artRadius, artPaint)
            } else {
                canvas.drawRoundRect(artRect, artRadius, artRadius, placeholderArtPaint)
            }
            canvas.drawText(titleText, textLeft, titleBase, titlePaint)
            canvas.drawText(artistText, textLeft, artistBase, artistPaint)
        }

        // 4) Lyrics rendering: SINGLE spotlight mode (one line ONLY, slides UP & fades!) or STACK mode
        if (style.layout == LyricVideoLayout.SINGLE) {
            drawSingleLineSpotlight(canvas, songPosMs, sweep)
        } else {
            // Compute smooth auto-scroll offset if user selected many lines exceeding card height
            val activeIdx = window.lines.indexOfLast { it.timeMs <= songPosMs }.coerceAtLeast(0)
            val maxScroll = (totalLyricsH - lyricsClipH).coerceAtLeast(0f)
            val targetScroll = if (maxScroll > 1f && activeIdx in lineLayouts.indices) {
                val lineCenter = lineTops[activeIdx] + lineLayouts[activeIdx].height * 0.5f
                (lineCenter - lyricsClipH * 0.42f).coerceIn(0f, maxScroll)
            } else 0f
            currentScrollY = if (abs(targetScroll - currentScrollY) > maxScroll * 0.6f) {
                targetScroll
            } else {
                currentScrollY + (targetScroll - currentScrollY) * 0.14f
            }

            canvas.save()
            canvas.clipRect(lyricsLeft - 8f, lyricsTop - 6f, cardRect.right - (lyricsLeft - cardRect.left) + 8f, lyricsTop + lyricsClipH + 6f)

            lineLayouts.forEachIndexed { idx, layout ->
                val line = window.lines[idx]
                val start = line.timeMs
                val end = window.lineEndMs[idx].coerceAtLeast(start + 300L)
                val drawY = lyricsTop + lineTops[idx] - currentScrollY
                if (drawY + layout.height < lyricsTop - 20f || drawY > lyricsTop + lyricsClipH + 20f) {
                    return@forEachIndexed
                }
                drawSweptLayout(canvas, layout, line, start, end, drawY, songPosMs, 1f, sweep)
            }
            canvas.restore()
        }

        // 5) Optional Saturn logo + wordmark & clip progress pill
        if (style.showBrand) {
            if (scaledLogo != null) {
                canvas.drawRoundRect(logoRect, logoRect.width() / 2f, logoRect.width() / 2f, logoPaint)
            } else {
                val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.primaryText }
                canvas.drawCircle(logoRect.centerX(), logoRect.centerY(), logoRect.width() * 0.42f, disc)
            }
            canvas.drawText("Saturn", logoRect.right + (16f * sxScale), brandBase, brandPaint)
        }

        if (style.showProgressBar) {
            val clipFrac = ((songPosMs - window.startMs).toFloat() / window.durationMs.toFloat()).coerceIn(0f, 1f)
            val prRadius = progressRect.height() / 2f
            canvas.drawRoundRect(progressRect, prRadius, prRadius, progressTrackPaint)
            progressFillRect.set(
                progressRect.left,
                progressRect.top,
                progressRect.left + progressRect.width() * clipFrac.coerceAtLeast(0.03f),
                progressRect.bottom,
            )
            canvas.drawRoundRect(progressFillRect, prRadius, prRadius, progressFillPaint)
        }
    }

    /**
     * Cinematic ONE-line-only spotlight:
     * - Strictly ONE line visible at a time, vertically centered in the card
     * - When line `i` ends, it smoothly slides UP & fades OUT (ease-out cubic)
     * - Only AFTER line `i` clears does line `i+1` slide UP from below & fade IN to center
     * - Zero overlapping neighbor lines while any line is singing!
     */
    private fun drawSingleLineSpotlight(
        canvas: Canvas,
        songPosMs: Long,
        sweep: LinearGradient?,
    ) {
        val count = lineLayouts.size
        if (count == 0) return
        val centerY = (lyricsAreaTop + lyricsAreaBottom) * 0.5f

        var chosenIdx = -1
        var offsetY = 0f
        var lineAlpha = 0f

        for (i in 0 until count) {
            val line = window.lines[i]
            val start = line.timeMs
            val end = window.lineEndMs[i].coerceAtLeast(start + 300L)
            val nextStart = window.lines.getOrNull(i + 1)?.timeMs ?: (window.endMs + 400L)
            val prevEnd = if (i > 0) window.lineEndMs[i - 1].coerceAtLeast(window.lines[i - 1].timeMs + 300L) else window.startMs

            val enterGap = (start - prevEnd).coerceAtLeast(0L)
            val enterMs = if (i == 0) {
                260L.coerceAtMost((start - window.startMs).coerceAtLeast(180L))
            } else {
                minOf(240L, (enterGap * 0.50f).toLong().coerceAtLeast(110L))
            }
            val exitGap = (nextStart - end).coerceAtLeast(0L)
            val exitMs = if (i == count - 1) {
                280L
            } else {
                minOf(220L, (exitGap * 0.48f).toLong().coerceAtLeast(110L))
            }

            // 1) Actively singing: strictly 100% solid dead-center
            if (songPosMs in start until end) {
                chosenIdx = i
                offsetY = 0f
                lineAlpha = 1f
                break
            }
            // 2) Sliding UP & fading OUT right after finishing
            if (songPosMs >= end && songPosMs < end + exitMs) {
                val p = ((songPosMs - end).toFloat() / exitMs.toFloat()).coerceIn(0f, 1f)
                val eased = p * p * (3f - 2f * p)
                chosenIdx = i
                offsetY = -slidePx * eased
                lineAlpha = 1f - eased
                break
            }
            // 3) Sliding UP from below & fading IN just before next vocal starts
            if (songPosMs >= start - enterMs && songPosMs < start) {
                val p = ((songPosMs - (start - enterMs)).toFloat() / enterMs.toFloat()).coerceIn(0f, 1f)
                val inv = 1f - p
                val eased = 1f - inv * inv * inv
                chosenIdx = i
                offsetY = slidePx * (1f - eased)
                lineAlpha = eased
                break
            }
        }

        if (chosenIdx < 0) {
            // Very start or very end rest margin
            val firstStart = window.lines.first().timeMs
            if (songPosMs < firstStart) {
                chosenIdx = 0
                offsetY = slidePx * 0.65f
                lineAlpha = 0.0f
            } else {
                return
            }
        }

        if (lineAlpha <= 0.01f) return
        val layout = lineLayouts[chosenIdx]
        val line = window.lines[chosenIdx]
        val start = line.timeMs
        val end = window.lineEndMs[chosenIdx].coerceAtLeast(start + 300L)
        val drawY = centerY - layout.height * 0.5f + offsetY

        canvas.save()
        canvas.clipRect(lyricsLeft - 12f, lyricsAreaTop - 12f, cardRect.right - (lyricsLeft - cardRect.left) + 12f, lyricsAreaBottom + 12f)
        drawSweptLayout(canvas, layout, line, start, end, drawY, songPosMs, lineAlpha, sweep)
        canvas.restore()
    }

    private fun drawSweptLayout(
        canvas: Canvas,
        layout: StaticLayout,
        line: LyricLine,
        start: Long,
        end: Long,
        drawY: Float,
        songPosMs: Long,
        opacity: Float,
        sweep: LinearGradient?,
    ) {
        val span = (end - start).coerceAtLeast(300L).toFloat()
        val isBefore = songPosMs < start
        val isAfter = songPosMs >= end
        val isActive = !isBefore && !isAfter
        val tp = layout.paint
        val alphaMult = opacity.coerceIn(0f, 1f)

        canvas.save()
        canvas.translate(lyricsLeft, drawY)

        if (!isActive || sweep == null) {
            tp.shader = null
            tp.color = colors.primaryText
            val baseA = if (isAfter) sungAlpha else dimAlpha
            tp.alpha = (baseA * alphaMult * 255f).toInt().coerceIn(0, 255)
            layout.draw(canvas)
        } else {
            val revealedChars = if (line.isWordSynced) {
                line.revealedChars(songPosMs)
            } else {
                (((songPosMs - start) / span).coerceIn(0f, 1f)) * line.text.length
            }
            val textLen = line.text.length.coerceAtLeast(1)

            for (vl in 0 until layout.lineCount) {
                val ls = layout.getLineStart(vl)
                val le = layout.getLineEnd(vl)
                val rawTop = layout.getLineTop(vl).toFloat()
                val rawBot = layout.getLineBottom(vl).toFloat()
                val clipTop = if (vl == 0) rawTop - 10f else (layout.getLineBottom(vl - 1).toFloat() + rawTop) * 0.5f
                val clipBot = if (vl == layout.lineCount - 1) rawBot + 10f else (rawBot + layout.getLineTop(vl + 1).toFloat()) * 0.5f
                val leftX = layout.getLineLeft(vl)
                val rightX = layout.getLineRight(vl)

                canvas.save()
                canvas.clipRect(-10f, clipTop, layout.width + 10f, clipBot)
                when {
                    revealedChars >= le || revealedChars >= textLen -> {
                        tp.shader = null
                        tp.color = colors.primaryText
                        tp.alpha = (alphaMult * 255f).toInt().coerceIn(0, 255)
                    }
                    revealedChars <= ls -> {
                        tp.shader = null
                        tp.color = colors.primaryText
                        tp.alpha = (dimAlpha * alphaMult * 255f).toInt().coerceIn(0, 255)
                    }
                    else -> {
                        val cutX = charXPosition(layout, revealedChars, ls, le, leftX, rightX, line.isWordSynced)
                        val rowWidth = (rightX - leftX).coerceAtLeast(1f)
                        val prog = ((cutX - leftX) / rowWidth).coerceIn(0f, 1f)
                        val sweepEnd = cutX + featherPx * (1f - prog)
                        sweepMatrix.setTranslate(sweepEnd - featherPx, 0f)
                        sweep.setLocalMatrix(sweepMatrix)
                        tp.shader = sweep
                        tp.alpha = (alphaMult * 255f).toInt().coerceIn(0, 255)
                    }
                }
                layout.draw(canvas)
                canvas.restore()
            }
            tp.shader = null
        }
        canvas.restore()
    }

    private fun charXPosition(
        layout: StaticLayout,
        chars: Float,
        lineStart: Int,
        lineEnd: Int,
        leftX: Float,
        rightX: Float,
        isWordSynced: Boolean,
    ): Float {
        val lineText = layout.text
        val isJoining = (lineStart until minOf(lineEnd, lineText.length)).any { i ->
            val code = lineText[i].code
            code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x0900..0x0D7F
        }
        val rowLen = (lineEnd - lineStart).coerceAtLeast(1).toFloat()
        val linearFrac = ((chars - lineStart) / rowLen).coerceIn(0f, 1f)
        if (!isWordSynced || isJoining) {
            return leftX + (rightX - leftX) * linearFrac
        }
        val idx = chars.toInt().coerceIn(lineStart, (lineEnd - 1).coerceAtLeast(lineStart))
        val next = (idx + 1).coerceAtMost(lineEnd)
        val x0 = runCatching { layout.getPrimaryHorizontal(idx) }.getOrDefault(leftX)
        val x1 = if (next >= lineEnd) rightX else runCatching { layout.getPrimaryHorizontal(next) }.getOrDefault(rightX)
        val frac = (chars - idx).coerceIn(0f, 1f)
        return (x0 + (x1 - x0) * frac).coerceIn(leftX, rightX)
    }

    fun release() {
        scaledArt?.recycle()
        scaledArt = null
        scaledLogo?.recycle()
        scaledLogo = null
    }
}

/**
 * Exports the 9:16 floating-card synced-lyrics clip as a real H.264 MP4 (60fps, fallback 30fps)
 * with **exact monotonic PTS starting at `0 µs`** and matching AAC song audio!
 */
suspend fun exportLyricShareVideo(
    context: Context,
    song: Song,
    window: LyricClipWindow,
    theme: LyricCardTheme,
    artwork: Bitmap?,
    appLogo: Bitmap?,
    style: LyricStudioStyle = LyricStudioStyle(),
    onProgress: (stage: String, fraction: Float) -> Unit,
): LyricVideoResult? = withContext(Dispatchers.IO) {
    val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
    val outFile = File(shareDir, "saturn_lyric_clip.mp4")
    val tempAudioFile = File(shareDir, "saturn_clip_audio_src.m4a")
    var audioSrcReady = false
    var localUri: Uri? = null

    try {
        onProgress("Preparing audio...", 0.06f)

        val localUrl = song.localUri?.takeIf { it.startsWith("content://") || it.startsWith("file://") }
        if (localUrl != null) {
            localUri = Uri.parse(localUrl)
        } else {
            val videoId = song.videoId?.takeIf { it.isNotBlank() }
            if (videoId != null) {
                val m4aStream = StreamResolver.resolveM4aForClip(videoId)
                val url = m4aStream?.url ?: runCatching { StreamResolver.resolve(videoId) }.getOrNull()
                if (url != null) {
                    val headers = StreamResolver.mediaHeadersFor(url)
                    audioSrcReady = downloadAudioToFile(url, headers, tempAudioFile) { f ->
                        onProgress("Preparing audio...", 0.06f + f * 0.22f)
                    }
                }
            }
        }

        coroutineContext.ensureActive()

        var audioExtractor: MediaExtractor? = null
        var audioTrackIndex = -1
        var audioFormat: MediaFormat? = null
        try {
            val ex = MediaExtractor()
            when {
                localUri != null -> ex.setDataSource(context, localUri, null)
                audioSrcReady && tempAudioFile.exists() -> ex.setDataSource(tempAudioFile.absolutePath)
                else -> ex.release().let { null }
            }
            if (localUri != null || audioSrcReady) {
                for (i in 0 until ex.trackCount) {
                    val fmt = ex.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true) ||
                        mime.startsWith("audio/mp4a", ignoreCase = true)
                    ) {
                        audioTrackIndex = i
                        audioFormat = fmt
                        audioExtractor = ex
                        break
                    }
                }
                if (audioExtractor == null) ex.release()
            }
        } catch (e: Exception) {
            Log.w(VIDEO_TAG, "Audio extractor unavailable: ${e.message}")
            runCatching { audioExtractor?.release() }
            audioExtractor = null
            audioTrackIndex = -1
            audioFormat = null
        }

        if (outFile.exists()) outFile.delete()
        val (encoder, chosenFps) = configureVideoEncoder()
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerVideoTrack = -1
        var muxerAudioTrack = -1
        var muxerStarted = false

        val renderer = LyricCardFrameRenderer(context, song, window, theme, artwork, appLogo, style)
        val bufferInfo = MediaCodec.BufferInfo()
        var outputFrameIndex = 0L

        // Pre-seek audio FIRST and align video frames to the exact first AAC packet timestamp!
        // Eliminates A/V sync drift caused by SEEK_TO_CLOSEST_SYNC snapping away from window.startMs.
        val rawStartUs = window.startMs * 1_000L
        var actualAudioStartUs = rawStartUs
        var audioReady = false
        if (audioExtractor != null && audioTrackIndex >= 0) {
            try {
                audioExtractor.selectTrack(audioTrackIndex)
                audioExtractor.seekTo(rawStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                while (true) {
                    val t = audioExtractor.sampleTime
                    if (t < 0L || t >= rawStartUs - 20_000L) break
                    if (!audioExtractor.advance()) break
                }
                val landed = audioExtractor.sampleTime
                if (landed >= 0L && abs(landed - rawStartUs) <= 450_000L) {
                    actualAudioStartUs = landed
                    audioReady = true
                } else if (landed >= 0L) {
                    audioExtractor.seekTo(rawStartUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    val fallback = audioExtractor.sampleTime
                    if (fallback >= 0L) {
                        actualAudioStartUs = fallback
                        audioReady = true
                    }
                }
            } catch (e: Exception) {
                Log.w(VIDEO_TAG, "Audio pre-seek failed: ${e.message}")
            }
        }
        val alignedStartMs = (actualAudioStartUs / 1_000L).coerceAtLeast(0L)
        val totalFrames = ((window.durationMs * chosenFps) / 1_000L).toInt().coerceAtLeast(chosenFps)

        fun drainEncoder(endOfStream: Boolean) {
            if (endOfStream) encoder.signalEndOfInputStream()
            while (true) {
                val outIndex = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                    }
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            muxerVideoTrack = muxer.addTrack(encoder.outputFormat)
                            if (audioFormat != null) {
                                muxerAudioTrack = muxer.addTrack(audioFormat)
                            }
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIndex >= 0 -> {
                        val encoded = encoder.getOutputBuffer(outIndex)
                        if (encoded != null && bufferInfo.size > 0 && muxerStarted) {
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                val exactPtsUs = (outputFrameIndex * 1_000_000L) / chosenFps
                                outputFrameIndex++
                                val cleanFlags = bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME
                                val writeInfo = MediaCodec.BufferInfo().apply {
                                    set(bufferInfo.offset, bufferInfo.size, exactPtsUs, cleanFlags)
                                }
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(muxerVideoTrack, encoded, writeInfo)
                            }
                        }
                        encoder.releaseOutputBuffer(outIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }
        }

        try {
            for (frame in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val songPosMs = alignedStartMs + (frame * 1_000L) / chosenFps
                val canvas = inputSurface.lockHardwareCanvas()
                try {
                    renderer.draw(canvas, VIDEO_W, VIDEO_H, songPosMs)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainEncoder(endOfStream = false)
                if (frame % 6 == 0 || frame == totalFrames - 1) {
                    val f = (frame + 1).toFloat() / totalFrames.toFloat()
                    onProgress("Rendering video...", 0.28f + f * 0.64f)
                }
            }
            drainEncoder(endOfStream = true)

            var wroteAudio = false
            var audioSamples = 0
            if (muxerStarted && audioReady && audioExtractor != null && audioTrackIndex >= 0 && muxerAudioTrack >= 0) {
                onProgress("Adding audio...", 0.94f)
                val maxDurUs = window.durationMs * 1_000L
                val endUs = actualAudioStartUs + maxDurUs

                val sampleBuf = ByteBuffer.allocate(256 * 1024)
                val sampleInfo = MediaCodec.BufferInfo()
                while (true) {
                    coroutineContext.ensureActive()
                    val size = audioExtractor.readSampleData(sampleBuf, 0)
                    if (size < 0) break
                    val sampleTimeUs = audioExtractor.sampleTime
                    if (sampleTimeUs < 0L || sampleTimeUs > endUs) break
                    val relPtsUs = (sampleTimeUs - actualAudioStartUs).coerceAtLeast(0L)
                    if (relPtsUs > maxDurUs) break
                    sampleInfo.set(
                        0,
                        size,
                        relPtsUs,
                        audioExtractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC,
                    )
                    muxer.writeSampleData(muxerAudioTrack, sampleBuf, sampleInfo)
                    wroteAudio = true
                    audioSamples++
                    audioExtractor.advance()
                }
            }

            Log.d(
                VIDEO_TAG,
                "Exported 9:16 MP4: dur=${window.durationMs}ms fps=$chosenFps frames=$outputFrameIndex audioSamples=$audioSamples",
            )

            onProgress("Finalizing...", 1f)
            runCatching { muxer.stop() }
            runCatching { muxer.release() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface.release() }
            runCatching { audioExtractor?.release() }
            renderer.release()

            return@withContext if (outFile.exists() && outFile.length() > 1_024L) {
                LyricVideoResult(file = outFile, hasAudio = wroteAudio, durationMs = window.durationMs)
            } else null
        } catch (t: Throwable) {
            runCatching { muxer.release() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface.release() }
            runCatching { audioExtractor?.release() }
            renderer.release()
            throw t
        }
    } catch (e: Exception) {
        Log.e(VIDEO_TAG, "Lyric video export failed: ${e.message}", e)
        return@withContext null
    } finally {
        runCatching { tempAudioFile.delete() }
    }
}

private fun configureVideoEncoder(): Pair<MediaCodec, Int> {
    val candidates = listOf(
        VIDEO_FPS_HIGH to VIDEO_BITRATE_60,
        VIDEO_FPS_FALLBACK to VIDEO_BITRATE_30,
    )
    var lastError: Throwable? = null
    for ((fps, bitrate) in candidates) {
        var created: MediaCodec? = null
        try {
            val c = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            created = c
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, VIDEO_W, VIDEO_H).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
                }
            }
            c.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            return c to fps
        } catch (t: Throwable) {
            lastError = t
            runCatching { created?.release() }
        }
    }
    throw lastError ?: IllegalStateException("No H.264 encoder available")
}

private fun downloadAudioToFile(
    url: String,
    headers: Map<String, String>,
    dest: File,
    onFraction: (Float) -> Unit,
): Boolean = runCatching {
    if (dest.exists()) dest.delete()
    var totalLen = -1L
    var downloaded = 0L
    FileOutputStream(dest).use { out ->
        while (downloaded < MAX_DOWNLOAD_BYTES) {
            val end = downloaded + RANGE_CHUNK_BYTES - 1L
            val req = Request.Builder()
                .url(url)
                .header("Range", "bytes=$downloaded-$end")
                .apply { headers.forEach { (k, v) -> header(k, v) } }
                .build()
            var gotBytes = 0
            var reachedEnd = false
            Http.transportClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) {
                    if (downloaded == 0L) return false
                    reachedEnd = true
                } else {
                    if (totalLen < 0L) {
                        val cr = resp.header("Content-Range")
                        totalLen = cr?.substringAfter('/')?.toLongOrNull()
                            ?: resp.body.contentLength().takeIf { it > 0L } ?: -1L
                    }
                    val stream = resp.body.byteStream()
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        gotBytes += n
                    }
                    downloaded += gotBytes
                    if (totalLen > 0L) {
                        onFraction((downloaded.toFloat() / totalLen.toFloat()).coerceIn(0f, 1f))
                        if (downloaded >= totalLen) reachedEnd = true
                    } else if (gotBytes < RANGE_CHUNK_BYTES / 2L) {
                        reachedEnd = true
                    }
                }
            }
            if (reachedEnd || gotBytes == 0) break
        }
    }
    dest.exists() && dest.length() > 8_192L
}.getOrDefault(false)

suspend fun shareVideoFile(context: Context, file: File, song: Song) = withContext(Dispatchers.IO) {
    val uri = runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull() ?: return@withContext
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "${song.title} — ${song.artistName}")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    withContext(Dispatchers.Main) {
        runCatching {
            context.startActivity(
                Intent.createChooser(intent, "Share lyric video")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

suspend fun saveVideoToGallery(context: Context, file: File, title: String): Boolean =
    withContext(Dispatchers.IO) {
        val safeName = title.replace(Regex("""[^a-zA-Z0-9_-]+"""), "_").take(32).ifBlank { "track" }
        val fileName = "Saturn_${safeName}_${System.currentTimeMillis()}.mp4"
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Saturn")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { it.copyTo(out) }
                } ?: return@runCatching false
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    "Saturn",
                ).apply { mkdirs() }
                file.copyTo(File(dir, fileName), overwrite = true)
                true
            }
        }.getOrDefault(false)
    }
