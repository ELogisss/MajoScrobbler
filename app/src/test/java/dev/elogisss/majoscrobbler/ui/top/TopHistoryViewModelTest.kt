package dev.elogisss.majoscrobbler.ui.top

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.RangeInfo
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.TopAlbumsPoint
import dev.elogisss.majoscrobbler.maloja.TopAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.TopArtistsPoint
import dev.elogisss.majoscrobbler.maloja.TopArtistsResponse
import dev.elogisss.majoscrobbler.maloja.TopTracksPoint
import dev.elogisss.majoscrobbler.maloja.TopTracksResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ReportMode
import dev.elogisss.majoscrobbler.viewer.ReportStep
import dev.elogisss.majoscrobbler.viewer.TopHistoryEntity
import dev.elogisss.majoscrobbler.viewer.TopHistoryQuery
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TopHistoryViewModelTest {
    private lateinit var application: Application
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var gateway: FakeTopHistoryGateway
    private lateinit var repository: ViewerRepository

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(application, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        gateway = FakeTopHistoryGateway()
        repository = ViewerRepository(ViewerCache(database.cachedResponseDao()), { gateway })
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun createViewModel(entity: TopHistoryEntity? = null): TopHistoryViewModel {
        val handle = if (entity == null) {
            SavedStateHandle()
        } else {
            SavedStateHandle(mapOf("entity" to entity.name))
        }
        return TopHistoryViewModel(application, handle, repository)
    }

    @Test
    fun defaultQueryIsAllTimeYearlyStandard() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(TopHistoryEntity.ARTISTS, viewModel.uiState.value.entity)
        assertEquals(
            TopHistoryParams(
                range = ChartPeriod.ALL,
                step = ReportStep.YEARLY,
                mode = ReportMode.STANDARD,
                separate = false,
            ),
            viewModel.uiState.value.params,
        )
        val query = gateway.artistQueries.single()
        assertEquals(
            TopHistoryQuery(
                from = null,
                until = null,
                inRange = "alltime",
                step = "year",
                stepN = 1,
                trail = 1,
                cumulative = false,
                separate = false,
                page = 0,
                perpage = 100,
            ),
            query,
        )
        assertFalse(viewModel.uiState.value.section.loading)
        assertEquals("Artist alltime", viewModel.uiState.value.section.data!!.single().title)
    }

    @Test
    fun stepMappingCoversDailyThroughYearly() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = createViewModel()
        advanceUntilIdle()

        for (step in ReportStep.entries) {
            viewModel.selectStep(step)
            advanceUntilIdle()
            val query = gateway.artistQueries.last()
            assertEquals(step, viewModel.uiState.value.params.step)
            assertEquals(step.apiStep, query.step)
            assertEquals(step.apiStepN, query.stepN)
        }
        assertEquals(ReportStep.entries.size, gateway.artistQueries.map { it.stepN to it.step }.distinct().size)
    }

    @Test
    fun modeMappingCoversAllFiveModes() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = createViewModel()
        advanceUntilIdle()

        for (mode in ReportMode.entries) {
            viewModel.selectMode(mode)
            advanceUntilIdle()
            val query = gateway.artistQueries.last()
            assertEquals(mode, viewModel.uiState.value.params.mode)
            assertEquals(mode.trail, query.trail)
            assertEquals(mode.cumulative, query.cumulative)
        }
        assertTrue(gateway.artistQueries.size >= ReportMode.entries.size)

        viewModel.selectMode(ReportMode.STANDARD)
        advanceUntilIdle()
        viewModel.selectMode(ReportMode.CUMULATIVE)
        advanceUntilIdle()
        val cumulative = gateway.artistQueries.last()
        assertEquals(1, cumulative.trail)
        assertEquals(true, cumulative.cumulative)
    }

    @Test
    fun separateOnlySentForArtists() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val artists = createViewModel(TopHistoryEntity.ARTISTS)
        advanceUntilIdle()
        assertEquals(false, gateway.artistQueries.last().separate)

        artists.setSeparate(true)
        advanceUntilIdle()
        assertEquals(true, gateway.artistQueries.last().separate)
        assertEquals(true, artists.uiState.value.params.separate)

        artists.setSeparate(false)
        advanceUntilIdle()
        assertEquals(false, gateway.artistQueries.last().separate)

        val tracks = createViewModel(TopHistoryEntity.TRACKS)
        advanceUntilIdle()
        assertNull(gateway.trackQueries.last().separate)
        tracks.setSeparate(true)
        advanceUntilIdle()
        assertEquals(true, tracks.uiState.value.params.separate)
        assertNull(gateway.trackQueries.last().separate)

        val albums = createViewModel(TopHistoryEntity.ALBUMS)
        advanceUntilIdle()
        assertNull(gateway.albumQueries.last().separate)
        albums.setSeparate(true)
        advanceUntilIdle()
        assertNull(gateway.albumQueries.last().separate)
    }

    @Test
    fun rowsMapNullEntityToNa() {
        val range = RangeInfo(description = "2026")
        val artists = listOf(
            TopArtistsPoint(range = range, artist = null, scrobbles = 42),
        ).toRows()
        assertEquals(
            TopHistoryRow(
                periodLabel = "2026",
                title = "n/a",
                subtitle = null,
                scrobbles = 0,
                entity = TopHistoryEntity.ARTISTS,
                artist = null,
            ),
            artists.single(),
        )

        val tracks = listOf(
            TopTracksPoint(range = range, track = null, scrobbles = 42),
        ).toRows()
        assertEquals(
            TopHistoryRow(
                periodLabel = "2026",
                title = "n/a",
                subtitle = null,
                scrobbles = 0,
                entity = TopHistoryEntity.TRACKS,
                track = null,
            ),
            tracks.single(),
        )

        val albums = listOf(
            TopAlbumsPoint(range = range, album = null, scrobbles = 42),
        ).toRows()
        assertEquals(
            TopHistoryRow(
                periodLabel = "2026",
                title = "n/a",
                subtitle = null,
                scrobbles = 0,
                entity = TopHistoryEntity.ALBUMS,
                album = null,
            ),
            albums.single(),
        )
    }

    @Test
    fun rowsMapArtistTrackAndAlbumEntities() {
        val range = RangeInfo(description = "Week 42")

        val artistRow = listOf(
            TopArtistsPoint(range = range, artist = "Ado", scrobbles = 12),
        ).toRows().single()
        assertEquals(
            TopHistoryRow(
                periodLabel = "Week 42",
                title = "Ado",
                subtitle = null,
                scrobbles = 12,
                entity = TopHistoryEntity.ARTISTS,
                artist = "Ado",
            ),
            artistRow,
        )

        val track = Track(artists = listOf("Artist A", "Artist B"), title = "Song")
        val trackRow = listOf(
            TopTracksPoint(range = range, track = track, scrobbles = 7),
        ).toRows().single()
        assertEquals(
            TopHistoryRow(
                periodLabel = "Week 42",
                title = "Song",
                subtitle = "Artist A, Artist B",
                scrobbles = 7,
                entity = TopHistoryEntity.TRACKS,
                track = track,
            ),
            trackRow,
        )

        val album = Album(artists = listOf("Artist A"), albumtitle = "Disc")
        val albumRow = listOf(
            TopAlbumsPoint(range = range, album = album, scrobbles = 9),
        ).toRows().single()
        assertEquals(
            TopHistoryRow(
                periodLabel = "Week 42",
                title = "Disc",
                subtitle = "Artist A",
                scrobbles = 9,
                entity = TopHistoryEntity.ALBUMS,
                album = album,
            ),
            albumRow,
        )
    }

    @Test
    fun changingRangeCancelsPreviousAndKeepsPreviousDataWhileLoading() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val gate = CompletableDeferred<Unit>()
        var cancelled = 0
        gateway.artistsHandler = { query ->
            if (query.inRange == "alltime") {
                MalojaResult.Success(
                    TopArtistsResponse(
                        list = listOf(
                            TopArtistsPoint(
                                range = RangeInfo(description = "All"),
                                artist = "Artist alltime",
                                scrobbles = 10,
                            ),
                        ),
                    ),
                )
            } else {
                try {
                    gate.await()
                } catch (error: CancellationException) {
                    cancelled += 1
                    throw error
                }
                MalojaResult.Success(
                    TopArtistsResponse(
                        list = listOf(
                            TopArtistsPoint(
                                range = RangeInfo(description = "Range"),
                                artist = "Artist ${query.inRange}",
                                scrobbles = 5,
                            ),
                        ),
                    ),
                )
            }
        }
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals("Artist alltime", viewModel.uiState.value.section.data!!.single().title)
        assertFalse(viewModel.uiState.value.section.loading)

        viewModel.selectRange(ChartPeriod.WEEK)
        runCurrent()

        val loadingWeek = viewModel.uiState.value
        assertTrue(loadingWeek.section.loading)
        assertEquals("Artist alltime", loadingWeek.section.data!!.single().title)
        assertEquals("thisweek", gateway.artistQueries.last().inRange)

        viewModel.selectRange(ChartPeriod.MONTH)
        runCurrent()

        val loadingMonth = viewModel.uiState.value
        assertTrue(loadingMonth.section.loading)
        assertEquals("Artist alltime", loadingMonth.section.data!!.single().title)
        assertEquals("thismonth", gateway.artistQueries.last().inRange)
        assertEquals(1, cancelled)

        gate.complete(Unit)
        advanceUntilIdle()

        val finished = viewModel.uiState.value
        assertFalse(finished.section.loading)
        assertEquals("Artist thismonth", finished.section.data!!.single().title)
        assertEquals(ChartPeriod.MONTH, finished.params.range)
        assertEquals(
            listOf("alltime", "thisweek", "thismonth"),
            gateway.artistQueries.map { it.inRange },
        )
    }

    @Test
    fun refreshReloadsWithRefreshingFlagAndKeepsPreviousData() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        gateway.artistsHandler = { query ->
            calls += 1
            if (calls > 1) gate.await()
            MalojaResult.Success(
                TopArtistsResponse(
                    list = listOf(
                        TopArtistsPoint(
                            range = RangeInfo(description = "All"),
                            artist = "Artist ${query.inRange} $calls",
                            scrobbles = 3,
                        ),
                    ),
                ),
            )
        }
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals("Artist alltime 1", viewModel.uiState.value.section.data!!.single().title)

        viewModel.refresh()
        runCurrent()

        val refreshing = viewModel.uiState.value
        assertTrue(refreshing.refreshing)
        assertTrue(refreshing.section.loading)
        assertEquals("Artist alltime 1", refreshing.section.data!!.single().title)

        gate.complete(Unit)
        advanceUntilIdle()

        val finished = viewModel.uiState.value
        assertFalse(finished.refreshing)
        assertFalse(finished.section.loading)
        assertEquals("Artist alltime 2", finished.section.data!!.single().title)
        assertEquals(2, gateway.artistQueries.size)
    }

    private class FakeTopHistoryGateway : ViewerGateway {
        val artistQueries = mutableListOf<TopHistoryQuery>()
        val trackQueries = mutableListOf<TopHistoryQuery>()
        val albumQueries = mutableListOf<TopHistoryQuery>()

        var artistsHandler: suspend (TopHistoryQuery) -> MalojaResult<TopArtistsResponse> =
            { query -> defaultArtists(query) }
        var tracksHandler: suspend (TopHistoryQuery) -> MalojaResult<TopTracksResponse> =
            { query -> defaultTracks(query) }
        var albumsHandler: suspend (TopHistoryQuery) -> MalojaResult<TopAlbumsResponse> =
            { query -> defaultAlbums(query) }

        override suspend fun topArtists(query: TopHistoryQuery): MalojaResult<TopArtistsResponse> {
            artistQueries += query
            return artistsHandler(query)
        }

        override suspend fun topTracks(query: TopHistoryQuery): MalojaResult<TopTracksResponse> {
            trackQueries += query
            return tracksHandler(query)
        }

        override suspend fun topAlbums(query: TopHistoryQuery): MalojaResult<TopAlbumsResponse> {
            albumQueries += query
            return albumsHandler(query)
        }

        override suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse> =
            MalojaResult.Success(PulseResponse())

        override suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse> =
            MalojaResult.Success(ChartsArtistsResponse())

        override suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse> =
            MalojaResult.Success(ChartsAlbumsResponse())

        override suspend fun chartTracks(inRange: String?): MalojaResult<ChartsTracksResponse> =
            MalojaResult.Success(ChartsTracksResponse())

        override suspend fun scrobbles(
            page: Int,
            perpage: Int,
            artist: String?,
            title: String?,
        ): MalojaResult<ScrobblesResponse> = MalojaResult.Success(ScrobblesResponse())

        override suspend fun artistInfo(artist: String): MalojaResult<ArtistInfo> =
            MalojaResult.Success(ArtistInfo())

        override suspend fun trackInfo(
            trackArtists: List<String>,
            title: String,
        ): MalojaResult<TrackInfo> = MalojaResult.Success(TrackInfo())

        override suspend fun albumInfo(
            albumArtists: List<String>,
            albumTitle: String,
        ): MalojaResult<AlbumInfo> = MalojaResult.Success(AlbumInfo())

        override suspend fun resolveImage(type: ImageType, id: Long): ImageResolution =
            ImageResolution.Placeholder

        private fun defaultArtists(query: TopHistoryQuery): MalojaResult<TopArtistsResponse> =
            MalojaResult.Success(
                TopArtistsResponse(
                    list = listOf(
                        TopArtistsPoint(
                            range = RangeInfo(description = "All"),
                            artist = "Artist ${query.inRange}",
                            scrobbles = 3,
                        ),
                    ),
                ),
            )

        private fun defaultTracks(query: TopHistoryQuery): MalojaResult<TopTracksResponse> =
            MalojaResult.Success(
                TopTracksResponse(
                    list = listOf(
                        TopTracksPoint(
                            range = RangeInfo(description = "All"),
                            track = Track(artists = listOf("Artist"), title = "Track"),
                            scrobbles = 2,
                        ),
                    ),
                ),
            )

        private fun defaultAlbums(query: TopHistoryQuery): MalojaResult<TopAlbumsResponse> =
            MalojaResult.Success(
                TopAlbumsResponse(
                    list = listOf(
                        TopAlbumsPoint(
                            range = RangeInfo(description = "All"),
                            album = Album(artists = listOf("Artist"), albumtitle = "Album"),
                            scrobbles = 2,
                        ),
                    ),
                ),
            )
    }
}
