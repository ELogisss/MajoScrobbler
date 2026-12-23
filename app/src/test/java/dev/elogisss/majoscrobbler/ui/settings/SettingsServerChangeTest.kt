package dev.elogisss.majoscrobbler.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsServerChangeTest {
    @Test
    fun otherOriginWithStoredCredentialsRequiresConfirmation() {
        assertTrue(
            requiresServerChangeConfirmation(
                currentUrl = "https://old.example",
                newUrl = "https://new.example",
                hasSavedApiKey = true,
                hasHeaders = false,
                hasSavedAdminPassword = false,
            ),
        )
        assertTrue(
            requiresServerChangeConfirmation(
                currentUrl = "",
                newUrl = "https://new.example",
                hasSavedApiKey = true,
                hasHeaders = false,
                hasSavedAdminPassword = false,
            ),
        )
        assertTrue(
            requiresServerChangeConfirmation(
                currentUrl = "no-es-url",
                newUrl = "https://new.example",
                hasSavedApiKey = false,
                hasHeaders = true,
                hasSavedAdminPassword = false,
            ),
        )
        assertTrue(
            requiresServerChangeConfirmation(
                currentUrl = "https://old.example",
                newUrl = "http://old.example",
                hasSavedApiKey = false,
                hasHeaders = true,
                hasSavedAdminPassword = false,
            ),
        )
        assertTrue(
            requiresServerChangeConfirmation(
                currentUrl = "https://old.example",
                newUrl = "https://old.example:8443",
                hasSavedApiKey = false,
                hasHeaders = false,
                hasSavedAdminPassword = true,
            ),
        )
    }

    @Test
    fun sameOriginOrNoStoredCredentialsDoesNotRequireConfirmation() {
        assertFalse(
            requiresServerChangeConfirmation(
                currentUrl = "https://old.example",
                newUrl = "https://old.example/otra",
                hasSavedApiKey = true,
                hasHeaders = true,
                hasSavedAdminPassword = true,
            ),
        )
        assertFalse(
            requiresServerChangeConfirmation(
                currentUrl = "https://old.example",
                newUrl = "https://new.example",
                hasSavedApiKey = false,
                hasHeaders = false,
                hasSavedAdminPassword = false,
            ),
        )
    }
}
