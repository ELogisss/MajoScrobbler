package dev.elogisss.majoscrobbler.ui.nav

import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.appearance.TabLabelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CapsuleNavBarTest {
    @Test
    fun horizontalCapsulePrefersRowThenStackThenScroll() {
        val labels = listOf(60.dp, 60.dp, 60.dp, 60.dp)
        val small = listOf(40.dp, 40.dp, 40.dp, 40.dp)
        assertEquals(
            CapsuleHorizontalLayout.ROW,
            fitHorizontalCapsule(labels, small, TabLabelMode.ALWAYS, false, 500.dp),
        )
        assertEquals(
            CapsuleHorizontalLayout.STACKED,
            fitHorizontalCapsule(labels, small, TabLabelMode.ALWAYS, false, 300.dp),
        )
        assertEquals(
            CapsuleHorizontalLayout.STACKED_SCROLL,
            fitHorizontalCapsule(labels, small, TabLabelMode.ALWAYS, false, 200.dp),
        )
        assertEquals(
            CapsuleHorizontalLayout.ROW,
            fitHorizontalCapsule(labels, small, TabLabelMode.NEVER, false, 100.dp),
        )
        assertEquals(
            CapsuleHorizontalLayout.ROW,
            fitHorizontalCapsule(labels, small, TabLabelMode.AUTO, true, 100.dp),
        )
    }

    @Test
    fun pillGeometryFollowsContinuousPagerPositionAndFarJumps() {
        val sizes = listOf(48f, 80f, 48f, 60f)
        val spacing = 4f
        val atZero = interpolatedPillGeometry(0f, sizes, spacing)
        assertEquals(0f, atZero.start, 0.0001f)
        assertEquals(48f, atZero.size, 0.0001f)
        val half = interpolatedPillGeometry(0.5f, sizes, spacing)
        // start del índice 1 = 48 + 4 = 52; a mitad entre 0 y 52 -> 26.
        assertEquals(26f, half.start, 0.0001f)
        assertEquals(64f, half.size, 0.0001f)
        val atThree = interpolatedPillGeometry(3f, sizes, spacing)
        assertEquals(48f + 4f + 80f + 4f + 48f + 4f, atThree.start, 0.0001f)
        assertEquals(60f, atThree.size, 0.0001f)
        // Salto lejano (snap de 0 a 3) cae exactamente en la pestaña destino.
        assertEquals(atThree, interpolatedPillGeometry(3f, sizes, spacing))
    }

    @Test
    fun activeOnlyUsesWidestLabelAsWorstCase() {
        val labels = listOf(60.dp, 20.dp, 20.dp, 20.dp)
        val small = listOf(40.dp, 40.dp, 40.dp, 40.dp)
        assertEquals(
            CapsuleHorizontalLayout.STACKED,
            fitHorizontalCapsule(labels, small, TabLabelMode.ACTIVE_ONLY, false, 280.dp),
        )
        assertEquals(
            CapsuleHorizontalLayout.ROW,
            fitHorizontalCapsule(labels, small, TabLabelMode.ACTIVE_ONLY, false, 300.dp),
        )
    }

    @Test
    fun stackedPillWidthKeeps48dpMinimum() {
        assertEquals(48f, stackedPillWidth(10.dp).value, 0.0001f)
        assertEquals(56f, stackedPillWidth(40.dp).value, 0.0001f)
        assertEquals(76f, stackedPillWidth(60.dp).value, 0.0001f)
    }

    @Test
    fun stackedLabelHeightFitsInside48dpPillAtLargeFontScales() {
        assertEquals(16f, stackedLabelHeightBudget(16.dp).value, 0.0001f)
        assertEquals(22f, stackedLabelHeightBudget(40.dp).value, 0.0001f)
        assertEquals(22f, stackedLabelHeightBudget(22.dp).value, 0.0001f)
    }
    @Test
    fun selectionWeightFollowsContinuousPagerPosition() {
        assertEquals(1f, tabSelectionWeight(position = 1f, index = 1), 0.0001f)
        assertEquals(0f, tabSelectionWeight(position = 1f, index = 3), 0.0001f)
        assertEquals(0.5f, tabSelectionWeight(position = 0.5f, index = 0), 0.0001f)
        assertEquals(0.5f, tabSelectionWeight(position = 0.5f, index = 1), 0.0001f)
        assertEquals(0.75f, tabSelectionWeight(position = 2.25f, index = 2), 0.0001f)
        assertEquals(0.25f, tabSelectionWeight(position = 2.25f, index = 3), 0.0001f)
    }

    @Test
    fun labelRevealRespectsModeAndContinuousWeight() {
        val mid = 0.4f
        assertEquals(1f, tabLabelReveal(TabLabelMode.ALWAYS, mid, ultraNarrow = true), 0.0001f)
        assertEquals(0f, tabLabelReveal(TabLabelMode.NEVER, mid, ultraNarrow = false), 0.0001f)
        assertEquals(mid, tabLabelReveal(TabLabelMode.ACTIVE_ONLY, mid, ultraNarrow = true), 0.0001f)
        assertEquals(mid, tabLabelReveal(TabLabelMode.AUTO, mid, ultraNarrow = false), 0.0001f)
        assertEquals(0f, tabLabelReveal(TabLabelMode.AUTO, mid, ultraNarrow = true), 0.0001f)
        assertEquals(1f, tabLabelReveal(TabLabelMode.AUTO, 1f, ultraNarrow = false), 0.0001f)
        assertEquals(0f, tabLabelReveal(TabLabelMode.AUTO, 0f, ultraNarrow = false), 0.0001f)
    }

    @Test
    fun pillWidthChangesContinuouslyWithSingleRevealValue() {
        val label = 60.dp
        assertEquals(48f, capsulePillWidth(label, reveal = 0f).value, 0.0001f)
        assertEquals(81f, capsulePillWidth(label, reveal = 0.5f).value, 0.0001f)
        assertEquals(114f, capsulePillWidth(label, reveal = 1f).value, 0.0001f)
        assertEquals(
            capsulePillWidth(label, reveal = 1f),
            capsulePillWidth(label, reveal = 1.5f),
        )
    }

    @Test
    fun verticalCapsuleWidthUsesLongestLabelAndStaysNarrowWithoutLabels() {
        assertEquals(64f, verticalCapsuleWidth(maxLabelWidth = 60.dp, showLabels = false).value, 0.0001f)
        assertEquals(92f, verticalCapsuleWidth(maxLabelWidth = 60.dp, showLabels = true).value, 0.0001f)
        assertEquals(64f, verticalCapsuleWidth(maxLabelWidth = 10.dp, showLabels = true).value, 0.0001f)
    }

    @Test
    fun verticalCapsuleHidesLabelsBeforeCompactingAndKeeps48dpItems() {
        val full = fitVerticalCapsule(availableHeight = 400.dp, labelHeight = 20.dp, TabLabelMode.AUTO)
        assertEquals(true, full.showLabels)
        assertEquals(8f, full.outerPadding.value, 0.0001f)
        assertEquals(4f, full.itemSpacing.value, 0.0001f)
        assertEquals(false, full.scrollable)

        // 220dp = 4*48 + 3*4 + 2*8; cabe sin nombres pero no con un nombre de 20dp.
        val noLabels = fitVerticalCapsule(availableHeight = 220.dp, labelHeight = 20.dp, TabLabelMode.AUTO)
        assertEquals(false, noLabels.showLabels)
        assertEquals(false, noLabels.scrollable)
        assertEquals(8f, noLabels.outerPadding.value, 0.0001f)

        val compact = fitVerticalCapsule(availableHeight = 210.dp, labelHeight = 20.dp, TabLabelMode.ALWAYS)
        assertEquals(false, compact.showLabels)
        assertEquals(4f, compact.outerPadding.value, 0.0001f)
        assertEquals(2f, compact.itemSpacing.value, 0.0001f)
        assertEquals(false, compact.scrollable)

        // 192dp = los 4 objetivos de 48dp; por debajo se conserva 48dp y la cápsula hace scroll.
        val tight = fitVerticalCapsule(availableHeight = 192.dp, labelHeight = 20.dp, TabLabelMode.AUTO)
        assertEquals(false, tight.showLabels)
        assertEquals(0f, tight.outerPadding.value, 0.0001f)
        assertEquals(0f, tight.itemSpacing.value, 0.0001f)
        assertEquals(false, tight.scrollable)

        val scroll = fitVerticalCapsule(availableHeight = 180.dp, labelHeight = 20.dp, TabLabelMode.AUTO)
        assertEquals(false, scroll.showLabels)
        assertEquals(true, scroll.scrollable)
    }

    @Test
    fun capsuleSpringPulseDisappearsAtZeroAndGrowsWithIntensity() {
        assertEquals(1f, capsulePillSpringScale(0f, 0f), 0.0001f)
        assertEquals(1f, capsulePillSpringScale(0.5f, 0f), 0.0001f)
        assertEquals(1f, capsulePillSpringScale(1f, 1f), 0.0001f)
        val half = capsulePillSpringScale(0f, 0.5f)
        val full = capsulePillSpringScale(0f, 1f)
        assertTrue(half < 1f)
        assertTrue(full < half)
        assertEquals(full, CAPSULE_SPRING_MAX_SCALE_DELTA * 0.75f * -1f + 1f, 0.0001f)
        assertTrue(capsulePillSpringScale(1.05f, 1f) > 1f)
    }

    @Test
    fun verticalCapsuleNeverShowsLabelsInNeverModeAndAlwaysNeedsRoomForAll() {
        val never = fitVerticalCapsule(availableHeight = 500.dp, labelHeight = 20.dp, TabLabelMode.NEVER)
        assertEquals(false, never.showLabels)
        assertEquals(false, never.scrollable)

        // 220 + 4*(2+20) = 308dp para los 4 nombres.
        val alwaysFits = fitVerticalCapsule(availableHeight = 308.dp, labelHeight = 20.dp, TabLabelMode.ALWAYS)
        assertEquals(true, alwaysFits.showLabels)
        val alwaysTight = fitVerticalCapsule(availableHeight = 307.dp, labelHeight = 20.dp, TabLabelMode.ALWAYS)
        assertEquals(false, alwaysTight.showLabels)
    }
}
