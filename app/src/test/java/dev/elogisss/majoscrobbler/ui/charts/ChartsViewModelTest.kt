package dev.elogisss.majoscrobbler.ui.charts

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartArtist
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaImages
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.viewer.ChartEntity
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ChartQuery
import dev.elogisss.majoscrobbler.viewer.ChartRow
import dev.elogisss.majoscrobbler.viewer.ChartsFilterRequest
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChartsViewModelTest {
    private lateinit var application: Application
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var gateway: FakeChartsGateway
    private lateinit var repository: ViewerRepository

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(application, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        gateway = FakeChartsGateway()
        repository = ViewerRepository(ViewerCache(database.cachedResponseDao()), { gateway })
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun changingPeriodClearsPreviousRowsWhileLoadingNewRequest() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ChartsViewModel(application, repository)
        advanceUntilIdle()

        assertEquals(listOf("thisweek"), gateway.artistRanges)
        assertEquals("Artist thisweek", viewModel.uiState.value.allRows.single().title)
        assertFalse(viewModel.uiState.value.section.loading)

        viewModel.selectPeriod(ChartPeriod.YEAR)

        assertTrue(viewModel.uiState.value.section.loading)
        assertTrue(viewModel.uiState.value.allRows.isEmpty())

        advanceUntilIdle()

        assertEquals(listOf("thisweek", "thisyear"), gateway.artistRanges)
        assertFalse(viewModel.uiState.value.section.loading)
        assertEquals("Artist thisyear", viewModel.uiState.value.allRows.single().title)
    }

    @Test
    fun filterRequestCarriesPeriodAndUsesAllTime() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val requests = MutableStateFlow<ChartsFilterRequest?>(null)
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            filterRequests = requests,
            consumeFilterRequest = { requests.value = null },
        )
        advanceUntilIdle()
        assertEquals(listOf("thisweek"), gateway.artistRanges)

        val filter = EntityFilter.Artist("Sigur Rós")
        requests.value = ChartsFilterRequest(
            entity = ChartEntity.ALBUMS,
            filter = filter,
            period = ChartPeriod.ALL,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(ChartEntity.ALBUMS, state.entity)
        assertEquals(ChartPeriod.ALL, state.period)
        assertEquals(filter, state.filter)
        assertEquals("alltime", gateway.albumRanges.last())
        assertEquals(filter, gateway.albumQueries.last().filter)
    }

    @Test
    fun changingEntityClearsPreviousRowsWhileLoadingNewRequest() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ChartsViewModel(application, repository)
        advanceUntilIdle()

        assertEquals("Artist thisweek", viewModel.uiState.value.allRows.single().title)

        viewModel.selectEntity(ChartEntity.ALBUMS)

        assertTrue(viewModel.uiState.value.section.loading)
        assertEquals(null, viewModel.uiState.value.section.data)
        assertTrue(viewModel.uiState.value.allRows.isEmpty())

        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.section.loading)
    }

    @Test
    fun todayPeriodUsesApiRangeToday() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            loadDefaults = { "TODAY" to "ARTISTS" },
        )
        advanceUntilIdle()

        assertEquals(ChartPeriod.TODAY, viewModel.uiState.value.period)
        assertEquals(listOf("today"), gateway.artistRanges)
    }

    @Test
    fun selectingTodayReloadsWithTodayRange() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ChartsViewModel(application, repository)
        advanceUntilIdle()

        viewModel.selectPeriod(ChartPeriod.TODAY)
        advanceUntilIdle()

        assertEquals(ChartPeriod.TODAY, viewModel.uiState.value.period)
        assertEquals(listOf("thisweek", "today"), gateway.artistRanges)
    }

    @Test
    fun separateFlagOnlySentForArtists() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ChartsViewModel(application, repository)
        advanceUntilIdle()

        viewModel.selectSeparate(true)
        advanceUntilIdle()
        assertEquals(listOf(false, true), gateway.artistQueries.map { it.separate })

        viewModel.selectEntity(ChartEntity.ALBUMS)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.separate)
        assertEquals(listOf<Boolean?>(null), gateway.albumQueries.map { it.separate })

        viewModel.selectEntity(ChartEntity.TRACKS)
        advanceUntilIdle()
        assertEquals(listOf<Boolean?>(null), gateway.trackQueries.map { it.separate })

        viewModel.selectSeparate(false)
        viewModel.selectEntity(ChartEntity.ARTISTS)
        advanceUntilIdle()
        assertEquals(listOf(false, true, false), gateway.artistQueries.map { it.separate })
    }

    @Test
    fun filterRequestSetsEntityAndFilterAndConsumes() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val requests = MutableStateFlow<ChartsFilterRequest?>(null)
        var consumed = 0
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            filterRequests = requests,
            consumeFilterRequest = {
                consumed += 1
                requests.value = null
            },
        )
        advanceUntilIdle()

        val artistFilter = EntityFilter.Artist("Radiohead")
        requests.value = ChartsFilterRequest(ChartEntity.ALBUMS, artistFilter)
        advanceUntilIdle()

        assertEquals(1, consumed)
        assertEquals(ChartEntity.ALBUMS, viewModel.uiState.value.entity)
        assertEquals(artistFilter, viewModel.uiState.value.filter)
        assertEquals(artistFilter, gateway.albumQueries.last().filter)
        assertEquals("thisweek", gateway.albumQueries.last().inRange)

        val albumFilter = EntityFilter.Album(listOf("Massive Attack"), "Mezzanine")
        requests.value = ChartsFilterRequest(ChartEntity.TRACKS, albumFilter)
        advanceUntilIdle()

        assertEquals(2, consumed)
        assertEquals(ChartEntity.TRACKS, viewModel.uiState.value.entity)
        assertEquals(albumFilter, viewModel.uiState.value.filter)
        assertEquals(albumFilter, gateway.trackQueries.last().filter)

        viewModel.clearFilter()
        advanceUntilIdle()

        assertEquals(null, viewModel.uiState.value.filter)
        assertEquals(null, gateway.trackQueries.last().filter)
    }

    @Test
    fun tabChangeClearRequestClearsFilterAndReloadsUnfiltered() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val requests = MutableStateFlow<ChartsFilterRequest?>(null)
        val clearRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            filterRequests = requests,
            consumeFilterRequest = { requests.value = null },
            clearRequests = clearRequests,
        )
        advanceUntilIdle()
        requests.value = ChartsFilterRequest(
            entity = ChartEntity.ALBUMS,
            filter = EntityFilter.Artist("Radiohead"),
            period = ChartPeriod.ALL,
        )
        advanceUntilIdle()
        assertEquals(EntityFilter.Artist("Radiohead"), viewModel.uiState.value.filter)

        clearRequests.tryEmit(Unit)
        advanceUntilIdle()

        assertEquals(null, viewModel.uiState.value.filter)
        assertEquals("", viewModel.uiState.value.searchQuery)
        assertEquals(null, gateway.albumQueries.last().filter)
    }

    @Test
    fun filterIsClearedWhenChangingEntity() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val requests = MutableStateFlow<ChartsFilterRequest?>(null)
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            filterRequests = requests,
            consumeFilterRequest = { requests.value = null },
        )
        advanceUntilIdle()

        val albumFilter = EntityFilter.Album(listOf("Massive Attack"), "Mezzanine")
        requests.value = ChartsFilterRequest(
            entity = ChartEntity.TRACKS,
            filter = albumFilter,
        )
        advanceUntilIdle()
        assertEquals(ChartEntity.TRACKS, viewModel.uiState.value.entity)
        assertEquals(albumFilter, gateway.trackQueries.last().filter)

        viewModel.selectEntity(ChartEntity.ALBUMS)
        advanceUntilIdle()

        assertEquals(ChartEntity.ALBUMS, viewModel.uiState.value.entity)
        assertEquals(null, viewModel.uiState.value.filter)
        assertEquals(null, gateway.albumQueries.last().filter)
    }

    @Test
    fun pendingFilterRequestIsNotOverwrittenBySuspendingDefaults() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val defaultsGate = CompletableDeferred<Unit>()
        val artistFilter = EntityFilter.Artist("Radiohead")
        val requests = MutableStateFlow<ChartsFilterRequest?>(
            ChartsFilterRequest(entity = ChartEntity.ALBUMS, filter = artistFilter),
        )
        var consumed = 0
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            loadDefaults = {
                defaultsGate.await()
                "YEAR" to "ARTISTS"
            },
            filterRequests = requests,
            consumeFilterRequest = {
                consumed += 1
                requests.value = null
            },
        )

        runCurrent()
        assertEquals(0, consumed)
        assertTrue(viewModel.uiState.value.allRows.isEmpty())
        assertTrue(gateway.albumQueries.isEmpty())

        defaultsGate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, consumed)
        val state = viewModel.uiState.value
        assertEquals(ChartEntity.ALBUMS, state.entity)
        assertEquals(artistFilter, state.filter)
        assertEquals(ChartPeriod.YEAR, state.period)
        assertEquals(artistFilter, gateway.albumQueries.last().filter)
        assertEquals("thisyear", gateway.albumQueries.last().inRange)
    }

    @Test
    fun configuredDefaultsAreUsedOnStart() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            loadDefaults = { "YEAR" to "ALBUMS" },
        )
        advanceUntilIdle()

        assertEquals(ChartPeriod.YEAR, viewModel.uiState.value.period)
        assertEquals(ChartEntity.ALBUMS, viewModel.uiState.value.entity)
        assertEquals(listOf("thisyear"), gateway.albumRanges)
        assertTrue(gateway.artistRanges.isEmpty())
    }

    @Test
    fun profileChangeClearsRowsAndImagesAndReloads() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val profiles = MutableStateFlow("default")
        val requests = MutableStateFlow<ChartsFilterRequest?>(null)
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            loadDefaults = { "WEEK" to "ARTISTS" },
            loadImage = { _, id ->
                ImageResolution.Url("https://maloja.example/cacheimages/$id", fromCache = false)
            },
            profileChanges = profiles,
            filterRequests = requests,
            consumeFilterRequest = { requests.value = null },
        )
        advanceUntilIdle()
        viewModel.requestImage(chartRow(rank = 1, entityId = 7L))
        advanceUntilIdle()
        assertEquals("Artist thisweek", viewModel.uiState.value.allRows.single().title)
        assertTrue(viewModel.uiState.value.images.containsKey(7L))

        viewModel.selectSeparate(true)
        advanceUntilIdle()
        val oldFilter = EntityFilter.Artist("Radiohead")
        requests.value = ChartsFilterRequest(entity = ChartEntity.ARTISTS, filter = oldFilter)
        advanceUntilIdle()
        assertEquals(oldFilter, viewModel.uiState.value.filter)
        assertTrue(viewModel.uiState.value.separate)

        val gate = CompletableDeferred<Unit>()
        gateway.tag = "B "
        gateway.artistsGate = gate
        profiles.value = "casa"
        runCurrent()

        val cleared = viewModel.uiState.value
        assertTrue(cleared.section.loading)
        assertEquals(null, cleared.section.data)
        assertTrue(cleared.allRows.isEmpty())
        assertTrue(cleared.images.isEmpty())
        assertEquals(null, cleared.filter)
        assertFalse(cleared.separate)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals("Artist B thisweek", viewModel.uiState.value.allRows.single().title)
        assertEquals(
            listOf("thisweek", "thisweek", "thisweek", "thisweek"),
            gateway.artistRanges,
        )
        assertEquals(listOf(false, true, true, false), gateway.artistQueries.map { it.separate })
        assertEquals(null, viewModel.uiState.value.filter)
        assertFalse(viewModel.uiState.value.separate)
    }

    @Test
    fun refreshSetsRefreshingFlagUntilResponseArrives() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ChartsViewModel(application, repository)
        advanceUntilIdle()

        viewModel.refresh()

        assertTrue(viewModel.uiState.value.refreshing)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.refreshing)
        assertEquals(2, gateway.artistRanges.size)
    }

    @Test
    fun refreshResetsPaginationToFirstPage() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.artistCount = 30
        val viewModel = ChartsViewModel(application, repository)
        advanceUntilIdle()

        viewModel.loadMore()
        assertEquals(1, viewModel.uiState.value.pageIndex)

        viewModel.refresh()
        assertEquals(0, viewModel.uiState.value.pageIndex)
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.pageIndex)
        assertFalse(viewModel.uiState.value.refreshing)
        assertEquals(25, viewModel.uiState.value.visibleRows.size)
    }

    @Test
    fun switchingEntityWhileTwoImagesAreInFlightCancelsThemWithoutCrashing() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val gates = (1L..2L).associateWith { CompletableDeferred<ImageResolution>() }
        val started = mutableListOf<Long>()
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            loadDefaults = { "WEEK" to "ARTISTS" },
            loadImage = { _, id ->
                started += id
                gates.getValue(id).await()
            },
        )
        advanceUntilIdle()

        viewModel.requestImage(chartRow(rank = 1, entityId = 1L))
        viewModel.requestImage(chartRow(rank = 2, entityId = 2L))
        assertEquals(listOf(1L, 2L), started)

        viewModel.selectEntity(ChartEntity.ALBUMS)
        advanceUntilIdle()

        assertEquals(ChartEntity.ALBUMS, viewModel.uiState.value.entity)
        assertTrue(viewModel.uiState.value.images.isEmpty())
    }

    @Test
    fun localQueryFiltersRowsByAnyVisibleField() {
        val rows = listOf(
            ChartRow(
                rank = 1,
                title = "FLAVOR FOLEY",
                subtitle = null,
                scrobbles = 5,
                entityId = 1L,
                artists = listOf("FLAVOR FOLEY"),
            ),
            ChartRow(
                rank = 2,
                title = "Toby Fox",
                subtitle = null,
                scrobbles = 3,
                entityId = 2L,
                artists = listOf("Toby Fox"),
            ),
        )
        val matching = rows.filter { it.matchesChartQuery("flavo") }
        assertEquals(listOf("FLAVOR FOLEY"), matching.map { it.title })
        assertEquals(2, rows.count { it.matchesChartQuery("") })
    }

    @Test
    fun trackImageFallsBackToAlbumCoverInCharts() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            loadDefaults = { "WEEK" to "ARTISTS" },
            loadImage = { _, _ -> ImageResolution.Placeholder },
            loadAlbumImage = { artists, title ->
                if (artists == listOf("Michael Jackson") && title == "XSCAPE") {
                    ImageResolution.Url(
                        "https://maloja.example/cacheimages/album-21",
                        fromCache = false,
                    )
                } else {
                    null
                }
            },
        )
        advanceUntilIdle()
        viewModel.selectEntity(ChartEntity.TRACKS)
        advanceUntilIdle()

        viewModel.requestImage(
            ChartRow(
                rank = 1,
                title = "Chicago",
                subtitle = "Michael Jackson",
                scrobbles = 5,
                entityId = 1008L,
                artists = listOf("Michael Jackson"),
                albumArtists = listOf("Michael Jackson"),
                albumTitle = "XSCAPE",
            ),
        )
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.images[1008L] is ImageResolution.Url)
    }

    @Test
    fun refreshRetriesPlaceholderImagesAfterFallbackIsEnabled() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var metadataCalls = 0
        val metadata = object : dev.elogisss.majoscrobbler.metadata.MetadataFallbackRepository {
            override suspend fun resolveAlbumImage(
                artists: List<String>,
                albumTitle: String,
                forceRefresh: Boolean,
            ): ImageResolution.Url? {
                metadataCalls += 1
                return if (metadataCalls >= 2) {
                    ImageResolution.Url(
                        "https://img/cover.jpg",
                        fromCache = false,
                        external = true,
                    )
                } else {
                    null
                }
            }
        }
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            loadDefaults = { "WEEK" to "ARTISTS" },
            loadImage = { _, _ -> ImageResolution.Placeholder },
            loadAlbumImage = { _, _ -> null },
            metadataFallback = metadata,
        )
        advanceUntilIdle()
        viewModel.selectEntity(ChartEntity.TRACKS)
        advanceUntilIdle()
        val row = ChartRow(
            rank = 1,
            title = "Chicago",
            subtitle = "Michael Jackson",
            scrobbles = 5,
            entityId = 1008L,
            artists = listOf("Michael Jackson"),
            albumArtists = listOf("Michael Jackson"),
            albumTitle = "XSCAPE",
        )
        viewModel.requestImage(row)
        advanceUntilIdle()
        assertEquals(ImageResolution.Placeholder, viewModel.uiState.value.images[1008L])

        viewModel.refresh()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.images.containsKey(1008L))

        viewModel.requestImage(row)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.images[1008L] is ImageResolution.Url)
        assertEquals(2, metadataCalls)
    }

    @Test
    fun requestImageUsesEntityTypeAndIdForArtistsAlbumsAndTracks() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val requested = mutableListOf<Pair<ImageType, Long>>()
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            loadDefaults = { "WEEK" to "ARTISTS" },
            loadImage = { type, id ->
                requested += type to id
                ImageResolution.Url("https://maloja.example/cacheimages/$type-$id", fromCache = false)
            },
        )
        advanceUntilIdle()

        viewModel.requestImage(chartRow(rank = 1, entityId = 688L))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.images[688L] is ImageResolution.Url)

        viewModel.selectEntity(ChartEntity.ALBUMS)
        advanceUntilIdle()
        viewModel.requestImage(chartRow(rank = 1, entityId = 719L))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.images[719L] is ImageResolution.Url)

        viewModel.selectEntity(ChartEntity.TRACKS)
        advanceUntilIdle()
        viewModel.requestImage(chartRow(rank = 1, entityId = 1008L))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.images[1008L] is ImageResolution.Url)

        assertEquals(
            listOf(
                ImageType.ARTIST to 688L,
                ImageType.ALBUM to 719L,
                ImageType.TRACK to 1008L,
            ),
            requested,
        )
    }

    @Test
    fun imageRequestsAreLimitedToThreeConcurrent() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val gates = (1L..5L).associateWith { CompletableDeferred<ImageResolution>() }
        var active = 0
        var maxActive = 0
        val started = mutableListOf<Long>()
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            loadDefaults = { "WEEK" to "ARTISTS" },
            loadImage = { _, id ->
                started += id
                active += 1
                maxActive = maxOf(maxActive, active)
                try {
                    gates.getValue(id).await()
                } finally {
                    active -= 1
                }
            },
        )
        advanceUntilIdle()

        for (id in 1L..5L) {
            viewModel.requestImage(chartRow(rank = id.toInt(), entityId = id))
        }
        runCurrent()

        assertEquals(3, active)
        assertEquals(3, maxActive)
        assertEquals(listOf(1L, 2L, 3L), started)

        gates.getValue(1L).complete(
            ImageResolution.Url("https://maloja.example/cacheimages/1", fromCache = false),
        )
        runCurrent()

        assertEquals(3, active)
        assertEquals(3, maxActive)
        assertTrue(4L in started)

        gates.values.forEach { gate ->
            if (!gate.isCompleted) {
                gate.complete(
                    ImageResolution.Url("https://maloja.example/cacheimages/x", fromCache = false),
                )
            }
        }
        advanceUntilIdle()

        assertEquals(5, viewModel.uiState.value.images.size)
        assertEquals(3, maxActive)
    }

    @Test
    fun retryImageReplacesErrorAfterLoadingAgain() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var calls = 0
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            loadDefaults = { "WEEK" to "ARTISTS" },
            loadImage = { _, id ->
                calls += 1
                if (calls == 1) {
                    ImageResolution.Error
                } else {
                    ImageResolution.Url("https://maloja.example/cacheimages/$id", fromCache = false)
                }
            },
        )
        advanceUntilIdle()
        val row = chartRow(rank = 1, entityId = 688L)

        viewModel.requestImage(row)
        advanceUntilIdle()
        assertEquals(ImageResolution.Error, viewModel.uiState.value.images[688L])

        viewModel.retryImage(row)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.images[688L] is ImageResolution.Url)
        assertEquals(2, calls)
    }

    private fun chartRow(rank: Int, entityId: Long) = ChartRow(
        rank = rank,
        title = "Entity $entityId",
        subtitle = null,
        scrobbles = 1,
        entityId = entityId,
    )

    private class FakeChartsGateway : ViewerGateway {
        val artistQueries = mutableListOf<ChartQuery>()
        val albumQueries = mutableListOf<ChartQuery>()
        val trackQueries = mutableListOf<ChartQuery>()
        val artistRanges: List<String?> get() = artistQueries.map { it.inRange }
        val albumRanges: List<String?> get() = albumQueries.map { it.inRange }
        var tag: String = ""
        var artistCount: Int = 1
        var artistsGate: CompletableDeferred<Unit>? = null

        override suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse> =
            MalojaResult.Success(PulseResponse())

        override suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse> =
            chartArtists(ChartQuery(inRange = inRange))

        override suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse> =
            chartAlbums(ChartQuery(inRange = inRange))

        override suspend fun chartTracks(inRange: String?): MalojaResult<ChartsTracksResponse> =
            chartTracks(ChartQuery(inRange = inRange))

        override suspend fun chartArtists(query: ChartQuery): MalojaResult<ChartsArtistsResponse> {
            artistQueries += query
            artistsGate?.await()
            return MalojaResult.Success(
                ChartsArtistsResponse(
                    list = (1..artistCount).map { index ->
                        ChartArtist(
                            artist = "Artist $tag${query.inRange}${if (artistCount > 1) " $index" else ""}",
                            rank = index,
                            scrobbles = 3,
                        )
                    },
                ),
            )
        }

        override suspend fun chartAlbums(query: ChartQuery): MalojaResult<ChartsAlbumsResponse> {
            albumQueries += query
            return MalojaResult.Success(ChartsAlbumsResponse())
        }

        override suspend fun chartTracks(query: ChartQuery): MalojaResult<ChartsTracksResponse> {
            trackQueries += query
            return MalojaResult.Success(ChartsTracksResponse())
        }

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
