package io.github.agaruppa.minisphoto.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Палитра Minis (SPEC-IRIS §7.2): то, что лончер отдаёт через `ThemeExportProvider`,
 * либо встроенный фолбэк §7.3, если лончера нет.
 *
 * Цвета — `Color` Compose; в кэш пишутся строкой `#AARRGGBB` (JSON).
 */
data class MinisPalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val cardContainer: Color,
    val accent: Color,
    val onAccent: Color,
    val text: Color,
    val muted: Color,
    val isDark: Boolean,
) {
    /**
     * Схема Material 3 из палитры. Контраст правится на входе:
     * `onAccent` к `accent` и `text` к `background` — не ниже 4.5:1, `muted` и `accent` — не ниже 3:1.
     *
     * @param amoled при активной палитре не применяется (SPEC-IRIS §7.3) — фон задаёт палитра.
     */
    fun toColorScheme(amoled: Boolean = false): ColorScheme {
        val bg = background
        val sf = surface
        val sv = surfaceVariant
        val card = cardContainer
        val ink = ensureContrast(text, bg)
        val mutedInk = ensureContrast(muted, bg, 3.0f)
        val accentInk = ensureContrast(accent, bg, 3.0f)
        val onAccentInk = ensureContrast(onAccent, accent, 4.5f)
        val container = accent.copy(alpha = if (isDark) 0.24f else 0.16f)
        // Контейнер «выделения» (secondaryContainer): им M3 красит выбранный FilterChip и
        // индикатор NavigationBarItem. Раньше здесь стоял surfaceVariant — тот же цвет, что
        // и фон диалога/листа (surfaceContainerHigh), поэтому выбранный элемент сливался с
        // фоном, а выбранным читался невыбранный (у него есть рамка outlineVariant).
        // Тонируем акцентом плотнее, чем primaryContainer: при 0.16 в светлой теме заливка
        // отличалась от фона всего на 1.2:1 и всё ещё не читалась как выделение.
        val selectionAlpha = if (isDark) 0.28f else 0.24f
        val selectionContainer = accent.copy(alpha = selectionAlpha)
        // Текст на полупрозрачной заливке считаем по фактическому фону под ней: это
        // surfaceVariant (фон диалога/листа). Порог 4.8 — запас на округление цветов.
        val onSelection = ensureContrast(accentInk, blend(sv, accent, selectionAlpha), 4.8f)

        val base = if (isDark) {
            darkColorScheme(
                primary = accent,
                onPrimary = onAccentInk,
                primaryContainer = container,
                onPrimaryContainer = accentInk,
                secondary = accentInk,
                onSecondary = onAccentInk,
                secondaryContainer = selectionContainer,
                onSecondaryContainer = onSelection,
                tertiary = accentInk,
                onTertiary = onAccentInk,
                tertiaryContainer = container,
                onTertiaryContainer = accentInk,
                background = bg,
                onBackground = ink,
                surface = sf,
                onSurface = ink,
                surfaceVariant = sv,
                onSurfaceVariant = mutedInk,
                surfaceTint = accent,
                inverseSurface = ink,
                inverseOnSurface = bg,
                inversePrimary = accent,
                outline = mutedInk.copy(alpha = 0.70f),
                outlineVariant = mutedInk.copy(alpha = 0.35f),
                scrim = Color.Black,
            )
        } else {
            lightColorScheme(
                primary = accent,
                onPrimary = onAccentInk,
                primaryContainer = container,
                onPrimaryContainer = accentInk,
                secondary = accentInk,
                onSecondary = onAccentInk,
                secondaryContainer = selectionContainer,
                onSecondaryContainer = onSelection,
                tertiary = accentInk,
                onTertiary = onAccentInk,
                tertiaryContainer = container,
                onTertiaryContainer = accentInk,
                background = bg,
                onBackground = ink,
                surface = sf,
                onSurface = ink,
                surfaceVariant = sv,
                onSurfaceVariant = mutedInk,
                surfaceTint = accent,
                inverseSurface = ink,
                inverseOnSurface = bg,
                inversePrimary = accent,
                outline = mutedInk.copy(alpha = 0.70f),
                outlineVariant = mutedInk.copy(alpha = 0.35f),
                scrim = Color.Black,
            )
        }
        return base.copy(
            surfaceContainerLowest = if (isDark) bg else sf,
            surfaceContainerLow = sf,
            surfaceContainer = card,
            surfaceContainerHigh = sv,
            surfaceContainerHighest = sv,
        )
    }

    /** JSON для кэша в SharedPreferences. */
    fun encode(): String = JSONObject().apply {
        put("background", hex(background))
        put("surface", hex(surface))
        put("surfaceVariant", hex(surfaceVariant))
        put("cardContainer", hex(cardContainer))
        put("accent", hex(accent))
        put("onAccent", hex(onAccent))
        put("text", hex(text))
        put("muted", hex(muted))
        put("isDark", isDark)
    }.toString()

    companion object {
        /** Фолбэк-палитра, SPEC-IRIS §7.3 (значения MinisDark / MinisLight). */
        fun fallback(dark: Boolean): MinisPalette = if (dark) {
            MinisPalette(
                background = Color(0xFF141318),
                surface = Color(0xFF1D1B20),
                surfaceVariant = Color(0xFF2B2930),
                cardContainer = Color(0xFF211F26),
                accent = Color(0xFFD0BCFF),
                onAccent = Color(0xFF381E72),
                text = Color(0xFFE6E0E9),
                muted = Color(0xFFCAC4D0),
                isDark = true,
            )
        } else {
            MinisPalette(
                background = Color(0xFFFEF7FF),
                surface = Color(0xFFF7F2FA),
                surfaceVariant = Color(0xFFE8DEF8),
                cardContainer = Color(0xFFF3EDF7),
                accent = Color(0xFF6750A4),
                onAccent = Color(0xFFFFFFFF),
                text = Color(0xFF1D1B20),
                muted = Color(0xFF49454E),
                isDark = false,
            )
        }

        fun decode(json: String?): MinisPalette? {
            if (json.isNullOrBlank()) return null
            return runCatching {
                val o = JSONObject(json)
                val bg = parseColor(o.optString("background")) ?: return null
                MinisPalette(
                    background = bg,
                    surface = parseColor(o.optString("surface")) ?: bg,
                    surfaceVariant = parseColor(o.optString("surfaceVariant")) ?: bg,
                    cardContainer = parseColor(o.optString("cardContainer")) ?: bg,
                    accent = parseColor(o.optString("accent")) ?: fallback(true).accent,
                    onAccent = parseColor(o.optString("onAccent")) ?: Color.White,
                    text = parseColor(o.optString("text")) ?: fallback(true).text,
                    muted = parseColor(o.optString("muted")) ?: fallback(true).muted,
                    isDark = o.optBoolean("isDark", luminance(bg) < 0.5f),
                )
            }.getOrNull()
        }

        fun hex(color: Color): String = "#%08X".format(color.toArgb())

        /** `#RRGGBB`, `#AARRGGBB` (и `0x…`); null — если не цвет. */
        fun parseColor(raw: String?): Color? {
            var s = raw?.trim() ?: return null
            if (s.startsWith("0x", ignoreCase = true)) s = s.substring(2)
            s = s.removePrefix("#")
            val value = s.toLongOrNull(16) ?: return null
            return when (s.length) {
                6 -> Color(0xFF000000L or value)
                8 -> Color(value)
                else -> null
            }
        }

        /** Относительная яркость WCAG 2.x (0 — чёрный, 1 — белый). */
        fun luminance(color: Color): Float {
            fun lin(v: Float): Float =
                if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
            return 0.2126f * lin(color.red) + 0.7152f * lin(color.green) + 0.0722f * lin(color.blue)
        }

        fun contrastRatio(a: Color, b: Color): Float {
            val la = luminance(a)
            val lb = luminance(b)
            return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
        }

        /**
         * Контраст текста к фону не ниже [minRatio] (WCAG): если ниже — шагаем `fg`
         * к чёрному или белому (к тому, у кого выше контраст с [bg], т.е. порог L ≈ 0.1791)
         * по 5 % за шаг.
         */
        fun ensureContrast(fg: Color, bg: Color, minRatio: Float = 4.5f): Color {
            val opaqueFg = fg.copy(alpha = 1f)
            val opaqueBg = bg.copy(alpha = 1f)
            if (contrastRatio(opaqueFg, opaqueBg) >= minRatio) return opaqueFg
            val target = if (contrastRatio(Color.Black, opaqueBg) >= contrastRatio(Color.White, opaqueBg)) {
                Color.Black
            } else {
                Color.White
            }
            var candidate = opaqueFg
            for (i in 1..20) {
                val t = i * 0.05f
                candidate = opaqueFg.copy(
                    red = opaqueFg.red + (target.red - opaqueFg.red) * t,
                    green = opaqueFg.green + (target.green - opaqueFg.green) * t,
                    blue = opaqueFg.blue + (target.blue - opaqueFg.blue) * t,
                )
                if (contrastRatio(candidate, opaqueBg) >= minRatio) return candidate
            }
            return candidate
        }

        /** Смесь двух цветов: [t] = 0 — [a], 1 — [b]. */
        fun blend(a: Color, b: Color, t: Float): Color = a.copy(
            red = a.red + (b.red - a.red) * t,
            green = a.green + (b.green - a.green) * t,
            blue = a.blue + (b.blue - a.blue) * t,
        )
    }
}
