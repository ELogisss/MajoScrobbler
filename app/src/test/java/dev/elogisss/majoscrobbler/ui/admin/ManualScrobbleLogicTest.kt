package dev.elogisss.majoscrobbler.ui.admin

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManualScrobbleLogicTest {
    @Test
    fun chipsTrimIgnoreBlankAndRemoveLast() {
        assertEquals(listOf("Ado"), addChip(emptyList(), "  Ado  "))
        assertEquals(listOf("Ado", "Tokyo"), addChip(listOf("Ado"), "Tokyo"))
        assertEquals(listOf("Ado"), addChip(listOf("Ado"), "   "))
        assertEquals(listOf("Ado"), addChip(listOf("Ado"), ""))
        assertEquals(listOf("Ado", "Tokyo"), addChip(listOf("Ado"), "Tokyo\t"))
        assertEquals(listOf("Ado"), removeLastChip(listOf("Ado", "Tokyo")))
        assertEquals(emptyList<String>(), removeLastChip(listOf("Ado")))
        assertEquals(emptyList<String>(), removeLastChip(emptyList()))
    }

    @Test
    fun removeChipAtRemovesFirstMiddleAndLastOnly() {
        val chips = listOf("Ado", "Tokyo", "Yoasobi")
        assertEquals(listOf("Tokyo", "Yoasobi"), removeChipAt(chips, 0))
        assertEquals(listOf("Ado", "Yoasobi"), removeChipAt(chips, 1))
        assertEquals(listOf("Ado", "Tokyo"), removeChipAt(chips, 2))
        assertEquals(chips, removeChipAt(chips, 3))
        assertEquals(chips, removeChipAt(chips, -1))
    }

    @Test
    fun parseManualTimeAcceptsValidFormatAndRejectsInvalid() {
        val zone = ZoneId.of("UTC")
        val expected = LocalDateTime.of(2026, 12, 25, 13, 45).atZone(zone).toEpochSecond()
        assertEquals(expected, parseManualTime("2026-12-25 13:45", zone))
        assertEquals(expected, parseManualTime(" 2026-12-25 13:45 ", zone))
        assertNull(parseManualTime("25/12/2026 13:45", zone))
        assertNull(parseManualTime("2026-12-25", zone))
        assertNull(parseManualTime("no es fecha", zone))
        assertNull(parseManualTime("2026-02-30 10:00", zone))
    }

    @Test
    fun buildManualDraftRequiresArtistsAndTitle() {
        assertNull(
            buildManualDraft(
                artists = emptyList(),
                newArtistInput = "",
                title = "Track",
                album = "",
                albumArtists = emptyList(),
                newAlbumArtistInput = "",
                useCustomTime = false,
                dateTimeLocal = "",
                useTrackArtistsAsAlbumArtists = true,
                zone = ZoneId.of("UTC"),
            ),
        )
        assertNull(
            buildManualDraft(
                artists = listOf("Ado"),
                newArtistInput = "",
                title = "   ",
                album = "",
                albumArtists = emptyList(),
                newAlbumArtistInput = "",
                useCustomTime = false,
                dateTimeLocal = "",
                useTrackArtistsAsAlbumArtists = true,
                zone = ZoneId.of("UTC"),
            ),
        )
    }

    @Test
    fun buildManualDraftIncludesPendingChipsAndAlbumRules() {
        val zone = ZoneId.of("UTC")
        val draft = buildManualDraft(
            artists = listOf("Ado"),
            newArtistInput = " Tokyo ",
            title = "  Useeewa  ",
            album = "   ",
            albumArtists = emptyList(),
            newAlbumArtistInput = " ",
            useCustomTime = false,
            dateTimeLocal = "",
            useTrackArtistsAsAlbumArtists = true,
            zone = zone,
        )
        assertEquals(
            ManualScrobbleDraft(
                artists = listOf("Ado", "Tokyo"),
                title = "Useeewa",
                album = null,
                albumArtists = null,
                time = null,
            ),
            draft,
        )

        val fallback = buildManualDraft(
            artists = listOf("Ado"),
            newArtistInput = "",
            title = "Track",
            album = "Album",
            albumArtists = emptyList(),
            newAlbumArtistInput = "",
            useCustomTime = false,
            dateTimeLocal = "",
            useTrackArtistsAsAlbumArtists = true,
            zone = zone,
        )
        assertEquals(null, fallback?.albumArtists)

        val noFallback = buildManualDraft(
            artists = listOf("Ado"),
            newArtistInput = "",
            title = "Track",
            album = "Album",
            albumArtists = emptyList(),
            newAlbumArtistInput = "",
            useCustomTime = false,
            dateTimeLocal = "",
            useTrackArtistsAsAlbumArtists = false,
            zone = zone,
        )
        assertEquals(emptyList<String>(), noFallback?.albumArtists)

        val explicit = buildManualDraft(
            artists = listOf("Ado"),
            newArtistInput = "",
            title = "Track",
            album = "Album",
            albumArtists = listOf("Ado"),
            newAlbumArtistInput = "Tokyo",
            useCustomTime = true,
            dateTimeLocal = "2026-12-25 13:45",
            useTrackArtistsAsAlbumArtists = false,
            zone = zone,
        )
        assertEquals(listOf("Ado", "Tokyo"), explicit?.albumArtists)
        assertEquals(
            LocalDateTime.of(2026, 12, 25, 13, 45).atZone(zone).toEpochSecond(),
            explicit?.time,
        )
    }
}
