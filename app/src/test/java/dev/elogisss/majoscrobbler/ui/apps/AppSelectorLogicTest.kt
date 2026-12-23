package dev.elogisss.majoscrobbler.ui.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSelectorLogicTest {
    private val apps = listOf(
        AppInfo("com.zeta.notes", "Notas"),
        AppInfo("com.spotify.music", "Spotify", isPlayer = true),
        AppInfo("com.alpha.music", "Alpha Music", isPlayer = true),
        AppInfo("com.media.vlc", "VLC", isPlayer = true),
        AppInfo("com.beta.gallery", "Galería"),
    )

    private val manyApps = listOf(
        AppInfo("com.notes", "Notas"),
        AppInfo("p1", "A Player", isPlayer = true),
        AppInfo("p2", "B Player", isPlayer = true),
        AppInfo("p3", "C Player", isPlayer = true),
        AppInfo("p4", "D Player", isPlayer = true),
        AppInfo("p5", "E Player", isPlayer = true),
        AppInfo("p6", "F Player", isPlayer = true),
        AppInfo("p7", "G Player", isPlayer = true),
        AppInfo("com.gallery", "Galería"),
    )

    @Test
    fun playersComeFirstThenAlphabetical() {
        val sorted = filterAndSortApps(apps, "")
        assertEquals(
            listOf("Alpha Music", "Spotify", "VLC", "Galería", "Notas"),
            sorted.map { it.label },
        )
    }

    @Test
    fun queryFiltersByLabelOrPackageIgnoringCaseAndWhitespace() {
        assertEquals(listOf("Spotify"), filterAndSortApps(apps, "  SPOT ").map { it.label })
        assertEquals(listOf("Notas"), filterAndSortApps(apps, "com.zeta").map { it.label })
        assertEquals(listOf("Alpha Music"), filterAndSortApps(apps, "alpha").map { it.label })
        assertTrue(filterAndSortApps(apps, "no-existe").isEmpty())
    }

    @Test
    fun playerDetectionUsesSystemResponseNotFixedAppList() {
        assertTrue(isMusicPlayer("com.unknown.app", "Cualquiera", handlesAudioIntent = true))
        assertFalse(isMusicPlayer("com.spotify.music", "Spotify"))
        assertFalse(isMusicPlayer("com.example.app", "Reproductor"))
        assertFalse(isMusicPlayer("com.example.ytmusic", "YT"))
        assertFalse(isMusicPlayer("com.zeta.notes", "Notas"))
    }

    @Test
    fun collapsedShowsFivePlayersThenExpandedShowsAll() {
        val collapsed = visibleApps(manyApps, "", emptySet(), expanded = false)
        assertEquals(
            listOf("A Player", "B Player", "C Player", "D Player", "E Player"),
            collapsed.apps.map { it.label },
        )
        assertTrue(collapsed.showMoreToggle)
        assertFalse(collapsed.expanded)

        val expanded = visibleApps(manyApps, "", emptySet(), expanded = true)
        assertEquals(9, expanded.apps.size)
        assertTrue(expanded.showMoreToggle)
        assertTrue(expanded.expanded)
    }

    @Test
    fun fewerThanFivePlayersShowsAvailablePlayers() {
        val result = visibleApps(apps, "", emptySet(), expanded = false)
        assertEquals(listOf("Alpha Music", "Spotify", "VLC"), result.apps.map { it.label })
        assertTrue(result.showMoreToggle)
    }

    @Test
    fun selectedAppStaysVisibleEvenIfNotAmongFivePlayers() {
        val selectedSixth = visibleApps(manyApps, "", setOf("p6"), expanded = false)
        assertTrue(selectedSixth.apps.any { it.packageName == "p6" })
        assertEquals(6, selectedSixth.apps.size)

        val selectedNonPlayer = visibleApps(manyApps, "", setOf("com.notes"), expanded = false)
        assertTrue(selectedNonPlayer.apps.any { it.packageName == "com.notes" })
        assertEquals(6, selectedNonPlayer.apps.size)
    }

    @Test
    fun noPlayersStillOffersShowMoreInsteadOfEmptyResults() {
        val nonPlayers = listOf(
            AppInfo("com.notes", "Notas"),
            AppInfo("com.gallery", "Galería"),
        )
        val collapsed = visibleApps(nonPlayers, "", emptySet(), expanded = false)
        assertTrue(collapsed.apps.isEmpty())
        assertTrue(collapsed.showMoreToggle)
        assertFalse(collapsed.expanded)

        val expanded = visibleApps(nonPlayers, "", emptySet(), expanded = true)
        assertEquals(2, expanded.apps.size)
        assertTrue(expanded.showMoreToggle)
    }

    @Test
    fun searchLooksInAllAppsEvenWhenCollapsed() {
        val result = visibleApps(manyApps, "G Player", setOf("p1"), expanded = false)
        assertEquals(listOf("G Player"), result.apps.map { it.label })
        assertFalse(result.showMoreToggle)
    }

    @Test
    fun toggleSelectionSupportsMultipleAndSingle() {
        val multiple = toggleAppSelection(emptySet(), "app.one", multiple = true)
        assertEquals(setOf("app.one"), multiple)
        val both = toggleAppSelection(multiple, "app.two", multiple = true)
        assertEquals(setOf("app.one", "app.two"), both)
        assertEquals(setOf("app.two"), toggleAppSelection(both, "app.one", multiple = true))

        val single = toggleAppSelection(setOf("app.one"), "app.two", multiple = false)
        assertEquals(setOf("app.two"), single)
        assertTrue(toggleAppSelection(single, "app.two", multiple = false).isEmpty())
    }

    @Test
    fun displayNameFallsBackToPackageWhenNotLoaded() {
        assertEquals("Spotify", appDisplayName("com.spotify.music", apps.map { it.copy(isPlayer = true) }))
        assertEquals("com.unknown", appDisplayName("com.unknown", apps))
    }
}
