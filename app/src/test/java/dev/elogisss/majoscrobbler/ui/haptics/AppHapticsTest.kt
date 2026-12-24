package dev.elogisss.majoscrobbler.ui.haptics

import dev.elogisss.majoscrobbler.appearance.HapticStrength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppHapticsTest {
    @Test
    fun noneDisablesEveryHaptic() {
        assertNull(hapticConstantFor(HapticStrength.NONE, HapticLevel.LIGHT))
        assertNull(hapticConstantFor(HapticStrength.NONE, HapticLevel.STRONG))
        var calls = 0
        val haptics = AppHaptics(HapticStrength.NONE) { calls += 1 }
        haptics.light()
        haptics.strong()
        assertEquals(0, calls)
    }

    @Test
    fun subtleAndNormalUseDifferentPlatformConstants() {
        val subtleLight = hapticConstantFor(HapticStrength.SUBTLE, HapticLevel.LIGHT)
        val normalLight = hapticConstantFor(HapticStrength.NORMAL, HapticLevel.LIGHT)
        val subtleStrong = hapticConstantFor(HapticStrength.SUBTLE, HapticLevel.STRONG)
        val normalStrong = hapticConstantFor(HapticStrength.NORMAL, HapticLevel.STRONG)
        assertNotNull(subtleLight)
        assertNotNull(normalLight)
        assertTrue(subtleLight != normalLight)
        assertTrue(subtleStrong != normalStrong)
    }
}
