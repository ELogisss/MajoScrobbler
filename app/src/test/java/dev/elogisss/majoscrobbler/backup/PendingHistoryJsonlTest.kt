package dev.elogisss.majoscrobbler.backup

import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingHistoryJsonlTest {
    private fun scrobble(
        artists: List<String> = listOf("Ado"),
        title: String = "Useeewa",
        album: String? = "Kyougen",
        durationSeconds: Long? = 120L,
        lengthSeconds: Long? = 200L,
        time: Long = 1_700_000_000L,
        albumArtists: List<String> = listOf("Ado"),
    ) = PendingScrobble(
        artists = artists,
        title = title,
        album = album,
        durationSeconds = durationSeconds,
        lengthSeconds = lengthSeconds,
        time = time,
        status = ScrobbleStatus.FAILED,
        lastError = "timeout",
        attempts = 2,
        albumArtists = albumArtists,
    )

    @Test
    fun roundTripPreservesFieldsAndMultipleArtists() {
        val original = listOf(
            scrobble(
                artists = listOf("Artista Uno", "Artista Dos"),
                title = "Título con ñ y \"comillas\"",
                album = null,
                albumArtists = emptyList(),
                time = 1_650_000_000L,
            ),
            scrobble(title = "Otra", time = 1_650_000_100L),
        )

        val text = PendingHistoryJsonl.export(original)
        val parsed = PendingHistoryJsonl.parse(text)

        assertTrue(parsed is PendingHistoryParseResult.Success)
        val entries = (parsed as PendingHistoryParseResult.Success).entries
        assertEquals(2, entries.size)
        assertEquals(
            PendingHistoryEntry(
                artists = listOf("Artista Uno", "Artista Dos"),
                title = "Título con ñ y \"comillas\"",
                album = null,
                albumArtists = emptyList(),
                durationSeconds = 120L,
                lengthSeconds = 200L,
                time = 1_650_000_000L,
            ),
            entries[0],
        )
        assertEquals("Otra", entries[1].title)
        assertEquals(2, text.trim().lines().size)
    }

    @Test
    fun parseIgnoresBlankLinesAndRejectsInvalidLineWithNumber() {
        val valid = PendingHistoryJsonl.export(listOf(scrobble()))
        val parsed = PendingHistoryJsonl.parse("\n$valid\n\n")

        assertTrue(parsed is PendingHistoryParseResult.Success)
        assertEquals(1, (parsed as PendingHistoryParseResult.Success).entries.size)

        val invalid = PendingHistoryJsonl.parse("$valid\n\n{no-es-json")
        assertTrue(invalid is PendingHistoryParseResult.Failure)
        assertEquals(3, (invalid as PendingHistoryParseResult.Failure).line)
    }

    @Test
    fun parseRejectsUnknownVersionAndMissingRequiredFields() {
        val unknownVersion = PendingHistoryJsonl.parse(
            """{"version":2,"artists":["A"],"title":"T","time":10}""",
        )
        assertTrue(unknownVersion is PendingHistoryParseResult.Failure)
        assertEquals(1, (unknownVersion as PendingHistoryParseResult.Failure).line)

        val missingArtist = PendingHistoryJsonl.parse(
            """{"version":1,"artists":[],"title":"T","time":10}""",
        )
        assertTrue(missingArtist is PendingHistoryParseResult.Failure)
        assertTrue((missingArtist as PendingHistoryParseResult.Failure).message.contains("artists"))

        val missingVersion = PendingHistoryJsonl.parse(
            """{"artists":["A"],"title":"T","time":10}""",
        )
        assertTrue(missingVersion is PendingHistoryParseResult.Failure)
        assertTrue((missingVersion as PendingHistoryParseResult.Failure).message.contains("versión"))

        val missingTitle = PendingHistoryJsonl.parse(
            """{"version":1,"artists":["A"],"title":"","time":10}""",
        )
        assertTrue(missingTitle is PendingHistoryParseResult.Failure)
        assertTrue((missingTitle as PendingHistoryParseResult.Failure).message.contains("title"))
    }

    @Test
    fun emptyListExportsEmptyTextAndParsesSuccessfully() {
        assertEquals("", PendingHistoryJsonl.export(emptyList()))
        val parsed = PendingHistoryJsonl.parse("  \n ")
        assertTrue(parsed is PendingHistoryParseResult.Success)
        assertTrue((parsed as PendingHistoryParseResult.Success).entries.isEmpty())
    }
}
