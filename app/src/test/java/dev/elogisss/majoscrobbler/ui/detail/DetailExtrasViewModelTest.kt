package dev.elogisss.majoscrobbler.ui.detail

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.AdminSession
import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ChartAlbum
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.security.AdminEntityService
import dev.elogisss.majoscrobbler.security.AdminSessionManager
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerImageRepository
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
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
class DetailExtrasViewModelTest {
    private lateinit var application: Application
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var gateway: FakeDetailGateway
    private lateinit var repository: ViewerRepository
    private lateinit var imageRepository: ViewerImageRepository
    private lateinit var extras: FakeDetailExtrasRepository
    private lateinit var admin: AdminEntityService
    private val fixedToday = LocalDate.of(2026, 12, 25)

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(application, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        gateway = FakeDetailGateway()
        extras = FakeDetailExtrasRepository()
        val cache = ViewerCache(database.cachedResponseDao(), clock = { 1_700_000_000_000L })
        repository = ViewerRepository(cache, { gateway })
        imageRepository = ViewerImageRepository(
            cache = cache,
            gatewayProvider = { gateway },
            baseUrlProvider = { TEST_SERVER },
            clock = { 1_700_000_000_000L },
        )
        admin = AdminEntityService(
            sessionManager = AdminSessionManager(
                loadPassword = { null },
                savePassword = {},
                clearPassword = {},
                login = { MalojaResult.Success(AdminSession(token = "token")) },
            ),
            gatewayProvider = { null },
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun artistViewModel(artist: String = "Sigur Rós"): ArtistDetailViewModel =
        ArtistDetailViewModel(
            application = application,
            savedStateHandle = SavedStateHandle(mapOf("artist" to artist)),
            repository = repository,
            imageRepository = imageRepository,
            entityAdmin = admin,
            extrasRepository = extras,
            today = { fixedToday },
        )

    @Test
    fun pulseFailureKeepsMainAndOtherSectionsIntact() =
        assertExtrasIsolation(failPulse = true)

    @Test
    fun performanceFailureKeepsMainAndOtherSectionsIntact() =
        assertExtrasIsolation(failPerformance = true)

    @Test
    fun lastScrobblesFailureKeepsMainAndOtherSectionsIntact() =
        assertExtrasIsolation(failScrobbles = true)

    private fun assertExtrasIsolation(
        failPulse: Boolean = false,
        failPerformance: Boolean = false,
        failScrobbles: Boolean = false,
    ) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        if (failPulse) {
            extras.pulseHandler = { ViewerResult.Failure(ViewerError.Network) }
        }
        if (failPerformance) {
            extras.performanceHandler = { ViewerResult.Failure(ViewerError.Network) }
        }
        if (failScrobbles) {
            extras.scrobblesHandler = { ViewerResult.Failure(ViewerError.Network) }
        }
        val viewModel = artistViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.section.data)
        assertEquals("Sigur Rós", state.section.data?.artist)
        assertNull(state.section.error)
        assertNotNull(state.extras.albums.data)
        assertNotNull(state.extras.topTracks.data)

        if (failPulse) {
            assertEquals(ViewerError.Network, state.extras.pulse.error)
            assertNull(state.extras.pulse.data)
        } else {
            assertNotNull(state.extras.pulse.data)
        }
        if (failPerformance) {
            assertEquals(ViewerError.Network, state.extras.performance.error)
            assertNull(state.extras.performance.data)
        } else {
            assertNotNull(state.extras.performance.data)
        }
        if (failScrobbles) {
            assertEquals(ViewerError.Network, state.extras.lastScrobbles.error)
            assertNull(state.extras.lastScrobbles.data)
        } else {
            assertNotNull(state.extras.lastScrobbles.data)
        }
    }

