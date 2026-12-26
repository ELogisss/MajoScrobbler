package dev.elogisss.majoscrobbler.ui.insights

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.PerformancePoint
import dev.elogisss.majoscrobbler.maloja.PerformanceResponse
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.RangeInfo
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.PerformanceQuery
import dev.elogisss.majoscrobbler.viewer.PulseQuery
import dev.elogisss.majoscrobbler.viewer.ReportMode
import dev.elogisss.majoscrobbler.viewer.ReportStep
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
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
class InsightsViewModelTest {
    private lateinit var application: Application
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var gateway: FakeInsightsGateway
    private lateinit var repository: ViewerRepository

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(application, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        gateway = FakeInsightsGateway()
        repository = ViewerRepository(ViewerCache(database.cachedResponseDao()), { gateway })
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        kind: InsightsKind,
        args: Map<String, Any?> = emptyMap(),
    ): InsightsViewModel = InsightsViewModel(
        application = application,
        savedStateHandle = SavedStateHandle(args),
        kind = kind,
        repository = repository,
    )

    @Test
    fun pulseGlobalAllowsNoFilter() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = createViewModel(InsightsKind.PULSE)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(InsightsKind.PULSE, state.kind)
        assertNull(state.filter)
        assertEquals(
            InsightsParams(
                range = ChartPeriod.ALL,
                step = ReportStep.YEARLY,
                mode = ReportMode.STANDARD,
                associated = false,
                separate = false,
            ),
            state.params,
        )
        assertEquals(
            PulseQuery(
                inRange = "alltime",
                step = "year",
                stepN = 1,
                trail = 1,
                cumulative = false,
                filter = null,
                associated = null,
                separate = null,
            ),
            gateway.pulseQueries.single(),
        )
        assertTrue(gateway.performanceQueries.isEmpty())
        assertFalse(state.section.loading)
        assertEquals("Pulse 1", state.section.data!!.single().label)
    }

    @Test
    fun performanceWithoutEntityDoesNotCallGateway() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = createViewModel(InsightsKind.PERFORMANCE)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.filter)
        assertEquals(ReportStep.WEEKLY, state.params.step)
        assertTrue(gateway.pulseQueries.isEmpty())
        assertTrue(gateway.performanceQueries.isEmpty())
        assertEquals(emptyList<InsightsRow>(), state.section.data)
        assertFalse(state.section.loading)

        viewModel.refresh()
        advanceUntilIdle()
        viewModel.setSeparate(true)
        advanceUntilIdle()
        assertTrue(gateway.pulseQueries.isEmpty())
        assertTrue(gateway.performanceQueries.isEmpty())
        assertEquals(emptyList<InsightsRow>(), viewModel.uiState.value.section.data)
        assertFalse(viewModel.uiState.value.section.loading)
    }

    @Test
    fun pulseWithArtistSendsAssociatedAndRangeStepMode() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = createViewModel(
            kind = InsightsKind.PULSE,
            args = mapOf(
                "step" to ReportStep.YEARLY.name,
                "entityType" to "artist",
                "artists" to "Sigur Rós",
                "title" to "",
            ),
        )
        advanceUntilIdle()
        assertEquals(EntityFilter.Artist("Sigur Rós"), viewModel.uiState.value.filter)

        viewModel.selectRange(ChartPeriod.WEEK)
        advanceUntilIdle()
        viewModel.selectStep(ReportStep.MONTHLY)
        advanceUntilIdle()
        viewModel.selectMode(ReportMode.CUMULATIVE)
        advanceUntilIdle()
        viewModel.setAssociated(true)
        advanceUntilIdle()

        val query = gateway.pulseQueries.last()
        assertEquals("thisweek", query.inRange)
        assertEquals("month", query.step)
        assertEquals(1, query.stepN)
        assertEquals(1, query.trail)
        assertEquals(true, query.cumulative)
        assertEquals(EntityFilter.Artist("Sigur Rós"), query.filter)
        assertEquals(true, query.associated)
        assertNull(query.separate)
        assertEquals(ChartPeriod.WEEK, viewModel.uiState.value.params.range)
        assertEquals(ReportStep.MONTHLY, viewModel.uiState.value.params.step)
        assertEquals(ReportMode.CUMULATIVE, viewModel.uiState.value.params.mode)
        assertEquals(true, viewModel.uiState.value.params.associated)
    }

    @Test
    fun performanceWithArtistSendsSeparate() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = createViewModel(
            kind = InsightsKind.PERFORMANCE,
            args = mapOf(
                "step" to ReportStep.WEEKLY.name,
                "entityType" to "Artist",
                "artists" to "Artista Uno",
                "title" to "",
            ),
        )
        advanceUntilIdle()

        assertEquals(EntityFilter.Artist("Artista Uno"), viewModel.uiState.value.filter)
        assertEquals(
            PerformanceQuery(
                inRange = "alltime",
                step = "week",
                stepN = 1,
                trail = 1,
                cumulative = false,
                filter = EntityFilter.Artist("Artista Uno"),
                associated = false,
                separate = false,
            ),
            gateway.performanceQueries.single(),
        )

        viewModel.setSeparate(true)
        advanceUntilIdle()

        val query = gateway.performanceQueries.last()
        assertEquals(true, query.separate)
        assertEquals(EntityFilter.Artist("Artista Uno"), query.filter)
        assertEquals(false, query.associated)
        assertEquals(true, viewModel.uiState.value.params.separate)
    }

    @Test
    fun changingStepReloadsAndKeepsPreviousData() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val gate = CompletableDeferred<Unit>()
        gateway.pulseHandler = { query ->
            if (query.step == "month") gate.await()
            MalojaResult.Success(
                PulseResponse(
                    list = listOf(
                        PulsePoint(
                            range = RangeInfo(description = "Step ${query.step}"),
                            scrobbles = 3,
                        ),
                    ),
                ),
            )
        }
        val viewModel = createViewModel(InsightsKind.PULSE)
        advanceUntilIdle()
        assertEquals("Step year", viewModel.uiState.value.section.data!!.single().label)
        assertFalse(viewModel.uiState.value.section.loading)

        viewModel.selectStep(ReportStep.MONTHLY)
        runCurrent()

        val loading = viewModel.uiState.value
        assertTrue(loading.section.loading)
        assertEquals("Step year", loading.section.data!!.single().label)
        assertEquals("month", gateway.pulseQueries.last().step)
        assertEquals(
            listOf("year", "month"),
            gateway.pulseQueries.map { it.step },
        )

        gate.complete(Unit)
        advanceUntilIdle()

        val finished = viewModel.uiState.value
        assertFalse(finished.section.loading)
        assertEquals("Step month", finished.section.data!!.single().label)
        assertEquals(ReportStep.MONTHLY, finished.params.step)
    }

    @Test
    fun routeFilterRoundTrip() {
        val filters = listOf(
            EntityFilter.Artist("Sigur Rós") to InsightsKind.PULSE,
            EntityFilter.Track(
                artists = listOf("Sigur Rós", "Árbol Niño"),
                title = "Canción / 100%",
            ) to InsightsKind.PULSE,
            EntityFilter.Album(
                artists = listOf("Björk"),
                title = "Álbum con espacios",
            ) to InsightsKind.PERFORMANCE,
        )
        val params = InsightsParams(
            range = ChartPeriod.WEEK,
            step = ReportStep.MONTHLY,
            mode = ReportMode.CUMULATIVE,
            associated = true,
            separate = true,
        )

        for ((filter, kind) in filters) {
            val route = when (kind) {
                InsightsKind.PULSE -> InsightsRoutes.pulse(filter, params)
                InsightsKind.PERFORMANCE -> InsightsRoutes.performance(filter, params)
            }
            assertTrue(route.contains("%20"))
            assertFalse(route.contains(" "))
            val encodedArgs = route
                .substringAfter("?")
                .split("&")
                .associate { pair ->
                    pair.substringBefore("=") to pair.substringAfter("=")
                }
            assertEquals(filter, InsightsRoutes.parseFilter(
                entityType = encodedArgs["entityType"],
                artists = encodedArgs["artists"],
                title = encodedArgs["title"],
            ))
            assertEquals(ReportStep.MONTHLY, InsightsRoutes.parseStep(encodedArgs["step"]))
            assertEquals(ChartPeriod.WEEK, InsightsRoutes.parseRange(encodedArgs["range"]))
            assertEquals(ReportMode.CUMULATIVE, InsightsRoutes.parseMode(encodedArgs["mode"]))
            assertTrue(InsightsRoutes.parseFlag(encodedArgs["associated"]))
            assertTrue(InsightsRoutes.parseFlag(encodedArgs["separate"]))
        }

        // Also accepts decoded values as delivered by NavController.
        assertEquals(
            EntityFilter.Artist("Sigur Rós"),
            InsightsRoutes.parseFilter("artist", "Sigur Rós", ""),
        )
        assertEquals(
            EntityFilter.Track(listOf("A B", "C"), "D / E"),
            InsightsRoutes.parseFilter("track", "A B\u001FC", "D / E"),
        )
        assertNull(InsightsRoutes.parseFilter("", "", ""))
        assertEquals(
            InsightsParams(step = ReportStep.WEEKLY),
            InsightsParams(
                range = InsightsRoutes.parseRange(null) ?: ChartPeriod.ALL,
                step = InsightsRoutes.parseStep(null) ?: ReportStep.WEEKLY,
                mode = InsightsRoutes.parseMode(null) ?: ReportMode.STANDARD,
                associated = InsightsRoutes.parseFlag(null),
                separate = InsightsRoutes.parseFlag(null),
            ),
        )
    }

    @Test
    fun switchingKindRoutePreservesAllReportParams() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val filter = EntityFilter.Artist("Sigur Rós")
        val pulseVm = createViewModel(
            kind = InsightsKind.PULSE,
            args = mapOf(
                "step" to ReportStep.YEARLY.name,
                "entityType" to "artist",
                "artists" to "Sigur Rós",
                "title" to "",
            ),
        )
        advanceUntilIdle()
        pulseVm.selectRange(ChartPeriod.WEEK)
        advanceUntilIdle()
        pulseVm.selectStep(ReportStep.MONTHLY)
        advanceUntilIdle()
        pulseVm.selectMode(ReportMode.LONG_TRAILING)
        advanceUntilIdle()
        pulseVm.setAssociated(true)
        advanceUntilIdle()

        val params = pulseVm.uiState.value.params
        val route = InsightsRoutes.performance(filter, params)
        val args = parseRouteArgs(route)
        val performanceVm = createViewModel(kind = InsightsKind.PERFORMANCE, args = args)
        advanceUntilIdle()

        assertEquals(params, performanceVm.uiState.value.params)
        assertEquals(filter, performanceVm.uiState.value.filter)
        val query = gateway.performanceQueries.last()
        assertEquals("thisweek", query.inRange)
        assertEquals("month", query.step)
        assertEquals(3, query.trail)
        assertEquals(false, query.cumulative)
        assertEquals(filter, query.filter)
        assertEquals(true, query.associated)
        assertEquals(false, query.separate)

        val performanceParams = params.copy(separate = true)
        performanceVm.setSeparate(true)
        advanceUntilIdle()
        val pulseRoute = InsightsRoutes.pulse(filter, performanceVm.uiState.value.params)
        val backVm = createViewModel(kind = InsightsKind.PULSE, args = parseRouteArgs(pulseRoute))
        advanceUntilIdle()
        assertEquals(performanceParams, backVm.uiState.value.params)
        assertEquals(filter, backVm.uiState.value.filter)
    }

    private fun parseRouteArgs(route: String): Map<String, Any?> =
        route.substringAfter("?")
            .split("&")
            .associate { pair ->
                pair.substringBefore("=") to pair.substringAfter("=")
            }

    private class FakeInsightsGateway : ViewerGateway {
        val pulseQueries = mutableListOf<PulseQuery>()
        val performanceQueries = mutableListOf<PerformanceQuery>()

        var pulseHandler: suspend (PulseQuery) -> MalojaResult<PulseResponse> = {
            MalojaResult.Success(
                PulseResponse(
                    list = listOf(
                        PulsePoint(
                            range = RangeInfo(description = "Pulse 1"),
                            scrobbles = 5,
                        ),
                    ),
                ),
            )
        }
        var performanceHandler: suspend (PerformanceQuery) -> MalojaResult<PerformanceResponse> = {
            MalojaResult.Success(
                PerformanceResponse(
                    list = listOf(
                        PerformancePoint(
                            range = RangeInfo(description = "Perf 1"),
                            rank = 1,
                        ),
                    ),
                ),
            )
        }

        override suspend fun pulse(query: PulseQuery): MalojaResult<PulseResponse> {
            pulseQueries += query
            return pulseHandler(query)
        }

        override suspend fun performance(query: PerformanceQuery): MalojaResult<PerformanceResponse> {
            performanceQueries += query
            return performanceHandler(query)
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
    }
}
