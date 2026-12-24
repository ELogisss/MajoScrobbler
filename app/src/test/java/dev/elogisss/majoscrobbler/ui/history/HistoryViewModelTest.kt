package dev.elogisss.majoscrobbler.ui.history

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaImages
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.Pagination
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.security.AdminCallResult
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
import dev.elogisss.majoscrobbler.viewer.ImageResolution

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HistoryViewModelTest {
    private lateinit var application: Application
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var gateway: FakeHistoryGateway
    private lateinit var repository: ViewerRepository
    private var now = 1_700_000_000_000L

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(application, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        gateway = FakeHistoryGateway()
        repository = ViewerRepository(
            ViewerCache(database.cachedResponseDao(), clock = { now }),
            { gateway },
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun ViewModelFixture.create(
        admin: Boolean = true,
        delete: suspend (Long) -> AdminCallResult<AdminActionResponse> = {
            AdminCallResult.Success(AdminActionResponse(status = "success"))
        },
        profileChanges: kotlinx.coroutines.flow.Flow<String> = kotlinx.coroutines.flow.emptyFlow(),
    ): HistoryViewModel {
        val viewModel = HistoryViewModel(
            application = application,
            repository = repository,
            adminAvailable = { admin },
            deleteAction = delete,
            invalidateCache = { invalidations += 1 },
            profileChanges = profileChanges,
        )
        return viewModel.also { created = it }
    }

    private class ViewModelFixture {
        var invalidations = 0
        var created: HistoryViewModel? = null
    }

    private fun scrobble(
        time: Long,
        artist: String = "Ado",
        title: String = "Track $time",
    ): Scrobble = Scrobble(
        time = time,
        track = Track(artists = listOf(artist), title = title),
    )

    private fun page(
        items: List<Scrobble>,
        page: Int = 0,
        hasNext: Boolean = false,
    ): MalojaResult<ScrobblesResponse> = MalojaResult.Success(
        ScrobblesResponse(
            list = items,
            pagination = Pagination(
                page = page,
                perpage = 25,
                nextPage = if (hasNext) "/apis/mlj_1/scrobbles?page=${page + 1}&perpage=25" else null,
            ),
        ),
    )

    @Test
    fun searchDebouncesAndFiltersLocallyWithoutSendingEntityFilters() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val ado = scrobble(1L, artist = "Ado", title = "Useeewa")
        val other = scrobble(2L, artist = "Tokyo", title = "Ado Song")
        gateway.handler = { _, _, _, _ -> page(listOf(ado, other)) }
        val fixture = ViewModelFixture()
        val viewModel = fixture.create()

        advanceUntilIdle()
        assertEquals(1, gateway.requests.size)
        assertEquals(null, gateway.requests.last().artist)
        assertEquals(null, gateway.requests.last().title)

        viewModel.onSearchQueryChange("Ado")
        advanceTimeBy(100L)
        assertTrue(viewModel.uiState.value.searching)
        advanceTimeBy(300L)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.searching)
        assertEquals(1, gateway.requests.size)
        assertEquals(
            listOf(ado.stableKey()),
            viewModel.uiState.value.visibleScrobbles.map { it.stableKey() },
        )

        viewModel.onSearchFieldChange(HistorySearchField.TITLE)
        advanceUntilIdle()
        assertEquals(
            listOf("Ado Song"),
            viewModel.uiState.value.visibleScrobbles.map { it.track.title },
        )
        assertTrue(gateway.requests.all { it.artist == null && it.title == null })
    }

    @Test
    fun searchLoadsOlderPagesWhenFirstPageHasNoLocalMatches() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val firstPage = (1L..25L).map { scrobble(it, artist = "Otro") }
        val match = scrobble(26L, artist = "Ado", title = "Useeewa")
        gateway.handler = { pageNumber, _, _, _ ->
            if (pageNumber == 0) {
                page(firstPage, page = 0, hasNext = true)
            } else {
                page(listOf(match), page = 1, hasNext = false)
            }
        }
        val viewModel = ViewModelFixture().create()
        advanceUntilIdle()
        assertEquals(1, gateway.requests.size)

        viewModel.onSearchQueryChange("Ado")
        advanceTimeBy(HistoryViewModel.SEARCH_DEBOUNCE_MS)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(match.stableKey()), state.visibleScrobbles.map { it.stableKey() })
        assertEquals(listOf(0, 1), gateway.requests.map { it.page })
        assertTrue(gateway.requests.all { it.artist == null && it.title == null })
        assertFalse(state.searching)
        assertTrue(state.endReached)
    }

    @Test
    fun refreshKeepsExistingRowsAndUsesRefreshingFlag() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val first = scrobble(1L, title = "First")
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        gateway.handler = { _, _, _, _ ->
            calls += 1
            if (calls == 1) page(listOf(first)) else {
                gate.await()
                page(listOf(first))
            }
        }
        val viewModel = ViewModelFixture().create()
        advanceUntilIdle()
        assertEquals(listOf("First"), viewModel.uiState.value.scrobbles.map { it.track.title })

        viewModel.refresh()
        runCurrent()

        val refreshing = viewModel.uiState.value
        assertTrue(refreshing.refreshing)
        assertFalse(refreshing.searching)
        assertEquals(listOf("First"), refreshing.scrobbles.map { it.track.title })

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.refreshing)
    }

    @Test
    fun searchWhileRefreshingClearsStaleRefreshingFlag() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val first = scrobble(1L, title = "First")
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        gateway.handler = { _, _, _, _ ->
            calls += 1
            if (calls == 1) page(listOf(first)) else {
                gate.await()
                page(listOf(first))
            }
        }
        val viewModel = ViewModelFixture().create()
        advanceUntilIdle()

        viewModel.refresh()
        runCurrent()
        assertTrue(viewModel.uiState.value.refreshing)

        now += 120_000L
        viewModel.onSearchQueryChange("First")
        advanceTimeBy(400L)
        runCurrent()

        val state = viewModel.uiState.value
        assertTrue(state.searching)
        assertFalse(state.refreshing)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.searching)
        assertFalse(viewModel.uiState.value.refreshing)
    }

    @Test
    fun searchUsesSearchingFlagInsteadOfGlobalRefresh() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val first = scrobble(1L, title = "First")
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        gateway.handler = { _, _, _, _ ->
            calls += 1
            if (calls == 1) page(listOf(first)) else {
                gate.await()
                page(listOf(first))
            }
        }
        val viewModel = ViewModelFixture().create()
        advanceUntilIdle()

        now += 120_000L
        viewModel.onSearchQueryChange("First")
        advanceTimeBy(400L)
        runCurrent()

        val searching = viewModel.uiState.value
        assertTrue(searching.searching)
        assertFalse(searching.refreshing)
        assertFalse(searching.initialLoading)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.searching)
    }

    @Test
    fun loadMoreAppendsNextPageWithoutDuplicates() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val firstPage = (1L..25L).map { scrobble(it) }
        val duplicate = firstPage.first()
        val newItem = scrobble(26L)
        gateway.handler = { pageNumber, _, _, _ ->
            if (pageNumber == 0) {
                page(firstPage, page = 0, hasNext = true)
            } else {
                page(listOf(duplicate, newItem), page = 1, hasNext = false)
            }
        }
        val viewModel = ViewModelFixture().create()

        advanceUntilIdle()
        assertEquals(25, viewModel.uiState.value.scrobbles.size)
        assertFalse(viewModel.uiState.value.endReached)

        viewModel.loadMore()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(26, state.scrobbles.size)
        assertEquals(26, state.scrobbles.map { it.stableKey() }.distinct().size)
        assertTrue(state.scrobbles.any { it.time == 26L })
        assertTrue(state.endReached)
        assertFalse(state.loadingMore)
        assertEquals(listOf(0, 1), gateway.requests.map { it.page })
    }

    @Test
    fun refreshDuringLoadMoreResetsLoadingMoreAndKeepsNextPageInSync() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val firstPage = (1L..25L).map { scrobble(it) }
        val gate = CompletableDeferred<Unit>()
        gateway.handler = { pageNumber, _, _, _ ->
            if (pageNumber == 0) {
                page(firstPage, page = 0, hasNext = true)
            } else {
                gate.await()
                page(listOf(scrobble(26L)), page = 1, hasNext = true)
            }
        }
        val viewModel = ViewModelFixture().create()
        advanceUntilIdle()
        assertEquals(listOf(0), gateway.requests.map { it.page })

        viewModel.loadMore()
        runCurrent()
        assertTrue(viewModel.uiState.value.loadingMore)
        assertEquals(listOf(0, 1), gateway.requests.map { it.page })

        viewModel.refresh()
        runCurrent()
        gate.complete(Unit)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.loadingMore)
        assertEquals(1, state.nextPage)
        assertEquals(listOf(0, 1, 0), gateway.requests.map { it.page })

        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(0, 1, 0, 1), gateway.requests.map { it.page })
    }

    @Test
    fun searchDuringLoadMoreResetsLoadingMoreAndKeepsNextPageInSync() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val firstPage = (1L..25L).map { scrobble(it, artist = "Ado") }
        val gate = CompletableDeferred<Unit>()
        gateway.handler = { pageNumber, _, _, _ ->
            if (pageNumber == 1) {
                gate.await()
                page(listOf(scrobble(26L, artist = "Ado")), page = 1, hasNext = true)
            } else {
                page(firstPage, page = 0, hasNext = true)
            }
        }
        val viewModel = ViewModelFixture().create()
        advanceUntilIdle()
        assertEquals(listOf(0), gateway.requests.map { it.page })

        viewModel.loadMore()
        runCurrent()
        assertTrue(viewModel.uiState.value.loadingMore)
        assertEquals(listOf(0, 1), gateway.requests.map { it.page })

        now += 120_000L
        viewModel.onSearchQueryChange("Ado")
        advanceTimeBy(HistoryViewModel.SEARCH_DEBOUNCE_MS)
        runCurrent()
        gate.complete(Unit)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.loadingMore)
        assertEquals(1, state.nextPage)
        assertEquals(listOf(0, 1, 0), gateway.requests.map { it.page })
        assertTrue(gateway.requests.all { it.artist == null && it.title == null })

        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(0, 1, 0, 1), gateway.requests.map { it.page })
        assertTrue(gateway.requests.all { it.artist == null && it.title == null })
    }

    @Test
    fun profileChangeClearsScrobblesAndReloads() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val profiles = MutableStateFlow("default")
        val first = scrobble(1L, title = "Servidor A")
        val second = scrobble(2L, title = "Servidor B")
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        gateway.handler = { _, _, _, _ ->
            calls += 1
            if (calls == 1) {
                page(listOf(first))
            } else {
                gate.await()
                page(listOf(second))
            }
        }
        val viewModel = ViewModelFixture().create(profileChanges = profiles)
        advanceUntilIdle()
        assertEquals(listOf("Servidor A"), viewModel.uiState.value.scrobbles.map { it.track.title })

        profiles.value = "casa"
        runCurrent()

        val cleared = viewModel.uiState.value
        assertTrue(cleared.initialLoading)
        assertTrue(cleared.scrobbles.isEmpty())

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("Servidor B"), viewModel.uiState.value.scrobbles.map { it.track.title })
        assertEquals(2, gateway.requests.size)
    }

    @Test
    fun deleteRemovesScrobbleFromFilteredSearchResultsAndInvalidatesCache() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val ado = scrobble(1L, artist = "Ado", title = "Useeewa")
        val other = scrobble(2L, artist = "Tokyo", title = "Other")
        gateway.handler = { _, _, _, _ -> page(listOf(ado, other)) }
        val fixture = ViewModelFixture()
        val deleted = mutableListOf<Long>()
        val viewModel = fixture.create(
            admin = true,
            delete = { timestamp ->
                deleted += timestamp
                AdminCallResult.Success(AdminActionResponse(status = "success"))
            },
        )

        advanceUntilIdle()

        viewModel.onSearchQueryChange("Ado")
        advanceTimeBy(400L)
        advanceUntilIdle()
        assertEquals(listOf("Useeewa"), viewModel.uiState.value.visibleScrobbles.map { it.track.title })

        viewModel.deleteScrobble(viewModel.uiState.value.visibleScrobbles.single())
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(1L), deleted)
        assertTrue(state.visibleScrobbles.isEmpty())
        assertFalse(state.scrobbles.any { it.time == 1L })
        assertEquals(DeleteScrobbleMessage.Deleted("Useeewa"), state.deleteMessage)
        assertEquals(1, fixture.invalidations)
    }

    private data class SearchRequest(
        val page: Int,
        val perpage: Int,
        val artist: String?,
        val title: String?,
    )

    private class FakeHistoryGateway : ViewerGateway {
        val requests = mutableListOf<SearchRequest>()
        var handler: suspend (Int, Int, String?, String?) -> MalojaResult<ScrobblesResponse> =
            { page, _, _, _ -> MalojaResult.Success(ScrobblesResponse(pagination = Pagination(page = page))) }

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
        ): MalojaResult<ScrobblesResponse> {
            requests += SearchRequest(page, perpage, artist, title)
            return handler(page, perpage, artist, title)
        }

        override suspend fun artistInfo(artist: String): MalojaResult<ArtistInfo> =
            MalojaResult.Success(ArtistInfo())

        override suspend fun trackInfo(
            trackArtists: List<String>,
            title: String,
        ): MalojaResult<dev.elogisss.majoscrobbler.maloja.TrackInfo> =
            MalojaResult.Success(dev.elogisss.majoscrobbler.maloja.TrackInfo())

        override suspend fun albumInfo(
            albumArtists: List<String>,
            albumTitle: String,
        ): MalojaResult<AlbumInfo> = MalojaResult.Success(AlbumInfo())

        override suspend fun resolveImage(type: ImageType, id: Long): ImageResolution =
            ImageResolution.Placeholder
    }
}
