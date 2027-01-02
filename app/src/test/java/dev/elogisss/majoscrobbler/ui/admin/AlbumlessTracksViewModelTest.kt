package dev.elogisss.majoscrobbler.ui.admin

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartTrack
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.security.AdminCallResult
import dev.elogisss.majoscrobbler.viewer.ChartQuery
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ScrobblesQuery
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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
class AlbumlessTracksViewModelTest {
    private lateinit var application: Application
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var gateway: FakeAlbumlessGateway
    private lateinit var repository: ViewerRepository

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(application, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        gateway = FakeAlbumlessGateway()
        repository = ViewerRepository(ViewerCache(database.cachedResponseDao()), { gateway })
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun track(title: String, album: String? = null, id: Long? = null): ChartTrack = ChartTrack(
        scrobbles = 3,
        trackId = id,
        track = Track(
            artists = listOf("Artist"),
            title = title,
            album = album?.let { Album(albumtitle = it) },
        ),
    )

    @Test
    fun filtersAlbumlessTracksKeepingOrderAndCount() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val tracks = listOf(
            track("Sin álbum 1"),
            track("Con álbum", album = "Disco"),
            track("Sin álbum 2"),
        )
        gateway.response = MalojaResult.Success(ChartsTracksResponse(list = tracks))

        val viewModel = AlbumlessTracksViewModel(application, repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(ChartQuery(inRange = "alltime"), gateway.lastQuery)
        assertEquals(listOf("Sin álbum 1", "Sin álbum 2"), state.section.data?.map { it.track.title })
        assertEquals(2, state.count)
        assertFalse(state.section.loading)
        assertNull(state.section.error)
    }

    @Test
    fun filterAlbumlessTracksPureFunctionPreservesOrder() {
        val filtered = filterAlbumlessTracks(
            listOf(
                track("A"),
                track("B", album = "X"),
                track("C"),
            ),
        )
        assertEquals(listOf("A", "C"), filtered.map { it.track.title })
    }

    @Test
    fun emptyResponseHasZeroCount() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.response = MalojaResult.Success(
            ChartsTracksResponse(list = listOf(track("Con álbum", album = "Disco"))),
        )
        val viewModel = AlbumlessTracksViewModel(application, repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.section.data!!.isEmpty())
        assertEquals(0, state.count)
        assertNull(state.section.error)
    }

    @Test
    fun errorExposesViewerErrorAndRetryReloads() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.response = MalojaResult.NetworkError(IOException("offline"))
        val viewModel = AlbumlessTracksViewModel(application, repository)
        advanceUntilIdle()

        assertEquals(ViewerError.Network, viewModel.uiState.value.section.error)
        assertNull(viewModel.uiState.value.section.data)
        assertEquals(0, viewModel.uiState.value.count)
        assertEquals(1, gateway.calls)

