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
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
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

    val startMs = (lines.first().timeMs - 320L).coerceAtLeast(0L)
    val rawEnd = (ends.last() + 580L).coerceAtLeast(startMs + MIN_CLIP_MS)
    val maxCap = if (songDurationMs > 0L) minOf(startMs + MAX_CLIP_MS, songDurationMs) else startMs + MAX_CLIP_MS
    val endMs = rawEnd.coerceAtMost(maxCap.coerceAtLeast(startMs + MIN_CLIP_MS))
    return LyricClipWindow(startMs = startMs, endMs = endMs, lines = lines, lineEndMs = ends)
}

/**
 * Zero-allocation-per-frame floating-card frame renderer shared by BOTH the live preview
 * and the hardware 60fps H.264 MP4 exporter!
 *
 * Features:
 * - Solid 9:16 artwork-colored Story backdrop + centered rounded floating card
 * - Center-cropped 1:1 artwork + vertically centered Title & Artist
 * - Smooth line-by-line + letter-by-letter feathered sweep (real glyph X position!)
 * - Supports UNLIMITED lines (smooth internal auto-scroll when taller than the card!)
 * - Real Saturn app logo + "Saturn" wordmark at bottom-left
 */
internal class LyricCardFrameRenderer(
    context: Context,
    private val song: Song,
    private val window: LyricClipWindow,
    private val theme: LyricCardTheme,
    private val artwork: Bitmap?,
    private val appLogo: Bitmap?,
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
    private val dimAlpha = if (theme == LyricCardTheme.LIGHT) 0.34f else 0.40f
    private val sungAlpha = if (theme == LyricCardTheme.LIGHT) 0.78f else 0.86f

    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.cardBg }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(AColor.BLACK, if (theme == LyricCardTheme.LIGHT) 26 else 70)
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
    private var featherPx = 42f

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
        val cardMarginX = 90f * sx
        val cardW = w - cardMarginX * 2f
        val padX = 76f * sx
        val artSize = 148f * sx
        val topPad = 76f * sx
        val headerToLyrics = 68f * sx
        val lyricsToLogo = 72f * sx
        val logoSize = 54f * sx
        val bottomPad = 68f * sx
        val maxCardH = h * 0.72f
        val fixedVertical = topPad + artSize + headerToLyrics + lyricsToLogo + logoSize + bottomPad
        val maxLyricsH = (maxCardH - fixedVertical).coerceAtLeast(160f * sx)
        val contentW = (cardW - padX * 2f).toInt().coerceAtLeast(100)

        cardRadius = 32f * sx
        artRadius = 14f * sx

        // Auto-size cleanly for 1..N lines; if > maxLyricsH even at 32px scaled,
        // keep readable size and enable smooth internal scrolling inside the card!
        var chosenSize = 54f * sx
        val minReadable = 32f * sx
        var gapPx = chosenSize * 0.28f
        while (chosenSize >= minReadable) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colors.primaryText
                textSize = chosenSize
                typeface = poppinsBold
                letterSpacing = -0.02f
            }
            gapPx = chosenSize * 0.28f
            val layouts = window.lines.map { line ->
                val isJoining = line.text.any { ch ->
                    val code = ch.code
                    code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x0900..0x0D7F
                }
                StaticLayout.Builder.obtain(line.text, 0, line.text.length, tp, contentW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, if (isJoining) 1.20f else 1.08f)
                    .setIncludePad(false)
                    .build()
            }
            val sumH = layouts.sumOf { it.height } + (layouts.size - 1).coerceAtLeast(0) * gapPx
            lineLayouts = layouts
            totalLyricsH = sumH
            if (sumH <= maxLyricsH) break
            chosenSize -= 2f * sx
        }

        val tops = FloatArray(lineLayouts.size)
        var cursor = 0f
        lineLayouts.forEachIndexed { idx, layout ->
            tops[idx] = cursor
            cursor += layout.height + gapPx
        }
        lineTops = tops

        lyricsClipH = totalLyricsH.coerceAtMost(maxLyricsH)
        val cardH = (fixedVertical + lyricsClipH).coerceIn(580f * sx, maxCardH)
        val cardTop = (h - cardH) / 2f
        cardRect.set(cardMarginX, cardTop, cardMarginX + cardW, cardTop + cardH)
        shadowRect.set(cardRect.left + 2f * sx, cardRect.top + 12f * sx, cardRect.right - 2f * sx, cardRect.bottom + 18f * sx)

        val artLeft = cardRect.left + padX
        val artTop = cardRect.top + topPad
        artRect.set(artLeft, artTop, artLeft + artSize, artTop + artSize)
        lyricsLeft = cardRect.left + padX
        lyricsTop = artRect.bottom + headerToLyrics

        val logoLeft = cardRect.left + padX
        val logoTop = cardRect.bottom - bottomPad - logoSize
        logoRect.set(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize)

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

        // Pre-build reusable feathered horizontal sweep shader (zero per-frame alloc!)
        featherPx = (52f * sx).coerceAtLeast(18f)
        val dimColor = ColorUtils.setAlphaComponent(colors.primaryText, (dimAlpha * 255f).toInt())
        sweepShader = LinearGradient(
            0f, 0f, featherPx, 0f,
            colors.primaryText, dimColor,
            Shader.TileMode.CLAMP,
        )
        currentScrollY = 0f
    }

    fun draw(canvas: Canvas, width: Int, height: Int, songPosMs: Long) {
        ensureLayout(width, height)
        val sweep = sweepShader

        // 1) Solid 9:16 outer Story background
        canvas.drawColor(colors.outerBg)

        // 2) Soft shadow + centered rounded floating card
        canvas.drawRoundRect(shadowRect, cardRadius, cardRadius, shadowPaint)
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardPaint)

        // 3) Center-cropped 1:1 album artwork
        if (scaledArt != null) {
            canvas.drawRoundRect(artRect, artRadius, artRadius, artPaint)
        } else {
            canvas.drawRoundRect(artRect, artRadius, artRadius, placeholderArtPaint)
        }

        // 4) Vertically centered Title & Artist
        canvas.drawText(titleText, textLeft, titleBase, titlePaint)
        canvas.drawText(artistText, textLeft, artistBase, artistPaint)

        // 5) Compute smooth auto-scroll offset if user selected many lines exceeding card height!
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

        // 6) Smooth line-by-line + letter-by-letter feathered sweep animation inside clipped card area
        canvas.save()
        canvas.clipRect(lyricsLeft - 8f, lyricsTop - 6f, cardRect.right - (lyricsLeft - cardRect.left) + 8f, lyricsTop + lyricsClipH + 6f)

        lineLayouts.forEachIndexed { idx, layout ->
            val line = window.lines[idx]
            val start = line.timeMs
            val end = window.lineEndMs[idx].coerceAtLeast(start + 300L)
            val span = (end - start).coerceAtLeast(300L).toFloat()

            val drawY = lyricsTop + lineTops[idx] - currentScrollY
            if (drawY + layout.height < lyricsTop - 20f || drawY > lyricsTop + lyricsClipH + 20f) {
                return@forEachIndexed
            }

            val isBefore = songPosMs < start
            val isAfter = songPosMs >= end
            val isActive = !isBefore && !isAfter
            val tp = layout.paint

            canvas.save()
            canvas.translate(lyricsLeft, drawY)

            if (!isActive || sweep == null) {
                tp.shader = null
                tp.color = colors.primaryText
                val a = if (isAfter) sungAlpha else dimAlpha
                tp.alpha = (a * 255f).toInt().coerceIn(0, 255)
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
                    // Non-overlapping midpoint bounds so zero horizontal seam lines ever appear across glyphs.
                    val clipTop = if (vl == 0) rawTop - 8f else (layout.getLineBottom(vl - 1).toFloat() + rawTop) * 0.5f
                    val clipBot = if (vl == layout.lineCount - 1) rawBot + 8f else (rawBot + layout.getLineTop(vl + 1).toFloat()) * 0.5f
                    val leftX = layout.getLineLeft(vl)
                    val rightX = layout.getLineRight(vl)

                    canvas.save()
                    canvas.clipRect(-8f, clipTop, layout.width + 8f, clipBot)
                    when {
                        revealedChars >= le || revealedChars >= textLen -> {
                            tp.shader = null
                            tp.color = colors.primaryText
                            tp.alpha = 255
                        }
                        revealedChars <= ls -> {
                            tp.shader = null
                            tp.color = colors.primaryText
                            tp.alpha = (dimAlpha * 255f).toInt()
                        }
                        else -> {
                            val cutX = charXPosition(layout, revealedChars, ls, le, leftX, rightX, line.isWordSynced)
                            val rowWidth = (rightX - leftX).coerceAtLeast(1f)
                            val prog = ((cutX - leftX) / rowWidth).coerceIn(0f, 1f)
                            val sweepEnd = cutX + featherPx * (1f - prog)
                            sweepMatrix.setTranslate(sweepEnd - featherPx, 0f)
                            sweep.setLocalMatrix(sweepMatrix)
                            tp.shader = sweep
                            tp.alpha = 255
                        }
                    }
                    layout.draw(canvas)
                    canvas.restore()
                }
                tp.shader = null
            }
            canvas.restore()
        }
        canvas.restore()

        // 7) Real Saturn app logo + "Saturn" wordmark at bottom-left
        if (scaledLogo != null) {
            canvas.drawRoundRect(logoRect, logoRect.width() / 2f, logoRect.width() / 2f, logoPaint)
        } else {
            val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.primaryText }
            canvas.drawCircle(logoRect.centerX(), logoRect.centerY(), logoRect.width() * 0.42f, disc)
        }
        canvas.drawText("Saturn", logoRect.right + (16f * (width / 1080f)), brandBase, brandPaint)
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

        val renderer = LyricCardFrameRenderer(context, song, window, theme, artwork, appLogo)
        val totalFrames = ((window.durationMs * chosenFps) / 1_000L).toInt().coerceAtLeast(chosenFps)
        val bufferInfo = MediaCodec.BufferInfo()
        var outputFrameIndex = 0L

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
                val songPosMs = window.startMs + (frame * 1_000L) / chosenFps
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
            if (muxerStarted && audioExtractor != null && audioTrackIndex >= 0 && muxerAudioTrack >= 0) {
                onProgress("Adding audio...", 0.94f)
                val startUs = window.startMs * 1_000L
                val maxDurUs = window.durationMs * 1_000L
                val endUs = startUs + maxDurUs
                audioExtractor.selectTrack(audioTrackIndex)
                audioExtractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

                val sampleBuf = ByteBuffer.allocate(256 * 1024)
                val sampleInfo = MediaCodec.BufferInfo()
                var basePtsUs = -1L
                while (true) {
                    coroutineContext.ensureActive()
                    val size = audioExtractor.readSampleData(sampleBuf, 0)
                    if (size < 0) break
                    val sampleTimeUs = audioExtractor.sampleTime
                    if (sampleTimeUs < 0L || sampleTimeUs > endUs) break
                    if (sampleTimeUs >= startUs - 40_000L) {
                        if (basePtsUs < 0L) basePtsUs = sampleTimeUs
                        val relPtsUs = (sampleTimeUs - basePtsUs).coerceAtLeast(0L)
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
                    }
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
