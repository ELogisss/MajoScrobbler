package dev.elogisss.majoscrobbler.ui.admin

import android.app.Application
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
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.SearchTrack
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.junit.Assert.assertNotNull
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
class ManualScrobbleViewModelTest {
    private lateinit var application: Application
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var gateway: FakeSearchGateway
    private lateinit var repository: ViewerRepository

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(application, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        gateway = FakeSearchGateway()
        repository = ViewerRepository(ViewerCache(database.cachedResponseDao()), { gateway })
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(
        search: suspend (String) -> ViewerResult<SearchResponse> = {
            ViewerResult.Success(SearchResponse())
        },
        submit: suspend (ManualScrobbleDraft) -> ManualScrobbleSubmitResult = {
            ManualScrobbleSubmitResult.Success("ok")
        },
        debounceMs: Long = 1000L,
        now: () -> LocalDateTime = { LocalDateTime.of(2026, 12, 25, 13, 45) },
    ) = ManualScrobbleViewModel(
        application = application,
        search = search,
        submit = submit,
        now = now,
        debounceMs = debounceMs,
    )

    @Test
    fun validationDoesNotSubmit() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val submitted = mutableListOf<ManualScrobbleDraft>()
        val viewModel = viewModel(submit = {
            submitted += it
            ManualScrobbleSubmitResult.Success("ok")
        })

        viewModel.scrobble()
        advanceUntilIdle()

        assertTrue(submitted.isEmpty())
        assertNotNull(viewModel.uiState.value.message)
        assertFalse(viewModel.uiState.value.busy)
        assertEquals("2026-12-25 13:45", viewModel.uiState.value.customDateTime)
        assertTrue(viewModel.uiState.value.useTrackArtistsFallback)
    }

    @Test
    fun doubleScrobbleWhileBusySubmitsOnce() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val gate = CompletableDeferred<ManualScrobbleSubmitResult>()
        val submitted = mutableListOf<ManualScrobbleDraft>()
        val viewModel = viewModel(submit = {
            submitted += it
            gate.await()
        })
        viewModel.onArtistInputChange("Ado")
        viewModel.addArtist()
        viewModel.onTitleChange("Useeewa")

        viewModel.scrobble()
        runCurrent()
        assertTrue(viewModel.uiState.value.busy)

        viewModel.scrobble()
        runCurrent()
        assertEquals(1, submitted.size)

