package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** Espera sin mover el slider antes de aplicar el valor al tema completo. */
const val SLIDER_COMMIT_DELAY_MILLIS = 1_000L

/** Preset pulsable mostrado debajo de un slider; el valor pertenece al dominio del slider. */
data class SliderPreset(
    val label: String,
    val value: Float,
)

/**
 * Slider Expressive reutilizable: valor destacado, botón Restablecer, slider con marcas,
 * etiquetas bajo la pista y presets conectados debajo. No repite título: el título es opcional
 * porque las tarjetas de Apariencia ya lo muestran en su cabecera.
 *
 * El arrastre mueve el thumb y la etiqueta de valor de forma local y fluida; [onValueChange] se
 * aplica al soltar el dedo o cuando el valor lleva [SLIDER_COMMIT_DELAY_MILLIS] sin cambiar. Así
 * los reajustes pesados del tema (densidad, texto, fondo) no ocurren en cada frame del arrastre.
 * El hueco de Restablecer está siempre reservado para que la tarjeta no cambie de altura al
 * aparecer o desaparecer.
 */
@Composable
fun ExpressiveSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueText: (Float) -> String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    defaultValue: Float? = null,
    presets: List<SliderPreset> = emptyList(),
    compactPresets: Boolean = false,
) {
    val haptics = rememberAppHaptics()
    val safeValue = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val safeSteps = steps.coerceAtLeast(0)
    val step = if (valueRange.endInclusive > valueRange.start) {
        (valueRange.endInclusive - valueRange.start) / (safeSteps + 1)
    } else {
        0f
    }
    val sliderState = key(safeSteps, valueRange) {
        rememberSliderState(
            value = safeValue,
            steps = safeSteps,
            trackRange = valueRange,
        )
    }
    var draftValue by remember { mutableFloatStateOf(safeValue) }
    var lastSent by remember { mutableFloatStateOf(safeValue) }
    var interacting by remember { mutableStateOf(false) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    fun commit(target: Float) {
        val safe = target.coerceIn(valueRange.start, valueRange.endInclusive)
        if (abs(safe - lastSent) > 0.0001f) {
            lastSent = safe
            currentOnValueChange(safe)
        }
    }

    LaunchedEffect(safeValue, safeSteps, valueRange) {
        if (!interacting) {
            sliderState.value = safeValue
            draftValue = safeValue
            lastSent = safeValue
        }
    }
    LaunchedEffect(draftValue, interacting) {
        if (interacting && abs(draftValue - lastSent) > 0.0001f) {
            delay(SLIDER_COMMIT_DELAY_MILLIS)
            commit(draftValue)
        }
    }

    val resetValue = defaultValue
    val showReset = resetValue != null && abs(draftValue - resetValue) > 0.0001f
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
                text = valueText(draftValue),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            if (resetValue != null) {
                TextButton(
                    onClick = {
                        interacting = false
                        draftValue = resetValue
                        sliderState.value = resetValue
                        commit(resetValue)
                    },
                    enabled = showReset,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .alpha(if (showReset) 1f else 0f)
                        .then(if (showReset) Modifier else Modifier.clearAndSetSemantics {}),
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
                    if (abs(next - draftValue) > 0.0001f) {
                        interacting = true
                        draftValue = next
                        sliderState.value = next
                        haptics.light()
                    }
                },
                onValueChangeFinished = {
                    interacting = false
                    commit(draftValue)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (shouldShowSliderPresets(safeSteps, presets)) {
            val selectedPreset = presets.indexOfFirst { abs(it.value - draftValue) <= 0.005f }
            OptionToggleGroup(
                labels = presets.map { it.label },
                selectedIndex = selectedPreset,
                onSelect = { index ->
                    val presetValue = presets[index].value
                    interacting = false
                    draftValue = presetValue
                    sliderState.value = presetValue
                    haptics.light()
                    commit(presetValue)
                },
                compact = compactPresets,
            )
        }
    }
}
