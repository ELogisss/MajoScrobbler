package dev.elogisss.majoscrobbler.ui.settings

import dev.elogisss.majoscrobbler.rules.AppFilterConfig
import dev.elogisss.majoscrobbler.settings.SettingsPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsUiStateMappingTest {
    @Test
    fun defaultPreferencesMatchInitialUiState() {
        val initial = SettingsUiState()
        val mapped = initial.withPreferences(SettingsPreferences(), queueCount = initial.queueCount)
        assertEquals(initial, mapped)
    }

    @Test
    fun withPreferencesAppliesAllLiveValuesAndKeepsOtherFields() {
        val original = SettingsUiState(
            serverUrl = "https://majo.example",
            apiKeyInput = "draft-key",
            savedNotice = true,
            connectionState = ConnectionState.Ok,
            cacheEntries = 4,
            cacheBytes = 2048L,
            cacheClearedNotice = true,
            queueClearedNotice = true,
        )
        val preferences = SettingsPreferences(
            homePulsePeriod = "YEAR",
            chartPeriod = "MONTH",
            chartEntity = "TRACKS",
            externalImagesEnabled = true,
            metadataFallbackEnabled = true,
            metadataSourceOrder = listOf("LASTFM", "DEEZER", "MUSICBRAINZ", "SPOTIFY"),
            metadataDisabledSources = setOf("SPOTIFY"),
            scrobbleFraction = 0.8,
            minTrackDurationSeconds = 45,
            ignoreRemotePlayback = false,
            artistSeparators = dev.elogisss.majoscrobbler.settings.ArtistSeparators(
                comma = true,
                ampersand = false,
                feat = false,
                cross = true,
            ),
        )

        val mapped = original.withPreferences(preferences, queueCount = 7)

        assertEquals("YEAR", mapped.homePulsePeriod)
        assertEquals("MONTH", mapped.chartPeriod)
        assertEquals("TRACKS", mapped.chartEntity)
        assertEquals(true, mapped.externalImagesEnabled)
        assertEquals(true, mapped.metadataFallbackEnabled)
        assertEquals(
            listOf("LASTFM", "DEEZER", "MUSICBRAINZ", "SPOTIFY"),
            mapped.metadataSourceOrder,
        )
        assertEquals(setOf("SPOTIFY"), mapped.metadataDisabledSources)
        assertEquals(0.8, mapped.scrobbleFraction, 0.0001)
        assertEquals(45, mapped.minTrackDurationSeconds)
        assertEquals(false, mapped.ignoreRemotePlayback)
        assertEquals(
            dev.elogisss.majoscrobbler.settings.ArtistSeparators(
                comma = true,
                ampersand = false,
                feat = false,
                cross = true,
            ),
            mapped.artistSeparators,
        )
        assertEquals(7, mapped.queueCount)
        assertEquals(
            original.copy(
                homePulsePeriod = "YEAR",
                chartPeriod = "MONTH",
                chartEntity = "TRACKS",
                externalImagesEnabled = true,
                metadataFallbackEnabled = true,
                metadataSourceOrder = listOf("LASTFM", "DEEZER", "MUSICBRAINZ", "SPOTIFY"),
                metadataDisabledSources = setOf("SPOTIFY"),
                scrobbleFraction = 0.8,
                minTrackDurationSeconds = 45,
                ignoreRemotePlayback = false,
                artistSeparators = dev.elogisss.majoscrobbler.settings.ArtistSeparators(
                    comma = true,
                    ampersand = false,
                    feat = false,
                    cross = true,
                ),
                queueCount = 7,
            ),
            mapped,
        )
    }

    @Test
    fun withAppsCopiesAllowedAndBlockedAndKeepsOtherFields() {
        val original = SettingsUiState(
            serverUrl = "https://majo.example",
            appsSavedNotice = true,
            allowedApps = setOf("old.allowed"),
            blockedApps = setOf("old.blocked"),
        )

        val mapped = original.withApps(
            AppFilterConfig(
                allowedApps = setOf("com.example.player"),
                blockedApps = setOf("com.example.ads"),
            ),
        )

        assertEquals(setOf("com.example.player"), mapped.allowedApps)
        assertEquals(setOf("com.example.ads"), mapped.blockedApps)
        assertEquals(true, mapped.appsSavedNotice)
        assertEquals(
            original.copy(
                allowedApps = setOf("com.example.player"),
                blockedApps = setOf("com.example.ads"),
            ),
            mapped,
        )
    }
}
