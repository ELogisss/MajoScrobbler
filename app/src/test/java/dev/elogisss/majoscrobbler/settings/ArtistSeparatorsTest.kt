package dev.elogisss.majoscrobbler.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistSeparatorsTest {
    @Test
    fun splitsAllSupportedSeparatorsByDefault() {
        assertEquals(
            listOf("A", "B", "C", "D", "E"),
            splitArtists("A, B & C feat. D × E", ArtistSeparators()),
        )
    }

    @Test
    fun handlesFeatVariantsAndCleanup() {
        assertEquals(
            listOf("Artist", "Guest"),
            splitArtists(" Artist ft. Guest ", ArtistSeparators()),
        )
        assertEquals(
            listOf("Artist", "Guest"),
            splitArtists("Artist featuring Guest", ArtistSeparators()),
        )
        assertEquals(
            listOf("Artist", "Guest"),
            splitArtists("Artist, Guest, ARTIST", ArtistSeparators()),
        )
    }

    @Test
    fun respectsDisabledSeparators() {
        val onlyComma = ArtistSeparators(
            comma = true,
            ampersand = false,
            feat = false,
            cross = false,
        )
        assertEquals(
            listOf("A", "B & C feat. D × E"),
            splitArtists("A, B & C feat. D × E", onlyComma),
        )
        val none = ArtistSeparators(
            comma = false,
            ampersand = false,
            feat = false,
            cross = false,
        )
        assertEquals(
            listOf("A, B & C feat. D × E"),
            splitArtists("A, B & C feat. D × E", none),
        )
    }

    @Test
    fun splitsListsFromServerResponses() {
        assertEquals(
            listOf("A", "B", "C"),
            splitArtists(listOf("A, B", "C"), ArtistSeparators()),
        )
        assertEquals(emptyList<String>(), splitArtists((null), ArtistSeparators()))
    }
}
