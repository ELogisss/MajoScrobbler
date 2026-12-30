package dev.elogisss.majoscrobbler.ui.settings

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class SettingsSectionOrderTest {
    @Test
    fun laterSectionMovesForward() {
        assertEquals(1, settingsDirection(SettingsSection.CONNECTION, SettingsSection.APPS))
        assertEquals(1, settingsDirection(SettingsSection.APPEARANCE, SettingsSection.DATA))
    }

    @Test
    fun earlierSectionMovesBackward() {
        assertEquals(-1, settingsDirection(SettingsSection.ABOUT, SettingsSection.CONNECTION))
        assertEquals(-1, settingsDirection(SettingsSection.DATA, SettingsSection.APPS))
    }

    @Test
    fun sameSectionHasNoDirection() {
        assertEquals(0, settingsDirection(SettingsSection.SCREENS, SettingsSection.SCREENS))
    }

    @Test
    fun metadataConfigBackReturnsToMetadataAndOthersToMain() {
        assertEquals(
            SettingsSection.METADATA,
            settingsBackTarget(SettingsSection.METADATA_SPOTIFY),
        )
        assertEquals(
            SettingsSection.METADATA,
            settingsBackTarget(SettingsSection.METADATA_LASTFM),
        )
        assertEquals(SettingsSection.APPEARANCE, settingsBackTarget(SettingsSection.APPEARANCE_CUSTOM))
        assertEquals(SettingsSection.APPEARANCE, settingsBackTarget(SettingsSection.APPEARANCE_COLOR))
        assertEquals(SettingsSection.MAIN, settingsBackTarget(SettingsSection.METADATA))
        assertEquals(SettingsSection.MAIN, settingsBackTarget(SettingsSection.CONNECTION))
    }

    @Test
    fun appearanceCustomSectionIsChildOfAppearanceAndInOrder() {
        assertTrue(isAppearanceCustomSection(SettingsSection.APPEARANCE_CUSTOM))
        assertFalse(isAppearanceCustomSection(SettingsSection.APPEARANCE))
        assertTrue(isAppearanceColorSection(SettingsSection.APPEARANCE_COLOR))
        assertFalse(isAppearanceColorSection(SettingsSection.APPEARANCE))
        assertTrue(settingsDirection(SettingsSection.APPEARANCE, SettingsSection.APPEARANCE_CUSTOM) > 0)
        assertTrue(settingsDirection(SettingsSection.APPEARANCE_CUSTOM, SettingsSection.APPEARANCE) < 0)
        assertTrue(settingsDirection(SettingsSection.APPEARANCE, SettingsSection.APPEARANCE_COLOR) > 0)
        assertTrue(settingsDirection(SettingsSection.APPEARANCE_COLOR, SettingsSection.APPEARANCE) < 0)
    }

    @Test
    fun nestedBackActionsPrioritizeColorPickerThenCustomEditor() {
        assertEquals(
            SettingsBackAction.CLOSE_COLOR_PICKER,
            settingsBackAction(SettingsSection.APPEARANCE_CUSTOM, colorPickerOpen = true),
        )
        assertEquals(
            SettingsBackAction.CLOSE_APPEARANCE_CUSTOM,
            settingsBackAction(SettingsSection.APPEARANCE_CUSTOM, colorPickerOpen = false),
        )
        assertEquals(
            SettingsBackAction.CLOSE_SECTION,
            settingsBackAction(SettingsSection.APPEARANCE, colorPickerOpen = false),
        )
        assertEquals(
            SettingsBackAction.CLOSE_MAIN,
            settingsBackAction(SettingsSection.MAIN, colorPickerOpen = false),
        )
    }
}
