package dev.elogisss.majoscrobbler.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
        assertEquals(SettingsSection.MAIN, settingsBackTarget(SettingsSection.METADATA))
        assertEquals(SettingsSection.MAIN, settingsBackTarget(SettingsSection.CONNECTION))
    }

    @Test
    fun appearanceColorThemeIsOnlyChildAndBackReturnsInOneStep() {
        assertTrue(isAppearanceCustomSection(SettingsSection.APPEARANCE_CUSTOM))
        assertFalse(isAppearanceCustomSection(SettingsSection.APPEARANCE))
        assertEquals(
            SettingsSection.APPEARANCE,
            settingsBackTarget(SettingsSection.APPEARANCE_CUSTOM),
        )
        assertTrue(settingsDirection(SettingsSection.APPEARANCE, SettingsSection.APPEARANCE_CUSTOM) > 0)
        assertTrue(settingsDirection(SettingsSection.APPEARANCE_CUSTOM, SettingsSection.APPEARANCE) < 0)
    }

    @Test
    fun legacyOrUnknownSavedSectionNameDoesNotBreakNavigation() {
        assertEquals(
            SettingsSection.APPEARANCE_CUSTOM,
            settingsSectionFromName("APPEARANCE_COLOR"),
        )
        assertEquals(
            SettingsSection.APPEARANCE_CUSTOM,
            settingsSectionFromName("APPEARANCE_CUSTOM"),
        )
        assertEquals(SettingsSection.MAIN, settingsSectionFromName("SECCION_VIEJA"))
        assertEquals(SettingsSection.MAIN, settingsSectionFromName(null))
    }

    @Test
    fun backActionClosesChildAndMain() {
        assertEquals(
            SettingsBackAction.CLOSE_SECTION,
            settingsBackAction(SettingsSection.APPEARANCE_CUSTOM),
        )
        assertEquals(
            SettingsBackAction.CLOSE_SECTION,
            settingsBackAction(SettingsSection.APPEARANCE),
        )
        assertEquals(
            SettingsBackAction.CLOSE_MAIN,
            settingsBackAction(SettingsSection.MAIN),
        )
    }
}
