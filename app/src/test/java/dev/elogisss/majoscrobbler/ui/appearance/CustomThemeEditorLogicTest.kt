package dev.elogisss.majoscrobbler.ui.appearance

import dev.elogisss.majoscrobbler.appearance.CustomSchemeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomThemeEditorLogicTest {
    @Test
    fun presetAndSeedSelectionCompareOpaqueRgbOnly() {
        assertTrue(isPresetActive(0xFF6750A4.toInt(), 0xFF6750A4.toInt()))
        assertTrue(isPresetActive(0x006750A4, 0xFF6750A4.toInt()))
        assertFalse(isPresetActive(0xFF6750A4.toInt(), 0xFF0E8A83.toInt()))
        assertTrue(isCustomSeedSelected(0xFF1F5C78.toInt(), 0xFF1F5C78.toInt()))
        assertFalse(isCustomSeedSelected(0xFF1F5C78.toInt(), 0xFF006A6A.toInt()))
    }

    @Test
    fun systemColorsDisableCustomControlsOnlyWhenAvailable() {
        assertFalse(customThemeControlsEnabled(useSystemColors = true, sdkInt = 31))
        assertFalse(customThemeControlsEnabled(useSystemColors = true, sdkInt = 34))
        assertTrue(customThemeControlsEnabled(useSystemColors = true, sdkInt = 30))
        assertTrue(customThemeControlsEnabled(useSystemColors = false, sdkInt = 34))
        assertTrue(customThemeControlsEnabled(useSystemColors = false, sdkInt = 26))
    }

    @Test
    fun previewSourceMatchesEffectiveSystemColors() {
        assertEquals(
            CustomSchemeSource.DYNAMIC_SYSTEM,
            customThemePreviewSource(useSystemColors = true, sdkInt = 34),
        )
        assertEquals(
            CustomSchemeSource.CUSTOM_ENGINE,
            customThemePreviewSource(useSystemColors = true, sdkInt = 30),
        )
        assertEquals(
            CustomSchemeSource.CUSTOM_ENGINE,
            customThemePreviewSource(useSystemColors = false, sdkInt = 34),
        )
    }
}
