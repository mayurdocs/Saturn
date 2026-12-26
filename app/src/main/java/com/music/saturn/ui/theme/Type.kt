package com.music.saturn.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.music.saturn.R

/** Bundled Poppins with a system sans-serif fallback for glyphs Poppins does not cover. */
val PoppinsFamily = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
)

private fun style(
    weight: FontWeight,
    size: Int,
    lineHeight: Int,
    letterSpacing: Double = 0.0,
) = TextStyle(
    fontFamily = PoppinsFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
)

val SaturnTypography = Typography(
    displayLarge = style(FontWeight.Bold, 48, 54, -1.0),
    displayMedium = style(FontWeight.Bold, 38, 44, -0.6),
    displaySmall = style(FontWeight.SemiBold, 32, 38, -0.4),
    headlineLarge = style(FontWeight.SemiBold, 28, 34, -0.3),
    headlineMedium = style(FontWeight.SemiBold, 24, 30, -0.2),
    headlineSmall = style(FontWeight.SemiBold, 21, 27, -0.1),
    titleLarge = style(FontWeight.SemiBold, 19, 25, 0.0),
    titleMedium = style(FontWeight.SemiBold, 16, 22, 0.0),
    titleSmall = style(FontWeight.Medium, 14, 20, 0.0),
    bodyLarge = style(FontWeight.Normal, 16, 24, 0.0),
    bodyMedium = style(FontWeight.Normal, 14, 21, 0.0),
    bodySmall = style(FontWeight.Normal, 12, 18, 0.1),
    labelLarge = style(FontWeight.Medium, 14, 20, 0.1),
    labelMedium = style(FontWeight.Medium, 12, 16, 0.2),
    labelSmall = style(FontWeight.Medium, 11, 15, 0.3),
)
