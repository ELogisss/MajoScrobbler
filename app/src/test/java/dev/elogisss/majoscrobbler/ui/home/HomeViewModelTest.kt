package dev.elogisss.majoscrobbler.ui.home

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartArtist
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaImages
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.RangeInfo
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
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
class HomeViewModelTest {
    private lateinit var application: Application
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var gateway: FakeHomeGateway
    private lateinit var repository: ViewerRepository

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(application, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        gateway = FakeHomeGateway()
        repository = ViewerRepository(ViewerCache(database.cachedResponseDao()), { gateway })
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun selectingPeriodReloadsPulseWithMappedRangeAndStepAndSavesChoice() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var saved = "MONTH"
        val imageCalls = mutableListOf<Long?>()
        val viewModel = HomeViewModel(
            application = application,
            repository = repository,
            pendingQueue = flowOf(emptyList()),
            loadPulsePeriod = { saved },
            savePulsePeriod = { saved = it },
            loadArtistImage = { _, id ->
                imageCalls += id
                ImageResolution.Url("https://maloja.example/cacheimages/artist-$id", fromCache = false)
            },
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        assertEquals(listOf("thisyear" to "month"), gateway.pulseRequests)
        assertTrue(viewModel.uiState.value.topArtistImages[7L] is ImageResolution.Url)
        assertEquals(listOf(7L), imageCalls)

        viewModel.selectPulsePeriod(HomePulsePeriod.WEEK)
        advanceUntilIdle()

        assertEquals(
            listOf("thisyear" to "month", "thismonth" to "week"),
            gateway.pulseRequests,
        )
        assertEquals("WEEK", saved)
        assertEquals(HomePulsePeriod.WEEK, viewModel.uiState.value.pulsePeriod)
        collector.cancel()
    }

    @Test
    fun selectingPeriodOnlyReloadsPulseNotTopArtistsOrScrobbles() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = HomeViewModel(
            application = application,
            repository = repository,
            pendingQueue = flowOf(emptyList()),
            loadPulsePeriod = { "MONTH" },
            savePulsePeriod = {},
            loadArtistImage = { _, id ->
                ImageResolution.Url("https://maloja.example/cacheimages/artist-$id", fromCache = false)
            },
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        assertEquals(1, gateway.chartArtistRequests.size)
        assertEquals(1, gateway.scrobbleRequests.size)

        viewModel.selectPulsePeriod(HomePulsePeriod.WEEK)
        advanceUntilIdle()

        assertEquals(2, gateway.pulseRequests.size)
        assertEquals(1, gateway.chartArtistRequests.size)
        assertEquals(1, gateway.scrobbleRequests.size)
        collector.cancel()
    }

    @Test
    fun refreshKeepsResolvedArtistImagesWhileLoading() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val imageCalls = mutableListOf<Long?>()
        val viewModel = HomeViewModel(
            application = application,
            repository = repository,
            pendingQueue = flowOf(emptyList()),
            loadPulsePeriod = { "MONTH" },
            savePulsePeriod = {},
            loadArtistImage = { _, id ->
                imageCalls += id
                ImageResolution.Url("https://maloja.example/cacheimages/artist-$id", fromCache = false)
            },
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.topArtistImages[7L] is ImageResolution.Url)
        assertEquals(listOf(7L), imageCalls)

        val gate = CompletableDeferred<Unit>()
        gateway.chartArtistsGate = gate
        viewModel.refresh()
        runCurrent()

        assertTrue(viewModel.uiState.value.refreshing)
        assertTrue(viewModel.uiState.value.topArtistImages[7L] is ImageResolution.Url)

        gate.complete(Unit)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.topArtistImages[7L] is ImageResolution.Url)
        assertEquals(listOf(7L), imageCalls)
        collector.cancel()
    }

    @Test
    fun refreshUpdatesArtistImagesOnlyWhenArtistSetChanges() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val imageCalls = mutableListOf<Long?>()
        val viewModel = HomeViewModel(
            application = application,
            repository = repository,
            pendingQueue = flowOf(emptyList()),
            loadPulsePeriod = { "MONTH" },
            savePulsePeriod = {},
            loadArtistImage = { _, id ->
                imageCalls += id
                ImageResolution.Url("https://maloja.example/cacheimages/artist-$id", fromCache = false)
            },
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()
        assertEquals(listOf(7L), imageCalls)

        gateway.artistIds = listOf(8L)
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(setOf(8L), viewModel.uiState.value.topArtistImages.keys)
        assertTrue(viewModel.uiState.value.topArtistImages[8L] is ImageResolution.Url)
        assertFalse(viewModel.uiState.value.topArtistImages.containsKey(7L))
        assertEquals(listOf(7L, 8L), imageCalls)
        collector.cancel()
    }

    @Test
    fun resolvesTopArtistImagesInParallel() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.artistIds = listOf(1L, 2L, 3L, 4L, 5L)
        var started = 0
        val allStarted = CompletableDeferred<Unit>()
        val viewModel = HomeViewModel(
            application = application,
            repository = repository,
            pendingQueue = flowOf(emptyList()),
            loadPulsePeriod = { "MONTH" },
            savePulsePeriod = {},
            loadArtistImage = { _, id ->
                started += 1
                if (started == 5) allStarted.complete(Unit)
                allStarted.await()
                ImageResolution.Url("https://maloja.example/cacheimages/artist-$id", fromCache = false)
            },
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        assertEquals(5, started)
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L), viewModel.uiState.value.topArtistImages.keys)
        assertTrue(viewModel.uiState.value.topArtistImages.values.all { it is ImageResolution.Url })
        collector.cancel()
    }

    @Test
    fun refreshRetriesFailedArtistImagesButKeepsResolvedOnes() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.artistIds = listOf(1L, 2L)
        val imageCalls = mutableListOf<Long?>()
        val viewModel = HomeViewModel(
            application = application,
            repository = repository,
            pendingQueue = flowOf(emptyList()),
            loadPulsePeriod = { "MONTH" },
            savePulsePeriod = {},
            loadArtistImage = { _, id ->
                imageCalls += id
                if (id == 1L && imageCalls.count { it == 1L } == 1) {
                    ImageResolution.Error
                } else {
                    ImageResolution.Url("https://maloja.example/cacheimages/artist-$id", fromCache = false)
                }
            },
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        assertEquals(1, imageCalls.count { it == 1L })
        assertEquals(1, imageCalls.count { it == 2L })
        assertTrue(viewModel.uiState.value.topArtistImages[1L] is ImageResolution.Error)
        assertTrue(viewModel.uiState.value.topArtistImages[2L] is ImageResolution.Url)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(2, imageCalls.count { it == 1L })
        assertEquals(1, imageCalls.count { it == 2L })
        assertTrue(viewModel.uiState.value.topArtistImages[1L] is ImageResolution.Url)
        assertTrue(viewModel.uiState.value.topArtistImages[2L] is ImageResolution.Url)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(2, imageCalls.count { it == 1L })
        assertEquals(1, imageCalls.count { it == 2L })
        collector.cancel()
    }

    @Test
    fun publishesEachArtistImageAsSoonAsItArrives() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.artistIds = listOf(1L, 2L)
        val slowSecond = CompletableDeferred<ImageResolution>()
        val viewModel = HomeViewModel(
            application = application,
            repository = repository,
            pendingQueue = flowOf(emptyList()),
            loadPulsePeriod = { "MONTH" },
            savePulsePeriod = {},
            loadArtistImage = { _, id ->
                if (id == 1L) {
                    ImageResolution.Url(
                        "https://maloja.example/cacheimages/artist-1",
                        fromCache = false,
                    )
                } else {
                    slowSecond.await()
                }
            },
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        runCurrent()

        assertTrue(
            viewModel.uiState.value.topArtistImages[1L] is ImageResolution.Url,
        )

        slowSecond.complete(
            ImageResolution.Url("https://maloja.example/cacheimages/artist-2", fromCache = false),
        )
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.topArtistImages[1L] is ImageResolution.Url)
        assertTrue(viewModel.uiState.value.topArtistImages[2L] is ImageResolution.Url)
        collector.cancel()
    }

    @Test
    fun profileChangeClearsOldStateAndReloads() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val profiles = MutableStateFlow("default")
        val imageCalls = mutableListOf<Long?>()
        val viewModel = HomeViewModel(
            application = application,
            repository = repository,
            pendingQueue = flowOf(emptyList()),
            loadPulsePeriod = { "MONTH" },
            savePulsePeriod = {},
            loadArtistImage = { _, id ->
                imageCalls += id
                ImageResolution.Url("https://maloja.example/cacheimages/artist-$id", fromCache = false)
            },
            profileChanges = profiles,
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()
        assertEquals(setOf(7L), viewModel.uiState.value.topArtistImages.keys)

        val gate = CompletableDeferred<Unit>()
        gateway.artistIds = listOf(8L)
        gateway.chartArtistsGate = gate
        gateway.pulseGate = gate
        gateway.scrobbleGate = gate
        profiles.value = "casa"
        runCurrent()

        val cleared = viewModel.uiState.value
        assertTrue(cleared.pulse.loading)
        assertTrue(cleared.pulse.data == null)
        assertTrue(cleared.topArtists.loading)
        assertTrue(cleared.topArtists.data == null)
        assertTrue(cleared.recentScrobbles.loading)
        assertTrue(cleared.recentScrobbles.data == null)
        assertTrue(cleared.topArtistImages.isEmpty())
        assertEquals(2, gateway.pulseRequests.size)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(setOf(8L), viewModel.uiState.value.topArtistImages.keys)
        assertEquals(listOf(7L, 8L), imageCalls)
        assertEquals(2, gateway.chartArtistRequests.size)
        assertEquals(2, gateway.scrobbleRequests.size)
        collector.cancel()
    }

    @Test
    fun pendingCountIsNotKnownUntilQueueEmits() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val queue = MutableSharedFlow<List<PendingScrobble>>()
        val viewModel = HomeViewModel(
            application = application,
            repository = repository,
            pendingQueue = queue,
            loadPulsePeriod = { "MONTH" },
            savePulsePeriod = {},
            loadArtistImage = { _, id ->
                ImageResolution.Url("https://maloja.example/cacheimages/artist-$id", fromCache = false)
            },
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        runCurrent()

        assertFalse(viewModel.uiState.value.pendingCountLoaded)

        queue.emit(
            listOf(
                PendingScrobble(
                    artists = listOf("Artist"),
                    title = "Track",
                    time = 1L,
                ),
                PendingScrobble(
                    artists = listOf("Artist"),
                    title = "Failed track",
                    time = 2L,
                    status = ScrobbleStatus.FAILED,
                ),
            ),
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.pendingCountLoaded)
        assertEquals(1, state.pendingCount)
        assertEquals(1, state.failedCount)
        assertEquals(2, state.queueCount)
        collector.cancel()
    }

    private class FakeHomeGateway : ViewerGateway {
        val pulseRequests = mutableListOf<Pair<String?, String?>>()
        val chartArtistRequests = mutableListOf<String?>()
        val scrobbleRequests = mutableListOf<Pair<Int, Int>>()
        var artistIds: List<Long> = listOf(7L)
        var chartArtistsGate: CompletableDeferred<Unit>? = null
        var pulseGate: CompletableDeferred<Unit>? = null
        var scrobbleGate: CompletableDeferred<Unit>? = null

        override suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse> {
            pulseRequests += inRange to step
            pulseGate?.await()
            return MalojaResult.Success(
                PulseResponse(
                    list = listOf(
                        PulsePoint(
                            range = RangeInfo(description = "2026-12"),
                            scrobbles = 2,
                            realScrobbles = 2,
                        ),
                    ),
                ),
            )
        }

        override suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse> {
            chartArtistRequests += inRange
            chartArtistsGate?.await()
            return MalojaResult.Success(
                ChartsArtistsResponse(
                    list = artistIds.mapIndexed { index, id ->
                        ChartArtist(artist = "Artist $id", artistId = id, rank = index + 1, scrobbles = 2)
                    },
                ),
            )
        }

        override suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse> =
            MalojaResult.Success(ChartsAlbumsResponse())

        override suspend fun chartTracks(inRange: String?): MalojaResult<ChartsTracksResponse> =
            MalojaResult.Success(ChartsTracksResponse())

        override suspend fun scrobbles(
            page: Int,
            perpage: Int,
            artist: String?,
            title: String?,
        ): MalojaResult<ScrobblesResponse> {
            scrobbleRequests += page to perpage
            scrobbleGate?.await()
            return MalojaResult.Success(ScrobblesResponse())
        }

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
