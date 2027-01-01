package dev.elogisss.majoscrobbler.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackArtistsSummaryTest {
    @Test
    fun artistDetailShowsOnlyCollaborators() {
        assertEquals(
            "Colaborador",
            trackArtistsSummary(listOf("Ado", "Colaborador"), primaryArtist = "Ado"),
        )
        assertNull(trackArtistsSummary(listOf("Ado"), primaryArtist = "Ado"))
    }

    @Test
    fun albumAndTrackScreensShowAllTrackArtists() {
        assertEquals(
            "Ado, Colaborador",
            trackArtistsSummary(listOf("Ado", "Colaborador"), primaryArtist = null),
        )
        assertNull(trackArtistsSummary(emptyList(), primaryArtist = null))
    }
}
