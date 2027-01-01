package com.brahmadeo.supertonic.tts.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.brahmadeo.supertonic.tts.R

/** EchoReaderTAT, 5.0: the titles are set in Alegreya, a face drawn for books; its figures sit in the line like letters. */
val BookFace = FontFamily(Font(R.font.alegreya_regular), Font(R.font.alegreya_bold, FontWeight.Bold), Font(R.font.alegreya_extrabold, FontWeight.ExtraBold))
/** …and everything else in Alegreya Sans, its sister: the same hand, no serifs. */
val HandFace = FontFamily(Font(R.font.alegreya_sans_regular), Font(R.font.alegreya_sans_medium, FontWeight.Medium), Font(R.font.alegreya_sans_bold, FontWeight.Bold))

/**
 * The whole type scale set by hand. The sizes are a step larger than usual ones: these letters are small in their size.
 * Figures in the interface are as tall as capitals («0 из 161» must not read as «o»); line heights about 1.3–1.45.
 */
private fun style(size: Double, line: Int, weight: FontWeight, face: FontFamily = HandFace, spacing: Double = 0.0) = TextStyle(
    fontFamily = face, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp, fontFeatureSettings = "lnum"
)

val Typography = Typography(
    displayLarge = style(56.0, 60, FontWeight.Bold, BookFace, -0.6),
    displayMedium = style(46.0, 50, FontWeight.Bold, BookFace, -0.4),
    displaySmall = style(38.0, 44, FontWeight.Bold, BookFace, -0.2),
    headlineLarge = style(33.0, 39, FontWeight.Bold, BookFace, -0.1),
    headlineMedium = style(28.0, 34, FontWeight.Bold, BookFace),
    headlineSmall = style(25.0, 31, FontWeight.Bold, BookFace),
    titleLarge = style(23.0, 29, FontWeight.Bold, BookFace),
    titleMedium = style(18.5, 24, FontWeight.Bold),
    titleSmall = style(16.5, 21, FontWeight.Bold),
    bodyLarge = style(17.5, 25, FontWeight.Normal),
    bodyMedium = style(15.8, 21, FontWeight.Normal),
    bodySmall = style(13.6, 18, FontWeight.Normal),
    labelLarge = style(15.8, 20, FontWeight.Medium),
    labelMedium = style(13.8, 17, FontWeight.Medium, spacing = 0.1),
    labelSmall = style(12.6, 16, FontWeight.Medium, spacing = 0.1)
)
