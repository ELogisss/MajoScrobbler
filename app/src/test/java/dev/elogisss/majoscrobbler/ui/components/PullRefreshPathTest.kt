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
    fun overscrollStaysCenteredWithoutExtraPull() {
        val scale = 108f
        assertEquals(0f, refreshOverscrollOffsetPx(0f, 0f, scale), 0.001f)
        assertEquals(0f, refreshOverscrollOffsetPx(-50f, 0f, scale), 0.001f)
    }

    @Test
    fun extraPullGoesLeftWithIncreasingResistanceButNoCap() {
        val scale = 108f
        val first = refreshOverscrollOffsetPx(200f, 0f, scale)
        val second = refreshOverscrollOffsetPx(400f, 0f, scale)
        val third = refreshOverscrollOffsetPx(600f, 0f, scale)
        val huge = refreshOverscrollOffsetPx(10_000f, 0f, scale)
        assertTrue(first > 0f)
        assertTrue(second > first)
        assertTrue(third > second)
        assertTrue(huge > third)
        assertTrue(huge > scale * 3f)
        assertTrue(second - first > third - second)
    }

    @Test
    fun fastPullGoesFurtherLeftAndKeepsGrowing() {
        val scale = 108f
        val slow = refreshOverscrollOffsetPx(400f, 0f, scale)
        val fast = refreshOverscrollOffsetPx(400f, 1800f, scale)
        val faster = refreshOverscrollOffsetPx(400f, 3600f, scale)
        assertTrue(fast > slow)
        assertTrue(faster > fast)
        assertEquals(
            slow,
            refreshOverscrollOffsetPx(400f, -1800f, scale),
            0.001f,
        )
    }

    @Test
    fun userRefreshControllerSeparatesHeaderPullAndFinish() {
        val controller = UserRefreshController()
        assertTrue(!controller.fromUser && !controller.fromPull && !controller.headerRefreshing)
        controller.start(pull = true)
        assertTrue(controller.fromUser)
        assertTrue(controller.fromPull)
        assertTrue(!controller.headerRefreshing)
        controller.finish()
        controller.start(pull = false)
        assertTrue(controller.fromUser)
        assertTrue(!controller.fromPull)
        assertTrue(controller.headerRefreshing)
        controller.finish()
        assertTrue(!controller.fromUser && !controller.fromPull && !controller.headerRefreshing)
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
