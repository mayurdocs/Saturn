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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.music.saturn.settings.ThemeMode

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
    accentSeed: Color = DefaultAccent,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Monochrome Apple Music-inspired neutrals: pure White accent in dark mode, pure Black in light mode.
    val smoothAccent = if (darkTheme) Color.White else Color.Black
    val smoothAmbient = if (darkTheme) AppleDarkSurface else AppleLightSurface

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

    val scheme = if (darkTheme) {
        SaturnDarkColorScheme.copy(
            primary = Color.White,
            onPrimary = Color.Black,
            secondary = Color.White,
            onSecondary = Color.Black,
            tertiary = Color.White,
            secondaryContainer = Color(0xFF242429),
        )
    } else {
        SaturnLightColorScheme.copy(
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
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = SaturnTypography,
            shapes = SaturnShapes,
            content = content,
        )
    }
}

/** MaterialTheme convenience for the current theme's foreground color. */
@Composable
fun MaterialTheme.contentColor(): Color = colorScheme.onBackground

@Composable
fun MaterialTheme.mutedContentColor(): Color = colorScheme.onSurfaceVariant
