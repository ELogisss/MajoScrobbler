package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.elogisss.majoscrobbler.appearance.springPressExpansionRatio
import dev.elogisss.majoscrobbler.appearance.springPressedWeight
import dev.elogisss.majoscrobbler.ui.theme.LocalSpringIntensity

/**
 * Grupo de opciones fijas con botones conectados y animación de ancho al pulsar.
 *
 * Usa [ButtonGroup] de Material 3 1.5 y anima el peso del botón pulsado con el spring espacial
 * de `MaterialTheme.motionScheme`, de modo que respeta el ajuste de Movimiento (incluido
 * "quitar animaciones", que lo vuelve instantáneo). Solo el botón pulsado se ensancha; los demás
 * mantienen su peso y ceden espacio sin expandirse.
 * El ancho de expansión sale de `LocalSpringIntensity` (0..100 %, recalibrado al 75 % del máximo
 * anterior): 0 % no ensancha nada.
 * Si las etiquetas no caben en una fila, reparte las opciones en filas equilibradas para que
 * ningún texto se corte a 360dp ni con fuente grande. [icons] añade un icono opcional junto al
 * texto y [compact] reduce tipografía y padding para grupos de tres opciones largas (como los
 * presets de escala) que deben caber en una sola fila.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OptionToggleGroup(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector?> = emptyList(),
    compact: Boolean = false,
    enabled: Boolean = true,
) {
    if (labels.isEmpty()) return
    val hasIcons = icons.any { it != null }
    val labelStyle = if (compact) {
        MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)
    } else {
        MaterialTheme.typography.labelLarge
    }
    val layoutDirection = LocalLayoutDirection.current
    val mediumPadding = ToggleButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight)
    val compactHorizontalPadding = ToggleButtonDefaults.contentPaddingFor(
        ButtonDefaults.ExtraSmallContainerHeight,
    )
    val horizontalPadding = when {
        hasIcons -> 2.dp
        compact -> 0.dp
        else -> null
    }
    val contentPadding = PaddingValues(
        start = horizontalPadding ?: compactHorizontalPadding.calculateStartPadding(layoutDirection),
        top = mediumPadding.calculateTopPadding(),
        end = horizontalPadding ?: compactHorizontalPadding.calculateEndPadding(layoutDirection),
        bottom = mediumPadding.calculateBottomPadding(),
    )
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val springIntensity = LocalSpringIntensity.current
    val expandedRatio = springPressExpansionRatio(springIntensity)
    val iconSize = 16.dp
    val iconGap = 2.dp
    val horizontalPaddingPx = with(density) {
        (contentPadding.calculateStartPadding(layoutDirection) +
            contentPadding.calculateEndPadding(layoutDirection)).toPx()
    }
    val iconExtraPx = with(density) { (iconSize + iconGap).toPx() }
    val labelWidthsPx = remember(labels, icons, labelStyle, density, textMeasurer, horizontalPaddingPx, iconExtraPx) {
        labels.mapIndexed { index, label ->
            val textWidth = textMeasurer.measure(
                text = label,
                style = labelStyle,
                maxLines = 1,
                softWrap = false,
            ).size.width.toFloat()
            textWidth + horizontalPaddingPx + if (icons.getOrNull(index) != null) iconExtraPx else 0f + 1f
        }
    }
    val spacingPx = with(density) { ButtonGroupDefaults.ConnectedSpaceBetween.toPx() }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = optionGroupColumns(
            itemCount = labels.size,
            maxLabelWidthPx = labelWidthsPx.maxOrNull() ?: 0f,
            availableWidthPx = constraints.maxWidth.toFloat(),
            spacingPx = spacingPx,
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            labels.indices.toList().chunked(columns).forEach { rowIndices ->
                val rowLabels = rowIndices.map { labels[it] }
                ButtonGroup(
                    overflowIndicator = { state ->
                        ButtonGroupDefaults.OverflowIndicator(state)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    expandedRatio = expandedRatio,
                    horizontalArrangement = Arrangement.spacedBy(
                        ButtonGroupDefaults.ConnectedSpaceBetween,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val groupScope = this
                    val pressedWeight = springPressedWeight(springIntensity, rowLabels.size)
                    rowIndices.forEachIndexed { rowIndex, optionIndex ->
                        customItem(
                            buttonGroupContent = {
                                val interactionSource = remember(optionIndex) {
                                    MutableInteractionSource()
                                }
                                val pressed by interactionSource.collectIsPressedAsState()
                                val animatedWeight by animateFloatAsState(
                                    targetValue = if (pressed) pressedWeight else 1f,
                                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                    label = "optionPressWeight",
                                )
                                val shapes = when {
                                    rowLabels.size == 1 -> ToggleButtonDefaults.shapesFor(
                                        ButtonDefaults.MinHeight,
                                    )

                                    rowIndex == 0 ->
                                        ButtonGroupDefaults.connectedLeadingButtonShapes()

                                    rowIndex == rowLabels.lastIndex ->
                                        ButtonGroupDefaults.connectedTrailingButtonShapes()

                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                }
                                val icon = icons.getOrNull(optionIndex)
                                ToggleButton(
                                    checked = optionIndex == selectedIndex,
                                    onCheckedChange = { onSelect(optionIndex) },
                                    enabled = enabled,
                                    interactionSource = interactionSource,
                                    shapes = shapes,
                                    modifier = with(groupScope) {
                                        Modifier.weight(animatedWeight)
                                    }.heightIn(
                                        min = ButtonDefaults.MinHeight,
                                    ),
                                    contentPadding = contentPadding,
                                ) {
                                    if (icon != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(iconGap),
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(iconSize),
                                            )
                                            Text(
                                                text = labels[optionIndex],
                                                style = labelStyle,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Visible,
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = labels[optionIndex],
                                            style = labelStyle,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Visible,
                                        )
                                    }
                                }
                            },
                            menuContent = { state ->
                                DropdownMenuItem(
                                    text = { Text(labels[optionIndex]) },
                                    onClick = {
                                        onSelect(optionIndex)
                                        state.dismiss()
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Columnas de un grupo de opciones equilibrado: el mayor divisor de [itemCount] en el que quepa
 * la etiqueta más ancha; si ni siquiera dos columnas caben, devuelve una.
 */
internal fun optionGroupColumns(
    itemCount: Int,
    maxLabelWidthPx: Float,
    availableWidthPx: Float,
    spacingPx: Float,
): Int {
    if (itemCount <= 1) return 1
    for (columns in itemCount downTo 2) {
        if (itemCount % columns != 0) continue
        val cellWidth = (availableWidthPx - spacingPx * (columns - 1)) / columns
        if (cellWidth > 0f && maxLabelWidthPx <= cellWidth) return columns
    }
    return 1
}
