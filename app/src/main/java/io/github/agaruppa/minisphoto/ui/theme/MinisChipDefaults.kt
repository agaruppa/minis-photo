package io.github.agaruppa.minisphoto.ui.theme

import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/**
 * Явные цвета `FilterChip` для Minis Photo.
 *
 * Штатный M3 рисует выбранный чип цветом `secondaryContainer`, а в палитре Minis
 * (`MinisPalette.toColorScheme`) `secondaryContainer` = `surfaceVariant`, который
 * одновременно является фоном диалога (`surfaceContainerHigh`). Из-за этого выбранный
 * чип сливался с фоном диалога, а «выбранным» читался невыбранный — у него была рамка
 * `outline`. Здесь выбранный чип залит акцентом (`primary`), текст — `onPrimary`
 * (контраст доводится до ≥ 4.5:1 через `MinisPalette.ensureContrast`), невыбранный —
 * прозрачный, без рамки, с приглушённым текстом. Цвета берутся из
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

/**
 * Единственный способ рисовать `FilterChip` в приложении.
 *
 * Рамка не рисуется никогда (`border = null`): у невыбранного чипа нет ни заливки,
 * ни обводки, у выбранного — только заливка `primary`. Выделение читается
 * исключительно заливкой, поэтому «выключенный» чип не спорит с выбранным.
 */
@Composable
fun MinisFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    shape: Shape = FilterChipDefaults.shape,
    colors: SelectableChipColors = minisFilterChipColors(),
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = shape,
        colors = colors,
        border = null,
    )
}
