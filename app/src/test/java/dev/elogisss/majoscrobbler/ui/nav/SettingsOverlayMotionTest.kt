package dev.elogisss.majoscrobbler.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsOverlayMotionTest {
    @Test
    fun offsetStartsAboveScreenAndEndsAtRest() {
        assertEquals(-1080f, settingsOverlayOffsetY(0f, 1080f), 0.001f)
        assertEquals(0f, settingsOverlayOffsetY(1f, 1080f), 0.001f)
    }

    @Test
    fun offsetIsPurelyVertical() {
        assertEquals(-540f, settingsOverlayOffsetY(0.5f, 1080f), 0.001f)
    }

    @Test
    fun offsetClampsProgress() {
        assertEquals(0f, settingsOverlayOffsetY(1.7f, 1080f), 0.001f)
        assertEquals(-1080f, settingsOverlayOffsetY(-0.3f, 1080f), 0.001f)
    }

    @Test
    fun backGestureProgressMapsOverlayVisibility() {
        assertEquals(1f, settingsBackProgressToOverlay(0f), 0.001f)
        assertEquals(0.4f, settingsBackProgressToOverlay(0.6f), 0.001f)
        assertEquals(0f, settingsBackProgressToOverlay(1f), 0.001f)
        assertEquals(0f, settingsBackProgressToOverlay(1.5f), 0.001f)
    }
}
