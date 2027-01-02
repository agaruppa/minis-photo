package io.github.agaruppa.minisphoto.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

class MinisPaletteThemeTest {

    @Test
    fun ensureContrastSelectsHigherContrastTargetAcrossLuminances() {
        val midBg = Color(0xFF808080)
        val adjusted = MinisPalette.ensureContrast(midBg, midBg, 4.5f)
        val ratio = MinisPalette.contrastRatio(adjusted, midBg)
        assertTrue("Expected >= 4.5:1 contrast on mid gray, got $ratio", ratio >= 4.5f)

        val lightYellow = Color(0xFFFFD54F)
        val onYellow = MinisPalette.ensureContrast(Color.White, lightYellow, 4.5f)
        val yellowRatio = MinisPalette.contrastRatio(onYellow, lightYellow)
        assertTrue("Expected >= 4.5:1 contrast on light yellow, got $yellowRatio", yellowRatio >= 4.5f)

        val darkNavy = Color(0xFF102030)
        val onNavy = MinisPalette.ensureContrast(Color.Black, darkNavy, 4.5f)
        val navyRatio = MinisPalette.contrastRatio(onNavy, darkNavy)
        assertTrue("Expected >= 4.5:1 contrast on dark navy, got $navyRatio", navyRatio >= 4.5f)
    }

    @Test
    fun defaultLightAndDarkPalettesMeetWcagContrast() {
        for (palette in listOf(MinisPalette.fallback(false), MinisPalette.fallback(true))) {
            val scheme = palette.toColorScheme()
            assertTrue(
                "onPrimary vs primary must be >= 4.5:1",
                MinisPalette.contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5f
            )
            assertTrue(
                "onBackground vs background must be >= 4.5:1",
                MinisPalette.contrastRatio(scheme.onBackground, scheme.background) >= 4.5f
            )
            assertTrue(
                "onSurface vs surface must be >= 4.5:1",
                MinisPalette.contrastRatio(scheme.onSurface, scheme.surface) >= 4.5f
            )
            val blendedSel = MinisPalette.blend(scheme.surfaceVariant, scheme.primary, if (palette.isDark) 0.28f else 0.24f)
            assertTrue(
                "onSecondaryContainer vs blended selection must be >= 4.5:1",
                MinisPalette.contrastRatio(scheme.onSecondaryContainer, blendedSel) >= 4.5f
            )
        }
    }

    @Test
    fun adversarialCustomPaletteIsCorrectedToWcagContrast() {
        val lowContrast = MinisPalette(
            background = Color(0xFF121212),
            surface = Color(0xFF181818),
            surfaceVariant = Color(0xFF222222),
            cardContainer = Color(0xFF1C1C1C),
            accent = Color(0xFFFFEA00), // bright yellow
            onAccent = Color(0xFFFFFFFF), // broken white-on-yellow input
            text = Color(0xFF252525), // broken dark-on-dark input
            muted = Color(0xFF202020),
            isDark = true,
        )
        val scheme = lowContrast.toColorScheme()
        assertTrue(MinisPalette.contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5f)
        assertTrue(MinisPalette.contrastRatio(scheme.onBackground, scheme.background) >= 4.5f)
        assertTrue(MinisPalette.contrastRatio(scheme.onSurfaceVariant, scheme.background) >= 3.0f)
    }
}
