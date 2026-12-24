package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PullRefreshPathTest {
    private val button = Offset(320f, 50f)
    private val target = Offset(180f, 150f)

    @Test
    fun startsOnButtonAndEndsOnTarget() {
        assertEquals(button, refreshPathPoint(button, target, 0f))
        assertEquals(target, refreshPathPoint(button, target, 1f))
    }

    @Test
    fun clampsOvershootAndNegativeDrag() {
        assertEquals(button, refreshPathPoint(button, target, -0.5f))
        assertEquals(target, refreshPathPoint(button, target, 1.8f))
    }

    @Test
    fun goesDownFirstAndThenTowardsCenter() {
        val half = refreshPathPoint(button, target, 0.5f)
        val downFraction = (half.y - button.y) / (target.y - button.y)
        val sideFraction = (button.x - half.x) / (button.x - target.x)
        assertTrue(downFraction > sideFraction)
    }

    @Test
    fun overscrollStaysCenteredUntilThreshold() {
        val threshold = 300f
        val maxOffset = 108f
        assertEquals(
            0f,
            refreshOverscrollOffsetPx(0.8f, 0f, threshold, maxOffset),
            0.001f,
        )
        assertEquals(
            0f,
            refreshOverscrollOffsetPx(1f, 0f, threshold, maxOffset),
            0.001f,
        )
    }

    @Test
    fun extraPullGoesLeftAndResistsTheLimit() {
        val threshold = 300f
        val maxOffset = 108f
        val small = refreshOverscrollOffsetPx(1.2f, 0f, threshold, maxOffset)
        val medium = refreshOverscrollOffsetPx(1.5f, 0f, threshold, maxOffset)
        val huge = refreshOverscrollOffsetPx(5f, 0f, threshold, maxOffset)
        assertTrue(small > 0f)
        assertTrue(medium > small)
        assertTrue(huge > medium)
        assertTrue(huge < maxOffset)
    }

    @Test
    fun fastPullGoesFurtherLeftButStaysBounded() {
        val threshold = 300f
        val maxOffset = 108f
        val slow = refreshOverscrollOffsetPx(1.25f, 0f, threshold, maxOffset)
        val fast = refreshOverscrollOffsetPx(1.25f, 1800f, threshold, maxOffset)
        val extreme = refreshOverscrollOffsetPx(1.25f, 80_000f, threshold, maxOffset)
        assertTrue(fast > slow)
        assertTrue(extreme < maxOffset)
        assertEquals(
            slow,
            refreshOverscrollOffsetPx(1.25f, -1800f, threshold, maxOffset),
            0.001f,
        )
    }

    @Test
    fun releaseInertiaUsesPullVelocityAndIsClamped() {
        val maxOffset = 108f
        assertEquals(0f, refreshReleaseVelocityPx(-500f, maxOffset), 0.001f)
        val normal = refreshReleaseVelocityPx(1000f, maxOffset)
        val fast = refreshReleaseVelocityPx(1800f, maxOffset)
        val clamped = refreshReleaseVelocityPx(80_000f, maxOffset)
        assertTrue(normal > 0f)
        assertTrue(fast > normal)
        assertEquals(maxOffset * 12f, clamped, 0.001f)
    }
}
