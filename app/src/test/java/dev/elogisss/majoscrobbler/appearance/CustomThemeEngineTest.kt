@file:SuppressLint("RestrictedApi")

package dev.elogisss.majoscrobbler.appearance

import android.annotation.SuppressLint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.google.android.material.color.utilities.Hct
import java.util.Locale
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
        isDark: Boolean = false,
    ) = CustomThemeSpec(
        seedArgb = seed,
        paletteStyle = paletteStyle,
        contrast = contrast,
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
    fun systemColorsAvailabilityOnlyFromApi31() {
        assertFalse(customSystemColorsAvailable(30))
        assertTrue(customSystemColorsAvailable(31))
    }

    @Test
    fun dynamicColorFallsBackToBrandBeforeApi31() {
        assertEquals(ColorMode.DYNAMIC, effectiveColorMode(ColorMode.DYNAMIC, 31))
        assertEquals(ColorMode.OWN, effectiveColorMode(ColorMode.DYNAMIC, 30))
        assertEquals(ColorMode.OWN, effectiveColorMode(ColorMode.OWN, 34))
        assertEquals(ColorMode.CUSTOM, effectiveColorMode(ColorMode.CUSTOM, 30))
    }

    @Test
    fun hueShiftPreservesToneAndChromaAndIsIdempotent() {
        val shifted = seedWithHue(seed, 120f)
        val originalHct = Hct.fromInt(seed)
        val shiftedHct = Hct.fromInt(shifted)
        assertTrue(abs(originalHct.chroma - shiftedHct.chroma) < 2.0)
        assertTrue(abs(originalHct.tone - shiftedHct.tone) < 2.0)
        assertTrue(abs(originalHct.hue - shiftedHct.hue) > 30.0)
        val reapplied = seedWithHue(shifted, 120f)
        val reappliedHct = Hct.fromInt(reapplied)
        assertTrue(abs(reappliedHct.hue - 120.0) < 2.0)
        assertTrue(abs(reappliedHct.tone - shiftedHct.tone) < 2.0)
    }

    @Test
    fun hueBarFractionAndSeedPositionStayInSync() {
        assertEquals(0f, hueFromBarFraction(-1f), 0f)
        assertEquals(0f, hueFromBarFraction(0f), 0f)
        assertEquals(180f, hueFromBarFraction(0.5f), 0.01f)
        assertEquals(359.999f, hueFromBarFraction(1.5f), 0.01f)
        val centered = seedWithHue(seed, hueFromBarFraction(0.5f))
        assertEquals(0.5f, barFractionFromSeed(centered), 0.01f)
        val rightEdge = seedWithHue(seed, hueFromBarFraction(1f))
        assertTrue(barFractionFromSeed(rightEdge) > 0.99f)
    }

    @Test
    fun allPalettesContrastsAndStylesProduceValidAccessibleSchemes() {
        CustomPaletteStyle.entries.forEach { palette ->
            CustomContrast.entries.forEach { contrast ->
                listOf(false, true).forEach { dark ->
                    val scheme = CustomThemeEngine.scheme(
                        CustomThemeSpec(
                            seedArgb = seed,
                            paletteStyle = palette,
                            contrast = contrast,
                            isDark = dark,
                        ),
                    )
                    listOf(
                        scheme.primary, scheme.onPrimary, scheme.primaryContainer,
                        scheme.onPrimaryContainer, scheme.secondary, scheme.onSecondary,
                        scheme.secondaryContainer, scheme.onSecondaryContainer,
                        scheme.tertiary, scheme.onTertiary, scheme.tertiaryContainer,
                        scheme.onTertiaryContainer, scheme.background, scheme.onBackground,
                        scheme.surface, scheme.onSurface, scheme.surfaceVariant,
                        scheme.onSurfaceVariant, scheme.surfaceTint, scheme.inverseSurface,
                        scheme.inverseOnSurface, scheme.outline, scheme.outlineVariant,
                        scheme.error, scheme.onError, scheme.errorContainer,
                        scheme.onErrorContainer, scheme.scrim, scheme.surfaceBright,
                        scheme.surfaceDim, scheme.surfaceContainerLowest,
                        scheme.surfaceContainerLow, scheme.surfaceContainer,
                        scheme.surfaceContainerHigh, scheme.surfaceContainerHighest,
                        scheme.primaryFixed, scheme.primaryFixedDim, scheme.onPrimaryFixed,
                        scheme.onPrimaryFixedVariant, scheme.secondaryFixed,
                        scheme.secondaryFixedDim, scheme.onSecondaryFixed,
                        scheme.onSecondaryFixedVariant, scheme.tertiaryFixed,
                        scheme.tertiaryFixedDim, scheme.onTertiaryFixed,
                        scheme.onTertiaryFixedVariant,
                    ).forEach { color ->
                        assertEquals(1f, color.alpha, 0f)
                        assertTrue(color != Color.Unspecified)
                    }
                    assertTrue(
                        "primary/onPrimary $palette $contrast dark=$dark",
                        contrastRatio(scheme.primary, scheme.onPrimary) >= 3.0,
                    )
                    assertTrue(
                        "surface/onSurface $palette $contrast dark=$dark",
                        contrastRatio(scheme.surface, scheme.onSurface) >= 4.5,
                    )
                }
            }
        }
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return maxOf(la, lb) / minOf(la, lb)
    }

    @Test
    fun randomPaletteAlwaysBelongsToPresetsAndChangesSelection() {
        val random = Random(42)
        var current = CustomPalettes.first()
        var currentStyle = current.paletteStyle ?: CustomPaletteStyle.TONAL_SPOT
        repeat(50) {
            val next = randomCustomPalette(current.seedArgb, currentStyle, random)
            assertTrue(next in CustomPalettes)
            val nextStyle = next.paletteStyle ?: currentStyle
            assertTrue(
                next.seedArgb != current.seedArgb || nextStyle != currentStyle,
            )
            current = next
            currentStyle = nextStyle
        }
    }

    @Test
    fun palettesHaveRequiredFamiliesAndUniqueSeeds() {
        assertTrue(CustomPalettes.size >= 48)
        assertEquals(CustomPalettes.size, CustomPalettes.map { it.seedArgb }.distinct().size)
        PaletteFamily.entries.forEach { family ->
            val count = CustomPalettes.count { it.family == family }
            assertTrue("familia $family con $count paletas", count >= 6)
        }
        assertTrue(CustomPalettes.all { (it.seedArgb ushr 24) == 0xFF })
    }

    @Test
    fun everyPaletteHasDistinctPrimaryAndContainerInLightAndDark() {
        val styles = CustomPaletteStyle.entries.filter { it != CustomPaletteStyle.MONOCHROME }
        listOf(false, true).forEach { isDark ->
            styles.forEach { globalStyle ->
                val swatches = CustomPalettes.map { palette ->
                    palette to CustomThemeEngine.swatch(
                        CustomThemeSpec(
                            seedArgb = palette.seedArgb,
                            paletteStyle = palette.paletteStyle ?: globalStyle,
                            contrast = CustomContrast.MEDIUM,
                            isDark = isDark,
                        ),
                    )
                }
                val duplicates = swatches
                    .groupBy { it.second.primary to it.second.primaryContainer }
                    .filterValues { it.size > 1 }
                assertTrue(
                    "Paletas con el mismo primary/primaryContainer " +
                        "(estilo=$globalStyle, dark=$isDark): " +
                        duplicates.values.joinToString { group ->
                            group.joinToString(" / ") { paletteLabel(it.first) }
                        },
                    duplicates.isEmpty(),
                )
            }
        }
    }

    private fun paletteLabel(palette: CustomPalette): String =
        "0x${String.format(Locale.ROOT, "%08X", palette.seedArgb)}"

    @Test
    fun sanitizeSeedRejectsTransparentAndBlackAndForcesOpaque() {
        assertEquals(DEFAULT_CUSTOM_COLOR_ARGB, sanitizeCustomSeedArgb(0))
        assertEquals(DEFAULT_CUSTOM_COLOR_ARGB, sanitizeCustomSeedArgb(0xFF000000.toInt()))
        assertEquals(0xFF1E6FD9.toInt(), sanitizeCustomSeedArgb(0x001E6FD9))
        assertEquals(0xFF1E6FD9.toInt(), sanitizeCustomSeedArgb(0xFF1E6FD9.toInt()))
    }

    @Test
    fun swatchMatchesFullSchemeRoles() {
        val spec = CustomThemeSpec(
            seedArgb = seed,
            paletteStyle = CustomPaletteStyle.EXPRESSIVE,
            contrast = CustomContrast.HIGH,
            isDark = true,
        )
        val scheme = CustomThemeEngine.scheme(spec)
        val swatch = CustomThemeEngine.swatch(spec)
        assertEquals(scheme.primary, swatch.primary)
        assertEquals(scheme.onPrimary, swatch.onPrimary)
        assertEquals(scheme.primaryContainer, swatch.primaryContainer)
        assertEquals(scheme.secondary, swatch.secondary)
        assertEquals(scheme.secondaryContainer, swatch.secondaryContainer)
        assertEquals(scheme.tertiary, swatch.tertiary)
        assertEquals(scheme.surfaceContainer, swatch.surfaceContainer)
        assertEquals(scheme.onSurface, swatch.onSurface)
    }

    @Test
    fun extremeSeedsProduceValidAccessibleSchemesAcrossAllStyles() {
        val seeds = CustomPalettes.map { it.seedArgb } +
            listOf(0xFFFFFFFF.toInt(), 0xFF808080.toInt())
        seeds.forEach { seedValue ->
            listOf(false, true).forEach { dark ->
                val scheme = CustomThemeEngine.scheme(
                    CustomThemeSpec(
                        seedArgb = seedValue,
                        paletteStyle = CustomPaletteStyle.TONAL_SPOT,
                        contrast = CustomContrast.MEDIUM,
                        isDark = dark,
                    ),
                )
                listOf(
                    scheme.primary to scheme.onPrimary,
                    scheme.primaryContainer to scheme.onPrimaryContainer,
                    scheme.secondary to scheme.onSecondary,
                    scheme.secondaryContainer to scheme.onSecondaryContainer,
                    scheme.tertiary to scheme.onTertiary,
                    scheme.tertiaryContainer to scheme.onTertiaryContainer,
                    scheme.surface to scheme.onSurface,
                    scheme.error to scheme.onError,
                    scheme.errorContainer to scheme.onErrorContainer,
                    scheme.surfaceContainer to scheme.onSurface,
                ).forEach { (background, foreground) ->
                    assertEquals(1f, background.alpha, 0f)
                    assertEquals(1f, foreground.alpha, 0f)
                    assertTrue(
                        "contrast seed=$seedValue dark=$dark",
                        contrastRatio(background, foreground) >= 3.0,
                    )
                }
            }
        }
    }

    @Test
    fun extremeSeedsAcrossAllPaletteStylesStayValid() {
        val extremeSeeds = listOf(0xFFFFFFFF.toInt(), 0xFF808080.toInt())
        extremeSeeds.forEach { seedValue ->
            CustomPaletteStyle.entries.forEach { palette ->
                listOf(false, true).forEach { dark ->
                    val scheme = CustomThemeEngine.scheme(
                        CustomThemeSpec(
                            seedArgb = seedValue,
                            paletteStyle = palette,
                            contrast = CustomContrast.MEDIUM,
                            isDark = dark,
                        ),
                    )
                    assertTrue(scheme.primary.alpha > 0f)
                    assertTrue(scheme.surfaceContainerHighest.alpha > 0f)
                    assertTrue(
                        "primary seed=$seedValue $palette dark=$dark",
                        contrastRatio(scheme.primary, scheme.onPrimary) >= 3.0,
                    )
                    assertTrue(
                        "surface seed=$seedValue $palette dark=$dark",
                        contrastRatio(scheme.surface, scheme.onSurface) >= 4.5,
                    )
                }
            }
        }
    }

    @Test
    fun hueShiftHandlesNegativeAndAchromaticSeeds() {
        val negative = seedWithHue(seed, -90f)
        val negativeHue = Hct.fromInt(negative).hue
        assertTrue(negativeHue in 260.0..275.0)
        val gray = seedWithHue(0xFF808080.toInt(), 90f)
        val grayHct = Hct.fromInt(gray)
        assertTrue(grayHct.chroma < 2.0)
    }
}
