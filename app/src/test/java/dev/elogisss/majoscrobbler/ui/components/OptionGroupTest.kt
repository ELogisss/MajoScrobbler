package dev.elogisss.majoscrobbler.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class OptionGroupTest {
    @Test
    fun columnsFitAllChipsOrWrapBalancedAtNarrowWidths() {
        // 360dp - 2*24dp padding de pantalla - 2*16dp padding de TonalCard = 280dp disponibles.
        val available = 280f
        val spacing = 2f
        // Con fuente normal y padding Medium el chip más ancho (Semana) pide ~99dp:
        // 4 columnas no caben (68.5dp), 2x2 sí (139dp).
        assertEquals(2, optionGroupColumns(4, 99f, available, spacing))
        // En pantalla ancha los 4 chips caben en una sola fila.
        assertEquals(4, optionGroupColumns(4, 99f, 420f, spacing))
        // Con fontScale grande (chip ~150dp) 2 columnas (139dp) ya no caben: 1 columna.
        assertEquals(1, optionGroupColumns(4, 150f, available, spacing))
        // Ajuste exacto en el borde: 4 columnas con celda >= maxChip.
        assertEquals(4, optionGroupColumns(4, 68.5f, available, spacing))
        // Número impar de elementos busca divisores para no dejar una fila huérfana.
        assertEquals(3, optionGroupColumns(3, 90f, available, spacing))
    }

    @Test
    fun historyFivePeriodsFitInOneRowCompactAt360WithLargeFont() {
        // 360dp - 2*24dp de pantalla - 2*16dp de TonalCard = 280dp; labelSmall compact a 130%.
        assertEquals(5, optionGroupColumns(5, 50f, 280f, 2f))
    }

    @Test
    fun detailInsightsFourPeriodsFitInOneRowCompactAt360WithLargeFont() {
        assertEquals(4, optionGroupColumns(4, 58f, 280f, 2f))
    }
}
