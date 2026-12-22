package com.a1573595.musicplayer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Opacity of the repeat and random icons while they are off. */
internal const val InactiveControlAlpha = 0.6f

/** Colors of the artwork that have no matching Material role. */
internal data class VinylColors(
    val disc: Color,
    val rim: Color,
    val groove: Color,
    val shine: Color,
    val heart: Color
)

private val Amber = Color(0xFFEF9F27)
private val OnAmber = Color(0xFF412402)

internal val DarkColorScheme = darkColorScheme(
    primary = Amber,
    onPrimary = OnAmber,
    primaryContainer = Amber,
    onPrimaryContainer = OnAmber,
    background = Color(0xFF1B1714),
    onBackground = Color(0xFFF5E9DA),
    surface = Color(0xFF1B1714),
    onSurface = Color(0xFFF5E9DA),
    onSurfaceVariant = Color(0xFFBFAE9B),
    surfaceContainer = Color(0xFF2A231D),
    outline = Color(0xFF8C7B6A),
    outlineVariant = Color(0xFF3A312A)
)

internal val LightColorScheme = lightColorScheme(
    primary = Color(0xFF8F5200),
    onPrimary = Color(0xFFFAF3E7),
    primaryContainer = Amber,
    onPrimaryContainer = OnAmber,
    background = Color(0xFFFAF3E7),
    onBackground = Color(0xFF2B2119),
    surface = Color(0xFFFAF3E7),
    onSurface = Color(0xFF2B2119),
    onSurfaceVariant = Color(0xFF6B5846),
    surfaceContainer = Color(0xFFF0E4D0),
    outline = Color(0xFF8A7459),
    outlineVariant = Color(0xFFDECDB3)
)

internal val DarkVinylColors = VinylColors(
    disc = Color(0xFF0C0A09),
    rim = Color(0xFF8C7B6A),
    groove = Color(0xFF3A312A),
    shine = Color(0xFF8C7B6A),
    heart = Color(0xFFF0997B)
)

internal val LightVinylColors = VinylColors(
    disc = Color(0xFF1B1714),
    rim = Color(0xFF1B1714),
    groove = Color(0xFF4A3E33),
    shine = Color(0xFF8C7B6A),
    heart = Color(0xFFB4472A)
)

internal val LocalVinylColors = staticCompositionLocalOf { DarkVinylColors }

private val MusicPlayerTypography = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum")
)

@Composable
internal fun MusicPlayerTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
        typography = MusicPlayerTypography
    ) {
        CompositionLocalProvider(
            LocalVinylColors provides if (isDark) DarkVinylColors else LightVinylColors,
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            content = content
        )
    }
}
