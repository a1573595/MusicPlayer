package com.a1573595.musicplayer.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemeContrastTest {
    @Test
    fun darkColors_meetContrast() = assertContrast(DarkColorScheme, DarkVinylColors)

    @Test
    fun lightColors_meetContrast() = assertContrast(LightColorScheme, LightVinylColors)

    @Test
    fun contrast_ofBlackOnWhite_is21() {
        assertEquals(21f, contrast(Color.Black, Color.White), 0.01f)
    }

    private fun assertContrast(scheme: ColorScheme, vinyl: VinylColors) {
        val background = scheme.background
        val container = scheme.surfaceContainer

        assertAtLeast(4.5f, "text on background", scheme.onBackground, background)
        assertAtLeast(4.5f, "text on container", scheme.onSurface, container)
        assertAtLeast(4.5f, "secondary text on background", scheme.onSurfaceVariant, background)
        assertAtLeast(4.5f, "secondary text on container", scheme.onSurfaceVariant, container)

        assertAtLeast(3f, "accent on background", scheme.primary, background)
        assertAtLeast(
            3f,
            "inactive control on background",
            scheme.onBackground.copy(alpha = InactiveControlAlpha).compositeOver(background),
            background
        )
        assertAtLeast(3f, "heart on background", vinyl.heart, background)
        assertAtLeast(3f, "outline on background", scheme.outline, background)
        assertAtLeast(
            3f,
            "play icon on its button",
            scheme.onPrimaryContainer,
            scheme.primaryContainer
        )
    }

    private fun assertAtLeast(expected: Float, name: String, foreground: Color, background: Color) {
        val actual = contrast(foreground, background)
        assertTrue(actual >= expected, "$name is $actual, expected at least $expected")
    }

    private fun contrast(first: Color, second: Color): Float {
        val a = first.luminance()
        val b = second.luminance()
        return (max(a, b) + 0.05f) / (min(a, b) + 0.05f)
    }
}
