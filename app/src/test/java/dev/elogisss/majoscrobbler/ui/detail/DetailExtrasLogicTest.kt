package dev.elogisss.majoscrobbler.ui.detail

import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.ChartAlbum
import dev.elogisss.majoscrobbler.maloja.PerformancePoint
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.maloja.RangeInfo
import dev.elogisss.majoscrobbler.viewer.ChartEntity
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ChartQuery
import dev.elogisss.majoscrobbler.viewer.ChartsFilterRequest
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.HistoryFilterRequest
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import dev.elogisss.majoscrobbler.viewer.PerformanceQuery
import dev.elogisss.majoscrobbler.viewer.PulseQuery
import dev.elogisss.majoscrobbler.viewer.ReportStep
import dev.elogisss.majoscrobbler.viewer.ScrobblesQuery
import dev.elogisss.majoscrobbler.viewer.trailingSince
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailExtrasLogicTest {
    private val today = LocalDate.of(2026, 12, 25)

    @Test
    fun detailExtrasQueriesForArtistAlbumTrack() {
        val artist = EntityFilter.Artist("Sigur Rós")
        val artistQueries = detailExtrasQueries(
            isArtist = true,
            filter = artist,
            period = DetailInsightsPeriod.WEEK,
            today = today,
        )
        val weekFrom = trailingSince(ReportStep.WEEKLY, today, 12)
        assertEquals(ChartQuery(inRange = "alltime", filter = artist), artistQueries.topAlbums)
        assertEquals(ChartQuery(inRange = "alltime", filter = artist), artistQueries.topTracks)
        assertEquals(
            PulseQuery(
                from = weekFrom,
                step = "week",
                trail = 1,
                filter = artist,
                associated = null,
                separate = null,
            ),
            artistQueries.pulse,
        )
        assertEquals(
            PerformanceQuery(
                from = weekFrom,
                step = "week",
                trail = 1,
                filter = artist,
                associated = null,
                separate = null,
            ),
            artistQueries.performance,
        )
        assertEquals(
            ScrobblesQuery(page = 0, perpage = 16, filter = artist),
            artistQueries.lastScrobbles,
        )

        val album = EntityFilter.Album(artists = listOf("Artist A"), title = "Album Name")
        val albumQueries = detailExtrasQueries(
            isArtist = false,
            filter = album,
            period = DetailInsightsPeriod.MONTH,
            today = today,
        )
        val monthFrom = trailingSince(ReportStep.MONTHLY, today, 12)
        assertNull(albumQueries.topAlbums)
        assertEquals(ChartQuery(inRange = "alltime", filter = album), albumQueries.topTracks)
        assertEquals(
            PulseQuery(
                from = monthFrom,
                step = "month",
                trail = 1,
                filter = album,
                associated = null,
                separate = null,
            ),
            albumQueries.pulse,
        )
        assertEquals(
            PerformanceQuery(
                from = monthFrom,
                step = "month",
                trail = 1,
                filter = album,
                associated = null,
                separate = null,
            ),
            albumQueries.performance,
        )
        assertEquals(
            ScrobblesQuery(page = 0, perpage = 16, filter = album),
            albumQueries.lastScrobbles,
        )

        val track = EntityFilter.Track(artists = listOf("Artist A"), title = "Track Name")
        val trackQueries = detailExtrasQueries(
            isArtist = false,
            filter = track,
            period = DetailInsightsPeriod.DAY,
            today = today,
        )
        val dayFrom = trailingSince(ReportStep.DAILY, today, 12)
        assertNull(trackQueries.topAlbums)
        assertNull(trackQueries.topTracks)
        assertEquals(
            PulseQuery(
                from = dayFrom,
                step = "day",
                trail = 1,
                filter = track,
                associated = null,
                separate = null,
            ),
            trackQueries.pulse,
        )
        assertEquals(
            PerformanceQuery(
                from = dayFrom,
                step = "day",
                trail = 1,
                filter = track,
                associated = null,
                separate = null,
            ),
            trackQueries.performance,
        )
        assertEquals(
            ScrobblesQuery(page = 0, perpage = 16, filter = track),
            trackQueries.lastScrobbles,
        )

        val yearFrom = trailingSince(ReportStep.YEARLY, today, 12)
        val yearQueries = detailExtrasQueries(
            isArtist = true,
            filter = artist,
            period = DetailInsightsPeriod.YEAR,
            today = today,
        )
        assertEquals(yearFrom, yearQueries.pulse.from)
        assertEquals("year", yearQueries.pulse.step)
        assertEquals(4, DetailInsightsPeriod.entries.size)
        assertTrue(DetailInsightsPeriod.entries.all { it.labelRes != 0 })
    }

    @Test
    fun detailSectionLinksCarryEntityFilterAndAllTimeHistoryRange() {        val artist = EntityFilter.Artist("Sigur Rós")
        val album = EntityFilter.Album(listOf("Artist A"), "Album Name")
        val track = EntityFilter.Track(listOf("Artist A"), "Track Name")

        assertEquals(
            ChartsFilterRequest(ChartEntity.ALBUMS, artist, ChartPeriod.ALL),
            detailAlbumsChartsRequest(artist),
        )
        assertEquals(
            ChartsFilterRequest(ChartEntity.TRACKS, artist, ChartPeriod.ALL),
            detailTopTracksChartsRequest(artist),
        )
        assertEquals(
            ChartsFilterRequest(ChartEntity.TRACKS, album, ChartPeriod.ALL),
            detailTopTracksChartsRequest(album),
        )
        assertEquals(
            ChartsFilterRequest(ChartEntity.ARTISTS, period = ChartPeriod.ALL),
            detailChartsRequest(ChartEntity.ARTISTS),
        )
        for (filter in listOf(artist, album, track)) {
            assertEquals(
                HistoryFilterRequest(range = HistoryRange.allTime(), filter = filter),
                detailHistoryFilterRequest(filter),
            )
        }
    }

    @Test
    fun insightsPeriodsRoundTripWithHomePulsePeriods() {
        DetailInsightsPeriod.entries.forEach { period ->
            assertEquals(period, period.toHomePulsePeriod().toDetailInsightsPeriod())
        }
        assertEquals(4, DetailInsightsPeriod.entries.size)
    }

    @Test
    fun latestWidgetPointsTruncatesTo12AndKeepsLast() {
        val points = (0 until 15).map { index ->
            PulsePoint(
                range = RangeInfo(description = "P$index"),
                scrobbles = index,
                realScrobbles = index,
            )
        }

        val latest = latestWidgetPoints(points)

        assertEquals(12, latest.size)
        assertEquals((3 until 15).map { "P$it" }, latest.map { it.range.description })
        assertEquals(points.takeLast(12), latest)
        assertEquals(points.takeLast(5), latestWidgetPoints(points, limit = 5))
    }

    @Test
    fun distinctArtistAlbumsCollapsesRepeatedTitleVariantsKeepingFirst() {
        val albums = listOf(
            ChartAlbum(
                scrobbles = 21,
                album = Album(artists = listOf("Estelle"), albumtitle = "Shine"),
                albumId = 1L,
                rank = 1,
            ),
            ChartAlbum(
                scrobbles = 11,
                album = Album(
                    artists = listOf("Kanye West", "Estelle"),
                    albumtitle = "  shine  ",
                ),
                albumId = 2L,
                rank = 2,
            ),
            ChartAlbum(
                scrobbles = 5,
                album = Album(artists = listOf("Estelle"), albumtitle = "Stay Alta"),
                albumId = 3L,
                rank = 3,
            ),
        )

        val result = distinctArtistAlbums(albums)

        assertEquals(2, result.size)
        assertEquals(1L, result[0].albumId)
        assertEquals("Shine", result[0].album.albumtitle)
        assertEquals(3L, result[1].albumId)
    }

    @Test
    fun distinctArtistAlbumsAlsoDeduplicatesSameAlbumId() {
        val albums = listOf(
            ChartAlbum(
                album = Album(artists = listOf("A"), albumtitle = "Uno"),
                albumId = 7L,
            ),
            ChartAlbum(
                album = Album(artists = listOf("A"), albumtitle = "Otro título"),
                albumId = 7L,
            ),
        )

        assertEquals(1, distinctArtistAlbums(albums).size)
    }

    @Test
    fun performanceWidgetRowsUsesSharedFormula() {
        val points = (0 until 13).map { index ->
            PerformancePoint(
                range = RangeInfo(description = "Perf $index"),
                rank = when (index) {
                    0 -> 1
                    12 -> null
                    else -> index + 1
                },
            )
        }

        val rows = performanceWidgetRows(points)

        assertEquals(12, rows.size)
        assertEquals("Perf 1", rows.first().label)
        assertEquals(2, rows.first().rank)
        val missing = rows.last()
        assertEquals("Perf 12", missing.label)
        assertNull(missing.rank)
        assertEquals(0f, missing.barFraction, 0f)
        assertEquals(0, missing.count)
        assertEquals(
            dev.elogisss.majoscrobbler.ui.insights.performanceRows(points.takeLast(12)),
            rows,
        )
    }
}
