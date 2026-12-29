package dev.elogisss.majoscrobbler.appearance

import androidx.compose.ui.graphics.Color
import com.google.android.material.color.utilities.Hct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class CustomThemeEngineTest {
    private val seed = 0xFF6750A4.toInt()

    private fun spec(
        paletteStyle: CustomPaletteStyle = CustomPaletteStyle.TONAL_SPOT,
        contrast: CustomContrast = CustomContrast.MEDIUM,
        colorStyle: CustomColorStyle = CustomColorStyle.BOLD,
        isDark: Boolean = false,
    ) = CustomThemeSpec(
        seedArgb = seed,
        paletteStyle = paletteStyle,
        contrast = contrast,
        colorStyle = colorStyle,
        isDark = isDark,
    )

    @Test
    fun schemeHasAllComposeRolesInLightAndDark() {
        listOf(false, true).forEach { dark ->
            val scheme = CustomThemeEngine.scheme(spec(isDark = dark))
            assertTrue(scheme.background.alpha > 0f)
            assertTrue(scheme.surface.alpha > 0f)
            assertTrue(scheme.onSurface.alpha > 0f)
            assertNotEquals(Color.Transparent, scheme.background)
            assertNotEquals(scheme.primary, scheme.primaryContainer)
            assertNotEquals(scheme.surfaceContainer, scheme.surfaceContainerHighest)
            assertNotEquals(Color.Transparent, scheme.surfaceContainerHighest)
        }
    }

    @Test
    fun paletteStylesChangeRoles() {
        val primaryValues = CustomPaletteStyle.entries.map { style ->
            CustomThemeEngine.scheme(spec(paletteStyle = style)).primary
        }
        assertTrue(primaryValues.distinct().size >= 4)
    }

    @Test
    fun contrastChangesRoles() {
        val low = CustomThemeEngine.scheme(spec(contrast = CustomContrast.LOW))
        val high = CustomThemeEngine.scheme(spec(contrast = CustomContrast.HIGH))
        assertTrue(
            low.primary != high.primary ||
                low.onSurface != high.onSurface ||
                low.background != high.background,
        )
    }

    @Test
    fun colorStylesChangeChroma() {
        val pastel = CustomThemeEngine.scheme(spec(colorStyle = CustomColorStyle.PASTEL))
        val bold = CustomThemeEngine.scheme(spec(colorStyle = CustomColorStyle.BOLD))
        val vibrant = CustomThemeEngine.scheme(spec(colorStyle = CustomColorStyle.VIBRANT))
        assertNotEquals(pastel.primary, vibrant.primary)
        assertNotEquals(bold.primary, vibrant.primary)
        assertNotEquals(pastel.primary, bold.primary)
    }

    @Test
    fun systemColorsAvailabilityOnlyFromApi31() {
        assertFalse(customSystemColorsAvailable(30))
        assertTrue(customSystemColorsAvailable(31))
    }

    @Test
    fun hueShiftPreservesToneAndChroma() {
        val shifted = hueShiftedSeed(seed, 120f)
        val originalHct = Hct.fromInt(seed)
        val shiftedHct = Hct.fromInt(shifted)
        assertTrue(abs(originalHct.chroma - shiftedHct.chroma) < 2.0)
        assertTrue(abs(originalHct.tone - shiftedHct.tone) < 2.0)
        assertTrue(abs(originalHct.hue - shiftedHct.hue) > 30.0)
    }

    @Test
    fun randomSeedAlwaysBelongsToSeedChoices() {
        val random = Random(42)
        var current = CustomSeedChoices.first()
        repeat(50) {
            current = randomCustomSeed(current, random)
            assertTrue(current in CustomSeedChoices)
        }
    }

    @Test
    fun presetsAreUniqueOpaqueColors() {
        assertEquals(8, CustomPalettePresets.size)
        assertEquals(CustomPalettePresets.size, CustomPalettePresets.distinct().size)
        assertTrue(CustomPalettePresets.all { (it ushr 24) == 0xFF })
        assertEquals(18, CustomSeedChoices.size)
        assertEquals(CustomSeedChoices.size, CustomSeedChoices.distinct().size)
        assertTrue(CustomSeedChoices.all { (it ushr 24) == 0xFF })
    }
}
