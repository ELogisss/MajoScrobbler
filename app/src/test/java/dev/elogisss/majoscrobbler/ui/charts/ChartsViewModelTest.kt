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
import dev.elogisss.majoscrobbler.viewer.ChartRow
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    fun changingPeriodKeepsPreviousRowsWhileLoadingNewRequest() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ChartsViewModel(application, repository)
        advanceUntilIdle()

        assertEquals(listOf("thisweek"), gateway.artistRanges)
        assertEquals("Artist thisweek", viewModel.uiState.value.allRows.single().title)
        assertFalse(viewModel.uiState.value.section.loading)

        viewModel.selectPeriod(ChartPeriod.YEAR)

        assertTrue(viewModel.uiState.value.section.loading)
        assertEquals("Artist thisweek", viewModel.uiState.value.allRows.single().title)

        advanceUntilIdle()

        assertEquals(listOf("thisweek", "thisyear"), gateway.artistRanges)
        assertFalse(viewModel.uiState.value.section.loading)
        assertEquals("Artist thisyear", viewModel.uiState.value.allRows.single().title)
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
        val viewModel = ChartsViewModel(
            application = application,
            repository = repository,
            loadDefaults = { "WEEK" to "ARTISTS" },
            loadImage = { _, id ->
                ImageResolution.Url("https://maloja.example/cacheimages/$id", fromCache = false)
            },
            profileChanges = profiles,
        )
        advanceUntilIdle()
        viewModel.requestImage(chartRow(rank = 1, entityId = 7L))
        advanceUntilIdle()
        assertEquals("Artist thisweek", viewModel.uiState.value.allRows.single().title)
        assertTrue(viewModel.uiState.value.images.containsKey(7L))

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

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals("Artist B thisweek", viewModel.uiState.value.allRows.single().title)
        assertEquals(listOf("thisweek", "thisweek"), gateway.artistRanges)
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
        val artistRanges = mutableListOf<String?>()
        val albumRanges = mutableListOf<String?>()
        var tag: String = ""
        var artistCount: Int = 1
        var artistsGate: CompletableDeferred<Unit>? = null

        override suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse> =
            MalojaResult.Success(PulseResponse())

        override suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse> {
            artistRanges += inRange
            artistsGate?.await()
            return MalojaResult.Success(
                ChartsArtistsResponse(
                    list = (1..artistCount).map { index ->
                        ChartArtist(
                            artist = "Artist $tag$inRange${if (artistCount > 1) " $index" else ""}",
                            rank = index,
                            scrobbles = 3,
                        )
                    },
                ),
            )
        }

        override suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse> {
            albumRanges += inRange
            return MalojaResult.Success(ChartsAlbumsResponse())
        }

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
