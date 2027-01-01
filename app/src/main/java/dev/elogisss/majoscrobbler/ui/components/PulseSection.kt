package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.ui.home.HomePulsePeriod
import dev.elogisss.majoscrobbler.ui.home.formatPulseRangeLabel
import dev.elogisss.majoscrobbler.ui.home.pulsePointHistoryRange
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled
import dev.elogisss.majoscrobbler.viewer.HistoryRange

/**
 * Fila de cabecera de Pulse compartida por Inicio y las fichas de detalle:
 * título «Pulse», selector compacto con icono y botón de abrir.
 */
@Composable
fun PulsePeriodRow(
    selected: HomePulsePeriod,
    onSelect: (HomePulsePeriod) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionLabel(stringResource(R.string.home_pulse_title))
        PeriodDropdown(
            options = HomePulsePeriod.entries.map { period ->
                PeriodOption(
                    value = period,
                    label = stringResource(period.labelRes),
                    icon = period.icon(),
                )
            },
            selected = selected,
            onSelect = onSelect,
            modifier = Modifier.weight(1f),
            compact = true,
            contentDescription = stringResource(R.string.home_pulse_title),
        )
        HeaderIconAction(
            icon = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = stringResource(R.string.home_open_pulse),
            onClick = onOpen,
        )
    }
}

internal fun HomePulsePeriod.icon(): ImageVector = when (this) {
    HomePulsePeriod.DAY -> Icons.Filled.Today
    HomePulsePeriod.WEEK -> Icons.Filled.ViewWeek
    HomePulsePeriod.MONTH -> Icons.Filled.CalendarMonth
    HomePulsePeriod.YEAR -> Icons.Filled.DateRange
}

/** Tarjeta de Pulse con las 12 filas onduladas clicables que abren Historial en ese rango. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PulseRowsCard(
    points: List<PulsePoint>,
    period: HomePulsePeriod,
    onOpenRange: (HistoryRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val countColor = MaterialTheme.colorScheme.onSurface
    val maxValue = points.maxOfOrNull { it.scrobbles }?.coerceAtLeast(1) ?: 1
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val wavelength = WavyProgressIndicatorDefaults.LinearDeterminateWavelength
    val waveSpeed = if (animationsEnabled) wavelength else 0.dp
    val appLocale = rememberAppLocale()
    val labels = remember(points, appLocale) {
        points.map { point -> formatPulseRangeLabel(point.range, appLocale) }
    }

    TonalCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            points.forEachIndexed { index, point ->
                val totalFraction = (point.scrobbles.toFloat() / maxValue.toFloat())
                    .coerceIn(0f, 1f)
                val realFraction = if (point.scrobbles > 0) {
                    (point.realScrobbles.toFloat() / maxValue.toFloat())
                        .coerceIn(0f, totalFraction)
                } else {
                    0f
                }
                val targetRange = remember(point.range, period) {
                    pulsePointHistoryRange(point.range, period)
                }
                PulseRow(
                    label = labels[index],
                    scrobbles = point.scrobbles,
                    totalFraction = totalFraction,
                    realFraction = realFraction,
                    waveSpeed = waveSpeed,
                    primary = primary,
                    tertiary = tertiary,
                    track = track,
                    countColor = countColor,
                    onClick = targetRange?.let { range -> { onOpenRange(range) } },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PulseRow(
    label: String,
    scrobbles: Int,
    totalFraction: Float,
    realFraction: Float,
    waveSpeed: Dp,
    primary: Color,
    tertiary: Color,
    track: Color,
    countColor: Color,
    onClick: (() -> Unit)?,
) {
    val wavelength = WavyProgressIndicatorDefaults.LinearDeterminateWavelength
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 44.dp) {
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.28f),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                // La capa terciaria marca el total (reales + extra); la primaria se superpone
                // solo sobre la parte real. Ambas comparten onda y amplitud, incluso al 100 %.
                LinearWavyProgressIndicator(
                    progress = { totalFraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = tertiary,
                    trackColor = track,
                    amplitude = { 1f },
                    wavelength = wavelength,
                    waveSpeed = waveSpeed,
                    stopSize = 0.dp,
                )
                LinearWavyProgressIndicator(
                    progress = { realFraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = primary,
                    trackColor = Color.Transparent,
                    amplitude = { 1f },
                    wavelength = wavelength,
                    waveSpeed = waveSpeed,
                    stopSize = 0.dp,
                )
            }
            Text(
                text = scrobbles.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = countColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.widthIn(min = 40.dp),
            )
        }
    }
    }
}
