package dev.elogisss.majoscrobbler.ui.background

import androidx.compose.ui.graphics.Color
import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientRotationDirection
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import dev.elogisss.majoscrobbler.appearance.SnowflakeStyle
import dev.elogisss.majoscrobbler.appearance.resolveFestiveSeason
import dev.elogisss.majoscrobbler.appearance.sanitizeAmbientFps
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
    fun snowflakeCountMultiplierClampsAndRoundsToTenths() {
        assertEquals(3, snowflakeCountFor(0.1f))
        assertEquals(30, snowflakeCountFor(1f))
        assertEquals(60, snowflakeCountFor(2f))
        assertEquals(3, snowflakeCountFor(0f))
        assertEquals(60, snowflakeCountFor(9f))
        assertEquals(51, snowflakeCountFor(1.7f))
        assertEquals(0.1f, MIN_SNOWFLAKE_MULTIPLIER, 0f)
        assertEquals(2f, MAX_SNOWFLAKE_MULTIPLIER, 0f)
        assertEquals(0.1f, SNOWFLAKE_MULTIPLIER_STEP, 0f)
    }

    @Test
    fun snowflakesAreDeterministicAndUseStyleVariants() {
        assertEquals(snowflakesFor(30, SnowflakeStyle.STAR), snowflakesFor(30, SnowflakeStyle.STAR))
        assertEquals(snowflakesFor(30, SnowflakeStyle.MIXED), snowflakesFor(30, SnowflakeStyle.MIXED))
        val mixed = snowflakesFor(10, SnowflakeStyle.MIXED)
        assertEquals(List(10) { it % 3 }, mixed.map { it.variant })
        assertTrue(snowflakesFor(12, SnowflakeStyle.DOT).all { it.variant == 0 })
        assertTrue(snowflakesFor(12, SnowflakeStyle.STAR).all { it.variant == 1 })
        assertTrue(snowflakesFor(12, SnowflakeStyle.CLASSIC).all { it.variant == 2 })
        for (spec in snowflakesFor(60, SnowflakeStyle.MIXED)) {
            assertTrue("size=${spec.sizeFraction}", spec.sizeFraction in 0.015f..0.03f)
            assertTrue("fall=${spec.fallSpeed}", spec.fallSpeed in 0.04f..0.10f)
            assertTrue("sway=${spec.swayAmplitude}", spec.swayAmplitude in 0.01f..0.035f)
        }
    }

    @Test
    fun snowflakeFallsWrapsSwaysAndSpinsContinuously() {
        val spec = snowflakesFor(30, SnowflakeStyle.MIXED).first()
        val a = snowflakeFrame(spec, 0f, 12f, 1f, 1f)
        val b = snowflakeFrame(spec, 2f, 12f, 1f, 1f)
        assertNotEquals(a.y, b.y)
        assertNotEquals(a.rotationDegrees, b.rotationDegrees)
        assertTrue(forwardDegrees(a.rotationDegrees, b.rotationDegrees) > 0f)

        for (step in 0..100) {
            val frame = snowflakeFrame(spec, step * 1.5f, 12f, 1f, 1f)
            assertTrue("y=${frame.y}", frame.y in -0.05f..1.05f)
            assertTrue(frame.x.isFinite() && frame.rotationDegrees.isFinite())
        }

        val still = snowflakeFrame(spec, 3f, 12f, 1f, 0f)
        assertEquals(spec.baseX, still.x, 0.0001f)

        val faster = snowflakeFrame(spec, 2f, 12f, 2f, 1f)
        assertNotEquals(b.y, faster.y)
    }

    @Test
    fun snowflakeRotationHonoursDirection() {
        val spec = snowflakesFor(30, SnowflakeStyle.MIXED).first()
        val cw = snowflakeFrame(spec, 2f, 12f, 1f, 1f, AmbientRotationDirection.CLOCKWISE)
        val ccw = snowflakeFrame(spec, 2f, 12f, 1f, 1f, AmbientRotationDirection.COUNTERCLOCKWISE)
        assertNotEquals(cw.rotationDegrees, ccw.rotationDegrees)
        val cw0 = snowflakeFrame(spec, 0f, 12f, 1f, 1f, AmbientRotationDirection.CLOCKWISE)
        assertTrue(forwardDegrees(cw0.rotationDegrees, cw.rotationDegrees) > 0f)
        val ccw0 = snowflakeFrame(spec, 0f, 12f, 1f, 1f, AmbientRotationDirection.COUNTERCLOCKWISE)
        assertTrue(forwardDegrees(ccw.rotationDegrees, ccw0.rotationDegrees) > 0f)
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
        assertEquals(30, defaults.ambientFps)
    }

    @Test
    fun fpsOptionsFollowScreenRefreshAndDefaultTo30OrLowerMax() {
        assertEquals(listOf(4, 15, 30, 60, 90, 120), ambientFpsOptions(120f))
        assertEquals(listOf(4, 15, 30, 60, 90), ambientFpsOptions(90f))
        assertEquals(listOf(4, 15, 30, 60), ambientFpsOptions(60f))
        assertEquals(listOf(4, 15, 24), ambientFpsOptions(24f))
        assertEquals(30, defaultAmbientFps(120f))
        assertEquals(30, defaultAmbientFps(60f))
        assertEquals(24, defaultAmbientFps(24f))
        assertEquals(4, defaultAmbientFps(1f))
        assertEquals(60, resolveAmbientFps(120, 60f))
        assertEquals(24, resolveAmbientFps(30, 24f))
        assertEquals(4, resolveAmbientFps(1, 60f))
        assertEquals(240, sanitizeAmbientFps(999))
        assertEquals(250_000_000L, ambientFrameIntervalNanos(4))
        assertEquals(33_333_333L, ambientFrameIntervalNanos(30))
        assertEquals(8_333_333L, ambientFrameIntervalNanos(120))
        assertEquals(60, nearestAmbientFpsOption(55, listOf(4, 15, 30, 60)))
    }

    @Test
    fun idleForegroundDropsAmbientTo4FpsAfter30Seconds() {
        assertEquals(30_000L, AMBIENT_IDLE_TIMEOUT_MS)
        assertEquals(120, ambientFpsForIdle(120, idle = false))
        assertEquals(60, ambientFpsForIdle(60, idle = false))
        assertEquals(4, ambientFpsForIdle(120, idle = true))
        assertEquals(4, ambientFpsForIdle(30, idle = true))
        assertEquals(4, ambientFpsForIdle(4, idle = true))
    }

    @Test
    fun lightAndDarkThemesBoostStrongAmbientColorsWithoutLosingContrast() {
        assertTrue(isLightSurfaceColor(Color.White))
        assertFalse(isLightSurfaceColor(Color.Black))
        assertEquals(0.10f, ambientDrawAlpha(0.05f, lightSurface = false), 0.0001f)
        assertEquals(0.10f, ambientDrawAlpha(0.05f, lightSurface = true), 0.0001f)
        assertEquals(0.12f, ambientDrawAlpha(0.09f, lightSurface = false), 0.0001f)
        assertEquals(0.12f, ambientDrawAlpha(0.09f, lightSurface = true), 0.0001f)
        assertEquals(0.12f, ambientDrawAlpha(0.90f, lightSurface = false), 0.0001f)
        assertTrue(MAX_BOOSTED_AMBIENT_ALPHA <= 0.12f)
    }

    @Test
    fun effectiveAlphaClampsAndOffDrawsNothing() {
        assertEquals(0f, effectiveAmbientAlpha(AmbientBackground.OFF, 0.05f), 0f)
        assertEquals(0.02f, effectiveAmbientAlpha(AmbientBackground.SUBTLE, 0f), 0f)
        assertEquals(0.05f, effectiveAmbientAlpha(AmbientBackground.SUBTLE, 0.05f), 0f)
        assertEquals(MAX_AMBIENT_ALPHA, effectiveAmbientAlpha(AmbientBackground.NORMAL, 0.5f), 0f)
        assertEquals(0.08f, effectiveAmbientAlpha(AmbientBackground.NORMAL, 0.08f), 0f)
        assertEquals(0.05f, effectiveAmbientAlpha(AmbientBackground.NORMAL, Float.NaN), 0f)
        assertEquals(0.05f, effectiveAmbientAlpha(AmbientBackground.NORMAL, Float.POSITIVE_INFINITY), 0f)
    }

    @Test
    fun festiveModeSelectsSnowflakeShapes() {
        assertEquals(AmbientShapeStyle.MATERIAL_SHAPES, ambientShapeStyleFor(false))
        assertEquals(AmbientShapeStyle.SNOWFLAKES, ambientShapeStyleFor(true))
        assertEquals(
            AmbientShapeStyle.SNOWFLAKES,
            ambientShapeStyleFor(resolveFestiveSeason(dev.elogisss.majoscrobbler.appearance.FestiveMode.AUTO, 12)),
        )
        assertEquals(
            AmbientShapeStyle.MATERIAL_SHAPES,
            ambientShapeStyleFor(resolveFestiveSeason(dev.elogisss.majoscrobbler.appearance.FestiveMode.AUTO, 6)),
        )
        assertEquals(
            AmbientShapeStyle.SNOWFLAKES,
            ambientShapeStyleFor(resolveFestiveSeason(dev.elogisss.majoscrobbler.appearance.FestiveMode.ON, 6)),
        )
        assertEquals(
            AmbientShapeStyle.MATERIAL_SHAPES,
            ambientShapeStyleFor(resolveFestiveSeason(dev.elogisss.majoscrobbler.appearance.FestiveMode.OFF, 12)),
        )
    }

    private fun forwardDegrees(from: Float, to: Float): Float =
        ((to - from) % 360f + 360f) % 360f
}
