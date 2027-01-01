@file:Suppress("DEPRECATION")
package com.brahmadeo.supertonic.tts.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * The app's own colours, chosen in the settings («Оформление»): as before (by the voice, or the
 * wallpaper's colours on Android 12+), warm dark brown, or indigo; dark or light as the system has
 * it, or always one of them. (The brown one people took for "built in" came from the wallpaper.)
 */
object AppTheme {
    const val AUTO = "auto"
    const val BROWN = "brown"
    const val INDIGO = "indigo"
    /** EchoReaderTAT's own calm palette — the default now */
    const val ECHO = "echo"
    const val MODE_SYSTEM = "system"
    const val MODE_DARK = "dark"
    const val MODE_LIGHT = "light"
    val style = androidx.compose.runtime.mutableStateOf(ECHO)
    val mode = androidx.compose.runtime.mutableStateOf(MODE_SYSTEM)
    @Volatile private var loaded = false

    private fun p(c: android.content.Context) = c.getSharedPreferences("SupertonicPrefs", android.content.Context.MODE_PRIVATE)

    fun load(c: android.content.Context) {
        if (loaded) return
        loaded = true
        // nothing chosen yet: EchoReaderTAT's palette; «auto» (by the voice / the wallpaper) only when chosen
        style.value = p(c).getString("app_theme", null)?.takeIf { it == BROWN || it == INDIGO || it == AUTO || it == ECHO } ?: ECHO
        mode.value = p(c).getString("app_theme_mode", MODE_SYSTEM)?.takeIf { it == MODE_DARK || it == MODE_LIGHT } ?: MODE_SYSTEM
    }

    fun setStyle(c: android.content.Context, s: String) { style.value = s; p(c).edit().putString("app_theme", s).apply() }
    fun setMode(c: android.content.Context, m: String) { mode.value = m; p(c).edit().putString("app_theme_mode", m).apply() }
}

private val BrownDarkColorScheme = darkColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFFD9A55B),
    onPrimary = androidx.compose.ui.graphics.Color(0xFF2A1D0E),
    secondary = androidx.compose.ui.graphics.Color(0xFFCBB59A),
    tertiary = androidx.compose.ui.graphics.Color(0xFFA9C79A),
    background = androidx.compose.ui.graphics.Color(0xFF1E1A16),
    surface = androidx.compose.ui.graphics.Color(0xFF1E1A16),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFF3A322A),
    surfaceContainer = androidx.compose.ui.graphics.Color(0xFF29231E),
    secondaryContainer = androidx.compose.ui.graphics.Color(0xFF4A3A28),
    primaryContainer = androidx.compose.ui.graphics.Color(0xFF5A3F1E)
)

private val BrownLightColorScheme = lightColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFF8B5E34),
    secondary = androidx.compose.ui.graphics.Color(0xFF75604A),
    tertiary = androidx.compose.ui.graphics.Color(0xFF55704A),
    background = androidx.compose.ui.graphics.Color(0xFFF6EEDF),
    surface = androidx.compose.ui.graphics.Color(0xFFF6EEDF),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFFE8DCC6),
    surfaceContainer = androidx.compose.ui.graphics.Color(0xFFEDE2CC),
    secondaryContainer = androidx.compose.ui.graphics.Color(0xFFE6D3B5),
    primaryContainer = androidx.compose.ui.graphics.Color(0xFFF0D7B4)
)

private val EchoLightColorScheme = lightColorScheme(
    primary = EchoPrimaryLight,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = EchoPrimaryContainerLight,
    onPrimaryContainer = EchoOnPrimaryContainerLight,
    secondary = EchoSecondaryLight,
    onSecondary = androidx.compose.ui.graphics.Color.White,
    secondaryContainer = EchoSecondaryContainerLight,
    onSecondaryContainer = EchoOnSecondaryContainerLight,
    tertiary = EchoTertiaryLight,
    onTertiary = androidx.compose.ui.graphics.Color.White,
    tertiaryContainer = EchoTertiaryContainerLight,
    onTertiaryContainer = EchoOnTertiaryContainerLight,
    background = EchoBackgroundLight,
    onBackground = EchoOnBackgroundLight,
    surface = EchoBackgroundLight,
    onSurface = EchoOnBackgroundLight,
    surfaceVariant = EchoSurfaceVariantLight,
    onSurfaceVariant = EchoOnSurfaceVariantLight,
    surfaceContainerLowest = EchoContainerLowestLight,
    surfaceContainerLow = EchoContainerLowLight,
    surfaceContainer = EchoContainerLight,
    surfaceContainerHigh = EchoContainerHighLight,
    surfaceContainerHighest = EchoContainerHighestLight,
    outline = EchoOutlineLight,
    outlineVariant = EchoOutlineVariantLight,
    error = EchoErrorLight,
    onError = androidx.compose.ui.graphics.Color.White,
    errorContainer = EchoErrorContainerLight,
    onErrorContainer = EchoOnErrorContainerLight,
    surfaceTint = EchoPrimaryLight
)

