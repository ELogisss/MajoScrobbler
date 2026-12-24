package dev.elogisss.majoscrobbler.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailRoutesTest {
    @Test
    fun artistRouteEncodesSpecialCharacters() {
        val route = DetailRoutes.artist("Sigur Rós / 日本語")
        assertEquals("artist?artist=Sigur%20R%C3%B3s%20%2F%20%E6%97%A5%E6%9C%AC%E8%AA%9E", route)
        assertFalse(route.contains(" "))
    }

    @Test
    fun artistListRoundTripsAcrossInternalDelimiter() {
        val artists = listOf("Artist, With Comma", "AC/DC", "Sigur Rós", "日本語")
        val formatted = DetailRoutes.formatArtists(artists)
        assertEquals(artists, DetailRoutes.parseArtists(formatted))
    }

    @Test
    fun emptyArtistsParseToEmptyList() {
        assertTrue(DetailRoutes.parseArtists("").isEmpty())
    }

    @Test
    fun artistLinesPreserveCommasInsideSingleArtistNames() {
        val artists = listOf("Earth, Wind & Fire", "Tyler, The Creator", "AC/DC")
        val text = DetailRoutes.formatArtistLines(artists)
        assertEquals("Earth, Wind & Fire\nTyler, The Creator\nAC/DC", text)
        assertEquals(artists, DetailRoutes.parseArtistLines(text))
        assertEquals(listOf("A, B"), DetailRoutes.parseArtistLines("  A, B  "))
    }

    @Test
    fun trackAndAlbumRoutesIncludeEncodedArguments() {
        val trackRoute = DetailRoutes.track(listOf("Artist A", "Artist B"), "Song / Title")
        assertTrue(trackRoute.startsWith("track?artists="))
        assertTrue(trackRoute.contains("&title=Song%20%2F%20Title"))
        assertTrue(trackRoute.contains("%1F"))

        val albumRoute = DetailRoutes.album(listOf("Artist A"), "Album Name")
        assertTrue(albumRoute.startsWith("album?albumArtists="))
        assertTrue(albumRoute.contains("&albumTitle=Album%20Name"))
        assertEquals(listOf("Artist A"), DetailRoutes.parseArtists("Artist A"))
    }
}
