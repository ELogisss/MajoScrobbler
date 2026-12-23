package dev.elogisss.majoscrobbler.ui.settings

import dev.elogisss.majoscrobbler.settings.ServerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerProfileUiTest {
    @Test
    fun profilesMapToUiItemsWithActiveFlag() {
        val profiles = listOf(
            ServerProfile("default", "Principal", "https://a.example"),
            ServerProfile("p-2", "Casa", "https://b.example"),
        )

        val items = profiles.toUiItems(activeId = "p-2")

        assertEquals(
            listOf(
                ServerProfileItem("default", "Principal", "https://a.example", active = false),
                ServerProfileItem("p-2", "Casa", "https://b.example", active = true),
            ),
            items,
        )
    }

    @Test
    fun draftRequiresNameAndValidUrl() {
        assertFalse(isValidProfileDraft("", "https://a.example"))
        assertFalse(isValidProfileDraft("   ", "https://a.example"))
        assertFalse(isValidProfileDraft("Casa", "no-es-url"))
        assertFalse(isValidProfileDraft("Casa", "ftp://a.example"))
        assertTrue(isValidProfileDraft("Casa", "https://a.example/path"))
    }

    @Test
    fun cannotDeleteWhenOnlyOneProfileRemains() {
        val single = listOf(
            ServerProfile("default", "Principal", "https://a.example"),
        ).toUiItems(activeId = "default")
        val two = listOf(
            ServerProfile("default", "Principal", "https://a.example"),
            ServerProfile("p-2", "Casa", "https://b.example"),
        ).toUiItems(activeId = "default")

        assertFalse(canDeleteProfile(single))
        assertTrue(canDeleteProfile(two))
    }
}
