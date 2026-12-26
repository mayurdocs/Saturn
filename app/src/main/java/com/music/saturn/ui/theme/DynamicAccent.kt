package com.music.saturn.ui.theme

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.artworkAt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Default accent shown before any track artwork is loaded. */
val DefaultAccent = Color(0xFFFF0033)
val DefaultAmbient = Color(0xFF2B1218)

/** Smoothly animated dominant accent color derived from the currently playing song's artwork. */
val LocalDynamicAccent = compositionLocalOf { DefaultAccent }

/** Smoothly animated darkened ambient wash derived from the currently playing song's artwork. */
val LocalAmbientSurface = compositionLocalOf { DefaultAmbient }

/** High-contrast vibrant accent suitable for dark obsidian surfaces. */
fun accentForDark(base: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgbInt(), hsv)
    hsv[1] = (hsv[1] * 1.15f).coerceIn(0.45f, 0.85f)
    hsv[2] = hsv[2].coerceIn(0.76f, 0.98f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** Deepened legible accent suitable for pure light surfaces. */
fun accentForLight(base: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgbInt(), hsv)
    hsv[1] = (hsv[1] * 1.2f).coerceIn(0.55f, 0.92f)
    hsv[2] = hsv[2].coerceIn(0.38f, 0.58f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** Deep atmospheric surface tint derived from the artwork for top gradients & player canvas. */
fun ambientSurfaceFor(base: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgbInt(), hsv)
    hsv[1] = (hsv[1] * 1.05f).coerceIn(0.28f, 0.72f)
    hsv[2] = hsv[2].coerceIn(0.22f, 0.42f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** Extracts a vibrant, hue-clustered dominant color from the playing song's cover art. */
suspend fun extractDynamicAccent(
    context: Context,
    artworkUrl: String?,
    artworkRes: Int,
): Color? = withContext(Dispatchers.IO) {
    val model: Any = artworkUrl?.takeIf { it.isNotBlank() }?.let { it.artworkAt(CARD_ART_PX) ?: it } ?: artworkRes
    val request = ImageRequest.Builder(context)
        .data(model)
        .size(64)
        .allowHardware(false)
        .build()
    val result = runCatching { SingletonImageLoader.get(context).execute(request) }.getOrNull()
        ?: return@withContext null
    val bitmap: Bitmap = runCatching { result.image?.toBitmap() }.getOrNull()
        ?: return@withContext null

    // Bucket hues into 12 bins (30° each) weighted by saturation & mid-tone luminance so
    // complementary covers don't average out into muddy brown/gray!
    val bins = 12
    val weightBin = FloatArray(bins)
    val rBin = FloatArray(bins)
    val gBin = FloatArray(bins)
    val bBin = FloatArray(bins)
    val step = maxOf(1, minOf(bitmap.width, bitmap.height) / 18)
    val hsv = FloatArray(3)

    for (y in 0 until bitmap.height step step) {
        for (x in 0 until bitmap.width step step) {
            val px = bitmap.getPixel(x, y)
            val r = android.graphics.Color.red(px)
            val g = android.graphics.Color.green(px)
            val b = android.graphics.Color.blue(px)
            android.graphics.Color.RGBToHSV(r, g, b, hsv)
            val sat = hsv[1]
            val lum = hsv[2]
            if (sat < 0.14f || lum < 0.12f || lum > 0.94f) continue
            val idx = ((hsv[0] / 30f).toInt()).coerceIn(0, bins - 1)
            val w = sat * sat * (1f - kotlin.math.abs(lum - 0.55f) * 0.7f)
            weightBin[idx] += w
            rBin[idx] += r * w
            gBin[idx] += g * w
            bBin[idx] += b * w
        }
    }

    var bestIdx = -1
    var bestW = 0f
    for (i in 0 until bins) {
        if (weightBin[i] > bestW) {
            bestW = weightBin[i]
            bestIdx = i
        }
    }
    if (bestIdx < 0 || bestW < 0.01f) return@withContext Color(0xFF90A4AE)

    val winner = android.graphics.Color.rgb(
        (rBin[bestIdx] / bestW).toInt().coerceIn(0, 255),
        (gBin[bestIdx] / bestW).toInt().coerceIn(0, 255),
        (bBin[bestIdx] / bestW).toInt().coerceIn(0, 255),
    )
    android.graphics.Color.colorToHSV(winner, hsv)
    hsv[1] = hsv[1].coerceIn(0.48f, 0.90f)
    hsv[2] = hsv[2].coerceIn(0.62f, 0.94f)
    Color(android.graphics.Color.HSVToColor(hsv))
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255f).toInt().coerceIn(0, 255),
    (red * 255f).toInt().coerceIn(0, 255),
    (green * 255f).toInt().coerceIn(0, 255),
    (blue * 255f).toInt().coerceIn(0, 255),
)