        gate.complete(ManualScrobbleSubmitResult.Success("insertado"))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.busy)
        assertEquals(1, submitted.size)
        assertEquals(ManualScrobbleMessage.Success("insertado"), viewModel.uiState.value.message)
        assertEquals(submitted.single(), viewModel.uiState.value.lastDraft)
    }

    @Test
    fun indexedRemovalDeletesSpecificArtistAndAlbumArtistChip() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = viewModel()
        listOf("Ado", "Tokyo", "Yoasobi").forEach {
            viewModel.onArtistInputChange(it)
            viewModel.addArtist()
        }
        listOf("AA", "BB", "CC").forEach {
            viewModel.onAlbumArtistInputChange(it)
            viewModel.addAlbumArtist()
        }

        viewModel.removeArtistAt(0)
        assertEquals(listOf("Tokyo", "Yoasobi"), viewModel.uiState.value.artists)
        viewModel.removeArtistAt(1)
        assertEquals(listOf("Tokyo"), viewModel.uiState.value.artists)

        viewModel.removeAlbumArtistAt(1)
        assertEquals(listOf("AA", "CC"), viewModel.uiState.value.albumArtists)
        viewModel.removeAlbumArtistAt(0)
        assertEquals(listOf("CC"), viewModel.uiState.value.albumArtists)
        viewModel.removeAlbumArtistAt(0)
        assertEquals(emptyList<String>(), viewModel.uiState.value.albumArtists)
    }

    @Test
    fun repeatLastRestoresFormFields() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = viewModel(submit = { ManualScrobbleSubmitResult.Success("ok") })
        viewModel.onArtistInputChange("Ado")
        viewModel.addArtist()
        viewModel.onTitleChange("Useeewa")
        viewModel.onAlbumChange("Album")
        viewModel.onAlbumArtistInputChange("Ado")
        viewModel.addAlbumArtist()
        viewModel.setUseCustomTime(true)
        viewModel.onCustomDateTimeChange("2026-12-25 13:45")
        viewModel.setUseTrackArtistsFallback(false)

        viewModel.scrobble()
        advanceUntilIdle()
        val draft = viewModel.uiState.value.lastDraft
        assertNotNull(draft)

        viewModel.onArtistInputChange("Otro")
        viewModel.addArtist()
        viewModel.onTitleChange("Otra")
        viewModel.onAlbumChange("")
        viewModel.onAlbumArtistInputChange("Otro")
        viewModel.addAlbumArtist()
        viewModel.setUseCustomTime(false)
        viewModel.setUseTrackArtistsFallback(true)

        viewModel.repeatLast()

        val state = viewModel.uiState.value
        assertEquals(listOf("Ado"), state.artists)
        assertEquals("Useeewa", state.title)
        assertEquals("Album", state.album)
        assertEquals(listOf("Ado"), state.albumArtists)
        assertTrue(state.useCustomTime)
        assertEquals("2026-12-25 13:45", state.customDateTime)
        assertFalse(state.useTrackArtistsFallback)
    }

    @Test
    fun dateAndTimePickersUpdateCustomDateTimeAndMessageCanBeCleared() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = viewModel()
        assertEquals("2026-12-25 13:45", viewModel.uiState.value.customDateTime)

        viewModel.setCustomDate(LocalDate.of(2026, 12, 26))
        assertEquals("2026-12-26 13:45", viewModel.uiState.value.customDateTime)
        viewModel.setCustomTime(LocalTime.of(8, 5))
        assertEquals("2026-12-26 08:05", viewModel.uiState.value.customDateTime)

        viewModel.scrobble()
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.message)
        viewModel.clearMessage()
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun searchDebouncesOneSecondCancelsStaleAndUsesMaxFive() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val queries = mutableListOf<String>()
        val firstGate = CompletableDeferred<ViewerResult<SearchResponse>>()
        val secondGate = CompletableDeferred<ViewerResult<SearchResponse>>()
        val searchResponse = SearchResponse(
            tracks = listOf(SearchTrack(track = Track(artists = listOf("Ado"), title = "Useeewa"))),
        )
        val viewModel = viewModel(search = { query ->
            queries += query
            when (query) {
                "Ado" -> firstGate.await()
                else -> secondGate.await()
            }
        })

        viewModel.onSearchQueryChange("Ado")
        advanceTimeBy(999)
        runCurrent()
        assertTrue(queries.isEmpty())

        viewModel.onSearchQueryChange("Tokyo")
        advanceTimeBy(999)
        runCurrent()
        assertTrue(queries.isEmpty())

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("Tokyo"), queries)

        firstGate.complete(ViewerResult.Success(searchResponse))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.searchSection?.data)

        secondGate.complete(ViewerResult.Success(searchResponse))
        advanceUntilIdle()
        assertEquals(
            "Useeewa",
            viewModel.uiState.value.searchSection
                ?.data?.tracks?.single()?.track?.title,
        )

        viewModel.onSearchQueryChange("   ")
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.searchSection)
    }

    @Test
    fun searchHelperRequestsMaxFive() = runTest {
        gateway.searchResponse = SearchResponse(
            tracks = listOf(SearchTrack(track = Track(artists = listOf("Ado"), title = "Useeewa"))),
        )
        val result = searchManualTracks(repository, "Ado")
        assertTrue(result is ViewerResult.Success)
        assertEquals(listOf("Ado" to 5), gateway.searchCalls)
    }

    @Test
    fun scrobbleSearchTrackBuildsMinimalDraftWithoutTouchingForm() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val submitted = mutableListOf<ManualScrobbleDraft>()
        val viewModel = viewModel(submit = {
            submitted += it
            ManualScrobbleSubmitResult.Success("ok")
        })
        viewModel.onArtistInputChange("FormArtist")
        viewModel.addArtist()
        viewModel.onTitleChange("FormTitle")
        viewModel.onAlbumChange("FormAlbum")
        viewModel.onAlbumArtistInputChange("FormAlbumArtist")
        viewModel.addAlbumArtist()

        viewModel.scrobbleSearchTrack(
            SearchTrack(
                track = Track(artists = listOf("TrackArtist"), title = "TrackTitle"),
            ),
        )
        advanceUntilIdle()

        assertEquals(
            ManualScrobbleDraft(
                artists = listOf("TrackArtist"),
                title = "TrackTitle",
                album = null,
                albumArtists = null,
                time = null,
            ),
            submitted.single(),
        )
        val state = viewModel.uiState.value
        assertEquals(listOf("FormArtist"), state.artists)
        assertEquals("FormTitle", state.title)
        assertEquals("FormAlbum", state.album)
        assertEquals(listOf("FormAlbumArtist"), state.albumArtists)
    }

    @Test
    fun submitResultsMapToMessages() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val cases = listOf(
            ManualScrobbleSubmitResult.Success("guardado") to
                ManualScrobbleMessage.Success("guardado"),
            ManualScrobbleSubmitResult.AlreadyExists to ManualScrobbleMessage.AlreadyExists,
            ManualScrobbleSubmitResult.AuthFailed to ManualScrobbleMessage.AuthFailed,
            ManualScrobbleSubmitResult.Conflict to ManualScrobbleMessage.Conflict,
            ManualScrobbleSubmitResult.NetworkError to ManualScrobbleMessage.NetworkError,
            ManualScrobbleSubmitResult.ServerError(503) to ManualScrobbleMessage.ServerError(503),
            ManualScrobbleSubmitResult.NotConfigured to ManualScrobbleMessage.NotConfigured,
        )
        for ((result, expected) in cases) {
            val viewModel = viewModel(submit = { result })
            viewModel.onArtistInputChange("Ado")
            viewModel.addArtist()
            viewModel.onTitleChange("Useeewa")
            viewModel.scrobble()
            advanceUntilIdle()
            assertEquals(expected, viewModel.uiState.value.message)
        }
    }

    private class FakeSearchGateway : ViewerGateway {
        val searchCalls = mutableListOf<Pair<String, Int>>()
        var searchResponse: SearchResponse = SearchResponse()

        override suspend fun search(query: String, max: Int): MalojaResult<SearchResponse> {
            searchCalls += query to max
            return MalojaResult.Success(searchResponse)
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
