package com.music.saturn.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.ColorUtils
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.artworkAt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

private const val MESH_GRID = 6
private const val MESH_SOURCE_PX = 48
private const val MESH_FADE_MS = 650

@Immutable
class SaturnArtworkMesh internal constructor(
    internal val image: ImageBitmap,
    internal val dominantDark: Color,
)

private val meshCache = ConcurrentHashMap<String, SaturnArtworkMesh>()

/**
 * BitChord-style true-artwork mesh backdrop:
 * Samples the real sleeve into a 6×6 grid of mean RGB cells (preserving exact color proportions
 * instead of muddy averaging), flips & rotates rows below the seam so there's no harsh reflection,
 * and draws the whole backdrop in a single hardware-accelerated bilinear Image sample.
 */
@Composable
fun BitChordArtworkBackdrop(
    artworkUrl: String?,
    artworkRes: Int,
    fallbackColor: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cacheKey = artworkUrl?.takeIf { it.isNotBlank() } ?: "res:$artworkRes"

    var targetMesh by remember(cacheKey) { mutableStateOf(meshCache[cacheKey]) }
    LaunchedEffect(cacheKey) {
        if (targetMesh != null) return@LaunchedEffect
        val loaded = loadArtworkMesh(context, artworkUrl, artworkRes, cacheKey)
        if (loaded != null) targetMesh = loaded
    }

    var shown by remember { mutableStateOf(targetMesh) }
    var incoming by remember { mutableStateOf<SaturnArtworkMesh?>(null) }
    val fade = remember { Animatable(0f) }

    LaunchedEffect(targetMesh) {
        val next = targetMesh ?: return@LaunchedEffect
        if (shown === next) return@LaunchedEffect
        if (shown == null) {
            shown = next
            return@LaunchedEffect
        }
        incoming = next
        fade.snapTo(0f)
        fade.animateTo(1f, tween(MESH_FADE_MS, easing = FastOutSlowInEasing))
        shown = next
        incoming = null
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
        drawRect(fallbackColor)

        shown?.let { mesh ->
            drawImage(
                image = mesh.image,
                dstOffset = IntOffset.Zero,
                dstSize = dstSize,
                filterQuality = FilterQuality.Medium,
            )
        }
        incoming?.let { mesh ->
            drawImage(
                image = mesh.image,
                dstOffset = IntOffset.Zero,
                dstSize = dstSize,
                alpha = fade.value.coerceIn(0f, 1f),
                filterQuality = FilterQuality.Medium,
            )
        }

        // Gentle legibility vignette so white typography & icons stay razor-sharp
        // without muddying or darkening the top seam where the artwork melts in.
        val tint = (incoming ?: shown)?.dominantDark ?: fallbackColor
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to Color.Transparent,
                0.45f to Color.Transparent,
                0.68f to tint.copy(alpha = 0.20f),
                0.88f to tint.copy(alpha = 0.36f),
                1.00f to Color.Black.copy(alpha = 0.48f),
            )
        )
    }
}

private suspend fun loadArtworkMesh(
    context: Context,
    artworkUrl: String?,
    artworkRes: Int,
    cacheKey: String,
): SaturnArtworkMesh? = withContext(Dispatchers.IO) {
    meshCache[cacheKey]?.let { return@withContext it }

    val model: Any = artworkUrl?.takeIf { it.isNotBlank() }?.let { it.artworkAt(CARD_ART_PX) ?: it } ?: artworkRes
    val request = ImageRequest.Builder(context)
        .data(model)
        .size(MESH_SOURCE_PX)
        .allowHardware(false)
        .build()
    val result = runCatching { SingletonImageLoader.get(context).execute(request) }.getOrNull()
        ?: return@withContext null
    val src: Bitmap = runCatching { result.image?.toBitmap() }.getOrNull()
        ?: return@withContext null

    val mesh = buildMesh(src)
    meshCache[cacheKey] = mesh
    mesh
}

private fun buildMesh(src: Bitmap): SaturnArtworkMesh {
    val w = src.width.coerceAtLeast(1)
    val h = src.height.coerceAtLeast(1)
    val means = Array(MESH_GRID) { IntArray(MESH_GRID) }
    val hsv = FloatArray(3)
    var rTotal = 0L; var gTotal = 0L; var bTotal = 0L; var countTotal = 0L

    for (gy in 0 until MESH_GRID) {
        val y0 = (gy * h) / MESH_GRID
        val y1 = (((gy + 1) * h) / MESH_GRID).coerceAtLeast(y0 + 1).coerceAtMost(h)
        for (gx in 0 until MESH_GRID) {
            val x0 = (gx * w) / MESH_GRID
            val x1 = (((gx + 1) * w) / MESH_GRID).coerceAtLeast(x0 + 1).coerceAtMost(w)
            var rs = 0L; var gs = 0L; var bs = 0L; var c = 0L
            for (y in y0 until y1) {
                for (x in x0 until x1) {
                    val px = src.getPixel(x, y)
                    rs += AndroidColor.red(px)
                    gs += AndroidColor.green(px)
                    bs += AndroidColor.blue(px)
                    c++
                }
            }
            val r = (rs / c.coerceAtLeast(1L)).toInt()
            val g = (gs / c.coerceAtLeast(1L)).toInt()
            val b = (bs / c.coerceAtLeast(1L)).toInt()
            // Subtle vibrancy boost & luminance ceiling so colors stay lush and deep behind white text.
            AndroidColor.RGBToHSV(r, g, b, hsv)
            hsv[1] = (hsv[1] * 1.18f).coerceIn(0f, 0.90f)
            hsv[2] = (hsv[2] * 0.86f).coerceIn(0.08f, 0.62f)
            val tuned = AndroidColor.HSVToColor(hsv)
            means[gy][gx] = tuned

            rTotal += AndroidColor.red(tuned)
            gTotal += AndroidColor.green(tuned)
            bTotal += AndroidColor.blue(tuned)
            countTotal++
        }
    }

    // Build BitChord's 6x6 flipped+rotated mesh: top matches cover hues naturally,
    // lower half rotates so vertical stripes/faces never look like an obvious mirror.
    val out = Bitmap.createBitmap(MESH_GRID, MESH_GRID, Bitmap.Config.ARGB_8888)
    for (y in 0 until MESH_GRID) {
        for (x in 0 until MESH_GRID) {
            val color = if (y < 2) {
                means[y][x]
            } else {
                // Flip vertically + rotate 90° so color proportions stay exact while breaking symmetry.
                val srcY = (MESH_GRID - 1 - x).coerceIn(0, MESH_GRID - 1)
                val srcX = (y).coerceIn(0, MESH_GRID - 1)
                means[srcY][srcX]
            }
            out.setPixel(x, y, color)
        }
    }

    val avg = AndroidColor.rgb(
        (rTotal / countTotal.coerceAtLeast(1L)).toInt().coerceIn(0, 255),
        (gTotal / countTotal.coerceAtLeast(1L)).toInt().coerceIn(0, 255),
        (bTotal / countTotal.coerceAtLeast(1L)).toInt().coerceIn(0, 255),
    )
    val darkAvg = Color(ColorUtils.blendARGB(avg, AndroidColor.BLACK, 0.55f))
    return SaturnArtworkMesh(image = out.asImageBitmap(), dominantDark = darkAvg)
}
