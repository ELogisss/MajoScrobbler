package dev.elogisss.majoscrobbler.ui.appearance

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import dev.elogisss.majoscrobbler.appearance.TextFitRole
import org.junit.Assert.assertEquals
import org.junit.Test

class RecommendedTextScaleBuilderTest {
    @Test
    fun probesUseRealWidthsFor360dpLayoutAndRoles() {
        val style = TextStyle.Default
        val probes = buildRecommendedTextScaleProbes(
            contentWidthPx = 360f,
            appDensity = Density(density = 1f, fontScale = 1f),
            titleStyle = style,
            tabStyle = style,
            buttonStyle = style,
            compactButtonStyle = style,
            navStyle = style,
            titleTexts = listOf("Título"),
            tabTexts = listOf("Pestaña"),
            buttonTexts = listOf("Botón"),
            compactButtonTexts = listOf("Compacto"),
            navTexts = listOf("Inicio"),
            buttonHorizontalPaddingPx = 32f,
            tabHorizontalPaddingPx = 24f,
        ) { text, _ -> text.length.toFloat() }

        val byRole = probes.associateBy { it.text }
        assertEquals(252f, byRole.getValue("Título").availableWidthPx, 0.001f)
        assertEquals(TextFitRole.TITLE, byRole.getValue("Título").role)
        assertEquals(288f, byRole.getValue("Pestaña").availableWidthPx, 0.001f)
        assertEquals(TextFitRole.TAB, byRole.getValue("Pestaña").role)
        assertEquals(248f, byRole.getValue("Botón").availableWidthPx, 0.001f)
        assertEquals(TextFitRole.BUTTON, byRole.getValue("Botón").role)
        assertEquals(120f, byRole.getValue("Compacto").availableWidthPx, 0.001f)
        assertEquals(TextFitRole.BUTTON, byRole.getValue("Compacto").role)
        assertEquals(102f, byRole.getValue("Inicio").availableWidthPx, 0.001f)
        assertEquals(TextFitRole.NAV_BAR, byRole.getValue("Inicio").role)
    }

    @Test
    fun probesIncludeSystemFontScaleInMeasuredWidthAtBaseScale() {
        val style = TextStyle.Default
        fun probesAt(fontScale: Float) = buildRecommendedTextScaleProbes(
            contentWidthPx = 360f,
            appDensity = Density(density = 1f, fontScale = fontScale),
            titleStyle = style,
            tabStyle = style,
            buttonStyle = style,
            compactButtonStyle = style,
            navStyle = style,
            titleTexts = listOf("Título"),
            tabTexts = emptyList(),
            buttonTexts = emptyList(),
            compactButtonTexts = emptyList(),
            navTexts = emptyList(),
            buttonHorizontalPaddingPx = 32f,
            tabHorizontalPaddingPx = 24f,
        ) { text, _ -> text.length * 10f * fontScale }

        assertEquals(60f, probesAt(1f).single().widthAtBasePx, 0.001f)
        assertEquals(84f, probesAt(1.4f).single().widthAtBasePx, 0.001f)
    }
}
