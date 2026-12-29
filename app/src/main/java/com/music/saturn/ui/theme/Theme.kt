package com.music.saturn.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.music.saturn.settings.ThemeMode

/** True when ThemeMode.DYNAMIC is active so screens can let the root ambient artwork glow show through. */
val LocalDynamicThemeActive = staticCompositionLocalOf { false }

private val SaturnShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun SaturnTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    glassEnabled: Boolean = true,
    accentSeed: Color = DefaultAccent,
    hasDynamicArtwork: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDynamic = themeMode == ThemeMode.DYNAMIC
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.DYNAMIC -> true
    }

    val rawDynamicBg = if (isDynamic) {
        if (hasDynamicArtwork) {
            dynamicBackgroundFor(accentSeed)
        } else {
            Color(0xFF0C0D12)
        }
    } else {
        AppleDarkBg
    }
    val smoothDynamicBg by animateColorAsState(
        targetValue = rawDynamicBg,
        animationSpec = tween(durationMillis = 700),
        label = "saturnDynamicBg",
    )
    val dynamicSurface = lerp(smoothDynamicBg, Color.White, 0.115f)
    val dynamicBar = lerp(smoothDynamicBg, Color.Black, 0.22f)
    val dynamicElevated = lerp(smoothDynamicBg, Color.White, 0.175f)
    val dynamicHighest = lerp(smoothDynamicBg, Color.White, 0.24f)
    val dynamicDivider = Color.White.copy(alpha = 0.14f)
    val dynamicMuted = Color.White.copy(alpha = 0.78f)

    // Monochrome Apple Music-inspired neutrals: pure White accent in dark/dynamic mode, pure Black in light mode.
    val smoothAccent = if (darkTheme) Color.White else Color.Black
    val smoothAmbient = when {
        isDynamic -> dynamicSurface
        darkTheme -> AppleDarkSurface
        else -> AppleLightSurface
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
    }

    val scheme = when {
        isDynamic -> SaturnDarkColorScheme.copy(
            primary = Color.White,
            onPrimary = Color.Black,
            secondary = Color.White,
            onSecondary = Color.Black,
            tertiary = Color.White,
            background = smoothDynamicBg,
            surface = smoothDynamicBg,
            surfaceVariant = dynamicSurface,
            onSurfaceVariant = dynamicMuted,
            surfaceBright = dynamicHighest,
            surfaceDim = dynamicBar,
            surfaceContainerLowest = smoothDynamicBg,
            surfaceContainerLow = dynamicBar,
            surfaceContainer = dynamicSurface,
            surfaceContainerHigh = dynamicElevated,
            surfaceContainerHighest = dynamicHighest,
            secondaryContainer = dynamicElevated,
            outlineVariant = dynamicDivider,
            scrim = Color.Black,
        )
        darkTheme -> SaturnDarkColorScheme.copy(
            primary = Color.White,
            onPrimary = Color.Black,
            secondary = Color.White,
            onSecondary = Color.Black,
            tertiary = Color.White,
            secondaryContainer = Color(0xFF242429),
        )
        else -> SaturnLightColorScheme.copy(
            primary = Color.Black,
            onPrimary = Color.White,
            secondary = Color.Black,
            onSecondary = Color.White,
            tertiary = Color.Black,
            secondaryContainer = Color(0xFFE7E7EC),
        )
    }

    CompositionLocalProvider(
        LocalDynamicAccent provides smoothAccent,
        LocalAmbientSurface provides smoothAmbient,
        LocalGlassEnabled provides glassEnabled,
        LocalDynamicThemeActive provides isDynamic,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = SaturnTypography,
            shapes = SaturnShapes,
            content = content,
        )
    }
}

/**
 * Computes a deep, jewel-toned Dynamic background color so cards, artwork, and crisp white text
 * stand out cleanly ("ubhar ke dikhein") without washing out monochrome covers into flat gray.
 */
private fun dynamicBackgroundFor(seed: Color): Color {
    val argb = android.graphics.Color.argb(
        255,
        (seed.red * 255f).toInt().coerceIn(0, 255),
        (seed.green * 255f).toInt().coerceIn(0, 255),
        (seed.blue * 255f).toInt().coerceIn(0, 255),
    )
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(argb, hsv)
    val sat = hsv[1]
    return if (sat < 0.24f) {
        // Monochrome / B&W covers stay sleek deep obsidian-graphite instead of washed flat gray.
        Color(0xFF141519)
    } else {
        hsv[1] = (sat * 1.12f).coerceIn(0.42f, 0.78f)
        hsv[2] = 0.22f
        Color(android.graphics.Color.HSVToColor(hsv))
    }
}

/** MaterialTheme convenience for the current theme's foreground color. */
@Composable
fun MaterialTheme.contentColor(): Color = colorScheme.onBackground

@Composable
fun MaterialTheme.mutedContentColor(): Color = colorScheme.onSurfaceVariant
