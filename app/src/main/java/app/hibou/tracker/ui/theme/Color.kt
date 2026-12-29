package app.hibou.tracker.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Colors that have no Material 3 role. */
@Immutable
data class ExtraColors(
    val progress: Color,
    val silhouette: Color,
    val zoneIdle: Color,
    val heatLow: Color,
    val heatHigh: Color,
    /** The background of a bottom panel that holds cards. */
    val sheet: Color,
    /** A minor muscle of the exercise figure; its primary is [heatHigh], its secondary [heatLow]. */
    val figureMinor: Color,
    val gear: Color,
    val gear2: Color,
    val steel: Color,
    val floor: Color,
    /** Muscles of the close-ups: working hard, moderately and lightly. */
    val tierStrong: Color,
    val tierMedium: Color,
    val tierLight: Color,
    /** A change for the better: the badge and what is written on it. */
    val good: Color,
    val onGood: Color,
    /** The bars of the four levels of difficulty, the easiest first. */
    val difficulty: List<Color>,
)

internal val LightColors = colors(
    base = lightColorScheme(),
    background = Color(0xFFFEF6F5),
    surface = Color(0xFFFFFFFF),
    ink = Color(0xFF251A16),
    muted = Color(0xFF655752),
    primary = Color(0xFFDB1C22),
    onPrimary = Color(0xFFFFFFFF),
    soft = Color(0xFFFFD6D1),
    onSoft = Color(0xFF4F1A17),
    error = Color(0xFFA3261B),
)

internal val DarkColors = colors(
    base = darkColorScheme(),
    background = Color(0xFF0E0C0B),
    surface = Color(0xFF211D1D),
    ink = Color(0xFFF2EDEC),
    muted = Color(0xFFB9AEAD),
    primary = Color(0xFFDF2A2A),
    onPrimary = Color(0xFFFFFFFF),
    soft = Color(0xFF592021),
    onSoft = Color(0xFFFFDFDC),
    error = Color(0xFFFFB4A6),
)

internal val LightExtraColors = ExtraColors(
    progress = Color(0xFFDB1C22),
    silhouette = Color(0xFFFAEDEB),
    zoneIdle = Color(0xFFF0D5D2),
    heatLow = Color(0xFFFE8F5B),
    heatHigh = Color(0xFFC1001E),
    sheet = Color(0xFFFEF6F5),
    figureMinor = Color(0xFFE9B7A2),
    gear = Color(0xFFB5AAA6),
    gear2 = Color(0xFF93877F),
    steel = Color(0xFF6F6561),
    floor = Color(0xFFE4DCD9),
    tierStrong = Color(0xFFC1001E),
    tierMedium = Color(0xFFEE6C12),
    tierLight = Color(0xFFD9A62B),
    good = Color(0xFFD5EFD6),
    onGood = Color(0xFF12561F),
    difficulty = listOf(Color(0xFF2E8B45), Color(0xFFB07800), Color(0xFFD9480F), Color(0xFFA3001A)),
)

internal val DarkExtraColors = ExtraColors(
    progress = Color(0xFFF84C41),
    silhouette = Color(0xFFE1D8D7),
    zoneIdle = Color(0xFFCABEBC),
    heatLow = Color(0xFFEC794A),
    heatHigh = Color(0xFFC8041C),
    sheet = Color(0xFF171413),
    figureMinor = Color(0xFFD9A08A),
    gear = Color(0xFF4A4341),
    gear2 = Color(0xFF6B6260),
    steel = Color(0xFFA79D9B),
    floor = Color(0xFF3A3433),
    tierStrong = Color(0xFFE0112B),
    tierMedium = Color(0xFFF58A2E),
    tierLight = Color(0xFFE8C66A),
    good = Color(0xFF1E4327),
    onGood = Color(0xFFBDF0C3),
    difficulty = listOf(Color(0xFF6CC27A), Color(0xFFE8C66A), Color(0xFFF58A2E), Color(0xFFFF5A52)),
)

// Also sets roles the design does not name, to keep default purple out of common components.
private fun colors(
    base: ColorScheme,
    background: Color,
    surface: Color,
    ink: Color,
    muted: Color,
    primary: Color,
    onPrimary: Color,
    soft: Color,
    onSoft: Color,
    error: Color,
) = base.copy(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = soft,
    onPrimaryContainer = onSoft,
    inversePrimary = soft,
    secondary = primary,
    onSecondary = onPrimary,
    secondaryContainer = soft,
    onSecondaryContainer = onSoft,
    tertiary = primary,
    onTertiary = onPrimary,
    tertiaryContainer = soft,
    onTertiaryContainer = onSoft,
    background = background,
    onBackground = ink,
    surface = background,
    onSurface = ink,
    surfaceVariant = background,
    onSurfaceVariant = muted,
    surfaceTint = primary,
    inverseSurface = ink,
    inverseOnSurface = background,
    error = error,
    outline = muted,
    outlineVariant = soft,
    surfaceBright = surface,
    surfaceDim = background,
    surfaceContainer = surface,
    surfaceContainerHigh = surface,
    surfaceContainerHighest = surface,
    surfaceContainerLow = surface,
    surfaceContainerLowest = surface,
)
