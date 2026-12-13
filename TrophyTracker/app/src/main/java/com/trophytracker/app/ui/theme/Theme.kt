package com.trophytracker.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.trophytracker.app.data.ThemeMode
import com.trophytracker.app.data.model.Grade

/**
 * Chart and trophy colours. Grade hues and the series/sequential steps were run through the dataviz
 * palette validator (lightness band, chroma floor, colour-blind separation, contrast) for both surfaces.
 * Silver is the one deliberate exception to the chroma floor: it's a blue-tinted grey, because silver
 * should look like the metal. Platinum is a pale blue like PlayStation's platinum trophy, so it sits
 * closer to silver than other grade pairs do; the two are never side by side in the grade chart, and
 * grades always appear with their name or trophy icon too, never as colour alone.
 */
@Immutable
data class VizColors(
    val surface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val grid: Color,
    val baseline: Color,
    val series: Color,
    val seriesWash: Color,
    val track: Color,
    val platinum: Color,
    val gold: Color,
    val silver: Color,
    val bronze: Color,
    /** Sequential ramp, "nothing" first. */
    val heat: List<Color>,
    val good: Color,
) {
    fun grade(grade: Grade): Color = when (grade) {
        Grade.PLATINUM -> platinum
        Grade.GOLD -> gold
        Grade.SILVER -> silver
        Grade.BRONZE -> bronze
    }
}

private val DarkViz = VizColors(
    surface = Color(0xFF141B2B),
    textPrimary = Color(0xFFEFEFEF),
    textSecondary = Color(0xFFA3ABBA),
    grid = Color(0xFF263048),
    baseline = Color(0xFF3B4660),
    series = Color(0xFF338CED),
    seriesWash = Color(0x1A338CED),
    track = Color(0xFF1E3350),
    platinum = Color(0xFF73A1DC),
    gold = Color(0xFFD28E05),
    silver = Color(0xFF8B9EB1),
    bronze = Color(0xFFC46536),
    heat = listOf(
        Color(0xFF1C2438), Color(0xFF0E3D7E), Color(0xFF1757AC), Color(0xFF2370CD), Color(0xFF338CED), Color(0xFF6AABF1), Color(0xFF9DC8F7),
    ),
    good = Color(0xFF53C556),
)

private val LightViz = VizColors(
    surface = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF191919),
    textSecondary = Color(0xFF5F6673),
    grid = Color(0xFFE7E7E7),
    baseline = Color(0xFFC2C2C2),
    series = Color(0xFF257DE0),
    seriesWash = Color(0x1A257DE0),
    track = Color(0xFFDCEAFB),
    platinum = Color(0xFF466FBD),
    gold = Color(0xFFC08400),
    silver = Color(0xFF63778C),
    bronze = Color(0xFFB5541D),
    heat = listOf(
        Color(0xFFEEF1F5), Color(0xFFB6D5F8), Color(0xFF84B9F3), Color(0xFF519CED), Color(0xFF2370CD), Color(0xFF1757AC), Color(0xFF0E3D7E),
    ),
    good = Color(0xFF006C10),
)

val LocalViz = staticCompositionLocalOf { DarkViz }

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF338CED),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF173A66),
    onPrimaryContainer = Color(0xFFD6E6FB),
    secondary = Color(0xFF9DC8F7),
    secondaryContainer = Color(0xFF1B3352),
    onSecondaryContainer = Color(0xFFD6E6FB),
    background = Color(0xFF0B1020),
    onBackground = Color(0xFFEFEFEF),
    surface = Color(0xFF0B1020),
    onSurface = Color(0xFFEFEFEF),
    surfaceVariant = Color(0xFF1C2438),
    onSurfaceVariant = Color(0xFFA3ABBA),
    surfaceContainerLowest = Color(0xFF0B1020),
    surfaceContainerLow = Color(0xFF111827),
    surfaceContainer = Color(0xFF141B2B),
    surfaceContainerHigh = Color(0xFF1A2234),
    surfaceContainerHighest = Color(0xFF222B3F),
    outline = Color(0xFF3B4660),
    outlineVariant = Color(0xFF263048),
    error = Color(0xFFFF8A80),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF1F6FCB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E6FB),
    onPrimaryContainer = Color(0xFF0E3D7E),
    secondary = Color(0xFF1757AC),
    secondaryContainer = Color(0xFFD6E6FB),
    onSecondaryContainer = Color(0xFF0E3D7E),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF191919),
    surface = Color(0xFFF4F6FA),
    onSurface = Color(0xFF191919),
    surfaceVariant = Color(0xFFE8ECF3),
    onSurfaceVariant = Color(0xFF5F6673),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FAFC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0F3F8),
    surfaceContainerHighest = Color(0xFFE8ECF3),
    outline = Color(0xFFC2C2C2),
    outlineVariant = Color(0xFFE7E7E7),
)

@Composable
fun TrophyTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    CompositionLocalProvider(LocalViz provides if (dark) DarkViz else LightViz) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
    }
}
