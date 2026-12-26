package dev.elogisss.majoscrobbler.ui.insights

import dev.elogisss.majoscrobbler.maloja.PerformancePoint
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ReportMode
import dev.elogisss.majoscrobbler.viewer.ReportStep

/** Pantalla de Insights: serie de scrobbles (Pulse) o ranking por periodo (Performance). */
enum class InsightsKind { PULSE, PERFORMANCE }

/** Nivel de rendimiento de una fila según su puesto. */
enum class RankTier { GOLD, SILVER, BRONZE, OTHER }

/** Fila normalizada de Pulse o Performance. */
data class InsightsRow(
    val label: String,
    val count: Int = 0,
    val rank: Int? = null,
    val barFraction: Float = 0f,
    val tier: RankTier = RankTier.OTHER,
)

/** Parámetros seleccionables de ambos informes. */
data class InsightsParams(
    val range: ChartPeriod = ChartPeriod.ALL,
    val step: ReportStep,
    val mode: ReportMode = ReportMode.STANDARD,
    val associated: Boolean = false,
    val separate: Boolean = false,
)

/** Convierte los puntos de `/pulse` en filas proporcionales al máximo de scrobbles. */
fun pulseRows(points: List<PulsePoint>): List<InsightsRow> {
    val maxScrobbles = points.maxOfOrNull { it.scrobbles } ?: 0
    return points.map { point ->
        val fraction = if (maxScrobbles > 0) {
            (point.scrobbles.toFloat() / maxScrobbles.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        InsightsRow(
            label = point.range.description,
            count = point.scrobbles,
            barFraction = fraction,
        )
    }
}

/** Convierte los puntos de `/performance` en filas con la fórmula y tiers de Maloja web. */
fun performanceRows(points: List<PerformancePoint>): List<InsightsRow> {
    val maxRank = points.mapNotNull { it.rank }.maxOrNull()
    val minRank = maxRank?.let { maxOf(it + 20, 80) } ?: 80
    return points.map { point ->
        val rank = point.rank
        val fraction = if (rank != null) {
            ((minRank + 1 - rank).toFloat() / minRank.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val tier = when (rank) {
            1 -> RankTier.GOLD
            2 -> RankTier.SILVER
            3 -> RankTier.BRONZE
            else -> RankTier.OTHER
        }
        InsightsRow(
            label = point.range.description,
            count = 0,
            rank = rank,
            barFraction = fraction,
            tier = tier,
        )
    }
}
