package com.music.saturn.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource

/** True when the user has enabled Liquid Glass in Settings > Appearance. */
val LocalGlassEnabled = staticCompositionLocalOf { true }

/** Shared HazeState capturing the scrolling app background behind floating glass surfaces. */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Registers the receiver as the live backdrop source sampled by floating glass surfaces.
 * Completely bypassed when Liquid Glass is OFF (zero recording/GPU overhead).
 */
fun Modifier.saturnGlassSource(hazeState: HazeState?): Modifier = composed {
    if (!LocalGlassEnabled.current || hazeState == null) this
    else this.hazeSource(hazeState)
}

/**
 * Apple Music / BitChord-grade frosted glassmorphism:
 * - Deep GPU-accelerated Gaussian `hazeBlur` (26 dp by default) melts background text and
 *   sharp edges into creamy bokeh while preserving rich color bloom underneath.
 * - Balanced frosted tint + soft inner top sheen + curved dual-stop specular rim border.
 * - Automatically falls back to a crisp solid surface with zero GPU cost when OFF.
 */
fun Modifier.saturnLiquidGlass(
    shape: Shape = CircleShape,
    elevation: Dp = 14.dp,
    darkModeOverride: Boolean? = null,
    tintAlphaDark: Float = 0.46f,
    tintAlphaLight: Float = 0.48f,
    blurRadius: Dp = 26.dp,
    solidDarkColor: Color? = null,
    solidLightColor: Color = Color(0xFFFFFFFF),
    hazeStateOverride: HazeState? = null,
): Modifier = composed {
    val glassEnabled = LocalGlassEnabled.current
    val hazeState = hazeStateOverride ?: LocalHazeState.current
    val isDark = darkModeOverride ?: (MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val themeSurface = MaterialTheme.colorScheme.surfaceContainer

    if (glassEnabled && hazeState != null) {
        val blurStyle = remember(blurRadius) {
            HazeBlurStyle {
                blurRadius(blurRadius)
            }
        }
        val frostedTint = if (isDark) {
            themeSurface.copy(alpha = tintAlphaDark)
        } else {
            Color(0xFFFFFFFF).copy(alpha = tintAlphaLight)
        }
        val innerSheen = Brush.verticalGradient(
            if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.02f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.09f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.06f),
                    Color.Transparent,
                    Color.White.copy(alpha = 0.14f),
                )
            },
        )
        val specularRim = Brush.verticalGradient(
            if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.44f),
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.26f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color.White.copy(alpha = 0.36f),
                    Color.White.copy(alpha = 0.78f),
                )
            },
        )
        this
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.50f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.58f else 0.18f),
            )
            .clip(shape)
            .hazeBlur(
                input = HazeInput.Sources(hazeState),
                style = blurStyle,
            )
            .background(frostedTint)
            .background(innerSheen)
            .border(width = 0.95.dp, brush = specularRim, shape = shape)
    } else {
        val solidBg = if (isDark) (solidDarkColor ?: themeSurface) else solidLightColor
        val rimColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.09f)
        this
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.18f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.60f else 0.22f),
            )
            .clip(shape)
            .background(solidBg)
            .border(0.75.dp, rimColor, shape)
    }
}

/**
 * Convenience surface for translucent frosted circular controls over full-bleed player artwork.
 */
@Composable
fun glassControlTint(isDark: Boolean, fallback: Color): Color =
    if (LocalGlassEnabled.current) {
        if (isDark) Color.Black.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.42f)
    } else fallback