        gateway.response = MalojaResult.Success(
            ChartsTracksResponse(list = listOf(track("Sin álbum"))),
        )
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(2, gateway.calls)
        assertEquals(1, viewModel.uiState.value.count)
        assertNull(viewModel.uiState.value.section.error)
    }

    @Test
    fun refreshRequestsAlltimeWithForceRefresh() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.response = MalojaResult.Success(
            ChartsTracksResponse(list = listOf(track("Sin álbum"))),
        )
        val viewModel = AlbumlessTracksViewModel(application, repository)
        advanceUntilIdle()
        assertEquals(1, gateway.calls)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(2, gateway.calls)
        assertEquals(ChartQuery(inRange = "alltime"), gateway.lastQuery)
        assertEquals(1, viewModel.uiState.value.count)
    }

    @Test
    fun longPressSelectionDeletesTracksSequentiallyAndClearsSelection() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val first = track("Primera", id = 1L)
        val second = track("Segunda", id = 2L)
        gateway.response = MalojaResult.Success(
            ChartsTracksResponse(list = listOf(first, second)),
        )
        gateway.scrobblesHandler = { query ->
            val title = (query.filter as? EntityFilter.Track)?.title
            val items = when (title) {
                "Primera" -> listOf(Scrobble(time = 10L, track = first.track))
                "Segunda" -> listOf(
                    Scrobble(time = 20L, track = second.track),
                    Scrobble(time = 21L, track = second.track),
                )
                else -> emptyList()
            }
            MalojaResult.Success(ScrobblesResponse(list = items))
        }
        var active = 0
        var maxActive = 0
        val deleted = mutableListOf<Long>()
        val viewModel = AlbumlessTracksViewModel(
            application = application,
            repository = repository,
            adminAvailable = { true },
            deleteAction = { timestamp ->
                active += 1
                maxActive = maxOf(maxActive, active)
                deleted += timestamp
                active -= 1
                AdminCallResult.Success(AdminActionResponse(status = "success"))
            },
            invalidateCache = { invalidated += 1 },
        )
        advanceUntilIdle()

        viewModel.toggleSelection(first)
        viewModel.toggleSelection(second)
        assertEquals(2, viewModel.uiState.value.selectedTracks.size)

        viewModel.deleteSelected()
        advanceUntilIdle()

        assertEquals(listOf(10L, 20L, 21L), deleted)
        assertEquals(1, maxActive)
        val state = viewModel.uiState.value
        assertTrue(state.selectedKeys.isEmpty())
        assertEquals(AlbumlessActionMessage.Deleted(deleted = 2, failed = 0), state.message)
        assertEquals(1, invalidated)
        assertEquals(2, gateway.calls)
    }

    @Test
    fun failedDeletionKeepsOnlyFailedTrackSelected() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val first = track("Primera", id = 1L)
        val second = track("Segunda", id = 2L)
        gateway.response = MalojaResult.Success(
            ChartsTracksResponse(list = listOf(first, second)),
        )
        gateway.scrobblesHandler = { query ->
            val title = (query.filter as? EntityFilter.Track)?.title
            MalojaResult.Success(
                ScrobblesResponse(
                    list = when (title) {
                        "Primera" -> listOf(Scrobble(time = 10L, track = first.track))
                        "Segunda" -> listOf(Scrobble(time = 20L, track = second.track))
                        else -> emptyList()
                    },
                ),
            )
        }
        val viewModel = AlbumlessTracksViewModel(
            application = application,
            repository = repository,
            adminAvailable = { true },
            deleteAction = { timestamp ->
                if (timestamp == 20L) {
                    AdminCallResult.ApiFailure(
                        dev.elogisss.majoscrobbler.maloja.MalojaApiError(
                            statusCode = 500,
                            type = "unknown_error",
                        ),
                    )
                } else {
                    AdminCallResult.Success(AdminActionResponse(status = "success"))
                }
            },
        )
        advanceUntilIdle()

        viewModel.toggleSelection(first)
        viewModel.toggleSelection(second)
        viewModel.deleteSelected()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(setOf(albumlessTrackKey(second)), state.selectedKeys)
        assertEquals(AlbumlessActionMessage.Deleted(deleted = 1, failed = 1), state.message)
        assertFalse(state.deleting)
    }

    @Test
    fun mergeSelectedUsesChosenTargetAndOtherSelectedAsSources() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val first = track("Primera", id = 1L)
        val second = track("Segunda", id = 2L)
        gateway.response = MalojaResult.Success(
            ChartsTracksResponse(list = listOf(first, second)),
        )
        var mergedTarget = 0L
        var mergedSources = emptyList<Long>()
        val viewModel = AlbumlessTracksViewModel(
            application = application,
            repository = repository,
            adminAvailable = { true },
            mergeAction = { targetId, sourceIds ->
                mergedTarget = targetId
                mergedSources = sourceIds
                AdminCallResult.Success(AdminActionResponse(status = "success"))
            },
        )
        advanceUntilIdle()

        viewModel.toggleSelection(first)
        viewModel.toggleSelection(second)
        viewModel.mergeSelected(second.track.artists, second.track.title)
        advanceUntilIdle()

        assertEquals(2L, mergedTarget)
        assertEquals(listOf(1L), mergedSources)
        val state = viewModel.uiState.value
        assertTrue(state.selectedKeys.isEmpty())
        assertEquals(AlbumlessActionMessage.Merged(1), state.message)
        assertFalse(state.merging)
    }

    private var invalidated = 0

    private class FakeAlbumlessGateway : ViewerGateway {
        var response: MalojaResult<ChartsTracksResponse> =
            MalojaResult.Success(ChartsTracksResponse())
        var calls = 0
        var lastQuery: ChartQuery? = null
        var scrobblesHandler: suspend (ScrobblesQuery) -> MalojaResult<ScrobblesResponse> = {
            MalojaResult.Success(ScrobblesResponse())
        }

        override suspend fun scrobbles(query: ScrobblesQuery): MalojaResult<ScrobblesResponse> =
            scrobblesHandler(query)

        override suspend fun chartTracks(query: ChartQuery): MalojaResult<ChartsTracksResponse> {
            calls += 1
            lastQuery = query
            return response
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

        override suspend fun search(query: String, max: Int): MalojaResult<SearchResponse> =
            MalojaResult.Success(SearchResponse())
    }
}
