package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    leading: List<(@Composable () -> Unit)?> = emptyList(),
    alternateLabels: List<String>? = null,
) {
    if (labels.isEmpty()) return
    val hasLeading = leading.any { it != null }
    val hasIcons = icons.any { it != null } || hasLeading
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
    val customLeadingSize = 24.dp
    val iconGap = 2.dp
    val customLeadingGap = 4.dp
    val horizontalPaddingPx = with(density) {
        (contentPadding.calculateStartPadding(layoutDirection) +
            contentPadding.calculateEndPadding(layoutDirection)).toPx()
    }
    val standardIconExtraPx = with(density) { (iconSize + iconGap).toPx() }
    val customLeadingExtraPx = with(density) { (customLeadingSize + customLeadingGap).toPx() }
    fun measureLabelWidths(labelList: List<String>): List<Float> =
        labelList.mapIndexed { index, label ->
            val textWidth = textMeasurer.measure(
                text = label,
                style = labelStyle,
                maxLines = 1,
                softWrap = false,
            ).size.width.toFloat()
            val leadingExtra = when {
                leading.getOrNull(index) != null -> customLeadingExtraPx
                icons.getOrNull(index) != null -> standardIconExtraPx
                else -> 0f
            }
            textWidth + horizontalPaddingPx + leadingExtra + 1f
        }
    val fullWidths = remember(
        labels,
        icons,
        leading,
        labelStyle,
        density,
        textMeasurer,
        horizontalPaddingPx,
        standardIconExtraPx,
        customLeadingExtraPx,
    ) { measureLabelWidths(labels) }
    val alternateWidths = remember(
        alternateLabels,
        icons,
        leading,
        labelStyle,
        density,
        textMeasurer,
        horizontalPaddingPx,
        standardIconExtraPx,
        customLeadingExtraPx,
    ) {
        alternateLabels?.let(::measureLabelWidths) ?: emptyList()
    }
    val spacingPx = with(density) { ButtonGroupDefaults.ConnectedSpaceBetween.toPx() }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val fullColumns = optionGroupColumns(
            itemCount = labels.size,
            maxLabelWidthPx = fullWidths.maxOrNull() ?: 0f,
            availableWidthPx = constraints.maxWidth.toFloat(),
            spacingPx = spacingPx,
        )
        val altColumns = if (alternateWidths.size == labels.size) {
            optionGroupColumns(
                itemCount = labels.size,
                maxLabelWidthPx = alternateWidths.maxOrNull() ?: 0f,
                availableWidthPx = constraints.maxWidth.toFloat(),
                spacingPx = spacingPx,
            )
        } else {
            fullColumns
        }
        val useAlternate = altColumns > fullColumns
        val columns = if (useAlternate) altColumns else fullColumns
        val displayLabels = if (useAlternate) alternateLabels.orEmpty() else labels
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
                                val leadingContent = leading.getOrNull(optionIndex)
                                val fullLabel = labels[optionIndex]
                                val displayLabel = displayLabels.getOrElse(optionIndex) { fullLabel }
                                val semanticsModifier = if (displayLabel != fullLabel) {
                                    Modifier.semantics { contentDescription = fullLabel }
                                } else {
                                    Modifier
                                }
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
                                    ).then(semanticsModifier),
                                    contentPadding = contentPadding,
                                ) {
                                    if (leadingContent != null || icon != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(
                                                if (leadingContent != null) customLeadingGap else iconGap,
                                            ),
                                        ) {
                                            if (leadingContent != null) {
                                                Box(
                                                    modifier = Modifier.size(customLeadingSize),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    leadingContent()
                                                }
                                            } else if (icon != null) {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(iconSize),
                                                )
                                            }
                                            Text(
                                                text = displayLabel,
                                                style = labelStyle,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Visible,
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = displayLabel,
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
