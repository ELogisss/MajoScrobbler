package dev.elogisss.majoscrobbler.ui.components

/** Un slider necesita al menos 7 posiciones (steps >= 5) para mostrar presets rápidos. */
internal const val MIN_SLIDER_PRESET_STEPS = 5

/** Presets solo tienen sentido con 3 atajos (bajo/centro/alto) y un slider de muchos pasos. */
internal fun shouldShowSliderPresets(steps: Int, presets: List<SliderPreset>): Boolean =
    presets.size == 3 && steps >= MIN_SLIDER_PRESET_STEPS

/** Construye los tres atajos estándar: valor mínimo, valor por defecto y valor máximo. */
internal fun lowCenterHighPresets(
    lowLabel: String,
    centerLabel: String,
    highLabel: String,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
): List<SliderPreset> = listOf(
    SliderPreset(lowLabel, valueRange.start),
    SliderPreset(centerLabel, defaultValue.coerceIn(valueRange.start, valueRange.endInclusive)),
    SliderPreset(highLabel, valueRange.endInclusive),
)
