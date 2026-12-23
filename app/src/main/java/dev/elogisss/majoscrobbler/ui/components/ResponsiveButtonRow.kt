package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Dos acciones en una fila; si las etiquetas no caben (360dp o letra grande), saltan a columna
 * para no recortarse. Usa los botones y shapes Expressive del tema.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ResponsiveButtonRow(
    firstLabel: String,
    secondLabel: String,
    onFirst: () -> Unit,
    onSecond: () -> Unit,
    modifier: Modifier = Modifier,
    firstEnabled: Boolean = true,
    secondEnabled: Boolean = true,
) {
    val containerHeight = ButtonDefaults.MinHeight
    val labelStyle = ButtonDefaults.textStyleFor(containerHeight)
    val layoutDirection = LocalLayoutDirection.current
    val mediumPadding = ButtonDefaults.contentPaddingFor(containerHeight)
    val compactHorizontal = ButtonDefaults.contentPaddingFor(
        ButtonDefaults.ExtraSmallContainerHeight,
    )
    val contentPadding = PaddingValues(
        start = compactHorizontal.calculateStartPadding(layoutDirection),
        top = mediumPadding.calculateTopPadding(),
        end = compactHorizontal.calculateEndPadding(layoutDirection),
        bottom = mediumPadding.calculateBottomPadding(),
    )
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val horizontalPaddingPx = with(density) {
        (contentPadding.calculateStartPadding(layoutDirection) +
            contentPadding.calculateEndPadding(layoutDirection)).toPx()
    }
    val labelsWidthPx = remember(firstLabel, secondLabel, labelStyle, density, textMeasurer) {
        listOf(firstLabel, secondLabel).map { label ->
            textMeasurer.measure(
                text = label,
                style = labelStyle,
                maxLines = 1,
                softWrap = false,
            ).size.width.toFloat()
        }
    }
    val gapPx = with(density) { 12.dp.toPx() }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val fitsRow = labelsWidthPx.maxOrNull()
            ?.plus(horizontalPaddingPx)
            ?.let { needed -> needed <= (constraints.maxWidth - gapPx) / 2f }
            ?: true
        if (fitsRow) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ActionButton(
                    label = firstLabel,
                    onClick = onFirst,
                    enabled = firstEnabled,
                    modifier = Modifier.weight(1f),
                    contentPadding = contentPadding,
                )
                ActionButton(
                    label = secondLabel,
                    onClick = onSecond,
                    enabled = secondEnabled,
                    modifier = Modifier.weight(1f),
                    contentPadding = contentPadding,
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ActionButton(
                    label = firstLabel,
                    onClick = onFirst,
                    enabled = firstEnabled,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = contentPadding,
                )
                ActionButton(
                    label = secondLabel,
                    onClick = onSecond,
                    enabled = secondEnabled,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = contentPadding,
                )
            }
        }
    }
}

/**
 * Dos acciones siempre en una sola fila, con etiqueta compacta para que acciones largas como
 * «Importar desde archivo» quepan junto a su acción principal en móvil.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CompactButtonRow(
    firstLabel: String,
    secondLabel: String,
    onFirst: () -> Unit,
    onSecond: () -> Unit,
    modifier: Modifier = Modifier,
    firstEnabled: Boolean = true,
    secondEnabled: Boolean = true,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CompactActionButton(
            label = firstLabel,
            onClick = onFirst,
            enabled = firstEnabled,
            modifier = Modifier.weight(1f),
        )
        CompactActionButton(
            label = secondLabel,
            onClick = onSecond,
            enabled = secondEnabled,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CompactActionButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val containerHeight = ButtonDefaults.MinHeight
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(containerHeight),
        shapes = ButtonDefaults.shapes(),
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ActionButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val containerHeight = ButtonDefaults.MinHeight
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(containerHeight),
        shapes = ButtonDefaults.shapes(),
        contentPadding = contentPadding,
    ) {
        Text(
            text = label,
            style = ButtonDefaults.textStyleFor(containerHeight),
            maxLines = 1,
            softWrap = false,
        )
    }
}
