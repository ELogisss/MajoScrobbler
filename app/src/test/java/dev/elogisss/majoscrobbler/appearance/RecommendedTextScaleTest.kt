package dev.elogisss.majoscrobbler.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendedTextScaleTest {
    private fun probe(
        role: TextFitRole = TextFitRole.BUTTON,
        text: String = "texto",
        widthAtBasePx: Float,
        availableWidthPx: Float,
    ) = TextFitProbe(
        role = role,
        text = text,
        widthAtBasePx = widthAtBasePx,
        availableWidthPx = availableWidthPx,
    )

    @Test
    fun fitsAt100KeepsFullScale() {
        val probes = listOf(
            probe(TextFitRole.TITLE, "Título", 190f, 250f),
            probe(TextFitRole.TAB, "Cabeceras", 95f, 120f),
            probe(TextFitRole.BUTTON, "Guardar", 120f, 180f),
            probe(TextFitRole.NAV_BAR, "Historial", 80f, 100f),
        )

        val result = selectRecommendedTextScale(probes)

        assertEquals(1f, result.textScale, 0.0001f)
        assertEquals(1f, result.recommendedTextScale, 0.0001f)
        assertFalse(result.titlesWrapToTwoLines)
        assertTrue(result.appliesToCurrentSetting)
    }

    @Test
    fun fitsAt90PicksHighestFittingStep() {
        val probes = listOf(
            probe(TextFitRole.BUTTON, "Vaciar cola de pendientes", 270f, 250f),
            probe(TextFitRole.TAB, "Cabeceras", 90f, 110f),
        )

        val result = selectRecommendedTextScale(probes)

        // 270 * 0.95 = 256.5 > 250; 270 * 0.90 = 243 <= 250.
        assertEquals(0.90f, result.textScale, 0.0001f)
        assertEquals(0.90f, result.recommendedTextScale, 0.0001f)
        assertFalse(result.titlesWrapToTwoLines)
        assertTrue(result.appliesToCurrentSetting)
    }

    @Test
    fun fitsAtMinStepKeeps85WithoutWrapping() {
        val probes = listOf(
            probe(TextFitRole.TITLE, "Título", 280f, 240f),
        )

        val result = selectRecommendedTextScale(probes)

        // 280 * 0.90 = 252 > 240; 280 * 0.85 = 238 <= 240.
        assertEquals(0.85f, result.textScale, 0.0001f)
        assertFalse(result.titlesWrapToTwoLines)
        assertTrue(result.appliesToCurrentSetting)
    }

    @Test
    fun doesNotFitEvenAt85FallsBackTo85AndWrapsTitles() {
        val probes = listOf(
            probe(TextFitRole.TITLE, "Apps permitidas y bloqueadas", 420f, 250f),
            probe(TextFitRole.BUTTON, "Guardar", 100f, 200f),
        )

        val result = selectRecommendedTextScale(probes)

        assertEquals(0.85f, result.textScale, 0.0001f)
        assertEquals(0.85f, result.recommendedTextScale, 0.0001f)
        assertTrue(result.titlesWrapToTwoLines)
        assertTrue(result.appliesToCurrentSetting)
    }

    @Test
    fun existingManualValueIsNeverOverwritten() {
        val probes = listOf(
            probe(TextFitRole.BUTTON, "Vaciar cola de pendientes", 270f, 250f),
        )

        val result = selectRecommendedTextScale(probes, existingManualScale = 1.25f)

        assertEquals(1.25f, result.textScale, 0.0001f)
        assertEquals(0.90f, result.recommendedTextScale, 0.0001f)
        assertFalse(result.appliesToCurrentSetting)
    }

    @Test
    fun existingManualDefaultIsPreservedEvenWhenLowerScaleFitsBetter() {
        val probes = listOf(
            probe(TextFitRole.BUTTON, "Vaciar cola de pendientes", 300f, 250f),
        )

        val result = selectRecommendedTextScale(probes, existingManualScale = 1f)

        assertEquals(1f, result.textScale, 0.0001f)
        assertEquals(0.85f, result.recommendedTextScale, 0.0001f)
        assertFalse(result.appliesToCurrentSetting)
        assertTrue(result.titlesWrapToTwoLines)
    }

    @Test
    fun at360dpNormalSystemFontUsesMinimumAndWrapsLongTitle() {
        // Medidas representativas a 360dp: "Apps permitidas y bloqueadas" a headlineMedium no
        // cabe ni al 85 % en una línea, así que baja al mínimo y deja que el título envuelva.
        val probes = probesAt360dp(systemFontScale = 1f)

        val result = selectRecommendedTextScale(probes)

        assertEquals(MIN_RECOMMENDED_TEXT_SCALE, result.textScale, 0.0001f)
        assertTrue(result.titlesWrapToTwoLines)
    }

    @Test
    fun at360dpLargeSystemFontStillClampsToMinimum() {
        val probes = probesAt360dp(systemFontScale = 1.4f)

        val result = selectRecommendedTextScale(probes)

        assertEquals(MIN_RECOMMENDED_TEXT_SCALE, result.textScale, 0.0001f)
        assertTrue(result.titlesWrapToTwoLines)
    }

    /**
     * Simula las medidas reales a 360dp: anchuras disponibles con los paddings de la app y
     * anchuras de texto escaladas por el `fontScale` del sistema. La densidad se cancela al
     * comparar píxeles contra píxeles, así que se expresa en dp equivalentes.
     */
    private fun probesAt360dp(systemFontScale: Float): List<TextFitProbe> {
        val screenWidthDp = 360f
        val titleAvailable = screenWidthDp - 24f * 2f - 48f - 12f // página + volver + gap
        val tabAvailable = screenWidthDp - 24f * 2f - 12f * 2f
        val buttonAvailable = screenWidthDp - 24f * 2f - 16f * 2f - 16f * 2f
        val navAvailable = screenWidthDp - 16f * 2f - 220f - 6f

        fun measured(baseWidthDp: Float) = baseWidthDp * systemFontScale

        return listOf(
            // Título más largo ("Apps permitidas y bloqueadas") a headlineMedium (~378dp a 100 %).
            probe(TextFitRole.TITLE, "Apps permitidas y bloqueadas", measured(378f), titleAvailable),
            // Pestaña más larga en una celda de ancho completo.
            probe(TextFitRole.TAB, "Clásica (legacy)", measured(100f), tabAvailable),
            // Botón largo en tarjeta a ancho completo.
            probe(TextFitRole.BUTTON, "Vaciar cola de pendientes", measured(161f), buttonAvailable),
            // Etiqueta más larga de la cápsula de navegación.
            probe(TextFitRole.NAV_BAR, "Historial", measured(53f), navAvailable),
        )
    }
}
