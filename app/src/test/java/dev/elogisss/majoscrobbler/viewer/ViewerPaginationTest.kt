package dev.elogisss.majoscrobbler.viewer

import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.ChartAlbum
import dev.elogisss.majoscrobbler.maloja.ChartArtist
import dev.elogisss.majoscrobbler.maloja.ChartTrack
import dev.elogisss.majoscrobbler.maloja.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerPaginationTest {
    @Test
    fun clientPageSlicesWithoutCallingServer() {
        val items = (1..60).toList()

        val first = ClientPagination.page(items, pageIndex = 0, pageSize = 25)
        assertEquals((1..25).toList(), first.items)
        assertEquals(60, first.totalCount)
        assertEquals(3, first.totalPages)
        assertTrue(first.hasMore)

        val second = ClientPagination.page(items, pageIndex = 1, pageSize = 25)
        assertEquals((26..50).toList(), second.items)
        assertTrue(second.hasMore)

        val third = ClientPagination.page(items, pageIndex = 2, pageSize = 25)
        assertEquals((51..60).toList(), third.items)
        assertFalse(third.hasMore)
    }

    @Test
    fun defaultPageSizeIs25() {
        val items = (1..26).toList()
        val first = ClientPagination.page(items, pageIndex = 0)
        assertEquals(25, first.items.size)
        assertEquals(25, ClientPagination.DEFAULT_PAGE_SIZE)
        assertTrue(first.hasMore)
        assertEquals(50, ClientPagination.visibleCount(pageIndex = 1))
    }

    @Test
    fun pageBeyondEndIsEmpty() {
        val page = ClientPagination.page(listOf(1, 2, 3), pageIndex = 5, pageSize = 25)
        assertTrue(page.items.isEmpty())
        assertFalse(page.hasMore)
    }

    @Test
    fun emptyListHasNoPagesOrMore() {
        val page = ClientPagination.page(emptyList<Int>(), pageIndex = 0, pageSize = 25)
        assertTrue(page.items.isEmpty())
        assertFalse(page.hasMore)
        assertEquals(0, page.totalPages)
    }

    @Test
    fun chartEntitiesMapToRows() {
        val artist = ChartArtist(
            scrobbles = 10,
            realScrobbles = 8,
            artist = "Artist",
            artistId = 7,
            rank = 1,
        ).toRow()
        assertEquals("Artist", artist.title)
        assertNull(artist.subtitle)
        assertEquals(7L, artist.entityId)
        assertEquals(10, artist.scrobbles)

        val album = ChartAlbum(
            scrobbles = 5,
            album = Album(artists = listOf("A", "B"), albumtitle = "Album"),
            albumId = 9,
            rank = 2,
        ).toRow()
        assertEquals("Album", album.title)
        assertEquals("A, B", album.subtitle)
        assertEquals(9L, album.entityId)
        assertEquals("A, B", album.artists.joinToString(", "))
        assertEquals(listOf("A", "B"), album.albumArtists)
        assertEquals("Album", album.albumTitle)

        val track = ChartTrack(
            scrobbles = 3,
            track = Track(artists = listOf("Artist"), title = "Song"),
            trackId = 11,
            rank = 3,
        ).toRow()
        assertEquals("Song", track.title)
        assertEquals("Artist", track.subtitle)
        assertEquals(11L, track.entityId)
        assertEquals(listOf("Artist"), track.artists)
    }
}
