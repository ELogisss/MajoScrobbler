package dev.elogisss.majoscrobbler.ui.insights

import dev.elogisss.majoscrobbler.maloja.PerformancePoint
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.maloja.RangeInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsFormatTest {
    @Test
    fun pulseRowsProportionsAndMaximums() {
        val points = listOf(
            pulsePoint("Enero", 10),
            pulsePoint("Febrero", 5),
            pulsePoint("Marzo", 20),
        )

        val rows = pulseRows(points)

        assertEquals(3, rows.size)
        assertEquals(
            listOf(
                InsightsRow(label = "Enero", count = 10, barFraction = 0.5f),
                InsightsRow(label = "Febrero", count = 5, barFraction = 0.25f),
                InsightsRow(label = "Marzo", count = 20, barFraction = 1f),
            ),
            rows,
        )
        rows.forEach { row ->
            assertNull(row.rank)
            assertEquals(RankTier.OTHER, row.tier)
        }
    }

    @Test
    fun pulseRowsEmptyAndZeroMaximumStayZero() {
        assertTrue(pulseRows(emptyList()).isEmpty())

        val zeroRows = pulseRows(listOf(pulsePoint("Vacío", 0)))
        assertEquals(
            listOf(InsightsRow(label = "Vacío", count = 0, barFraction = 0f)),
            zeroRows,
        )
        assertEquals(0f, zeroRows.single().barFraction, 0f)
    }

    @Test
    fun performanceRowsExactFormulaTiersAndNa() {
        val points = listOf(
            performancePoint("P1", 1),
            performancePoint("P2", 2),
            performancePoint("P3", 3),
            performancePoint("P23", 23),
            performancePoint("Pna", null),
        )

        val rows = performanceRows(points)

        assertEquals(
            listOf("P1", "P2", "P3", "P23", "Pna"),
            rows.map { it.label },
        )
        assertEquals(listOf(1, 2, 3, 23, null), rows.map { it.rank })
        assertEquals(listOf(0, 0, 0, 0, 0), rows.map { it.count })
        assertEquals(
            listOf(
                RankTier.GOLD,
                RankTier.SILVER,
                RankTier.BRONZE,
                RankTier.OTHER,
                RankTier.OTHER,
            ),
            rows.map { it.tier },
        )
        assertEquals(1f, rows[0].barFraction, 0.00001f)
        assertEquals(0.9875f, rows[1].barFraction, 0.00001f)
        assertEquals(0.975f, rows[2].barFraction, 0.00001f)
        assertEquals(0.725f, rows[3].barFraction, 0.00001f)
        assertEquals(0f, rows[4].barFraction, 0.00001f)
    }

    @Test
    fun performanceRowsMinimumRankIsAtLeast80() {
        val lowRanks = performanceRows(
            listOf(performancePoint("Gold", 1), performancePoint("Silver", 2)),
        )
        assertEquals(1f, lowRanks[0].barFraction, 0.00001f)
        assertEquals(0.9875f, lowRanks[1].barFraction, 0.00001f)

        val highRanks = performanceRows(
            listOf(
                performancePoint("Worst", 100),
                performancePoint("Best", 60),
                performancePoint("Missing", null),
            ),
        )
        // max rank 100 -> minRank = max(120, 80) = 120
        assertEquals(0.175f, highRanks[0].barFraction, 0.00001f)
        assertEquals(0.5083333f, highRanks[1].barFraction, 0.00001f)
        assertEquals(0f, highRanks[2].barFraction, 0.00001f)
        assertEquals(RankTier.OTHER, highRanks[0].tier)
        assertEquals(RankTier.OTHER, highRanks[1].tier)
    }

    private fun pulsePoint(description: String, scrobbles: Int) = PulsePoint(
        range = RangeInfo(description = description),
        scrobbles = scrobbles,
    )

    private fun performancePoint(description: String, rank: Int?) = PerformancePoint(
        range = RangeInfo(description = description),
        rank = rank,
    )
}
