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
}
