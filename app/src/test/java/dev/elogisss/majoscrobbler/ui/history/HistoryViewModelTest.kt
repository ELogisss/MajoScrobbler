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
import dev.elogisss.majoscrobbler.maloja.ImageReference
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.NumScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.Pagination
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.SearchArtist
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.SearchTrack
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.security.AdminCallResult
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.HistoryFilterRequest
import dev.elogisss.majoscrobbler.viewer.HistoryPeriod
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ScrobblesQuery
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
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
class HistoryViewModelTest {
    private lateinit var application: Application
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var gateway: FakeHistoryGateway
    private lateinit var repository: ViewerRepository
    private var now = 1_700_000_000_000L
    private val fixedToday = LocalDate.of(2026, 12, 25)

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
        profileChanges: Flow<String> = emptyFlow(),
        loadCount: (suspend (ScrobblesQuery) -> ViewerResult<NumScrobblesResponse>)? = null,
        filterRequests: Flow<HistoryFilterRequest?> = emptyFlow(),
        consumeFilterRequest: () -> Unit = {},
        today: LocalDate = fixedToday,
        loadCover: (suspend (Track) -> ImageResolution)? = null,
        resolveImage: (suspend (ImageType, Long) -> ImageResolution)? = null,
        loadAlbumCover: (suspend (List<String>, String) -> ImageResolution?)? = null,
        reparse: suspend (Long) -> AdminCallResult<AdminActionResponse> = {
            AdminCallResult.Success(AdminActionResponse(status = "success"))
        },
    ): HistoryViewModel {
        val viewModel = HistoryViewModel(
            application = application,
            repository = repository,
            adminAvailable = { admin },
            deleteAction = delete,
            reparseAction = reparse,
            invalidateCache = { invalidations += 1 },
            profileChanges = profileChanges,
            loadCount = loadCount ?: { query -> repository.numScrobbles(query) },
            filterRequests = filterRequests,
            consumeFilterRequest = consumeFilterRequest,
            today = { today },
            loadCover = loadCover ?: { ImageResolution.Placeholder },
            resolveImage = resolveImage ?: { _, _ -> ImageResolution.Placeholder },
            loadAlbumCover = loadAlbumCover ?: { _, _ -> null },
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
    fun selectRangeJumpsDirectlyToChosenYearAndReloads() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.handler = { _ -> page(listOf(scrobble(1L))) }
        val viewModel = ViewModelFixture().create()
        advanceUntilIdle()

        val target = HistoryRange(HistoryPeriod.YEAR, LocalDate.of(2021, 1, 1))
        viewModel.selectRange(target)
        advanceUntilIdle()

        assertEquals(target, viewModel.uiState.value.range)
        assertEquals("2021", gateway.requests.last().inRange)
    }

    @Test
    fun resolvesScrobbleCoversForHistoryRows() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val first = scrobble(1L, title = "First")
        gateway.handler = { _ -> page(listOf(first)) }
        val cover = ImageResolution.Url(
            "https://maloja.example/cacheimages/album-2",
            fromCache = false,
        )
        val viewModel = ViewModelFixture().create(loadCover = { cover })
        advanceUntilIdle()

        assertEquals(cover, viewModel.uiState.value.images[first.track])
    }

    @Test
    fun searchDebouncesServerSuggestionsWithoutFilteringLoadedRows() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val ado = scrobble(1L, artist = "Ado", title = "Useeewa")
        val other = scrobble(2L, artist = "Tokyo", title = "Ado Song")
        gateway.handler = { _ -> page(listOf(ado, other)) }
        gateway.searchResponse = SearchResponse(
            artists = listOf(SearchArtist(artist = "Ado")),
            tracks = listOf(
                SearchTrack(track = Track(artists = listOf("Ado"), title = "Useeewa")),
            ),
        )
        val viewModel = ViewModelFixture().create()

        advanceUntilIdle()
        assertEquals(1, gateway.requests.size)
        assertNull(gateway.requests.last().filter)

        viewModel.onSearchQueryChange("Ado")
        advanceTimeBy(100L)
        assertTrue(viewModel.uiState.value.searching)
        advanceTimeBy(300L)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.searching)
        assertEquals(listOf("Ado" to HistoryViewModel.SEARCH_SUGGESTIONS_MAX), gateway.searchCalls)
        assertEquals(1, gateway.requests.size)
        assertEquals(listOf(ado.stableKey(), other.stableKey()), state.scrobbles.map { it.stableKey() })
        assertEquals(1, state.searchSection?.data?.artists?.size)
    }

    @Test
    fun searchSuggestionsResolveEntityImages() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.searchResponse = SearchResponse(
            artists = listOf(
                SearchArtist(artist = "Laufey", image = "/image?artist_id=42"),
            ),
            tracks = listOf(
                SearchTrack(
                    track = Track(artists = listOf("beabadoobee", "Laufey"), title = "A Night To Remember"),
                    image = "/image?track_id=99",
                ),
            ),
        )
        val resolved = mutableListOf<ImageReference>()
        val viewModel = ViewModelFixture().create(
            resolveImage = { type, id ->
                resolved += ImageReference(type, id)
                ImageResolution.Url(
                    url = "https://maloja.example/cacheimages/${type.name.lowercase()}-$id",
                    fromCache = false,
                )
            },
        )
        advanceUntilIdle()

        viewModel.onSearchQueryChange("laufey")
        advanceTimeBy(HistoryViewModel.SEARCH_DEBOUNCE_MS)
        advanceUntilIdle()

        assertEquals(
            setOf(
                ImageReference(ImageType.ARTIST, 42L),
                ImageReference(ImageType.TRACK, 99L),
            ),
            resolved.toSet(),
        )
        val images = viewModel.uiState.value.suggestionImages
        assertEquals(
            ImageResolution.Url(
                "https://maloja.example/cacheimages/artist-42",
                fromCache = false,
            ),
            images[ImageReference(ImageType.ARTIST, 42L)],
        )
        assertEquals(
            ImageResolution.Url(
                "https://maloja.example/cacheimages/track-99",
                fromCache = false,
            ),
            images[ImageReference(ImageType.TRACK, 99L)],
        )
    }

    @Test
    fun choosingSuggestionAppliesSameEntityFilterAndClearsQuery() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val match = scrobble(10L, artist = "Ado", title = "Useeewa")
        gateway.handler = { query ->
            if (query.filter == EntityFilter.Artist("Ado")) {
                page(listOf(match))
            } else {
                page(listOf(scrobble(1L, artist = "Otro", title = "Otro")))
            }
        }
        val viewModel = ViewModelFixture().create()
        advanceUntilIdle()

        viewModel.onSearchQueryChange("Ado")
        advanceTimeBy(HistoryViewModel.SEARCH_DEBOUNCE_MS)
        advanceUntilIdle()
        viewModel.applyFilter(EntityFilter.Artist("Ado"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("", state.searchQuery)
        assertNull(state.searchSection)
        assertEquals(EntityFilter.Artist("Ado"), state.filter)
        assertEquals(listOf("Useeewa"), state.scrobbles.map { it.track.title })
        assertEquals(EntityFilter.Artist("Ado"), gateway.requests.last().filter)
    }

    @Test
    fun changingFilterClearsRowsUntilNewPageArrives() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.handler = { _ -> page(listOf(scrobble(1L, title = "First"))) }
        val viewModel = ViewModelFixture().create()
        advanceUntilIdle()
        assertEquals(listOf("First"), viewModel.uiState.value.scrobbles.map { it.track.title })

        val gate = CompletableDeferred<Unit>()
        gateway.handler = { _ ->
            gate.await()
            page(listOf(scrobble(2L, title = "Second")))
        }
        viewModel.selectPeriod(HistoryPeriod.DAY)
        runCurrent()
        assertTrue(viewModel.uiState.value.scrobbles.isEmpty())
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("Second"), viewModel.uiState.value.scrobbles.map { it.track.title })
    }

    @Test
    fun refreshKeepsExistingRowsAndUsesRefreshingFlag() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val first = scrobble(1L, title = "First")
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        gateway.handler = { _ ->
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
    fun typingSuggestionsDoesNotClearRefreshOrReloadScrobbleList() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val first = scrobble(1L, title = "First")
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        gateway.handler = { _ ->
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
        val requestsBefore = gateway.requests.size

        viewModel.onSearchQueryChange("First")
        advanceTimeBy(100L)
        runCurrent()
        assertTrue(viewModel.uiState.value.searching)
        advanceTimeBy(300L)
        runCurrent()

        val state = viewModel.uiState.value
        assertFalse(state.searching)
        assertTrue(state.refreshing)
        assertEquals(requestsBefore, gateway.requests.size)
        assertEquals(listOf("First"), state.scrobbles.map { it.track.title })

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.searching)
        assertFalse(viewModel.uiState.value.refreshing)
    }

    @Test
    fun loadMoreAppendsNextPageWithoutDuplicates() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val firstPage = (1L..25L).map { scrobble(it) }
        val duplicate = firstPage.first()
        val newItem = scrobble(26L)
        gateway.handler = { query ->
            if (query.page == 0) {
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
        gateway.handler = { query ->
            if (query.page == 0) {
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
    fun suggestionsDuringLoadMoreDoNotInterruptPagination() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val firstPage = (1L..25L).map { scrobble(it, artist = "Ado") }
        val gate = CompletableDeferred<Unit>()
        gateway.handler = { query ->
            if (query.page == 1) {
                gate.await()
                page(listOf(scrobble(26L, artist = "Ado")), page = 1, hasNext = true)
            } else {
                page(firstPage, page = 0, hasNext = true)
            }
        }
        val viewModel = ViewModelFixture().create()
        advanceUntilIdle()

        viewModel.loadMore()
        runCurrent()
        assertTrue(viewModel.uiState.value.loadingMore)

        viewModel.onSearchQueryChange("Ado")
        advanceTimeBy(HistoryViewModel.SEARCH_DEBOUNCE_MS)
        runCurrent()
        gate.complete(Unit)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.loadingMore)
        assertEquals(26, state.scrobbles.size)
        assertEquals(listOf(0, 1), gateway.requests.map { it.page })
    }

    @Test
    fun profileChangeClearsScrobblesAndReloads() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val profiles = MutableStateFlow("default")
        val first = scrobble(1L, title = "Servidor A")
        val second = scrobble(2L, title = "Servidor B")
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        gateway.handler = { _ ->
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
        gateway.handler = { _ -> page(listOf(ado, other)) }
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
        assertEquals(2, viewModel.uiState.value.scrobbles.size)

        viewModel.deleteScrobble(viewModel.uiState.value.scrobbles.first())
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(1L), deleted)
        assertEquals(listOf("Other"), state.visibleScrobbles.map { it.track.title })
        assertFalse(state.scrobbles.any { it.time == 1L })
        assertEquals(DeleteScrobbleMessage.Deleted("Useeewa"), state.deleteMessage)
        assertEquals(1, fixture.invalidations)
    }

    @Test
    fun reparseInvokesAdminAndReloadsChangedScrobble() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val first = scrobble(1L, title = "First")
        gateway.handler = { _ -> page(listOf(first)) }
        val reparsed = mutableListOf<Long>()
        val fixture = ViewModelFixture()
        val viewModel = fixture.create(
            admin = true,
            reparse = { timestamp ->
                reparsed += timestamp
                AdminCallResult.Success(AdminActionResponse(status = "success"))
            },
        )
        advanceUntilIdle()

        viewModel.reparseScrobble(first)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(1L), reparsed)
        assertEquals(ReparseScrobbleMessage.Reparsed("First"), state.reparseMessage)
        assertEquals(1, fixture.invalidations)
        assertEquals(2, gateway.requests.size)
    }

    @Test
    fun selectingPeriodLoadsRangeAndCountAndResetsPagination() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.handler = { query ->
            if (query.page == 0) {
                page(listOf(scrobble(1L)), page = 0, hasNext = true)
            } else {
                page(listOf(scrobble(2L)), page = 1, hasNext = false)
            }
        }
        gateway.countHandler = { MalojaResult.Success(NumScrobblesResponse(amount = 42)) }
        val viewModel = ViewModelFixture().create(today = fixedToday)
        advanceUntilIdle()
        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(1, gateway.requests.last().page)

        for (period in HistoryPeriod.entries) {
            now += 120_000L
            viewModel.selectPeriod(period)
            advanceUntilIdle()
            val expected = HistoryRange.chips(fixedToday).getValue(period)
            val state = viewModel.uiState.value
            assertEquals(expected, state.range)
            assertEquals(expected.apiIn(), gateway.requests.last().inRange)
            assertEquals(0, gateway.requests.last().page)
            assertEquals(25, gateway.requests.last().perpage)
            assertEquals(1, state.nextPage)
            assertEquals(42, state.totalCount)
            assertEquals(expected.apiIn(), gateway.countRequests.last().inRange)
            assertFalse(state.filterLoading)
        }
    }

    @Test
    fun previousAndNextUpdateRangeAndLoadEmptyFuture() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val futureDay = HistoryRange(HistoryPeriod.DAY, fixedToday.plusDays(1))
        gateway.handler = { query ->
            if (query.inRange == futureDay.apiIn()) {
                page(emptyList(), page = query.page, hasNext = false)
            } else {
                page(listOf(scrobble(1L)), page = query.page, hasNext = false)
            }
        }
        gateway.countHandler = { query ->
            val amount = if (query.inRange == futureDay.apiIn()) 0 else 5
            MalojaResult.Success(NumScrobblesResponse(amount = amount))
        }
        val viewModel = ViewModelFixture().create(today = fixedToday)
        advanceUntilIdle()
        assertEquals(HistoryRange.allTime(), viewModel.uiState.value.range)
        val requestsBeforeAllNext = gateway.requests.size

        viewModel.nextPeriod()
        advanceUntilIdle()
        assertEquals(HistoryRange.allTime(), viewModel.uiState.value.range)
        assertEquals(requestsBeforeAllNext, gateway.requests.size)

        now += 120_000L
        viewModel.selectPeriod(HistoryPeriod.DAY)
        advanceUntilIdle()
        assertEquals(HistoryRange.today(fixedToday), viewModel.uiState.value.range)

        now += 120_000L
        viewModel.nextPeriod()
        advanceUntilIdle()
        val futureState = viewModel.uiState.value
        assertEquals(futureDay, futureState.range)
        assertEquals(futureDay.apiIn(), gateway.requests.last().inRange)
        assertTrue(futureState.scrobbles.isEmpty())
        assertEquals(0, futureState.totalCount)
        assertNull(futureState.error)

        now += 120_000L
        viewModel.previousPeriod()
        advanceUntilIdle()
        val backState = viewModel.uiState.value
        assertEquals(HistoryRange.today(fixedToday), backState.range)
        assertEquals(HistoryRange.today(fixedToday).apiIn(), gateway.requests.last().inRange)
        assertEquals(listOf(1L), backState.scrobbles.map { it.time })
        assertEquals(5, backState.totalCount)
    }

    @Test
    fun filterRequestAppliesArtistAssociatedAndConsumes() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val requests = MutableStateFlow<HistoryFilterRequest?>(null)
        var consumed = 0
        val viewModel = ViewModelFixture().create(
            filterRequests = requests,
            consumeFilterRequest = {
                consumed += 1
                requests.value = null
            },
            today = fixedToday,
        )
        advanceUntilIdle()

        val todayRange = HistoryRange.today(fixedToday)
        requests.value = HistoryFilterRequest(
            range = todayRange,
            filter = EntityFilter.Artist("X"),
            associated = true,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(todayRange, state.range)
        assertEquals(EntityFilter.Artist("X"), state.filter)
        assertTrue(state.associated)
        assertEquals(1, consumed)
        val listQuery = gateway.requests.last()
        assertEquals(todayRange.apiIn(), listQuery.inRange)
        assertEquals(EntityFilter.Artist("X"), listQuery.filter)
        assertEquals(true, listQuery.associated)
        val countQuery = gateway.countRequests.last()
        assertEquals(todayRange.apiIn(), countQuery.inRange)
        assertEquals(EntityFilter.Artist("X"), countQuery.filter)
        assertEquals(true, countQuery.associated)
        assertEquals(1, consumed)
    }

    @Test
    fun filterRequestClearsTypedSearchQuery() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val requests = MutableStateFlow<HistoryFilterRequest?>(null)
        gateway.handler = { query ->
            if (query.filter == EntityFilter.Artist("X")) {
                page(listOf(scrobble(10L, artist = "X", title = "Match")))
            } else {
                page(listOf(scrobble(1L, artist = "Otro", title = "Otro")))
            }
        }
        val viewModel = ViewModelFixture().create(
            filterRequests = requests,
            consumeFilterRequest = { requests.value = null },
            today = fixedToday,
        )
        advanceUntilIdle()

        viewModel.onSearchQueryChange("texto viejo")
        advanceUntilIdle()
        requests.value = HistoryFilterRequest(
            range = HistoryRange.allTime(),
            filter = EntityFilter.Artist("X"),
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("", state.searchQuery)
        assertEquals(listOf("Match"), state.visibleScrobbles.map { it.track.title })
    }

    @Test
    fun allTimeFilterRequestResetsStaleHistoryRange() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val requests = MutableStateFlow<HistoryFilterRequest?>(null)
        val viewModel = ViewModelFixture().create(
            filterRequests = requests,
            consumeFilterRequest = { requests.value = null },
            today = fixedToday,
        )
        advanceUntilIdle()
        viewModel.selectPeriod(HistoryPeriod.DAY)
        advanceUntilIdle()
        assertEquals(HistoryPeriod.DAY, viewModel.uiState.value.range.period)

        requests.value = HistoryFilterRequest(
            range = HistoryRange.allTime(),
            filter = EntityFilter.Artist("X"),
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(HistoryRange.allTime(), state.range)
        assertEquals(EntityFilter.Artist("X"), state.filter)
        assertNull(gateway.requests.last().inRange)
        assertNull(gateway.countRequests.last().inRange)
    }

    @Test
    fun artistFilterSupportsAssociatedToggleAndClearsFilter() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val requests = MutableStateFlow<HistoryFilterRequest?>(null)
        val viewModel = ViewModelFixture().create(
            filterRequests = requests,
            consumeFilterRequest = { requests.value = null },
            today = fixedToday,
        )
        advanceUntilIdle()

        requests.value = HistoryFilterRequest(
            filter = EntityFilter.Artist("X"),
            associated = true,
        )
        advanceUntilIdle()
        assertEquals(true, gateway.requests.last().associated)
        assertEquals(true, gateway.countRequests.last().associated)

        now += 120_000L
        viewModel.setAssociated(false)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.associated)
        assertEquals(EntityFilter.Artist("X"), gateway.requests.last().filter)
        assertEquals(false, gateway.requests.last().associated)
        assertEquals(false, gateway.countRequests.last().associated)

        now += 120_000L
        viewModel.setAssociated(true)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.associated)
        assertEquals(true, gateway.requests.last().associated)
        assertEquals(true, gateway.countRequests.last().associated)

        now += 120_000L
        viewModel.clearFilter()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertNull(state.filter)
        assertFalse(state.associated)
        assertNull(gateway.requests.last().filter)
        assertNull(gateway.requests.last().associated)
        assertNull(gateway.countRequests.last().filter)
        assertNull(gateway.countRequests.last().associated)
    }

    @Test
    fun countErrorLeavesTotalCountNullAndDoesNotBlockList() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val first = scrobble(1L, title = "First")
        gateway.handler = { _ -> page(listOf(first)) }
        val viewModel = ViewModelFixture().create(
            loadCount = { ViewerResult.Failure(ViewerError.Network) },
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("First"), state.scrobbles.map { it.track.title })
        assertNull(state.totalCount)
        assertFalse(state.filterLoading)
    }

    private class FakeHistoryGateway : ViewerGateway {
        val requests = mutableListOf<ScrobblesQuery>()
        val countRequests = mutableListOf<ScrobblesQuery>()
        val searchCalls = mutableListOf<Pair<String, Int>>()
        var searchResponse: SearchResponse = SearchResponse()
        var handler: suspend (ScrobblesQuery) -> MalojaResult<ScrobblesResponse> =
            { query ->
                MalojaResult.Success(
                    ScrobblesResponse(pagination = Pagination(page = query.page)),
                )
            }
        var countHandler: suspend (ScrobblesQuery) -> MalojaResult<NumScrobblesResponse> =
            { MalojaResult.Success(NumScrobblesResponse(amount = 0)) }

        override suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse> =
            MalojaResult.Success(PulseResponse())

        override suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse> =
            MalojaResult.Success(ChartsArtistsResponse())

        override suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse> =
            MalojaResult.Success(ChartsAlbumsResponse())

        override suspend fun chartTracks(inRange: String?): MalojaResult<ChartsTracksResponse> =
            MalojaResult.Success(ChartsTracksResponse())

        override suspend fun search(query: String, max: Int): MalojaResult<SearchResponse> {
            searchCalls += query to max
            return MalojaResult.Success(searchResponse)
        }

        override suspend fun scrobbles(
            page: Int,
            perpage: Int,
            artist: String?,
            title: String?,
        ): MalojaResult<ScrobblesResponse> =
            MalojaResult.Success(ScrobblesResponse(pagination = Pagination(page = page)))

        override suspend fun scrobbles(query: ScrobblesQuery): MalojaResult<ScrobblesResponse> {
            requests += query
            return handler(query)
        }

        override suspend fun numScrobbles(
            query: ScrobblesQuery,
        ): MalojaResult<NumScrobblesResponse> {
            countRequests += query
            return countHandler(query)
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
