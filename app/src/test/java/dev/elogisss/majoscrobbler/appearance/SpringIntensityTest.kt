package dev.elogisss.majoscrobbler.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpringIntensityTest {
    @Test
    fun pressExpansionIsLinearAndRecalibratedTo75PercentOfOldMax() {
        assertEquals(0f, springPressExpansionRatio(0f), 0.00001f)
        assertEquals(BASE_PRESS_EXPANSION_RATIO * 0.75f * 0.5f, springPressExpansionRatio(0.5f), 0.00001f)
        assertEquals(BASE_PRESS_EXPANSION_RATIO * 0.75f, springPressExpansionRatio(1f), 0.00001f)
        assertTrue(springPressExpansionRatio(1f) < BASE_PRESS_EXPANSION_RATIO)
        assertEquals(0f, springPressExpansionRatio(-2f), 0.00001f)
        assertEquals(springPressExpansionRatio(1f), springPressExpansionRatio(4f), 0.00001f)
    }

    @Test
    fun pressedWeightExpandsOnlyPressedButtonToConfiguredRatio() {
        assertEquals(1f, springPressedWeight(0.5f, 1), 0f)
        assertEquals(1f, springPressedWeight(0f, 3), 0f)
        val ratio = springPressExpansionRatio(0.75f)
        val items = 3
        val pressedWeight = springPressedWeight(0.75f, items)
        // Con pesos [pressedWeight, 1, 1], la cuota del pulsado crece exactamente `ratio`
        // respecto a su cuota base 1/3, y los otros dos conservan pesos iguales entre sí.
        val pressedShare = pressedWeight / (pressedWeight + 2f)
        val baseShare = 1f / items
        assertEquals(baseShare * (1f + ratio), pressedShare, 0.00001f)
        assertTrue(pressedWeight > 1f)
    }

    @Test
    fun springIntensitySanitizesAndClamps() {
        assertEquals(DEFAULT_SPRING_INTENSITY, sanitizeSpringIntensity(Float.NaN), 0f)
        assertEquals(DEFAULT_SPRING_INTENSITY, sanitizeSpringIntensity(Float.POSITIVE_INFINITY), 0f)
        assertEquals(0f, sanitizeSpringIntensity(-1f), 0f)
        assertEquals(1f, sanitizeSpringIntensity(2f), 0f)
        assertEquals(0.25f, sanitizeSpringIntensity(0.25f), 0f)
    }

    @Test
    fun effectiveMotionStyleFollowsSpringIntensity() {
        assertEquals(MotionStyle.STANDARD, AppearanceOptions(springIntensity = 0f).effectiveMotionStyle())
        assertEquals(MotionStyle.EXPRESSIVE, AppearanceOptions(springIntensity = 0.5f).effectiveMotionStyle())
        assertEquals(MotionStyle.EXPRESSIVE, AppearanceOptions(springIntensity = 1f).effectiveMotionStyle())
    }
}
