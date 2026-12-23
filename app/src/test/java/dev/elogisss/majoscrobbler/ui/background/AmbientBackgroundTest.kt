package dev.elogisss.majoscrobbler.ui.background

import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientRotationDirection
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AmbientBackgroundTest {
    @Test
    fun countsClampBetweenOneAndTen() {
        assertEquals(1, ambientFiguresFor(0).size)
        assertEquals(1, ambientFiguresFor(1).size)
        assertEquals(10, ambientFiguresFor(10).size)
        assertEquals(10, ambientFiguresFor(99).size)
        val ten = ambientFiguresFor(10)
        assertEquals(10, ten.map { it.baseX to it.baseY }.toSet().size)
        assertEquals(5, ambientFiguresFor(5).map { it.shapeIndex }.toSet().size)
        assertTrue(ambientFiguresFor(3).map { it.colorIndex }.all { it in 0..2 })
    }

    @Test
    fun rotationIsContinuousAndHonoursDirectionAndSpeed() {
        val spec = ambientFiguresFor(1).first()
        val a = ambientFigureRotation(spec, 0f, 1f, AmbientRotationDirection.CLOCKWISE)
        val b = ambientFigureRotation(spec, 2f, 1f, AmbientRotationDirection.CLOCKWISE)
        val c = ambientFigureRotation(spec, 4f, 1f, AmbientRotationDirection.CLOCKWISE)
        assertNotEquals(a, b)
        assertTrue(forwardDegrees(a, b) > 0f)
        assertTrue(forwardDegrees(b, c) > 0f)

        val cw2 = ambientFigureRotation(spec, 2f, 1f, AmbientRotationDirection.CLOCKWISE)
        val ccw2 = ambientFigureRotation(spec, 2f, 1f, AmbientRotationDirection.COUNTERCLOCKWISE)
        assertNotEquals(cw2, ccw2)
        assertTrue(abs(forwardDegrees(ccw2, cw2)) > 0.001f)

        val still = ambientFigureRotation(spec, 5f, 0f, AmbientRotationDirection.CLOCKWISE)
        val still0 = ambientFigureRotation(spec, 0f, 0f, AmbientRotationDirection.CLOCKWISE)
        assertEquals(still0, still, 0f)
    }

    @Test
    fun figureFramesStayFiniteAndInsideBounds() {
        for (spec in ambientFiguresFor(10)) {
            assertTrue("size=${spec.sizeFraction}", spec.sizeFraction in 0.15f..0.40f)
            for (step in 0..10) {
                val frame = ambientFigureFrame(spec, step * 3f)
                assertTrue("x=${frame.x}", frame.x in 0.02f..0.98f)
                assertTrue("y=${frame.y}", frame.y in 0.02f..0.98f)
                assertTrue(frame.rotationDegrees.isFinite())
            }
        }
    }

    @Test
    fun animationRespectsMotionSystemAndForeground() {
        assertTrue(
            ambientShouldAnimate(
                AmbientBackground.SUBTLE,
                MotionStyle.EXPRESSIVE,
                animationsEnabled = true,
                inForeground = true,
            ),
        )
        assertFalse(
            ambientShouldAnimate(
                AmbientBackground.SUBTLE,
                MotionStyle.STANDARD,
                animationsEnabled = true,
                inForeground = true,
            ),
        )
        assertFalse(
            ambientShouldAnimate(
                AmbientBackground.SUBTLE,
                MotionStyle.EXPRESSIVE,
                animationsEnabled = false,
                inForeground = true,
            ),
        )
        assertFalse(
            ambientShouldAnimate(
                AmbientBackground.SUBTLE,
                MotionStyle.EXPRESSIVE,
                animationsEnabled = true,
                inForeground = false,
            ),
        )
        assertFalse(
            ambientShouldAnimate(
                AmbientBackground.OFF,
                MotionStyle.EXPRESSIVE,
                animationsEnabled = true,
                inForeground = true,
            ),
        )
    }

    @Test
    fun offStillDrawsNothingAndAlphasStayUnderContrastLimit() {
        assertFalse(ambientDrawsFigures(AmbientBackground.OFF))
        assertEquals(0f, ambientAlphaFor(AmbientBackground.OFF), 0f)
        assertTrue(ambientAlphaFor(AmbientBackground.SUBTLE) < ambientAlphaFor(AmbientBackground.NORMAL))
        assertTrue(ambientAlphaFor(AmbientBackground.NORMAL) <= MAX_AMBIENT_ALPHA)
        assertTrue(MAX_AMBIENT_ALPHA <= 0.12f)
    }

    @Test
    fun optionsDefaultsAreSubtleAndSlow() {
        val defaults = AppearanceOptions()
        assertEquals(AmbientBackground.SUBTLE, defaults.ambientBackground)
        assertEquals(AmbientSpeed.SLOW, defaults.ambientSpeed)
    }

    @Test
    fun festiveModeSelectsSnowflakeShapes() {
        assertEquals(AmbientShapeStyle.MATERIAL_SHAPES, ambientShapeStyleFor(false))
        assertEquals(AmbientShapeStyle.SNOWFLAKES, ambientShapeStyleFor(true))
    }

    private fun forwardDegrees(from: Float, to: Float): Float =
        ((to - from) % 360f + 360f) % 360f
}
