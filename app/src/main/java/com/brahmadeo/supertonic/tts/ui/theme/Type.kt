package com.brahmadeo.supertonic.tts.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * EchoReaderTAT: the whole type scale set by hand (before, half of it was Material's defaults, so sizes and
 * spacing jumped from screen to screen). Three weights only — Normal for reading, Medium for labels,
 * SemiBold for titles; letter spacing near zero (0.5 sp on body text made the lines look loose and «jumpy»);
 * line heights on a 4 sp grid, about 1.4–1.5 of the size for text that is read.
 */
private fun style(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp
)

val Typography = Typography(
    displayLarge = style(52, 60, FontWeight.Normal, -0.5),
    displayMedium = style(42, 50, FontWeight.Normal),
    displaySmall = style(34, 42, FontWeight.Normal),
    headlineLarge = style(30, 38, FontWeight.SemiBold),
    headlineMedium = style(26, 34, FontWeight.SemiBold),
    headlineSmall = style(22, 30, FontWeight.SemiBold),
    titleLarge = style(20, 28, FontWeight.SemiBold),
    titleMedium = style(17, 24, FontWeight.SemiBold, 0.1),
    titleSmall = style(15, 20, FontWeight.Medium, 0.1),
    bodyLarge = style(16, 24, FontWeight.Normal, 0.15),
    bodyMedium = style(14, 20, FontWeight.Normal, 0.15),
    bodySmall = style(12, 16, FontWeight.Normal, 0.2),
    labelLarge = style(14, 20, FontWeight.Medium, 0.1),
    labelMedium = style(12, 16, FontWeight.Medium, 0.3),
    labelSmall = style(11, 16, FontWeight.Medium, 0.3)
)