    @Test
    fun trackDetailFallsBackToAlbumCoverWhenTrackImageIsMissing() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.trackInfoResult = MalojaResult.Success(
            TrackInfo(
                id = 3L,
                track = Track(
                    artists = listOf("Michael Jackson"),
                    title = "Chicago",
                    album = Album(
                        artists = emptyList(),
                        albumtitle = "XSCAPE",
                    ),
                ),
            ),
        )
        gateway.albumInfoResult = MalojaResult.Success(
            AlbumInfo(
                id = 2L,
                album = Album(artists = listOf("Michael Jackson"), albumtitle = "XSCAPE"),
            ),
        )
        gateway.imageResolver = { type, id ->
            when (type) {
                ImageType.TRACK -> ImageResolution.Placeholder
                ImageType.ALBUM -> ImageResolution.Url(
                    url = "$TEST_SERVER/cacheimages/album-$id",
                    fromCache = false,
                )
                ImageType.ARTIST -> ImageResolution.Placeholder
            }
        }
        val viewModel = TrackDetailViewModel(
            application = application,
            savedStateHandle = SavedStateHandle(
                mapOf("artists" to "Michael Jackson", "title" to "Chicago"),
            ),
            repository = repository,
            imageRepository = imageRepository,
            entityAdmin = admin,
            extrasRepository = extras,
            today = { fixedToday },
        )
        advanceUntilIdle()

        assertEquals(
            DetailImageState.Url("$TEST_SERVER/cacheimages/album-2"),
            viewModel.uiState.value.image,
        )

        viewModel.refresh()
        advanceUntilIdle()

