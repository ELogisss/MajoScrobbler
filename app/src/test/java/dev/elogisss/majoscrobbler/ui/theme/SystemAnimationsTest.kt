package dev.elogisss.majoscrobbler.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemAnimationsTest {
    @Test
    fun onlyAnimatorDurationScaleDisablesComposeMotion() {
        assertFalse(animationsEnabledFromScale(0f))
        assertTrue(animationsEnabledFromScale(0.5f))
        assertTrue(animationsEnabledFromScale(1f))
    }
}
