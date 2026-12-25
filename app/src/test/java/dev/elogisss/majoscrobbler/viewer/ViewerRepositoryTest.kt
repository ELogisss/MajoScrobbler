package dev.elogisss.majoscrobbler.viewer

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.NumScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.PerformanceResponse
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.RangeInfo
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.TopAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.TopArtistsResponse
import dev.elogisss.majoscrobbler.maloja.TopTracksResponse
import dev.elogisss.majoscrobbler.maloja.Track
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ViewerRepositoryTest {
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var cache: ViewerCache
    private lateinit var gateway: FakeGateway
    private var now: Long = 1_700_000_000_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        cache = ViewerCache(database.cachedResponseDao(), clock = { now })
        gateway = FakeGateway()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun repository(provider: suspend () -> ViewerGateway? = { gateway }) =
        ViewerRepository(cache, provider)

    private fun pulse(scrobbles: Int): PulseResponse = PulseResponse(
        list = listOf(
            PulsePoint(
                range = RangeInfo(description = "January 2026"),
                scrobbles = scrobbles,
                realScrobbles = scrobbles,
            ),
        ),
    )

    private fun scrobble(time: Long, title: String = "Track $time"): Scrobble =
        Scrobble(time = time, track = Track(artists = listOf("Artist"), title = title))

    @Test
    fun historySearchSendsFiltersAndUsesSeparateCacheKey() = runTest {
        gateway.scrobblesHandler = { page, _ ->
            MalojaResult.Success(
                ScrobblesResponse(
                    list = listOf(scrobble(page.toLong(), title = "Ado Song")),
                    pagination = dev.elogisss.majoscrobbler.maloja.Pagination(page = page, perpage = 25),
                ),
            )
        }
        val repo = repository()

        val byArtist = repo.historyPage(page = 0, artist = "Ado")

        assertTrue(byArtist is ViewerResult.Success)
        assertEquals("Ado", gateway.lastArtist)
        assertNull(gateway.lastTitle)
        assertTrue(
            cache.get(
                ViewerCacheKeys.scrobbles(0, 25, artist = "Ado"),
                ScrobblesResponse.serializer(),
            ) != null,
        )
        assertNull(
            cache.get(
                ViewerCacheKeys.scrobbles(0, 25),
                ScrobblesResponse.serializer(),
            ),
        )

        repo.historyPage(page = 0, title = "Ado Song")
        assertNull(gateway.lastArtist)
        assertEquals("Ado Song", gateway.lastTitle)
        assertEquals(2, gateway.scrobbleCalls)
    }

    @Test
    fun networkSuccessCachesResponseAndFreshCacheSkipsNetwork() = runTest {
        val response = pulse(3)
        gateway.pulseResult = MalojaResult.Success(response)
        val repo = repository()

        val first = repo.pulse(forceRefresh = false)

        assertTrue(first is ViewerResult.Success)
        val firstSuccess = first as ViewerResult.Success
        assertEquals(response, firstSuccess.data)
        assertFalse(firstSuccess.fromCache)
        assertFalse(firstSuccess.offline)
        assertEquals(now, firstSuccess.fetchedAt)
        assertEquals(1, gateway.pulseCalls)

        val second = repo.pulse(forceRefresh = false)

        assertTrue(second is ViewerResult.Success)
        val secondSuccess = second as ViewerResult.Success
        assertEquals(response, secondSuccess.data)
        assertTrue(secondSuccess.fromCache)
        assertFalse(secondSuccess.offline)
        assertEquals(1, gateway.pulseCalls)
    }

    @Test
    fun forceRefreshCallsNetworkAndOverwritesCache() = runTest {
        gateway.pulseResult = MalojaResult.Success(pulse(3))
        val repo = repository()
        repo.pulse()
        assertEquals(1, gateway.pulseCalls)

        now += 5_000
        gateway.pulseResult = MalojaResult.Success(pulse(9))
        val refreshed = repo.pulse(forceRefresh = true)

        assertTrue(refreshed is ViewerResult.Success)
        val success = refreshed as ViewerResult.Success
        assertEquals(9, success.data.list.single().scrobbles)
        assertFalse(success.fromCache)
        assertFalse(success.offline)
        assertEquals(2, gateway.pulseCalls)
        assertEquals(now, success.fetchedAt)
        val cached = cache.get(ViewerCacheKeys.pulse("thisyear", "month"), PulseResponse.serializer())
        assertEquals(9, cached!!.data.list.single().scrobbles)
    }

    @Test
    fun networkErrorWithoutCacheReturnsNetworkFailure() = runTest {
        gateway.pulseResult = MalojaResult.NetworkError(IOException("offline"))
        val repo = repository()

        val result = repo.pulse()

        assertTrue(result is ViewerResult.Failure)
        val failure = result as ViewerResult.Failure
        assertEquals(ViewerError.Network, failure.error)
        assertNull(failure.cachedData)
    }

    @Test
    fun networkErrorWithStaleCacheReturnsCachedDataOffline() = runTest {
        val response = pulse(4)
        gateway.pulseResult = MalojaResult.Success(response)
        val repo = repository()
        repo.pulse()

        now += ViewerCachePolicy.HOME_TTL_MS + 1
        gateway.pulseResult = MalojaResult.NetworkError(IOException("offline"))
        var cachedCallback: PulseResponse? = null
        val result = repo.pulse(forceRefresh = false, onCached = { cachedCallback = it.data })

        assertTrue(result is ViewerResult.Success)
        val success = result as ViewerResult.Success
        assertEquals(response, success.data)
        assertEquals(response, cachedCallback)
        assertTrue(success.fromCache)
        assertTrue(success.offline)
        assertEquals(2, gateway.pulseCalls)
    }

    @Test
    fun apiErrorWithoutCacheReturnsApiFailure() = runTest {
        gateway.pulseResult = MalojaResult.ApiError(
            MalojaApiError(statusCode = 500, type = "unknown_error", desc = "boom"),
        )
        val repo = repository()

        val result = repo.pulse()

        assertTrue(result is ViewerResult.Failure)
        val failure = result as ViewerResult.Failure
        assertTrue(failure.error is ViewerError.Api)
        val apiError = (failure.error as ViewerError.Api).error
        assertEquals(500, apiError.statusCode)
        assertEquals("unknown_error", apiError.type)
        assertNull(failure.cachedData)
    }

    @Test
    fun apiErrorWithCacheReturnsFailureAndCachedData() = runTest {
        val response = pulse(6)
        gateway.pulseResult = MalojaResult.Success(response)
        val repo = repository()
        repo.pulse()
        val cachedAt = now

        gateway.pulseResult = MalojaResult.ApiError(MalojaApiError(statusCode = 502))
        val result = repo.pulse(forceRefresh = true)

        assertTrue(result is ViewerResult.Failure)
        val failure = result as ViewerResult.Failure
        assertTrue(failure.error is ViewerError.Api)
        assertEquals(502, (failure.error as ViewerError.Api).error.statusCode)
        assertEquals(response, failure.cachedData)
        assertEquals(cachedAt, failure.cachedFetchedAt)
    }

    @Test
    fun apiError401And403MapToDistinctAuthErrors() = runTest {
        gateway.pulseResult = MalojaResult.ApiError(MalojaApiError(statusCode = 401))
        val proxyFailure = repository().pulse() as ViewerResult.Failure
        assertEquals(ViewerError.ProxyAuthRequired, proxyFailure.error)

        gateway.pulseResult = MalojaResult.ApiError(MalojaApiError(statusCode = 403))
        val keyFailure = repository().pulse() as ViewerResult.Failure
        assertEquals(ViewerError.ApiKeyRejected, keyFailure.error)
    }

    @Test
    fun notConfiguredReturnsFailureAndCanExposeCachedData() = runTest {
        val response = pulse(2)
        gateway.pulseResult = MalojaResult.Success(response)
        val onlineRepo = repository()
        onlineRepo.pulse()

        val offlineRepo = repository(provider = { null })
        val result = offlineRepo.pulse(forceRefresh = true)

        assertTrue(result is ViewerResult.Failure)
        val failure = result as ViewerResult.Failure
        assertEquals(ViewerError.NotConfigured, failure.error)
        assertEquals(response, failure.cachedData)
    }

    @Test
    fun onCachedRunsBeforeNetworkRefreshes() = runTest {
        gateway.pulseResult = MalojaResult.Success(pulse(1))
        val repo = repository()
        repo.pulse()

        val order = mutableListOf<String>()
        gateway.pulseResult = MalojaResult.Success(pulse(2))
        val result = repo.pulse(
            forceRefresh = true,
            onCached = { cached -> order += "cached:${cached.data.list.single().scrobbles}" },
        )

        assertTrue(result is ViewerResult.Success)
        assertEquals(2, (result as ViewerResult.Success).data.list.single().scrobbles)
        assertEquals(listOf("cached:1"), order)
    }

    @Test
    fun historyPagesUseSeparateCacheKeysAndFallBackOffline() = runTest {
        gateway.scrobblesHandler = { page, _ ->
            MalojaResult.Success(
                ScrobblesResponse(
                    list = listOf(scrobble(page.toLong())),
                    pagination = dev.elogisss.majoscrobbler.maloja.Pagination(
                        page = page,
                        perpage = 25,
                        nextPage = if (page == 0) "/apis/mlj_1/scrobbles?page=1&perpage=25" else null,
                    ),
                ),
            )
        }
        val repo = repository()
        repo.historyPage(page = 0)
        repo.historyPage(page = 1)
        assertEquals(2, gateway.scrobbleCalls)

        now += ViewerCachePolicy.HISTORY_TTL_MS + 1
        gateway.scrobblesHandler = { _, _ -> MalojaResult.NetworkError(IOException("offline")) }

        val page0 = repo.historyPage(page = 0)
        val page1 = repo.historyPage(page = 1)

        assertTrue(page0 is ViewerResult.Success)
        assertTrue(page1 is ViewerResult.Success)
        assertEquals(0L, (page0 as ViewerResult.Success).data.list.single().time)
        assertEquals(1L, (page1 as ViewerResult.Success).data.list.single().time)
        assertTrue(page0.offline)
        assertTrue(page1.offline)
        assertTrue(page0.fromCache)
        assertTrue(page1.fromCache)
    }

    @Test
    fun requestStartedBeforeCacheClearRetriesAgainstCurrentGateway() = runTest {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        gateway.pulseResult = MalojaResult.Success(pulse(8))
        gateway.pulseHook = {
            if (gateway.pulseCalls == 1) {
                started.complete(Unit)
                release.await()
            }
        }
        val repo = repository()

        val pending = async { repo.pulse(forceRefresh = true) }
        started.await()
        cache.clear()
        gateway.pulseResult = MalojaResult.Success(pulse(6))
        release.complete(Unit)
        val result = pending.await()

        assertTrue(result is ViewerResult.Success)
        assertEquals(6, (result as ViewerResult.Success).data.list.single().scrobbles)
        assertEquals(2, gateway.pulseCalls)
        val cached = cache.get(ViewerCacheKeys.pulse("thisyear", "month"), PulseResponse.serializer())
        assertEquals(6, cached!!.data.list.single().scrobbles)
    }

    @Test
    fun repeatedCacheClearReturnsFailureInsteadOfStaleSuccess() = runTest {
        gateway.pulseResult = MalojaResult.Success(pulse(9))
        gateway.pulseHook = {
            cache.clear()
        }

        val result = repository().pulse(forceRefresh = true)

        assertTrue(result is ViewerResult.Failure)
        assertEquals(ViewerError.Stale, (result as ViewerResult.Failure).error)
        assertEquals(2, gateway.pulseCalls)
    }

    @Test
    fun requestStartedBeforeInvalidateDataDoesNotWriteBackOldData() = runTest {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        gateway.pulseResult = MalojaResult.Success(pulse(8))
        gateway.pulseHook = {
            if (gateway.pulseCalls == 1) {
                started.complete(Unit)
                release.await()
            }
        }
        val repo = repository()

        val pending = async { repo.pulse(forceRefresh = true) }
        started.await()
        cache.invalidateData()
        gateway.pulseResult = MalojaResult.Success(pulse(6))
        release.complete(Unit)
        val result = pending.await()

        assertTrue(result is ViewerResult.Success)
        assertEquals(6, (result as ViewerResult.Success).data.list.single().scrobbles)
        assertEquals(2, gateway.pulseCalls)
        val cached = cache.get(ViewerCacheKeys.pulse("thisyear", "month"), PulseResponse.serializer())
        assertEquals(6, cached!!.data.list.single().scrobbles)
    }

    @Test
    fun requestStartedAfterCacheClearCanWriteCache() = runTest {
        gateway.pulseResult = MalojaResult.Success(pulse(5))
        cache.clear()

        repository().pulse(forceRefresh = true)

        val cached = cache.get(ViewerCacheKeys.pulse("thisyear", "month"), PulseResponse.serializer())
        assertEquals(5, cached!!.data.list.single().scrobbles)
    }

    @Test
    fun typedPulseForwardsQueryAndCachesDistinctKeysPerFilterAndSeparate() = runTest {
        val repo = repository()
        val query = PulseQuery(
            from = "2025/01/01",
            until = "2025/12/31",
            inRange = "2025",
            step = "week",
            stepN = 2,
            trail = 2,
            cumulative = true,
            filter = EntityFilter.Artist("Ado", associated = true),
            associated = false,
            separate = true,
            page = 1,
            perpage = 10,
        )
        val otherFilter = query.copy(filter = EntityFilter.Artist("Ado", associated = false))
        val otherSeparate = query.copy(separate = false)
        val otherPage = query.copy(page = 2)

        assertTrue(repo.pulse(query) is ViewerResult.Success)
        assertEquals(query, gateway.lastPulseQuery)
        assertEquals(1, gateway.pulseQueryCalls)

        repo.pulse(query)
        assertEquals(1, gateway.pulseQueryCalls)

        repo.pulse(otherFilter)
        repo.pulse(otherSeparate)
        repo.pulse(otherPage)
        assertEquals(4, gateway.pulseQueryCalls)

        assertNotNull(cache.get(ViewerCacheKeys.pulse(query), PulseResponse.serializer()))
        assertNotNull(cache.get(ViewerCacheKeys.pulse(otherFilter), PulseResponse.serializer()))
        assertNotNull(cache.get(ViewerCacheKeys.pulse(otherSeparate), PulseResponse.serializer()))
        assertNotNull(cache.get(ViewerCacheKeys.pulse(otherPage), PulseResponse.serializer()))
        assertEquals(
            4,
            setOf(
                ViewerCacheKeys.pulse(query),
                ViewerCacheKeys.pulse(otherFilter),
                ViewerCacheKeys.pulse(otherSeparate),
                ViewerCacheKeys.pulse(otherPage),
            ).size,
        )
    }

    @Test
    fun typedPerformanceForwardsAllFieldsAndCachesByQuery() = runTest {
        val repo = repository()
        val query = PerformanceQuery(
            from = "2025/01/01",
            until = "2025/12/31",
            inRange = "2025",
            step = "month",
            stepN = 1,
            trail = 3,
            cumulative = false,
            filter = EntityFilter.Album(listOf("Artist A", "Artist B"), "Disc"),
            associated = true,
            separate = true,
        )

        assertTrue(repo.performance(query) is ViewerResult.Success)
        assertEquals(query, gateway.lastPerformanceQuery)
        assertEquals(1, gateway.performanceCalls)
        assertNotNull(cache.get(ViewerCacheKeys.performance(query), PerformanceResponse.serializer()))

        repo.performance(query)
        assertEquals(1, gateway.performanceCalls)
    }

    @Test
    fun typedTopHistoryForwardsEntityAndQueryAndUsesDistinctKeys() = runTest {
        val repo = repository()
        val query = TopHistoryQuery(
            from = "2024/01/01",
            until = "2026/12/31",
            inRange = "2026",
            step = "week",
            stepN = 2,
            trail = 2,
            cumulative = true,
            separate = true,
            page = 2,
            perpage = 50,
        )

        repo.topArtists(query)
        repo.topTracks(query)
        repo.topAlbums(query)
        assertEquals(
            listOf(
                TopHistoryEntity.ARTISTS to query,
                TopHistoryEntity.TRACKS to query,
                TopHistoryEntity.ALBUMS to query,
            ),
            gateway.topCalls,
        )

        repo.topArtists(query.copy(page = 3))
        repo.topTracks(query.copy(separate = false))
        assertEquals(5, gateway.topCalls.size)

        assertNotNull(cache.get(ViewerCacheKeys.top(TopHistoryEntity.ARTISTS, query), TopArtistsResponse.serializer()))
        assertNotNull(cache.get(ViewerCacheKeys.top(TopHistoryEntity.TRACKS, query), TopTracksResponse.serializer()))
        assertNotNull(cache.get(ViewerCacheKeys.top(TopHistoryEntity.ALBUMS, query), TopAlbumsResponse.serializer()))
        assertTrue(
            ViewerCacheKeys.top(TopHistoryEntity.ARTISTS, query) !=
                ViewerCacheKeys.top(TopHistoryEntity.ARTISTS, query.copy(page = 3)),
        )
        assertTrue(
            ViewerCacheKeys.top(TopHistoryEntity.TRACKS, query) !=
                ViewerCacheKeys.top(TopHistoryEntity.TRACKS, query.copy(separate = false)),
        )
    }

    @Test
    fun typedSearchForwardsMaxAndCachesDistinctKeys() = runTest {
        val repo = repository()

        assertTrue(repo.search("Ado", 8) is ViewerResult.Success)
        assertEquals(listOf("Ado" to 8), gateway.searchCalls)
        assertTrue(repo.search("Ado", 8) is ViewerResult.Success)
        assertEquals(1, gateway.searchCalls.size)

        assertTrue(repo.search("Ado", 5) is ViewerResult.Success)
        assertTrue(repo.search("Giga", 8) is ViewerResult.Success)
        assertEquals(3, gateway.searchCalls.size)

        val query = "Ado"
        assertNotNull(cache.get(ViewerCacheKeys.search(query, 8), SearchResponse.serializer()))
        assertNotNull(cache.get(ViewerCacheKeys.search(query, 5), SearchResponse.serializer()))
        assertTrue(ViewerCacheKeys.search(query, 8) != ViewerCacheKeys.search(query, 5))
    }

    @Test
    fun typedScrobblesAndCountForwardFiltersAndUseDistinctKeys() = runTest {
        val repo = repository()
        val scrobblesQuery = ScrobblesQuery(
            page = 2,
            perpage = 10,
            inRange = "2026/W01",
            filter = EntityFilter.Track(listOf("Ado", "Giga"), "Song"),
            associated = true,
            reverse = true,
        )

        assertTrue(repo.scrobbles(scrobblesQuery) is ViewerResult.Success)
        assertEquals(scrobblesQuery, gateway.lastScrobblesQuery)
        assertNotNull(
            cache.get(ViewerCacheKeys.scrobbles(scrobblesQuery), ScrobblesResponse.serializer()),
        )
        assertTrue(
            ViewerCacheKeys.scrobbles(scrobblesQuery) !=
                ViewerCacheKeys.scrobbles(scrobblesQuery.copy(reverse = false)),
        )

        val countQuery = ScrobblesQuery(
            inRange = "2026",
            filter = EntityFilter.Artist("Ado"),
            associated = false,
        )
        assertTrue(repo.numScrobbles(countQuery) is ViewerResult.Success)
        assertEquals(countQuery, gateway.lastNumScrobblesQuery)
        assertNotNull(
            cache.get(ViewerCacheKeys.numScrobbles(countQuery), NumScrobblesResponse.serializer()),
        )
    }

    @Test
    fun typedChartsForwardQueryFiltersAndUseDistinctKeys() = runTest {
        val repo = repository()
        val artistsQuery = ChartQuery(inRange = "2026", separate = true)
        val albumsQuery = ChartQuery(
            inRange = "2026",
            separate = false,
            filter = EntityFilter.Artist("Ado", associated = true),
        )
        val tracksQuery = ChartQuery(
            inRange = "2026",
            filter = EntityFilter.Album(listOf("Ado"), "Disc"),
        )

        repo.chartArtists(artistsQuery)
        repo.chartAlbums(albumsQuery)
        repo.chartTracks(tracksQuery)

        assertEquals(artistsQuery, gateway.lastChartArtistsQuery)
        assertEquals(albumsQuery, gateway.lastChartAlbumsQuery)
        assertEquals(tracksQuery, gateway.lastChartTracksQuery)
        assertNotNull(
            cache.get(ViewerCacheKeys.chartArtists(artistsQuery), ChartsArtistsResponse.serializer()),
        )
        assertNotNull(
            cache.get(ViewerCacheKeys.chartAlbums(albumsQuery), ChartsAlbumsResponse.serializer()),
        )
        assertNotNull(
            cache.get(ViewerCacheKeys.chartTracks(tracksQuery), ChartsTracksResponse.serializer()),
        )
        assertTrue(
            ViewerCacheKeys.chartArtists(artistsQuery) !=
                ViewerCacheKeys.chartArtists(artistsQuery.copy(separate = false)),
        )
        assertTrue(
            ViewerCacheKeys.chartAlbums(albumsQuery) !=
                ViewerCacheKeys.chartAlbums(albumsQuery.copy(filter = EntityFilter.Artist("Other"))),
        )
    }

    private class FakeGateway : ViewerGateway {
        var pulseResult: MalojaResult<PulseResponse> =
            MalojaResult.Success(PulseResponse())
        var pulseHook: (suspend () -> Unit)? = null
        var artistsResult: MalojaResult<ChartsArtistsResponse> =
            MalojaResult.Success(ChartsArtistsResponse())
        var albumsResult: MalojaResult<ChartsAlbumsResponse> =
            MalojaResult.Success(ChartsAlbumsResponse())
        var tracksResult: MalojaResult<ChartsTracksResponse> =
            MalojaResult.Success(ChartsTracksResponse())
        var scrobblesHandler: suspend (Int, Int) -> MalojaResult<ScrobblesResponse> =
            { _, _ -> MalojaResult.Success(ScrobblesResponse()) }

        var pulseCalls = 0
        var pulseQueryCalls = 0
        var performanceCalls = 0
        var scrobbleCalls = 0
        var lastArtist: String? = null
        var lastTitle: String? = null
        var lastPulseQuery: PulseQuery? = null
        var lastPerformanceQuery: PerformanceQuery? = null
        val topCalls = mutableListOf<Pair<TopHistoryEntity, TopHistoryQuery>>()
        val searchCalls = mutableListOf<Pair<String, Int>>()
        var lastScrobblesQuery: ScrobblesQuery? = null
        var lastNumScrobblesQuery: ScrobblesQuery? = null
        var lastChartArtistsQuery: ChartQuery? = null
        var lastChartAlbumsQuery: ChartQuery? = null
        var lastChartTracksQuery: ChartQuery? = null

        override suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse> {
            pulseCalls += 1
            pulseHook?.invoke()
            return pulseResult
        }

        override suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse> =
            artistsResult

        override suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse> =
            albumsResult

        override suspend fun chartTracks(inRange: String?): MalojaResult<ChartsTracksResponse> =
            tracksResult

        override suspend fun scrobbles(
            page: Int,
            perpage: Int,
            artist: String?,
            title: String?,
        ): MalojaResult<ScrobblesResponse> {
            scrobbleCalls += 1
            lastArtist = artist
            lastTitle = title
            return scrobblesHandler(page, perpage)
        }

        override suspend fun artistInfo(artist: String): MalojaResult<dev.elogisss.majoscrobbler.maloja.ArtistInfo> =
            MalojaResult.Success(dev.elogisss.majoscrobbler.maloja.ArtistInfo(artist = artist))

        override suspend fun trackInfo(
            trackArtists: List<String>,
            title: String,
        ): MalojaResult<dev.elogisss.majoscrobbler.maloja.TrackInfo> =
            MalojaResult.Success(dev.elogisss.majoscrobbler.maloja.TrackInfo())

        override suspend fun albumInfo(
            albumArtists: List<String>,
            albumTitle: String,
        ): MalojaResult<dev.elogisss.majoscrobbler.maloja.AlbumInfo> =
            MalojaResult.Success(dev.elogisss.majoscrobbler.maloja.AlbumInfo())

        override suspend fun resolveImage(
            type: dev.elogisss.majoscrobbler.maloja.ImageType,
            id: Long,
        ): ImageResolution = ImageResolution.Placeholder

        override suspend fun pulse(query: PulseQuery): MalojaResult<PulseResponse> {
            pulseQueryCalls += 1
            lastPulseQuery = query
            return MalojaResult.Success(PulseResponse())
        }

        override suspend fun performance(query: PerformanceQuery): MalojaResult<PerformanceResponse> {
            performanceCalls += 1
            lastPerformanceQuery = query
            return MalojaResult.Success(PerformanceResponse())
        }

        override suspend fun topArtists(query: TopHistoryQuery): MalojaResult<TopArtistsResponse> {
            topCalls += TopHistoryEntity.ARTISTS to query
            return MalojaResult.Success(TopArtistsResponse())
        }

        override suspend fun topTracks(query: TopHistoryQuery): MalojaResult<TopTracksResponse> {
            topCalls += TopHistoryEntity.TRACKS to query
            return MalojaResult.Success(TopTracksResponse())
        }

        override suspend fun topAlbums(query: TopHistoryQuery): MalojaResult<TopAlbumsResponse> {
            topCalls += TopHistoryEntity.ALBUMS to query
            return MalojaResult.Success(TopAlbumsResponse())
        }

        override suspend fun search(query: String, max: Int): MalojaResult<SearchResponse> {
            searchCalls += query to max
            return MalojaResult.Success(SearchResponse())
        }

        override suspend fun scrobbles(query: ScrobblesQuery): MalojaResult<ScrobblesResponse> {
            lastScrobblesQuery = query
            return MalojaResult.Success(ScrobblesResponse())
        }

        override suspend fun numScrobbles(query: ScrobblesQuery): MalojaResult<NumScrobblesResponse> {
            lastNumScrobblesQuery = query
            return MalojaResult.Success(NumScrobblesResponse())
        }

        override suspend fun chartArtists(query: ChartQuery): MalojaResult<ChartsArtistsResponse> {
            lastChartArtistsQuery = query
            return MalojaResult.Success(ChartsArtistsResponse())
        }

        override suspend fun chartAlbums(query: ChartQuery): MalojaResult<ChartsAlbumsResponse> {
            lastChartAlbumsQuery = query
            return MalojaResult.Success(ChartsAlbumsResponse())
        }

        override suspend fun chartTracks(query: ChartQuery): MalojaResult<ChartsTracksResponse> {
            lastChartTracksQuery = query
            return MalojaResult.Success(ChartsTracksResponse())
        }
    }
}
