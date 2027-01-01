package dev.elogisss.majoscrobbler.ui.detail

import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.settings.ArtistSeparators
import org.junit.Assert.assertEquals
import org.junit.Test

class DetailArtistNormalizationTest {
    @Test
    fun splitsTrackAndAlbumArtistsUsingConfiguredSeparators() {
        val separators = ArtistSeparators(
            comma = true,
            ampersand = false,
            feat = true,
            cross = false,
        )
        val info = TrackInfo(
            track = Track(
                title = "Canción",
                artists = listOf("A, B & C feat. D × E"),
                album = Album(albumtitle = "Álbum", artists = listOf("A, B")),
            ),
        )

        val normalized = info.normalizedArtistSeparators(separators)

        assertEquals(listOf("A", "B & C", "D × E"), normalized.track.artists)
        assertEquals(listOf("A", "B"), normalized.track.album?.artists)
    }

    @Test
    fun splitsAlbumAndArtistAssociatedArtists() {
        val separators = ArtistSeparators()
        val album = AlbumInfo(
            album = Album(albumtitle = "Álbum", artists = listOf("A & B")),
        ).normalizedArtistSeparators(separators)
        val artist = ArtistInfo(
            artist = "A",
            associated = listOf("B, C", "D × E"),
        ).normalizedArtistSeparators(separators)

        assertEquals(listOf("A", "B"), album.album.artists)
        assertEquals(listOf("B", "C", "D", "E"), artist.associated)
    }
}
