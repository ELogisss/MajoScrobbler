package dev.elogisss.majoscrobbler.ui.background

import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AmbientBackgroundTest {
    @Test
    fun offDrawsNothingAndSubtleNormalUseThreeAndFiveFigures() {
        assertTrue(ambientFiguresFor(AmbientBackground.OFF).isEmpty())
        assertFalse(ambientDrawsFigures(AmbientBackground.OFF))
        assertEquals(3, ambientFiguresFor(AmbientBackground.SUBTLE).size)
        assertEquals(5, ambientFiguresFor(AmbientBackground.NORMAL).size)
        assertTrue(ambientDrawsFigures(AmbientBackground.SUBTLE))
        assertTrue(ambientDrawsFigures(AmbientBackground.NORMAL))
        assertEquals(0f, ambientAlphaFor(AmbientBackground.OFF), 0f)
    }

    @Test
    fun alphasStaySubtleAndUnderContrastLimit() {
        assertTrue(ambientAlphaFor(AmbientBackground.SUBTLE) < ambientAlphaFor(AmbientBackground.NORMAL))
        assertTrue(ambientAlphaFor(AmbientBackground.NORMAL) <= MAX_AMBIENT_ALPHA)
        assertTrue(MAX_AMBIENT_ALPHA <= 0.12f)
        assertTrue(ambientFiguresFor(AmbientBackground.NORMAL).map { it.shapeIndex }.toSet().size == 5)
    }

    @Test
    fun figureFrameIsDeterministicFiniteAndMoves() {
        val spec = ambientFiguresFor(AmbientBackground.SUBTLE).first()
        val a = ambientFigureFrame(spec, 0f)
        val b = ambientFigureFrame(spec, 0f)
        assertEquals(a, b)
        val c = ambientFigureFrame(spec, 2f)
        val d = ambientFigureFrame(spec, 4f)
        assertTrue(a.x.isFinite() && a.y.isFinite() && a.rotationDegrees.isFinite())
        assertTrue(abs(a.x - c.x) > 0.0001f || abs(a.y - c.y) > 0.0001f)
        assertTrue(abs(c.x - d.x) > 0.0001f || abs(c.rotationDegrees - d.rotationDegrees) > 0.0001f)
        assertTrue(abs(c.rotationDegrees) <= abs(spec.rotationAmplitudeDegrees) + 0.001f)
    }

    @Test
    fun figuresStayInsideReasonableBoundsAndKeepConstantSize() {
        for (spec in ambientFiguresFor(AmbientBackground.NORMAL)) {
            assertTrue("size=${spec.sizeFraction}", spec.sizeFraction in 0.15f..0.40f)
            for (step in 0..10) {
                val frame = ambientFigureFrame(spec, step * 3f)
                assertTrue("x=${frame.x}", frame.x in 0.02f..0.98f)
                assertTrue("y=${frame.y}", frame.y in 0.02f..0.98f)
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
    fun optionsDefaultsAreSubtleAndSlow() {
        val defaults = AppearanceOptions()
        assertEquals(AmbientBackground.SUBTLE, defaults.ambientBackground)
        assertEquals(AmbientSpeed.SLOW, defaults.ambientSpeed)
    }

    @Test
    fun festiveModeSelectsSnowflakeShapesAndKeepsFiveFigureSlots() {
        assertEquals(AmbientShapeStyle.MATERIAL_SHAPES, ambientShapeStyleFor(false))
        assertEquals(AmbientShapeStyle.SNOWFLAKES, ambientShapeStyleFor(true))
        for (spec in ambientFiguresFor(AmbientBackground.NORMAL)) {
            assertTrue(spec.shapeIndex in 0 until 5)
        }
    }
}
