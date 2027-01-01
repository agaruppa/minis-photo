package io.github.agaruppa.minisphoto.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Явные цвета `FilterChip` для Minis Photo.
 *
 * Штатный M3 рисует выбранный чип цветом `secondaryContainer`, а в палитре Minis
 * (`MinisPalette.toColorScheme`) `secondaryContainer` = `surfaceVariant`, который
 * одновременно является фоном диалога (`surfaceContainerHigh`). Из-за этого выбранный
 * чип сливался с фоном диалога, а «выбранным» читался невыбранный — у него есть рамка
 * `outline`. Здесь выбранный чип залит акцентом (`primary`), текст — `onPrimary`
 * (контраст доводится до ≥ 4.5:1 через `MinisPalette.ensureContrast`), невыбранный —
 * без заливки, с приглушённым текстом и тонкой рамкой. Цвета берутся из
 * `MaterialTheme.colorScheme`, поэтому стиль работает во всех ветках темы
 * (палитра Minis, ручные акценты, MONOCHROME) и в светлой, и в тёмной.
 */
@Composable
fun minisFilterChipColors(): SelectableChipColors {
    val cs = MaterialTheme.colorScheme
    return FilterChipDefaults.filterChipColors(
        containerColor = Color.Transparent,
        labelColor = MinisPalette.ensureContrast(cs.onSurfaceVariant, cs.surfaceContainerHigh, 4.5f),
        iconColor = MinisPalette.ensureContrast(cs.onSurfaceVariant, cs.surfaceContainerHigh, 4.5f),
        selectedContainerColor = cs.primary,
        selectedLabelColor = MinisPalette.ensureContrast(cs.onPrimary, cs.primary, 4.5f),
        selectedLeadingIconColor = MinisPalette.ensureContrast(cs.onPrimary, cs.primary, 4.5f),
    )
}

/** Рамка чипа: у выбранного её нет, у невыбранного — тонкая приглушённая. */
@Composable
fun minisFilterChipBorder(selected: Boolean): BorderStroke {
    val cs = MaterialTheme.colorScheme
    return if (selected) {
        BorderStroke(0.dp, Color.Transparent)
    } else {
        BorderStroke(1.dp, cs.outlineVariant)
    }
}
