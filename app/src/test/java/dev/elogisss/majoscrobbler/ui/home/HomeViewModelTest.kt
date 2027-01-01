package dev.elogisss.majoscrobbler.ui.home

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartAlbum
import dev.elogisss.majoscrobbler.maloja.ChartArtist
import dev.elogisss.majoscrobbler.maloja.ChartTrack
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.NumScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.RangeInfo
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ChartQuery
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.PulseQuery
import dev.elogisss.majoscrobbler.viewer.ScrobblesQuery
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import java.time.LocalDate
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

    private val fixedToday = LocalDate.of(2026, 12, 25)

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

    private fun createViewModel(
        loadPulsePeriod: suspend () -> String = { "MONTH" },
        savePulsePeriod: suspend (String) -> Unit = {},
        loadTopPeriod: suspend () -> String = { "WEEK" },
        saveTopPeriod: suspend (String) -> Unit = {},
        imageCalls: MutableList<Pair<ImageType, Long?>>? = null,
        loadArtistImage: (suspend (ImageType, Long?) -> ImageResolution)? = null,
        loadAlbumImage: (suspend (List<String>, String) -> ImageResolution?)? = null,
        loadRecentImage: (suspend (Track) -> ImageResolution)? = null,
        metadataFallback: dev.elogisss.majoscrobbler.metadata.MetadataFallbackRepository? = null,
        profileChanges: kotlinx.coroutines.flow.Flow<String> = flowOf(),
        pendingQueue: kotlinx.coroutines.flow.Flow<List<PendingScrobble>> = flowOf(emptyList()),
    ): HomeViewModel = HomeViewModel(
        application = application,
        repository = repository,
        pendingQueue = pendingQueue,
        loadPulsePeriod = loadPulsePeriod,
        savePulsePeriod = savePulsePeriod,
        loadTopPeriod = loadTopPeriod,
        saveTopPeriod = saveTopPeriod,
        loadArtistImage = loadArtistImage ?: { type, id ->
            imageCalls?.add(type to id)
            ImageResolution.Url(
                "https://maloja.example/cacheimages/${type.name.lowercase()}-$id",
                fromCache = false,
            )
        },
        profileChanges = profileChanges,
        loadAlbumImage = loadAlbumImage ?: { _, _ -> null },
        loadRecentImage = loadRecentImage ?: { ImageResolution.Placeholder },
        metadataFallback = metadataFallback,
        today = { fixedToday },
    )

    @Test
    fun selectingPeriodReloadsPulseWithTrailingQueryAndSavesChoice() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var saved = "MONTH"
        val viewModel = createViewModel(
            loadPulsePeriod = { saved },
            savePulsePeriod = { saved = it },
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        assertEquals(
            listOf(PulseQuery(from = "2026/01", step = "month", trail = 1)),
            gateway.pulseQueries,
        )
        assertTrue(viewModel.uiState.value.topArtistImages[7L] is ImageResolution.Url)

        viewModel.selectPulsePeriod(HomePulsePeriod.WEEK)
        advanceUntilIdle()

        assertEquals(
            listOf(
                PulseQuery(from = "2026/01", step = "month", trail = 1),
                PulseQuery(from = "2026/W41", step = "week", trail = 1),
            ),
            gateway.pulseQueries,
        )
        assertEquals("WEEK", saved)
        assertEquals(HomePulsePeriod.WEEK, viewModel.uiState.value.pulsePeriod)
        collector.cancel()
    }

    @Test
    fun selectingPeriodOnlyReloadsPulseNotTopChartsOrScrobbles() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = createViewModel()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        assertEquals(1, gateway.chartArtistQueries.size)
        assertEquals(1, gateway.chartTrackQueries.size)
        assertEquals(1, gateway.chartAlbumQueries.size)
        assertEquals(1, gateway.scrobbleRequests.size)
        assertEquals(5, gateway.numScrobbleQueries.size)

        viewModel.selectPulsePeriod(HomePulsePeriod.WEEK)
        advanceUntilIdle()

        assertEquals(2, gateway.pulseQueries.size)
        assertEquals(1, gateway.chartArtistQueries.size)
        assertEquals(1, gateway.chartTrackQueries.size)
        assertEquals(1, gateway.chartAlbumQueries.size)
        assertEquals(1, gateway.scrobbleRequests.size)
        assertEquals(5, gateway.numScrobbleQueries.size)
        collector.cancel()
    }

    @Test
    fun initialLoadLoadsPulseTopChartsTwelveScrobblesAndFiveCounts() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.trackIds = listOf(11L)
        gateway.albumIds = listOf(21L)
        val imageCalls = mutableListOf<Pair<ImageType, Long?>>()
        val viewModel = createViewModel(imageCalls = imageCalls)
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        assertEquals(
            listOf(PulseQuery(from = "2026/01", step = "month", trail = 1)),
            gateway.pulseQueries,
        )
        assertEquals(listOf(ChartQuery(inRange = "thisweek")), gateway.chartArtistQueries)
        assertEquals(listOf(ChartQuery(inRange = "thisweek")), gateway.chartTrackQueries)
        assertEquals(listOf(ChartQuery(inRange = "thisweek")), gateway.chartAlbumQueries)
        assertEquals(listOf(0 to 12), gateway.scrobbleRequests)
        assertEquals(
            setOf("today", "thisweek", "thismonth", "thisyear", "alltime"),
            gateway.numScrobbleQueries.map { it.inRange }.toSet(),
        )
        assertEquals(5, gateway.numScrobbleQueries.size)

        val state = viewModel.uiState.value
        assertEquals(ChartPeriod.WEEK, state.topPeriod)
        assertTrue(state.topArtists.data!!.list.isNotEmpty())
        assertTrue(state.topTracks.data!!.list.isNotEmpty())
        assertTrue(state.topAlbums.data!!.list.isNotEmpty())
        assertTrue(state.topTrackImages[11L] is ImageResolution.Url)
        assertTrue(state.topAlbumImages[21L] is ImageResolution.Url)
        assertEquals(
            mapOf(
                ChartPeriod.TODAY to 1,
                ChartPeriod.WEEK to 2,
                ChartPeriod.MONTH to 3,
                ChartPeriod.YEAR to 4,
                ChartPeriod.ALL to 5,
            ),
            state.scrobbleCounts,
        )
        assertFalse(state.countsLoading)
        assertTrue(imageCalls.contains(ImageType.TRACK to 11L))
        assertTrue(imageCalls.contains(ImageType.ALBUM to 21L))
        collector.cancel()
    }

    @Test
    fun selectingTopPeriodReloadsOnlySelectedTabAndLoadsOthersWhenOpened() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var savedTop = "WEEK"
        val viewModel = createViewModel(
            loadTopPeriod = { savedTop },
            saveTopPeriod = { savedTop = it },
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        viewModel.selectTopPeriod(ChartPeriod.MONTH)
        advanceUntilIdle()

        assertEquals("MONTH", savedTop)
        assertEquals(ChartPeriod.MONTH, viewModel.uiState.value.topPeriod)
        assertEquals(
            listOf("thisweek", "thismonth"),
            gateway.chartArtistQueries.map { it.inRange },
        )
        assertEquals(listOf("thisweek"), gateway.chartTrackQueries.map { it.inRange })
        assertEquals(listOf("thisweek"), gateway.chartAlbumQueries.map { it.inRange })
        assertEquals(1, gateway.pulseQueries.size)
        assertEquals(1, gateway.scrobbleRequests.size)
        assertEquals(5, gateway.numScrobbleQueries.size)

        viewModel.selectTopTab(HomeTopTab.TRACKS)
        advanceUntilIdle()

        assertEquals(
            listOf("thisweek", "thismonth"),
            gateway.chartTrackQueries.map { it.inRange },
        )
        assertEquals(listOf("thisweek"), gateway.chartAlbumQueries.map { it.inRange })

        viewModel.selectTopTab(HomeTopTab.ALBUMS)
        advanceUntilIdle()

        assertEquals(
            listOf("thisweek", "thismonth"),
            gateway.chartAlbumQueries.map { it.inRange },
        )
        assertEquals(2, gateway.chartArtistQueries.size)
        assertEquals(2, gateway.chartTrackQueries.size)
        collector.cancel()
    }

    @Test
    fun sectionRetriesDoNotReloadOtherSections() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = createViewModel()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        viewModel.retryPulse()
        advanceUntilIdle()
        assertEquals(2, gateway.pulseQueries.size)
        assertEquals(1, gateway.chartArtistQueries.size)
        assertEquals(1, gateway.chartTrackQueries.size)
        assertEquals(1, gateway.chartAlbumQueries.size)
        assertEquals(1, gateway.scrobbleRequests.size)

        viewModel.selectTopTab(HomeTopTab.TRACKS)
        viewModel.retryTop()
        advanceUntilIdle()
        assertEquals(1, gateway.chartArtistQueries.size)
        assertEquals(2, gateway.chartTrackQueries.size)
        assertEquals(1, gateway.chartAlbumQueries.size)

        viewModel.retryRecent()
        advanceUntilIdle()
        assertEquals(2, gateway.scrobbleRequests.size)
        assertEquals(2, gateway.pulseQueries.size)
        assertEquals(2, gateway.chartTrackQueries.size)
        collector.cancel()
    }

    @Test
    fun topPeriodDefaultsPersisted() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = createViewModel(loadTopPeriod = { "MONTH" })
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        assertEquals(ChartPeriod.MONTH, viewModel.uiState.value.topPeriod)
        assertEquals(listOf("thismonth"), gateway.chartArtistQueries.map { it.inRange })
        assertEquals(listOf("thismonth"), gateway.chartTrackQueries.map { it.inRange })
        assertEquals(listOf("thismonth"), gateway.chartAlbumQueries.map { it.inRange })
        collector.cancel()
    }

    @Test
    fun unknownSavedTopPeriodFallsBackToWeek() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = createViewModel(loadTopPeriod = { "NO_EXISTE" })
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        assertEquals(ChartPeriod.WEEK, viewModel.uiState.value.topPeriod)
        assertEquals(listOf("thisweek"), gateway.chartArtistQueries.map { it.inRange })
        collector.cancel()
    }

    @Test
    fun refreshKeepsPreviousTopDataAndImagesWhileLoading() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.trackIds = listOf(11L)
        gateway.albumIds = listOf(21L)
        val viewModel = createViewModel()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.topArtists.data != null)
        assertTrue(viewModel.uiState.value.topTracks.data != null)
        assertTrue(viewModel.uiState.value.topAlbums.data != null)
        assertTrue(viewModel.uiState.value.topTrackImages[11L] is ImageResolution.Url)
        assertTrue(viewModel.uiState.value.topAlbumImages[21L] is ImageResolution.Url)

        val gate = CompletableDeferred<Unit>()
        gateway.chartArtistsGate = gate
        gateway.chartTracksGate = gate
        gateway.chartAlbumsGate = gate
        viewModel.refresh()
        runCurrent()

        val loading = viewModel.uiState.value
        assertTrue(loading.refreshing)
        assertTrue(loading.topArtists.loading)
        assertTrue(loading.topTracks.loading)
        assertTrue(loading.topAlbums.loading)
        assertTrue(loading.topArtists.data != null)
        assertTrue(loading.topTracks.data != null)
        assertTrue(loading.topAlbums.data != null)
        assertTrue(loading.topArtistImages[7L] is ImageResolution.Url)
        assertTrue(loading.topTrackImages[11L] is ImageResolution.Url)
        assertTrue(loading.topAlbumImages[21L] is ImageResolution.Url)

        gate.complete(Unit)
        advanceUntilIdle()

        val done = viewModel.uiState.value
        assertFalse(done.refreshing)
        assertTrue(done.topTracks.data != null)
        assertTrue(done.topAlbumImages[21L] is ImageResolution.Url)
        collector.cancel()
    }

    @Test
    fun refreshKeepsResolvedArtistImagesWhileLoading() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val imageCalls = mutableListOf<Pair<ImageType, Long?>>()
        val viewModel = createViewModel(imageCalls = imageCalls)
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.topArtistImages[7L] is ImageResolution.Url)
        assertEquals(listOf(ImageType.ARTIST to 7L), imageCalls)

        val gate = CompletableDeferred<Unit>()
        gateway.chartArtistsGate = gate
        viewModel.refresh()
        runCurrent()

        assertTrue(viewModel.uiState.value.refreshing)
        assertTrue(viewModel.uiState.value.topArtistImages[7L] is ImageResolution.Url)

        gate.complete(Unit)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.topArtistImages[7L] is ImageResolution.Url)
        assertEquals(listOf(ImageType.ARTIST to 7L), imageCalls)
        collector.cancel()
    }

    @Test
    fun refreshUpdatesArtistImagesOnlyWhenArtistSetChanges() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val imageCalls = mutableListOf<Pair<ImageType, Long?>>()
        val viewModel = createViewModel(imageCalls = imageCalls)
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()
        assertEquals(listOf(ImageType.ARTIST to 7L), imageCalls)

        gateway.artistIds = listOf(8L)
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(setOf(8L), viewModel.uiState.value.topArtistImages.keys)
        assertTrue(viewModel.uiState.value.topArtistImages[8L] is ImageResolution.Url)
        assertFalse(viewModel.uiState.value.topArtistImages.containsKey(7L))
        assertEquals(listOf(ImageType.ARTIST to 7L, ImageType.ARTIST to 8L), imageCalls)
        collector.cancel()
    }

    @Test
    fun resolvesTopArtistImagesInParallel() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.artistIds = listOf(1L, 2L, 3L, 4L, 5L)
        var started = 0
        val allStarted = CompletableDeferred<Unit>()
        val viewModel = createViewModel(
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
        val viewModel = createViewModel(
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
        val viewModel = createViewModel(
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
    fun topTrackImageFallsBackToAlbumCoverAndRecentScrobblesResolveArtwork() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.trackIds = listOf(11L)
        gateway.trackAlbum = Album(artists = listOf("Michael Jackson"), albumtitle = "XSCAPE")
        gateway.scrobbles = listOf(
            Scrobble(
                time = 10L,
                track = Track(
                    artists = listOf("Michael Jackson"),
                    title = "Chicago",
                    album = Album(artists = listOf("Michael Jackson"), albumtitle = "XSCAPE"),
                ),
            ),
        )
        val viewModel = createViewModel(
            loadArtistImage = { type, _ ->
                if (type == ImageType.TRACK) ImageResolution.Placeholder else ImageResolution.Placeholder
            },
            loadAlbumImage = { artists, title ->
                if (artists == listOf("Michael Jackson") && title == "XSCAPE") {
                    ImageResolution.Url("https://maloja.example/cacheimages/album-21", fromCache = false)
                } else {
                    null
                }
            },
            loadRecentImage = { ImageResolution.Placeholder },
            metadataFallback = object : dev.elogisss.majoscrobbler.metadata.MetadataFallbackRepository {
                override suspend fun resolveAlbumImage(
                    artists: List<String>,
                    albumTitle: String,
                    forceRefresh: Boolean,
                ): ImageResolution.Url? = ImageResolution.Url(
                    "https://coverartarchive.org/release/demo/front",
                    fromCache = false,
                    external = true,
                )
            },
        )
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.topTrackImages[11L] is ImageResolution.Url)
        val recent = state.recentImages.values.single()
        assertTrue(recent is ImageResolution.Url)
        assertTrue((recent as ImageResolution.Url).external)
        collector.cancel()
    }

    @Test
    fun profileChangeClearsOldStateAndReloads() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val profiles = MutableStateFlow("default")
        val imageCalls = mutableListOf<Pair<ImageType, Long?>>()
        val viewModel = createViewModel(
            imageCalls = imageCalls,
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
        gateway.chartTracksGate = gate
        gateway.chartAlbumsGate = gate
        gateway.pulseGate = gate
        gateway.scrobbleGate = gate
        gateway.numScrobblesGate = gate
        profiles.value = "casa"
        runCurrent()

        val cleared = viewModel.uiState.value
        assertTrue(cleared.pulse.loading)
        assertTrue(cleared.pulse.data == null)
        assertTrue(cleared.topArtists.loading)
        assertTrue(cleared.topArtists.data == null)
        assertTrue(cleared.topTracks.loading)
        assertTrue(cleared.topTracks.data == null)
        assertTrue(cleared.topAlbums.loading)
        assertTrue(cleared.topAlbums.data == null)
        assertTrue(cleared.recentScrobbles.loading)
        assertTrue(cleared.recentScrobbles.data == null)
        assertTrue(cleared.topArtistImages.isEmpty())
        assertTrue(cleared.topTrackImages.isEmpty())
        assertTrue(cleared.topAlbumImages.isEmpty())
        assertTrue(cleared.countsLoading)
        assertEquals(2, gateway.pulseQueries.size)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(setOf(8L), viewModel.uiState.value.topArtistImages.keys)
        assertEquals(
            listOf(ImageType.ARTIST to 7L, ImageType.ARTIST to 8L),
            imageCalls,
        )
        assertEquals(2, gateway.chartArtistQueries.size)
        assertEquals(2, gateway.chartTrackQueries.size)
        assertEquals(2, gateway.chartAlbumQueries.size)
        assertEquals(2, gateway.scrobbleRequests.size)
        assertEquals(10, gateway.numScrobbleQueries.size)
        collector.cancel()
    }

    @Test
    fun pendingCountIsNotKnownUntilQueueEmits() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val queue = MutableSharedFlow<List<PendingScrobble>>()
        val viewModel = createViewModel(pendingQueue = queue)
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
        val pulseQueries = mutableListOf<PulseQuery>()
        val chartArtistQueries = mutableListOf<ChartQuery>()
        val chartTrackQueries = mutableListOf<ChartQuery>()
        val chartAlbumQueries = mutableListOf<ChartQuery>()
        val scrobbleRequests = mutableListOf<Pair<Int, Int>>()
        val numScrobbleQueries = mutableListOf<ScrobblesQuery>()
        var scrobbles: List<Scrobble> = emptyList()
        var trackAlbum: Album? = null
        var artistIds: List<Long> = listOf(7L)
        var trackIds: List<Long> = emptyList()
        var albumIds: List<Long> = emptyList()
        val countAmounts: Map<String?, Int> = mapOf(
            "today" to 1,
            "thisweek" to 2,
            "thismonth" to 3,
            "thisyear" to 4,
            "alltime" to 5,
        )
        var chartArtistsGate: CompletableDeferred<Unit>? = null
        var chartTracksGate: CompletableDeferred<Unit>? = null
        var chartAlbumsGate: CompletableDeferred<Unit>? = null
        var pulseGate: CompletableDeferred<Unit>? = null
        var scrobbleGate: CompletableDeferred<Unit>? = null
        var numScrobblesGate: CompletableDeferred<Unit>? = null

        override suspend fun pulse(query: PulseQuery): MalojaResult<PulseResponse> {
            pulseQueries += query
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

        override suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse> =
            pulse(PulseQuery(inRange = inRange, step = step))

        override suspend fun chartArtists(query: ChartQuery): MalojaResult<ChartsArtistsResponse> {
            chartArtistQueries += query
            chartArtistsGate?.await()
            return MalojaResult.Success(
                ChartsArtistsResponse(
                    list = artistIds.mapIndexed { index, id ->
                        ChartArtist(
                            artist = "Artist $id",
                            artistId = id,
                            rank = index + 1,
                            scrobbles = 2,
                        )
                    },
                ),
            )
        }

        override suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse> =
            chartArtists(ChartQuery(inRange = inRange))

        override suspend fun chartTracks(query: ChartQuery): MalojaResult<ChartsTracksResponse> {
            chartTrackQueries += query
            chartTracksGate?.await()
            return MalojaResult.Success(
                ChartsTracksResponse(
                    list = trackIds.mapIndexed { index, id ->
                        ChartTrack(
                            track = Track(
                                artists = listOf("Track Artist $id"),
                                title = "Track $id",
                                album = trackAlbum,
                            ),
                            trackId = id,
                            rank = index + 1,
                            scrobbles = 2,
                        )
                    },
                ),
            )
        }

        override suspend fun chartTracks(inRange: String?): MalojaResult<ChartsTracksResponse> =
            chartTracks(ChartQuery(inRange = inRange))

        override suspend fun chartAlbums(query: ChartQuery): MalojaResult<ChartsAlbumsResponse> {
            chartAlbumQueries += query
            chartAlbumsGate?.await()
            return MalojaResult.Success(
                ChartsAlbumsResponse(
                    list = albumIds.mapIndexed { index, id ->
                        ChartAlbum(
                            album = Album(
                                artists = listOf("Album Artist $id"),
                                albumtitle = "Album $id",
                            ),
                            albumId = id,
                            rank = index + 1,
                            scrobbles = 2,
                        )
                    },
                ),
            )
        }

        override suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse> =
            chartAlbums(ChartQuery(inRange = inRange))

        override suspend fun scrobbles(
            page: Int,
            perpage: Int,
            artist: String?,
            title: String?,
        ): MalojaResult<ScrobblesResponse> {
            scrobbleRequests += page to perpage
            scrobbleGate?.await()
            return MalojaResult.Success(ScrobblesResponse(list = scrobbles))
        }

        override suspend fun numScrobbles(query: ScrobblesQuery): MalojaResult<NumScrobblesResponse> {
            numScrobbleQueries += query
            numScrobblesGate?.await()
            return MalojaResult.Success(
                NumScrobblesResponse(amount = countAmounts[query.inRange] ?: 0),
            )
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
