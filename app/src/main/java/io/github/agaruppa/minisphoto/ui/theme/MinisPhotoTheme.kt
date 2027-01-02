package io.github.agaruppa.minisphoto.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.agaruppa.minisphoto.data.AccentColor
import io.github.agaruppa.minisphoto.data.ThemeMode

private fun createLightPalette(primary: Color, secondary: Color, tertiary: Color): androidx.compose.material3.ColorScheme {
    val bg = Color(0xFFFBF8FE)
    val surfaceHigh = Color(0xFFEEEAF4)
    val onPrimary = MinisPalette.ensureContrast(Color.White, primary, 4.5f)
    val onSecondary = MinisPalette.ensureContrast(Color.White, secondary, 4.5f)
    val onPrimaryContainer = MinisPalette.ensureContrast(primary, MinisPalette.blend(bg, primary, 0.20f), 4.8f)
    val onSecondaryContainer = MinisPalette.ensureContrast(secondary, MinisPalette.blend(surfaceHigh, secondary, 0.24f), 4.8f)
    return lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primary.copy(alpha = 0.20f),
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondary.copy(alpha = 0.24f),
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        background = bg,
        surface = bg,
        surfaceVariant = Color(0xFFE7E2EE),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF6F2FA),
        surfaceContainer = Color(0xFFF1ECF6),
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = Color(0xFFE6E0EE),
        onSurface = Color(0xFF1D1B20),
        onSurfaceVariant = Color(0xFF49454E),
    )
}

private fun createDarkPalette(primary: Color, secondary: Color, tertiary: Color, amoled: Boolean): androidx.compose.material3.ColorScheme {
    val bg = if (amoled) Color.Black else Color(0xFF141218)
    val surfaceHigh = if (amoled) Color(0xFF161618) else Color(0xFF28252E)
    val onPrimary = MinisPalette.ensureContrast(Color.White, primary, 4.5f)
    val onSecondary = MinisPalette.ensureContrast(Color.White, secondary, 4.5f)
    val onPrimaryContainer = MinisPalette.ensureContrast(primary, MinisPalette.blend(bg, primary, 0.26f), 4.8f)
    val onSecondaryContainer = MinisPalette.ensureContrast(secondary, MinisPalette.blend(surfaceHigh, secondary, 0.30f), 4.8f)
    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primary.copy(alpha = 0.26f),
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondary.copy(alpha = 0.30f),
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        background = bg,
        surface = bg,
        surfaceContainer = if (amoled) Color.Black else Color(0xFF1E1B24),
        surfaceContainerLow = if (amoled) Color.Black else Color(0xFF19171D),
        surfaceContainerLowest = if (amoled) Color.Black else Color(0xFF0F0D13),
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = if (amoled) Color(0xFF201E26) else Color(0xFF332F39),
        surfaceVariant = if (amoled) Color(0xFF1A1A1E) else Color(0xFF3B3842),
        onSurface = Color(0xFFE6E1E5),
        onSurfaceVariant = Color(0xFFCAC4D0),
    )
}

private fun createMonochromeLightPalette() = lightColorScheme(
    primary = Color(0xFF18181B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4D4D8),
    onPrimaryContainer = Color(0xFF09090B),
    secondary = Color(0xFF3F3F46),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4D4D8),
    onSecondaryContainer = Color(0xFF09090B),
    tertiary = Color(0xFF71717A),
    onTertiary = Color.White,
    background = Color(0xFFFAFAFA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF0F0F2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F7F8),
    surfaceContainer = Color(0xFFF2F2F4),
    surfaceContainerHigh = Color(0xFFEAEAEA),
    surfaceContainerHighest = Color(0xFFE0E0E4),
    onSurface = Color(0xFF09090B),
    onSurfaceVariant = Color(0xFF52525B),
    outline = Color(0xFFD4D4D8),
    outlineVariant = Color(0xFFE4E4E7),
)

