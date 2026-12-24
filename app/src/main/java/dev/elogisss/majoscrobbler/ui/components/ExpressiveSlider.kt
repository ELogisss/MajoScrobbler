package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics
import kotlin.math.abs
import kotlin.math.roundToInt

/** Preset pulsable mostrado debajo de un slider; el valor pertenece al dominio del slider. */
data class SliderPreset(
    val label: String,
    val value: Float,
)

/**
 * Slider Expressive reutilizable: valor destacado, botón Restablecer, slider con marcas,
 * etiquetas bajo la pista y presets conectados debajo. No repite título: el título es opcional
 * porque las tarjetas de Apariencia ya lo muestran en su cabecera.
 */
@Composable
fun ExpressiveSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueText: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    defaultValue: Float? = null,
    tickLabels: List<String> = emptyList(),
    presets: List<SliderPreset> = emptyList(),
) {
    val haptics = rememberAppHaptics()
    val safeValue = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val safeSteps = steps.coerceAtLeast(0)
    val step = if (valueRange.endInclusive > valueRange.start) {
        (valueRange.endInclusive - valueRange.start) / (safeSteps + 1)
    } else {
        0f
    }
    val sliderState = rememberSliderState(
        value = safeValue,
        steps = safeSteps,
        trackRange = valueRange,
    )
    var lastSent by remember { mutableFloatStateOf(safeValue) }
    LaunchedEffect(safeValue) {
        sliderState.value = safeValue
        lastSent = safeValue
    }
    val resetValue = defaultValue
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            if (resetValue != null && abs(safeValue - resetValue) > 0.0001f) {
                TextButton(
                    onClick = {
                        lastSent = resetValue
                        onValueChange(resetValue)
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.appearance_reset),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        if (valueRange.endInclusive > valueRange.start) {
            Slider(
                state = sliderState,
                onValueChange = { raw ->
                    val snapped = if (step > 0f) {
                        valueRange.start +
                            ((raw - valueRange.start) / step).roundToInt() * step
                    } else {
                        raw
                    }
                    val next = snapped.coerceIn(valueRange.start, valueRange.endInclusive)
                    if (abs(next - lastSent) > 0.0001f) {
                        lastSent = next
                        haptics.light()
                        onValueChange(next)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (tickLabels.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                tickLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (presets.isNotEmpty()) {
            val selectedPreset = presets.indexOfFirst { abs(it.value - safeValue) <= 0.005f }
            OptionToggleGroup(
                labels = presets.map { it.label },
                selectedIndex = selectedPreset,
                onSelect = { index ->
                    val presetValue = presets[index].value
                    lastSent = presetValue
                    onValueChange(presetValue)
                },
            )
        }
    }
}
