package dev.elogisss.majoscrobbler.ui.components

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class SliderPresetsTest {
    private val threePresets = listOf(
        SliderPreset("low", 0f),
        SliderPreset("center", 0.5f),
        SliderPreset("high", 1f),
    )

    @Test
    fun hidesPresetsOnFewStepSliders() {
        assertFalse(shouldShowSliderPresets(steps = 0, presets = threePresets))
        assertFalse(shouldShowSliderPresets(steps = 1, presets = threePresets))
        assertFalse(shouldShowSliderPresets(steps = 2, presets = threePresets))
        assertFalse(shouldShowSliderPresets(steps = 4, presets = threePresets))
    }

    @Test
    fun showsExactlyThreePresetsOnManyStepSliders() {
        assertTrue(shouldShowSliderPresets(steps = 5, presets = threePresets))
        assertTrue(shouldShowSliderPresets(steps = 14, presets = threePresets))
        assertFalse(shouldShowSliderPresets(steps = 14, presets = threePresets.drop(1)))
        assertFalse(shouldShowSliderPresets(steps = 14, presets = threePresets + SliderPreset("x", 2f)))
    }

    @Test
    fun lowCenterHighUsesRangeAndDefault() {
        val presets = lowCenterHighPresets(
            lowLabel = "Bajo",
            centerLabel = "Medio",
            highLabel = "Alto",
            valueRange = 0.5f..2f,
            defaultValue = 1f,
        )
        assertEquals(listOf("Bajo", "Medio", "Alto"), presets.map { it.label })
        assertEquals(listOf(0.5f, 1f, 2f), presets.map { it.value })
    }
}
