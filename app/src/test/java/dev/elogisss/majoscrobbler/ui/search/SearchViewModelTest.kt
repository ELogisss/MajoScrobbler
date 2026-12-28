package dev.elogisss.majoscrobbler.ui.search

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageReference
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.SearchAlbum
import dev.elogisss.majoscrobbler.maloja.SearchArtist
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.SearchTrack
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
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
class SearchViewModelTest {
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

    private fun response(artist: String): SearchResponse = SearchResponse(
        status = "ok",
        artists = listOf(SearchArtist(artist = artist)),
    )

    @Test
    fun debouncesOneSecondAndSendsMax5() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = SearchViewModel(application = application, repository = repository)

        viewModel.onQueryChange("l")
        advanceTimeBy(999)
        runCurrent()
        assertTrue(gateway.requests.isEmpty())

        advanceTimeBy(1)
        runCurrent()
        advanceUntilIdle()
        assertEquals(listOf("l" to 5), gateway.requests)
    }

    @Test
    fun blankClearsWithoutRequest() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val viewModel = SearchViewModel(application = application, repository = repository)
        gateway.handler = { _, _ -> MalojaResult.Success(response("Ado")) }

        viewModel.onQueryChange("Ado")
        advanceTimeBy(1000)
        runCurrent()
        advanceUntilIdle()
        assertEquals("Ado", viewModel.uiState.value.results?.artists?.single()?.artist)

        viewModel.onQueryChange("   ")
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.section)
        assertNull(viewModel.uiState.value.results)
        assertEquals(1, gateway.requests.size)
    }

    @Test
    fun staleResponseIsIgnored() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val firstGate = CompletableDeferred<MalojaResult<SearchResponse>>()
        val secondGate = CompletableDeferred<MalojaResult<SearchResponse>>()
        gateway.handler = { query, _ ->
            when (query) {
                "first" -> firstGate.await()
                "second" -> secondGate.await()
                else -> MalojaResult.Success(SearchResponse())
            }
        }
        val viewModel = SearchViewModel(application = application, repository = repository)

        viewModel.onQueryChange("first")
        advanceTimeBy(1000)
        runCurrent()

        viewModel.onQueryChange("second")
        advanceTimeBy(1000)
        runCurrent()

        firstGate.complete(MalojaResult.Success(response("First")))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.results)

        secondGate.complete(MalojaResult.Success(response("Second")))
        advanceUntilIdle()

        assertEquals(
            "Second",
            viewModel.uiState.value.results?.artists?.single()?.artist,
        )
        assertEquals(listOf("first", "second"), gateway.requests.map { it.first })
    }

    @Test
    fun errorExposesApiError() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val apiError = MalojaApiError(statusCode = 500, desc = "boom")
        gateway.handler = { _, _ -> MalojaResult.ApiError(apiError) }
        val viewModel = SearchViewModel(application = application, repository = repository)

        viewModel.onQueryChange("Ado")
        advanceTimeBy(1000)
        runCurrent()
        advanceUntilIdle()

        assertEquals(ViewerError.Api(apiError), viewModel.uiState.value.error)
        assertNull(viewModel.uiState.value.results)
    }

    @Test
    fun retryReloadsSameQuery() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        var calls = 0
        gateway.handler = { _, _ ->
            calls += 1
            if (calls == 1) {
                MalojaResult.NetworkError(java.io.IOException("offline"))
            } else {
                MalojaResult.Success(response("Ado"))
            }
        }
        val viewModel = SearchViewModel(application = application, repository = repository)

        viewModel.onQueryChange("Ado")
        advanceTimeBy(1000)
        runCurrent()
        advanceUntilIdle()
        assertEquals(ViewerError.Network, viewModel.uiState.value.error)

        viewModel.retry()
        advanceUntilIdle()

        assertEquals(listOf("Ado" to 5, "Ado" to 5), gateway.requests)
        assertEquals("Ado", viewModel.uiState.value.results?.artists?.single()?.artist)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun resolvesSearchResultImagesFromMalojaImagePaths() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val artist = SearchArtist(artist = "Demo Artist", image = "/image?artist_id=688")
        val track = SearchTrack(
            track = Track(artists = listOf("Demo Artist"), title = "Demo Track"),
            image = "/image?track_id=1008",
        )
        val album = SearchAlbum(
            album = Album(artists = listOf("Demo Artist"), albumtitle = "Demo Album"),
            image = "/image?album_id=719",
        )
        gateway.handler = { _, _ ->
            MalojaResult.Success(SearchResponse(artists = listOf(artist), tracks = listOf(track), albums = listOf(album)))
        }
        val resolved = mutableListOf<ImageReference>()
        val viewModel = SearchViewModel(
            application = application,
            repository = repository,
            resolveImage = { type, id ->
                resolved += ImageReference(type, id)
                ImageResolution.Url("https://maloja.example/cacheimages/${type.name.lowercase()}-$id", false)
            },
        )

        viewModel.onQueryChange("Demo")
        advanceTimeBy(1000)
        runCurrent()
        advanceUntilIdle()

        assertEquals(
            setOf(
                ImageReference(ImageType.ARTIST, 688L),
                ImageReference(ImageType.TRACK, 1008L),
                ImageReference(ImageType.ALBUM, 719L),
            ),
            resolved.toSet(),
        )
        val images = viewModel.uiState.value.images
        assertEquals(
            ImageResolution.Url("https://maloja.example/cacheimages/artist-688", false),
            images[ImageReference(ImageType.ARTIST, 688L)],
        )
        assertEquals(
            ImageResolution.Url("https://maloja.example/cacheimages/track-1008", false),
            images[ImageReference(ImageType.TRACK, 1008L)],
        )
        assertEquals(
            ImageResolution.Url("https://maloja.example/cacheimages/album-719", false),
            images[ImageReference(ImageType.ALBUM, 719L)],
        )
    }

    @Test
    fun ignoresInvalidSearchImagePaths() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.handler = { _, _ ->
            MalojaResult.Success(
                SearchResponse(
                    artists = listOf(SearchArtist(artist = "Sin imagen", image = null)),
                    tracks = listOf(SearchTrack(image = "/img/tracks/1")),
                    albums = listOf(SearchAlbum(image = "/image?album_id=abc")),
                ),
            )
        }
        val resolved = mutableListOf<ImageReference>()
        val viewModel = SearchViewModel(
            application = application,
            repository = repository,
            resolveImage = { type, id ->
                resolved += ImageReference(type, id)
                ImageResolution.Placeholder
            },
        )

        viewModel.onQueryChange("Demo")
        advanceTimeBy(1000)
        runCurrent()
        advanceUntilIdle()

        assertTrue(resolved.isEmpty())
        assertTrue(viewModel.uiState.value.images.isEmpty())
    }

    @Test
    fun trackSearchCoverFallsBackToAlbumArt() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val track = SearchTrack(
            track = Track(
                artists = listOf("Michael Jackson"),
                title = "Chicago",
                album = Album(artists = listOf("Michael Jackson"), albumtitle = "XSCAPE"),
            ),
            image = "/image?track_id=1008",
        )
        gateway.handler = { _, _ -> MalojaResult.Success(SearchResponse(tracks = listOf(track))) }
        val albumCover = ImageResolution.Url(
            "https://maloja.example/cacheimages/album-21",
            fromCache = false,
        )
        val viewModel = SearchViewModel(
            application = application,
            repository = repository,
            resolveImage = { _, _ -> ImageResolution.Placeholder },
            loadAlbumCover = { artists, title ->
                if (artists == listOf("Michael Jackson") && title == "XSCAPE") albumCover else null
            },
        )

        viewModel.onQueryChange("Chicago")
        advanceTimeBy(1000)
        runCurrent()
        advanceUntilIdle()

        val resolved = viewModel.uiState.value.images[
            ImageReference(ImageType.TRACK, 1008L)
        ]
        assertTrue(resolved is ImageResolution.Url)
        assertEquals(albumCover, resolved)
    }

    private class FakeSearchGateway : ViewerGateway {
        val requests = mutableListOf<Pair<String, Int>>()
        var handler: suspend (String, Int) -> MalojaResult<SearchResponse> = { _, _ ->
            MalojaResult.Success(SearchResponse())
        }

        override suspend fun search(query: String, max: Int): MalojaResult<SearchResponse> {
            requests += query to max
            return handler(query, max)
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
