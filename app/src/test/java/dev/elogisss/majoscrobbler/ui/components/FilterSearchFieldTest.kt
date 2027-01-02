package dev.elogisss.majoscrobbler.ui.components

import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.SearchAlbum
import dev.elogisss.majoscrobbler.maloja.SearchArtist
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.SearchTrack
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterSearchFieldTest {
    private val response = SearchResponse(
        artists = listOf(
            SearchArtist(artist = "Ado"),
            SearchArtist(artist = "Ado 2"),
            SearchArtist(artist = "Ado 3"),
        ),
        tracks = listOf(SearchTrack(track = Track(artists = listOf("Ado"), title = "Useeewa"))),
        albums = listOf(SearchAlbum(album = Album(artists = listOf("Ado"), albumtitle = "Album"))),
    )

    @Test
    fun mapsArtistsTracksAndAlbumsToEntityFiltersInterleaved() {
        val suggestions = response.toFilterSuggestions()
        assertEquals(
            listOf(
                EntityFilter.Artist("Ado"),
                EntityFilter.Track(listOf("Ado"), "Useeewa"),
                EntityFilter.Album(listOf("Ado"), "Album"),
                EntityFilter.Artist("Ado 2"),
            ),
            suggestions.map { it.filter },
        )
    }

    @Test
    fun chartsCanExcludeUnsupportedTrackSuggestions() {
        val suggestions = response.toFilterSuggestions(includeTracks = false)
        assertTrue(suggestions.none { it.kind == SearchSuggestionKind.TRACK })
        assertTrue(suggestions.any { it.kind == SearchSuggestionKind.ARTIST })
        assertTrue(suggestions.any { it.kind == SearchSuggestionKind.ALBUM })
    }

    @Test
    fun suggestionsCarryEntityImagePathsFromSearchResponse() {
        val withImages = SearchResponse(
            artists = listOf(SearchArtist(artist = "Laufey", image = "/image?artist_id=42")),
            tracks = listOf(
                SearchTrack(
                    track = Track(artists = listOf("Laufey"), title = "From The Start"),
                    image = "/image?track_id=99",
                ),
            ),
            albums = listOf(
                SearchAlbum(
                    album = Album(artists = listOf("Laufey"), albumtitle = "Bewitched"),
                    image = "/image?album_id=7",
                ),
            ),
        )
        val suggestions = withImages.toFilterSuggestions()
        assertEquals(
            setOf("/image?artist_id=42", "/image?track_id=99", "/image?album_id=7"),
            suggestions.mapNotNull { it.image }.toSet(),
        )
    }
}
