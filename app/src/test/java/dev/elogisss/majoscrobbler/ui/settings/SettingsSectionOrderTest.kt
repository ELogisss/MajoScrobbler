package dev.elogisss.majoscrobbler.ui.settings

import org.junit.Test
import org.junit.Assert.assertEquals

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
}