private fun createMonochromeDarkPalette(amoled: Boolean) = darkColorScheme(
    primary = Color(0xFFF4F4F5),
    onPrimary = Color(0xFF09090B),
    primaryContainer = if (amoled) Color(0xFF2E2E33) else Color(0xFF3F3F46),
    onPrimaryContainer = Color(0xFFFAFAFA),
    secondary = Color(0xFFD4D4D8),
    onSecondary = Color(0xFF18181B),
    secondaryContainer = if (amoled) Color(0xFF2E2E33) else Color(0xFF3F3F46),
    onSecondaryContainer = Color(0xFFFAFAFA),
    tertiary = Color(0xFFA1A1AA),
    onTertiary = Color(0xFF09090B),
    background = if (amoled) Color.Black else Color(0xFF09090B),
    surface = if (amoled) Color.Black else Color(0xFF09090B),
    surfaceContainer = if (amoled) Color.Black else Color(0xFF121215),
    surfaceContainerLow = if (amoled) Color.Black else Color(0xFF0D0D10),
    surfaceContainerLowest = if (amoled) Color.Black else Color(0xFF060608),
    surfaceContainerHigh = if (amoled) Color(0xFF1C1C1F) else Color(0xFF27272A),
    surfaceContainerHighest = if (amoled) Color(0xFF242428) else Color(0xFF323238),
    surfaceVariant = if (amoled) Color(0xFF1A1A1E) else Color(0xFF232328),
    onSurface = Color(0xFFFAFAFA),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF3F3F46),
    outlineVariant = Color(0xFF27272A),
)

@Composable
fun MinisPhotoTheme(
    accentColor: AccentColor = AccentColor.VIOLET,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    amoledBlack: Boolean = false,
    palette: MinisPalette? = null,
    content: @Composable () -> Unit,
) {
    val isSystemDark = isSystemInDarkTheme()
    // Палитра Minis (SPEC-IRIS §7.2–7.3) — единственный источник для ветки
    // «Тема Minis» (AccentColor.MATERIAL_YOU): цвета лончера, а без лончера —
    // фирменный фолбэк Minis (тёмный фон #141318, акцент #D0BCFF).
    // Цвета обоев Android (dynamic*ColorScheme) не используются вообще.
    // Ручные акценты и MONOCHROME — как раньше.
    val minisPalette = palette?.takeIf { accentColor == AccentColor.MATERIAL_YOU }
    val isDark = if (minisPalette != null) minisPalette.isDark else when (themeMode) {
        ThemeMode.SYSTEM -> isSystemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colors = if (accentColor == AccentColor.MATERIAL_YOU) {
        // Палитра лончера (amoledBlack при ней не применяется — фон задаёт палитра)
        // либо фолбэк Minis, к которому AMOLED-чёрный применяется.
        val fallback = minisPalette == null
        val scheme = (minisPalette ?: MinisPalette.fallback(isDark)).toColorScheme()
        if (fallback && isDark && amoledBlack) {
            scheme.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceContainer = Color.Black,
                surfaceContainerLow = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerHigh = Color(0xFF161618),
                surfaceContainerHighest = Color(0xFF201E26),
                surfaceVariant = Color(0xFF161616)
            )
        } else scheme
    } else if (accentColor == AccentColor.MONOCHROME) {
        if (isDark) createMonochromeDarkPalette(amoledBlack) else createMonochromeLightPalette()
    } else {
        val (primary, secondary, tertiary) = when (accentColor) {
            AccentColor.VIOLET -> Triple(Color(0xFF8A4AF3), Color(0xFF6C5CE7), Color(0xFFD0BCFF))
            AccentColor.LAPIS_MESOPOTAMIA -> Triple(Color(0xFF1976D2), Color(0xFF0288D1), Color(0xFFFFD700))
            AccentColor.EMERALD -> Triple(Color(0xFF00897B), Color(0xFF26A69A), Color(0xFF80CBC4))
            AccentColor.ISHTAR_AMBER -> Triple(Color(0xFFF57C00), Color(0xFFFFA726), Color(0xFFFFD54F))
            AccentColor.ROSE -> Triple(Color(0xFFD81B60), Color(0xFFEC407A), Color(0xFFFF80AB))
            AccentColor.MATERIAL_YOU, AccentColor.MONOCHROME -> Triple(Color(0xFF8A4AF3), Color(0xFF6C5CE7), Color(0xFFD0BCFF))
        }

        if (isDark) {
            createDarkPalette(primary, secondary, tertiary, amoledBlack)
        } else {
            createLightPalette(primary, secondary, tertiary)
        }
    }

    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (view.context as? android.app.Activity)?.window
            if (window != null) {
                val insetsController = androidx.core.view.WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !isDark
                insetsController.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    MaterialTheme(colorScheme = colors, content = content)
}
