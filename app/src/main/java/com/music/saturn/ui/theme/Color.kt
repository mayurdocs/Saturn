package com.music.saturn.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Authentic Apple Music iOS Dark & Light neutral palettes (using monochrome white/black accent, no pink).
val AppleDarkBg = Color(0xFF000000)
val AppleDarkSurface = Color(0xFF1C1C1E)
val AppleDarkBar = Color(0xFF121214)
val AppleDarkElevated = Color(0xFF2C2C2E)
val AppleDarkHighest = Color(0xFF3A3A3C)
val AppleDarkDivider = Color(0xFF2E2E32)
val AppleDarkMuted = Color(0xFF8E8E93)

val AppleLightBg = Color(0xFFFFFFFF)
val AppleLightSurface = Color(0xFFF2F2F7)
val AppleLightBar = Color(0xFFF8F8FA)
val AppleLightElevated = Color(0xFFE5E5EA)
val AppleLightHighest = Color(0xFFD1D1D6)
val AppleLightDivider = Color(0xFFD1D1D6)
val AppleLightMuted = Color(0xFF6E6E73)

val PureWhite = Color(0xFFFFFFFF)
val PureBlack = Color(0xFF000000)

val SaturnDarkColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    primaryContainer = AppleDarkElevated,
    onPrimaryContainer = PureWhite,
    secondary = PureWhite,
    onSecondary = PureBlack,
    secondaryContainer = Color(0xFF242426),
    onSecondaryContainer = PureWhite,
    tertiary = PureWhite,
    onTertiary = PureBlack,
    tertiaryContainer = AppleDarkElevated,
    onTertiaryContainer = PureWhite,
    background = AppleDarkBg,
    onBackground = PureWhite,
    surface = AppleDarkBg,
    onSurface = PureWhite,
    surfaceVariant = AppleDarkSurface,
    onSurfaceVariant = AppleDarkMuted,
    surfaceTint = Color.Transparent,
    surfaceBright = AppleDarkHighest,
    surfaceDim = AppleDarkBg,
    surfaceContainerLowest = AppleDarkBg,
    surfaceContainerLow = Color(0xFF0E0E10),
    surfaceContainer = AppleDarkSurface,
    surfaceContainerHigh = AppleDarkBar,
    surfaceContainerHighest = AppleDarkElevated,
    inverseSurface = PureWhite,
    inverseOnSurface = PureBlack,
    inversePrimary = PureBlack,
    outline = Color(0xFF48484A),
    outlineVariant = AppleDarkDivider,
    scrim = PureBlack,
    error = Color(0xFFFF453A),
    onError = PureWhite,
    errorContainer = Color(0xFF3A1614),
    onErrorContainer = Color(0xFFFFDAD6),
)

val SaturnLightColorScheme = lightColorScheme(
    primary = PureBlack,
    onPrimary = PureWhite,
    primaryContainer = AppleLightSurface,
    onPrimaryContainer = PureBlack,
    secondary = PureBlack,
    onSecondary = PureWhite,
    secondaryContainer = AppleLightElevated,
    onSecondaryContainer = PureBlack,
    tertiary = PureBlack,
    onTertiary = PureWhite,
    tertiaryContainer = AppleLightElevated,
    onTertiaryContainer = PureBlack,
    background = AppleLightBg,
    onBackground = PureBlack,
    surface = AppleLightBg,
    onSurface = PureBlack,
    surfaceVariant = AppleLightSurface,
    onSurfaceVariant = AppleLightMuted,
    surfaceTint = Color.Transparent,
    surfaceBright = AppleLightBg,
    surfaceDim = AppleLightElevated,
    surfaceContainerLowest = AppleLightBg,
    surfaceContainerLow = AppleLightBar,
    surfaceContainer = AppleLightSurface,
    surfaceContainerHigh = AppleLightElevated,
    surfaceContainerHighest = AppleLightElevated,
    inverseSurface = PureBlack,
    inverseOnSurface = PureWhite,
    inversePrimary = PureWhite,
    outline = Color(0xFFC6C6C8),
    outlineVariant = AppleLightDivider,
    scrim = PureBlack,
    error = Color(0xFFFF3B30),
    onError = PureWhite,
    errorContainer = Color(0xFFFFE5E5),
    onErrorContainer = Color(0xFF410002),
)