        val refreshed = viewModel.uiState.value.image
        assertTrue(refreshed is DetailImageState.Url)
        assertEquals("$TEST_SERVER/cacheimages/album-2", (refreshed as DetailImageState.Url).url)
    }

    @Test
    fun albumDetailFallsBackToMetadataWhenMalojaHasNoCover() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.albumInfoResult = MalojaResult.Success(
            AlbumInfo(
                id = 2L,
                album = Album(artists = listOf("Michael Jackson"), albumtitle = "XSCAPE"),
            ),
        )
        gateway.imageResolver = { _, _ -> ImageResolution.Placeholder }
        var metadataCalls = 0
        val metadata = object : dev.elogisss.majoscrobbler.metadata.MetadataFallbackRepository {
            override suspend fun resolveAlbumImage(
                artists: List<String>,
                albumTitle: String,
                forceRefresh: Boolean,
            ): ImageResolution.Url? {
                metadataCalls += 1
                return ImageResolution.Url(
                    url = "https://coverartarchive.org/release/demo/front",
                    fromCache = false,
                    external = true,
                )
            }
        }
        val viewModel = AlbumDetailViewModel(
            application = application,
            savedStateHandle = SavedStateHandle(
                mapOf("albumArtists" to "Michael Jackson", "albumTitle" to "XSCAPE"),
            ),
            repository = repository,
            imageRepository = imageRepository,
            entityAdmin = admin,
            extrasRepository = extras,
            metadataFallback = metadata,
            today = { fixedToday },
        )
        advanceUntilIdle()

        val image = viewModel.uiState.value.image
        assertTrue(image is DetailImageState.Url)
        assertEquals(
            "https://coverartarchive.org/release/demo/front",
            (image as DetailImageState.Url).url,
        )
        assertEquals(1, metadataCalls)

        viewModel.refresh()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.image is DetailImageState.Url)
        assertEquals(2, metadataCalls)
    }

    @Test
    fun periodChangeReloadsOnlyInsightsAndIgnoresStaleResponse() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val staleGate = CompletableDeferred<Unit>()
        var pulseCalls = 0
        extras.pulseHandler = { query ->
            pulseCalls += 1
            if (pulseCalls == 1) {
                try {
                    staleGate.await()
                } catch (_: CancellationException) {
                    withContext(NonCancellable) { staleGate.await() }
                }
                ViewerResult.Success(testPulseResponse("Pulse stale"))
            } else {
                ViewerResult.Success(testPulseResponse("Pulse fresh ${query.step}"))
            }
        }
        val viewModel = artistViewModel()
        advanceUntilIdle()

        assertEquals(1, extras.albumQueries.size)
        assertEquals(1, extras.trackQueries.size)
        assertEquals(1, extras.scrobblesQueries.size)
        assertEquals(1, extras.pulseQueries.size)
        assertEquals(1, extras.performanceQueries.size)
        assertEquals("week", extras.pulseQueries.single().step)

        viewModel.selectInsightsPeriod(DetailInsightsPeriod.MONTH)
        advanceUntilIdle()

        assertEquals(DetailInsightsPeriod.MONTH, viewModel.uiState.value.extras.insightsPeriod)
        assertEquals(1, extras.albumQueries.size)
        assertEquals(1, extras.trackQueries.size)
        assertEquals(1, extras.scrobblesQueries.size)
        assertEquals(2, extras.pulseQueries.size)
        assertEquals(2, extras.performanceQueries.size)
        assertEquals("month", extras.pulseQueries.last().step)
        assertEquals("month", extras.performanceQueries.last().step)
        assertEquals(
            "Pulse fresh month",
            viewModel.uiState.value.extras.pulse.data?.list?.single()?.range?.description,
        )

        staleGate.complete(Unit)
        advanceUntilIdle()

        assertEquals(
            "Pulse fresh month",
            viewModel.uiState.value.extras.pulse.data?.list?.single()?.range?.description,
        )
    }

    @Test
    fun artistAlbumsCollapseRepeatedTitleVariants() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        extras.albumsHandler = {
            ViewerResult.Success(
                ChartsAlbumsResponse(
                    list = listOf(
                        ChartAlbum(
                            scrobbles = 20,
                            album = Album(artists = listOf("Estelle"), albumtitle = "Shine"),
                            albumId = 10L,
                            rank = 1,
                        ),
                        ChartAlbum(
                            scrobbles = 11,
                            album = Album(
                                artists = listOf("Kanye West", "Estelle"),
                                albumtitle = "Shine",
                            ),
                            albumId = 11L,
                            rank = 2,
                        ),
                    ),
                ),
            )
        }
        val viewModel = artistViewModel("Estelle")

        advanceUntilIdle()

        val albums = viewModel.uiState.value.extras.albums.data?.list.orEmpty()
        assertEquals(1, albums.size)
        assertEquals(10L, albums.single().albumId)
    }

    @Test
    fun refreshDiscardsStaleExtrasGeneration() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val staleGate = CompletableDeferred<Unit>()
        var albumCalls = 0
        extras.albumsHandler = {
            albumCalls += 1
            if (albumCalls == 1) {
                try {
                    staleGate.await()
                } catch (_: CancellationException) {
                    withContext(NonCancellable) { staleGate.await() }
                }
                ViewerResult.Success(testAlbumsResponse("Stale album"))
            } else {
                ViewerResult.Success(testAlbumsResponse("Fresh album"))
            }
        }
        val viewModel = artistViewModel()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.extras.albums.data)
        assertEquals(1, extras.albumQueries.size)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(2, extras.albumQueries.size)
        assertEquals(
            "Fresh album",
            viewModel.uiState.value.extras.albums.data?.list?.single()?.album?.albumtitle,
        )

        staleGate.complete(Unit)
        advanceUntilIdle()

        assertEquals(
            "Fresh album",
            viewModel.uiState.value.extras.albums.data?.list?.single()?.album?.albumtitle,
        )
    }

    @Test
    fun retryImagesUpdatesStateAfterFailure() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = artistViewModel()
        advanceUntilIdle()

        val initial = viewModel.uiState.value.extras
        assertEquals(ImageResolution.Error, initial.albumImages[5L])
        assertEquals(ImageResolution.Error, initial.topTrackImages[9L])

        viewModel.retryAlbumImage(5L)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.extras.albumImages[5L] is ImageResolution.Url)

        viewModel.retryTrackImage(9L)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.extras.topTrackImages[9L] is ImageResolution.Url)
    }

    @Test
    fun recentScrobblesResolveAlbumImageUsingAlbumIdentity() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val track = Track(
            artists = listOf("Sigur Rós"),
            title = "Canción",
            album = Album(artists = listOf("Sigur Rós"), albumtitle = "Álbum"),
        )
        extras.scrobblesHandler = {
            ViewerResult.Success(ScrobblesResponse(list = listOf(Scrobble(time = 1L, track = track))))
        }
        gateway.failFirstImage = false
        val viewModel = artistViewModel()

        advanceUntilIdle()

        val images = viewModel.uiState.value.extras.recentImages
        assertEquals(
            ImageResolution.Url("https://maloja.ejemplo.com/cacheimages/album-2", false),
            images[track],
        )
        assertEquals(listOf("Sigur Rós" to "Álbum"), extras.albumDetailQueries)
        assertTrue(extras.trackDetailQueries.isEmpty())
    }

    @Test
    fun recentScrobblesFallBackToTrackImageWithoutAlbum() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val track = Track(artists = listOf("Sigur Rós"), title = "Sin álbum")
        extras.scrobblesHandler = {
            ViewerResult.Success(ScrobblesResponse(list = listOf(Scrobble(time = 1L, track = track))))
        }
        gateway.failFirstImage = false
        val viewModel = artistViewModel()

        advanceUntilIdle()

        val images = viewModel.uiState.value.extras.recentImages
        assertEquals(
            ImageResolution.Url("https://maloja.ejemplo.com/cacheimages/track-3", false),
            images[track],
        )
        assertTrue(extras.albumDetailQueries.isEmpty())
        assertEquals(listOf(listOf("Sigur Rós") to "Sin álbum"), extras.trackDetailQueries)
    }

    @Test
    fun trackDetailResolvesRelatedArtistAndAlbumImages() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        gateway.albumInfoResult = MalojaResult.Success(
            AlbumInfo(
                id = 2L,
                album = Album(artists = listOf("Sigur Rós"), albumtitle = "Álbum"),
            ),
        )
        gateway.trackInfoResult = MalojaResult.Success(
            TrackInfo(
                id = 3L,
                track = Track(
                    artists = listOf("Sigur Rós"),
                    title = "Canción",
                    album = Album(artists = listOf("Sigur Rós"), albumtitle = "Álbum"),
                ),
            ),
        )
        gateway.failFirstImage = false
        val viewModel = TrackDetailViewModel(
            application = application,
            savedStateHandle = SavedStateHandle(
                mapOf("artists" to "Sigur Rós", "title" to "Canción"),
            ),
            repository = repository,
            imageRepository = imageRepository,
            entityAdmin = admin,
            extrasRepository = extras,
            today = { fixedToday },
        )
        advanceUntilIdle()

        val extrasState = viewModel.uiState.value.extras
        assertTrue(extrasState.relatedArtistImages["Sigur Rós"] is ImageResolution.Url)
        assertTrue(extrasState.relatedAlbumImage is ImageResolution.Url)
        assertEquals(listOf("Sigur Rós"), extras.artistDetailQueries)
    }

    @Test
    fun recentScrobblesFallBackToMetadataCoverWhenMalojaHasNone() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val track = Track(
            artists = listOf("Sigur Rós"),
            title = "Canción",
            album = Album(artists = listOf("Sigur Rós"), albumtitle = "Álbum"),
        )
        extras.scrobblesHandler = {
            ViewerResult.Success(ScrobblesResponse(list = listOf(Scrobble(time = 1L, track = track))))
        }
        gateway.imageResolver = { _, _ -> ImageResolution.Placeholder }
        val metadata = object : dev.elogisss.majoscrobbler.metadata.MetadataFallbackRepository {
            override suspend fun resolveAlbumImage(
                artists: List<String>,
                albumTitle: String,
                forceRefresh: Boolean,
            ): ImageResolution.Url = ImageResolution.Url(
                "https://coverartarchive.org/release/demo/front",
                fromCache = false,
                external = true,
            )
        }
        val viewModel = ArtistDetailViewModel(
            application = application,
            savedStateHandle = SavedStateHandle(mapOf("artist" to "Sigur Rós")),
            repository = repository,
            imageRepository = imageRepository,
            entityAdmin = admin,
            extrasRepository = extras,
            metadataFallback = metadata,
            today = { fixedToday },
        )
        advanceUntilIdle()

        val image = viewModel.uiState.value.extras.recentImages[track]
        assertTrue(image is ImageResolution.Url)
        assertEquals(
            "https://coverartarchive.org/release/demo/front",
            (image as ImageResolution.Url).url,
        )
    }

    @Test
    fun artistAdminSearchesAssociatesAndUploadsImage() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val adminCalls = mutableListOf<String>()
        val adminGateway = object : dev.elogisss.majoscrobbler.security.AdminGateway {
            override suspend fun deleteScrobble(
                sessionToken: String,
                timestamp: Long,
            ): MalojaResult<AdminActionResponse> = MalojaResult.Success(AdminActionResponse("success"))

            override suspend fun associateAlbumsToArtist(
                sessionToken: String,
                targetId: Long,
                sourceIds: List<Long>,
                remove: Boolean,
            ): MalojaResult<AdminActionResponse> {
                adminCalls += "album:$sessionToken:$targetId:${sourceIds.joinToString(",")}:$remove"
                return MalojaResult.Success(AdminActionResponse("success"))
            }

            override suspend fun associateTracksToArtist(
                sessionToken: String,
                targetId: Long,
                sourceIds: List<Long>,
                remove: Boolean,
            ): MalojaResult<AdminActionResponse> {
                adminCalls += "track:$sessionToken:$targetId:${sourceIds.joinToString(",")}:$remove"
                return MalojaResult.Success(AdminActionResponse("success"))
            }

            override suspend fun addArtistImage(
                sessionToken: String,
                artist: String,
                b64: String,
            ): MalojaResult<AdminActionResponse> {
                adminCalls += "image:$sessionToken:$artist:$b64"
                return MalojaResult.Success(AdminActionResponse("success"))
            }
        }
        val adminSession = AdminSessionManager(
            loadPassword = { null },
            savePassword = {},
            clearPassword = {},
            login = { MalojaResult.Success(AdminSession(token = "token-1")) },
        )
        runBlocking {
            adminSession.login("secreta", remember = false)
        }
        val adminService = AdminEntityService(
            sessionManager = adminSession,
            gatewayProvider = { adminGateway },
        )
        gateway.searchResult = MalojaResult.Success(
            SearchResponse(
                albums = listOf(
                    dev.elogisss.majoscrobbler.maloja.SearchAlbum(
                        album = Album(artists = listOf("Sigur Rós"), albumtitle = "Álbum"),
                    ),
                ),
                tracks = listOf(
                    dev.elogisss.majoscrobbler.maloja.SearchTrack(
                        track = Track(artists = listOf("Sigur Rós"), title = "Canción"),
                    ),
                ),
            ),
        )
        gateway.failFirstImage = false
        val viewModel = ArtistDetailViewModel(
            application = application,
            savedStateHandle = SavedStateHandle(mapOf("artist" to "Sigur Rós")),
            repository = repository,
            imageRepository = imageRepository,
            entityAdmin = adminService,
            extrasRepository = extras,
            today = { fixedToday },
            cacheInvalidator = {},
            invalidateArtistImage = {},
        )
        advanceUntilIdle()

        viewModel.onAssociationQueryChange(ArtistAssociationKind.ALBUM, "Álbum")
        advanceTimeBy(350)
        advanceUntilIdle()
        val albumCandidate = viewModel.uiState.value.adminAssocSearch.results.single()
        assertEquals("Álbum", albumCandidate.title)

        viewModel.associateAlbum(albumCandidate, remove = false)
        advanceUntilIdle()
        assertEquals(EntityAdminMessage.AlbumAssociated, viewModel.uiState.value.adminMessage)

        viewModel.onAssociationQueryChange(ArtistAssociationKind.TRACK, "Canción")
        advanceTimeBy(350)
        advanceUntilIdle()
        val trackCandidate = viewModel.uiState.value.adminAssocSearch.results.single()
        assertEquals("Canción", trackCandidate.title)

        viewModel.associateTrack(trackCandidate, remove = true)
        advanceUntilIdle()
        assertEquals(EntityAdminMessage.TrackDissociated, viewModel.uiState.value.adminMessage)

        viewModel.uploadArtistImage(byteArrayOf(1, 2, 3), "image/png")
        advanceUntilIdle()
        assertEquals(EntityAdminMessage.ImageUploaded, viewModel.uiState.value.adminMessage)

        assertEquals(
            listOf(
                "album:token-1:1:2:false",
                "track:token-1:1:3:true",
                "image:token-1:Sigur Rós:data:image/png;base64,AQID",
            ),
            adminCalls,
        )
    }

    @Test
    fun albumDetailLoadsTopTracksAndInsightsForAlbumFilter() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = AlbumDetailViewModel(
            application = application,
            savedStateHandle = SavedStateHandle(
                mapOf("albumArtists" to "Sigur Rós", "albumTitle" to "Álbum"),
            ),
            repository = repository,
            imageRepository = imageRepository,
            entityAdmin = admin,
            extrasRepository = extras,
            today = { fixedToday },
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.section.data)
        assertTrue(extras.albumQueries.isEmpty())
        assertEquals(1, extras.trackQueries.size)
        val filter = dev.elogisss.majoscrobbler.viewer.EntityFilter.Album(
            artists = listOf("Sigur Rós"),
            title = "Álbum",
        )
        assertEquals(filter, extras.trackQueries.single().filter)
        assertEquals(filter, extras.pulseQueries.single().filter)
        assertEquals(filter, extras.performanceQueries.single().filter)
        assertEquals(filter, extras.scrobblesQueries.single().filter)
        assertNotNull(state.extras.topTracks.data)
        assertNotNull(state.extras.pulse.data)
    }
}
