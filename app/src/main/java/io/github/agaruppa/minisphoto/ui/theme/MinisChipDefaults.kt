package io.github.agaruppa.minisphoto.ui.theme

import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/**
 * Явные цвета `FilterChip` для Minis Photo.
 *
 * Выбранный чип залит акцентом (`primary`) с контрастным текстом (`onPrimary`, ≥ 4.5:1),
 * невыбранный — мягкая тональная пилюля без обводки (`surfaceVariant @ 0.55f`), чтобы
 * кликабельность читалась сразу и отличалась от `disabled`-состояния, но без спорящей
 * M3-рамки. Работает во всех ветках темы (палитра Minis, ручные акценты, MONOCHROME).
 */
@Composable
fun minisFilterChipColors(): SelectableChipColors {
    val cs = MaterialTheme.colorScheme
    val unselectedSurface = MinisPalette.blend(cs.surface, cs.surfaceVariant, 0.55f)
    val unselectedInk = MinisPalette.ensureContrast(cs.onSurfaceVariant, unselectedSurface, 4.5f)
    val selectedInk = MinisPalette.ensureContrast(cs.onPrimary, cs.primary, 4.5f)
    return FilterChipDefaults.filterChipColors(
        containerColor = cs.surfaceVariant.copy(alpha = 0.55f),
        labelColor = unselectedInk,
        iconColor = unselectedInk,
        disabledContainerColor = cs.surfaceVariant.copy(alpha = 0.22f),
        disabledLabelColor = unselectedInk.copy(alpha = 0.38f),
        disabledLeadingIconColor = unselectedInk.copy(alpha = 0.38f),
        disabledTrailingIconColor = unselectedInk.copy(alpha = 0.38f),
        selectedContainerColor = cs.primary,
        selectedLabelColor = selectedInk,
        selectedLeadingIconColor = selectedInk,
        selectedTrailingIconColor = selectedInk,
        disabledSelectedContainerColor = cs.primary.copy(alpha = 0.38f),
    )
}

/**
 * Единственный способ рисовать `FilterChip` в приложении.
 *
 * Рамка не рисуется (`border = null`): у невыбранного чипа мягкая тональная подложка,
 * у выбранного — заливка `primary`.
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