private val EchoDarkColorScheme = darkColorScheme(
    primary = EchoPrimaryDark,
    onPrimary = EchoOnPrimaryDark,
    primaryContainer = EchoPrimaryContainerDark,
    onPrimaryContainer = EchoOnPrimaryContainerDark,
    secondary = EchoSecondaryDark,
    secondaryContainer = EchoSecondaryContainerDark,
    onSecondaryContainer = EchoOnSecondaryContainerDark,
    tertiary = EchoTertiaryDark,
    tertiaryContainer = EchoTertiaryContainerDark,
    onTertiaryContainer = EchoOnTertiaryContainerDark,
    background = EchoBackgroundDark,
    onBackground = EchoOnBackgroundDark,
    surface = EchoBackgroundDark,
    onSurface = EchoOnBackgroundDark,
    surfaceVariant = EchoSurfaceVariantDark,
    onSurfaceVariant = EchoOnSurfaceVariantDark,
    surfaceContainerLowest = EchoContainerLowestDark,
    surfaceContainerLow = EchoContainerLowDark,
    surfaceContainer = EchoContainerDark,
    surfaceContainerHigh = EchoContainerHighDark,
    surfaceContainerHighest = EchoContainerHighestDark,
    outline = EchoOutlineDark,
    outlineVariant = EchoOutlineVariantDark,
    onSecondary = androidx.compose.ui.graphics.Color(0xFF2B2520),
    onTertiary = androidx.compose.ui.graphics.Color(0xFF06301F),
    error = EchoErrorDark,
    onError = androidx.compose.ui.graphics.Color(0xFF3E0A05),
    errorContainer = EchoErrorContainerDark,
    onErrorContainer = EchoOnErrorContainerDark,
    surfaceTint = EchoPrimaryDark
)

private val DarkColorScheme = darkColorScheme(
    primary = Indigo80,
    secondary = IndigoGrey80,
    tertiary = Teal80,
    surface = SurfaceDark,
    surfaceContainer = SurfaceContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = Indigo40,
    secondary = IndigoGrey40,
    tertiary = Teal40,
    surface = SurfaceLight,
    surfaceContainer = SurfaceContainerLight
)

private val FemaleDarkColorScheme = darkColorScheme(
    primary = Pink80,
    secondary = PinkGrey80,
    tertiary = Teal80,
    surface = SurfaceDark,
    surfaceContainer = SurfaceContainerDark
)

private val FemaleLightColorScheme = lightColorScheme(
    primary = Pink40,
    secondary = PinkGrey40,
    tertiary = Teal40,
    surface = SurfaceLight,
    surfaceContainer = SurfaceContainerLight
)

private val MaleDarkColorScheme = darkColorScheme(
    primary = Blue80,
    secondary = BlueGrey80,
    tertiary = Teal80,
    surface = SurfaceDark,
    surfaceContainer = SurfaceContainerDark
)

private val MaleLightColorScheme = lightColorScheme(
    primary = Blue40,
    secondary = BlueGrey40,
    tertiary = Teal40,
    surface = SurfaceLight,
    surfaceContainer = SurfaceContainerLight
)

@Composable
fun SupertonicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    voiceFile: String? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    AppTheme.load(context)
    val chosen = AppTheme.style.value
    // dark or light: as the system has it, or as chosen
    val darkTheme = when (AppTheme.mode.value) { AppTheme.MODE_DARK -> true; AppTheme.MODE_LIGHT -> false; else -> darkTheme }
    val effectiveVoiceFile = voiceFile ?: remember(voiceFile) {
        context.getSharedPreferences("SupertonicPrefs", android.content.Context.MODE_PRIVATE)
            .getString("selected_voice", "ru_f1.json")
    }

    val colorScheme = when {
        chosen == AppTheme.ECHO -> if (darkTheme) EchoDarkColorScheme else EchoLightColorScheme
        chosen == AppTheme.BROWN -> if (darkTheme) BrownDarkColorScheme else BrownLightColorScheme
        chosen == AppTheme.INDIGO -> if (darkTheme) DarkColorScheme else LightColorScheme
        effectiveVoiceFile?.substringAfterLast('/')?.startsWith("F") == true -> {
            if (darkTheme) FemaleDarkColorScheme else FemaleLightColorScheme
        }
        effectiveVoiceFile?.substringAfterLast('/')?.startsWith("M") == true -> {
            if (darkTheme) MaleDarkColorScheme else MaleLightColorScheme
        }
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            window?.let {
                val controller = WindowCompat.getInsetsController(it, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = ExpressiveShapes,
        typography = Typography
    ) {
        // EchoReaderTAT: one press feedback for every plain clickable (see PressIndication)
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.foundation.LocalIndication provides PressIndication,
            content = content
        )
    }
}
