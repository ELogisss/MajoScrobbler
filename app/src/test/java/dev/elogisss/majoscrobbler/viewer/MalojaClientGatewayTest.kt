package dev.elogisss.majoscrobbler.viewer

import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaClient
import dev.elogisss.majoscrobbler.maloja.MalojaImages
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MalojaClientGatewayTest {
    private lateinit var server: MockWebServer
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        baseUrl = server.url("/").toString().trimEnd('/')
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun gateway(): MalojaClientGateway =
        MalojaClientGateway(MalojaClient(baseUrl = baseUrl, apiKey = null, okHttpClient = okHttpClient()))

    private fun okHttpClient() = okhttp3.OkHttpClient.Builder().build()

    private fun resource(file: String): String =
        checkNotNull(javaClass.classLoader?.getResource("fixtures/$file")) {
            "Missing fixture: $file"
        }.readText()

    private fun enqueueJson(file: String, code: Int = 200) {
        server.enqueue(
            MockResponse()
                .setResponseCode(code)
                .setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody(resource(file)),
        )
    }

    private fun enqueueJsonBody(body: String, code: Int = 200) {
        server.enqueue(
            MockResponse()
                .setResponseCode(code)
                .setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody(body),
        )
    }

    @Test
    fun scrobblesSuccessSendsPaginationWithoutApiKey() = runTest {
        enqueueJson("scrobbles_page0.json")

        val result = gateway().scrobbles(page = 0, perpage = 1)

        assertTrue(result is MalojaResult.Success)
        val response = (result as MalojaResult.Success).value
        assertEquals(1, response.list.size)
        assertEquals("API Spike Probe", response.list.single().track.title)
        val request = server.takeRequest()
        assertEquals("/apis/mlj_1/scrobbles", request.requestUrl?.encodedPath)
        assertEquals("0", request.requestUrl?.queryParameter("page"))
        assertEquals("1", request.requestUrl?.queryParameter("perpage"))
        assertNull(request.requestUrl?.queryParameter("key"))
    }

    @Test
    fun chartAndPulseSuccess() = runTest {
        enqueueJson("charts_artists.json")
        val artists = gateway().chartArtists("2001")
        assertTrue(artists is MalojaResult.Success)
        assertEquals("MajoScrobbler H0 Test", (artists as MalojaResult.Success).value.list.single().artist)
        val artistsRequest = server.takeRequest()
        assertEquals("2001", artistsRequest.requestUrl?.queryParameter("in"))

        enqueueJson("pulse.json")
        val pulse = gateway().pulse("2001", "month")
        assertTrue(pulse is MalojaResult.Success)
        assertEquals(2, (pulse as MalojaResult.Success).value.list.size)
        val pulseRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/pulse", pulseRequest.requestUrl?.encodedPath)
        assertEquals("2001", pulseRequest.requestUrl?.queryParameter("in"))
        assertEquals("month", pulseRequest.requestUrl?.queryParameter("step"))
    }

    @Test
    fun artistTrackAndAlbumInfoDelegateToClient() = runTest {
        enqueueJson("artistinfo.json")
        val artist = gateway().artistInfo("MajoScrobbler H0 Test")
        assertTrue(artist is MalojaResult.Success)
        assertEquals(688L, (artist as MalojaResult.Success).value.id)
        assertEquals(
            "MajoScrobbler H0 Test",
            server.takeRequest().requestUrl?.queryParameter("artist"),
        )

        enqueueJson("trackinfo.json")
        val track = gateway().trackInfo(listOf("Artist A", "Artist B"), "Song")
        assertTrue(track is MalojaResult.Success)
        val trackRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/trackinfo", trackRequest.requestUrl?.encodedPath)
        assertEquals(listOf("Artist A", "Artist B"), trackRequest.requestUrl?.queryParameterValues("trackartist"))
        assertEquals("Song", trackRequest.requestUrl?.queryParameter("title"))

        enqueueJson("albuminfo.json")
        val album = gateway().albumInfo(listOf("Album Artist"), "Album")
        assertTrue(album is MalojaResult.Success)
        val albumRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/albuminfo", albumRequest.requestUrl?.encodedPath)
        assertEquals(listOf("Album Artist"), albumRequest.requestUrl?.queryParameterValues("albumartist"))
        assertEquals("Album", albumRequest.requestUrl?.queryParameter("albumtitle"))
    }

    @Test
    fun resolveImageFollowsOnlySameHostAndReturnsPlaceholderForExternalRedirect() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(307)
                .setHeader("Location", "https://external.invalid/image.png"),
        )

        val result = gateway().resolveImage(ImageType.ARTIST, 688L)

        assertEquals(ImageResolution.Placeholder, result)
        assertEquals(1, server.requestCount)
        val request = server.takeRequest()
        assertEquals("/image", request.requestUrl?.encodedPath)
        assertEquals("688", request.requestUrl?.queryParameter("artist_id"))
    }

    @Test
    fun resolveImageKeepsBaseOriginWhenLocationUsesOtherSchemeOrPort() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(307)
                .setHeader("Location", "https://${server.hostName}:443/cacheimages/uuid-same-origin"),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/png")
                .setBody("synthetic-image-bytes"),
        )

        val result = gateway().resolveImage(ImageType.ARTIST, 688L)

        assertEquals(
            ImageResolution.Url(
                server.url("/cacheimages/uuid-same-origin").toString(),
                fromCache = false,
            ),
            result,
        )
        assertEquals(2, server.requestCount)
        assertEquals("/image", server.takeRequest().requestUrl?.encodedPath)
        assertEquals("/cacheimages/uuid-same-origin", server.takeRequest().requestUrl?.encodedPath)
    }

    @Test
    fun resolveImageRetries202AndFollowsSameHostRedirect() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(202)
                .setHeader("Retry-After", "0")
                .setBody(""),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(307)
                .setHeader("Location", "/cacheimages/uuid-final"),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/png")
                .setBody("synthetic-image-bytes"),
        )

        val result = gateway().resolveImage(ImageType.TRACK, 1008L)

        assertEquals(
            ImageResolution.Url(
                server.url("/cacheimages/uuid-final").toString(),
                fromCache = false,
            ),
            result,
        )
        assertEquals(3, server.requestCount)
    }

    @Test
    fun server500IsTypedApiError() = runTest {
        enqueueJson("error_500.json", code = 500)

        val result = gateway().scrobbles(page = 0, perpage = 25)

        assertTrue(result is MalojaResult.ApiError)
        val error: MalojaApiError = (result as MalojaResult.ApiError).error
        assertEquals(500, error.statusCode)
        assertEquals("unknown_error", error.type)
    }

    @Test
    fun typedPulseForwardsTimeRangeStepsAndEntityFilters() = runTest {
        enqueueJson("pulse.json")
        val artistResult = gateway().pulse(
            PulseQuery(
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
            ),
        )
        assertTrue(artistResult is MalojaResult.Success)
        val artistRequest = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/pulse", artistRequest?.encodedPath)
        assertEquals("2025/01/01", artistRequest?.queryParameter("from"))
        assertEquals("2025/12/31", artistRequest?.queryParameter("until"))
        assertEquals("2025", artistRequest?.queryParameter("in"))
        assertEquals("Ado", artistRequest?.queryParameter("artist"))
        assertEquals("yes", artistRequest?.queryParameter("associated"))
        assertEquals("week", artistRequest?.queryParameter("step"))
        assertEquals("2", artistRequest?.queryParameter("stepn"))
        assertEquals("2", artistRequest?.queryParameter("trail"))
        assertEquals("yes", artistRequest?.queryParameter("cumulative"))
        assertEquals("1", artistRequest?.queryParameter("page"))
        assertEquals("10", artistRequest?.queryParameter("perpage"))
        assertNull(artistRequest?.queryParameter("trackartist"))
        assertNull(artistRequest?.queryParameter("albumtitle"))

        enqueueJson("pulse.json")
        val trackResult = gateway().pulse(
            PulseQuery(
                filter = EntityFilter.Track(listOf("Ado", "Giga"), "Song"),
                associated = true,
            ),
        )
        assertTrue(trackResult is MalojaResult.Success)
        val trackRequest = server.takeRequest().requestUrl
        assertNull(trackRequest?.queryParameter("artist"))
        assertEquals(listOf("Ado", "Giga"), trackRequest?.queryParameterValues("trackartist"))
        assertEquals("Song", trackRequest?.queryParameter("title"))
        assertEquals("yes", trackRequest?.queryParameter("associated"))

        enqueueJson("pulse.json")
        val albumResult = gateway().pulse(
            PulseQuery(filter = EntityFilter.Album(listOf("Artist A"), "Disc")),
        )
        assertTrue(albumResult is MalojaResult.Success)
        val albumRequest = server.takeRequest().requestUrl
        assertEquals(listOf("Artist A"), albumRequest?.queryParameterValues("albumartist"))
        assertEquals("Disc", albumRequest?.queryParameter("albumtitle"))
        assertNull(albumRequest?.queryParameter("artist"))
    }

    @Test
    fun typedPerformanceForwardsFiltersSeparateAndRange() = runTest {
        enqueueJsonBody("""{"status":"ok","list":[]}""")

        val result = gateway().performance(
            PerformanceQuery(
                from = "2025/01/01",
                until = "2025/12/31",
                inRange = "2025",
                step = "month",
                stepN = 3,
                trail = 3,
                cumulative = false,
                filter = EntityFilter.Album(listOf("Artist A", "Artist B"), "Disc"),
                associated = true,
                separate = true,
            ),
        )

        assertTrue(result is MalojaResult.Success)
        val request = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/performance", request?.encodedPath)
        assertEquals("2025/01/01", request?.queryParameter("from"))
        assertEquals("2025/12/31", request?.queryParameter("until"))
        assertEquals("2025", request?.queryParameter("in"))
        assertEquals(listOf("Artist A", "Artist B"), request?.queryParameterValues("albumartist"))
        assertEquals("Disc", request?.queryParameter("albumtitle"))
        assertEquals("yes", request?.queryParameter("associated"))
        assertEquals("month", request?.queryParameter("step"))
        assertEquals("3", request?.queryParameter("stepn"))
        assertEquals("3", request?.queryParameter("trail"))
        assertEquals("no", request?.queryParameter("cumulative"))
        assertEquals("yes", request?.queryParameter("separate"))
    }

    @Test
    fun typedTopHistoryForwardsQueryParamsToEachEndpoint() = runTest {
        val query = TopHistoryQuery(
            from = "2024/01/01",
            until = "2026/12/31",
            inRange = "2026",
            step = "week",
            stepN = 2,
            trail = 2,
            cumulative = true,
            separate = true,
            page = 1,
            perpage = 20,
        )

        enqueueJsonBody("""{"status":"ok","list":[]}""")
        assertTrue(gateway().topArtists(query) is MalojaResult.Success)
        val artists = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/top/artists", artists?.encodedPath)
        assertEquals("2024/01/01", artists?.queryParameter("from"))
        assertEquals("2026/12/31", artists?.queryParameter("until"))
        assertEquals("2026", artists?.queryParameter("in"))
        assertEquals("week", artists?.queryParameter("step"))
        assertEquals("2", artists?.queryParameter("stepn"))
        assertEquals("2", artists?.queryParameter("trail"))
        assertEquals("yes", artists?.queryParameter("cumulative"))
        assertEquals("yes", artists?.queryParameter("separate"))
        assertEquals("1", artists?.queryParameter("page"))
        assertEquals("20", artists?.queryParameter("perpage"))

        enqueueJsonBody("""{"status":"ok","list":[]}""")
        assertTrue(gateway().topTracks(query) is MalojaResult.Success)
        val tracks = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/top/tracks", tracks?.encodedPath)
        assertEquals("2026", tracks?.queryParameter("in"))
        assertEquals("yes", tracks?.queryParameter("cumulative"))
        assertEquals("1", tracks?.queryParameter("page"))
        assertEquals("20", tracks?.queryParameter("perpage"))

        enqueueJsonBody("""{"status":"ok","list":[]}""")
        assertTrue(gateway().topAlbums(query) is MalojaResult.Success)
        val albums = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/top/albums", albums?.encodedPath)
        assertEquals("2026", albums?.queryParameter("in"))
        assertEquals("2", albums?.queryParameter("trail"))
    }

    @Test
    fun typedSearchForwardsQueryAndMax() = runTest {
        enqueueJsonBody("""{"status":"ok","artists":[],"tracks":[],"albums":[]}""")

        val result = gateway().search("Ado", 8)

        assertTrue(result is MalojaResult.Success)
        val request = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/search", request?.encodedPath)
        assertEquals("Ado", request?.queryParameter("query"))
        assertEquals("8", request?.queryParameter("max"))
    }

    @Test
    fun typedScrobblesAndNumScrobblesForwardFiltersAndFlags() = runTest {
        enqueueJson("scrobbles_page0.json")
        val scrobblesResult = gateway().scrobbles(
            ScrobblesQuery(
                page = 1,
                perpage = 10,
                inRange = "2026",
                filter = EntityFilter.Track(listOf("Ado", "Giga"), "Song"),
                associated = true,
                reverse = true,
            ),
        )
        assertTrue(scrobblesResult is MalojaResult.Success)
        val scrobblesRequest = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/scrobbles", scrobblesRequest?.encodedPath)
        assertEquals("1", scrobblesRequest?.queryParameter("page"))
        assertEquals("10", scrobblesRequest?.queryParameter("perpage"))
        assertEquals("2026", scrobblesRequest?.queryParameter("in"))
        assertNull(scrobblesRequest?.queryParameter("artist"))
        assertEquals(listOf("Ado", "Giga"), scrobblesRequest?.queryParameterValues("trackartist"))
        assertEquals("Song", scrobblesRequest?.queryParameter("title"))
        assertEquals("yes", scrobblesRequest?.queryParameter("associated"))
        assertEquals("yes", scrobblesRequest?.queryParameter("reverse"))

        enqueueJsonBody("""{"status":"ok","amount":7}""")
        val countResult = gateway().numScrobbles(
            ScrobblesQuery(
                inRange = "2026",
                filter = EntityFilter.Artist("Ado", associated = false),
                associated = true,
                reverse = true,
            ),
        )
        assertTrue(countResult is MalojaResult.Success)
        assertEquals(7, (countResult as MalojaResult.Success).value.amount)
        val countRequest = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/numscrobbles", countRequest?.encodedPath)
        assertEquals("2026", countRequest?.queryParameter("in"))
        assertEquals("Ado", countRequest?.queryParameter("artist"))
        assertEquals("no", countRequest?.queryParameter("associated"))
        assertNull(countRequest?.queryParameter("page"))
        assertNull(countRequest?.queryParameter("reverse"))
    }

    @Test
    fun combinedArtistsChartOmitsSeparateParameter() = runTest {
        val chartGateway = gateway()
        enqueueJson("charts_artists.json")
        assertTrue(
            chartGateway.chartArtists(
                ChartQuery(inRange = "2026", separate = false),
            ) is MalojaResult.Success,
        )
        val artistsRequest = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/charts/artists", artistsRequest?.encodedPath)
        assertEquals("2026", artistsRequest?.queryParameter("in"))
        assertNull(artistsRequest?.queryParameter("separate"))
    }

    @Test
    fun typedChartsForwardCompatibleFiltersAndSeparate() = runTest {
        val chartGateway = gateway()

        enqueueJson("charts_artists.json")
        assertTrue(
            chartGateway.chartArtists(ChartQuery(inRange = "2026", separate = true)) is MalojaResult.Success,
        )
        val artistsRequest = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/charts/artists", artistsRequest?.encodedPath)
        assertEquals("2026", artistsRequest?.queryParameter("in"))
        assertEquals("yes", artistsRequest?.queryParameter("separate"))

        enqueueJson("charts_albums.json")
        assertTrue(
            chartGateway.chartAlbums(
                ChartQuery(
                    inRange = "2026",
                    separate = true,
                    filter = EntityFilter.Artist("Ado", associated = false),
                ),
            ) is MalojaResult.Success,
        )
        val albumsRequest = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/charts/albums", albumsRequest?.encodedPath)
        assertEquals("2026", albumsRequest?.queryParameter("in"))
        assertEquals("Ado", albumsRequest?.queryParameter("artist"))
        assertEquals("no", albumsRequest?.queryParameter("associated"))

        enqueueJson("charts_tracks.json")
        assertTrue(
            chartGateway.chartTracks(
                ChartQuery(
                    inRange = "2026",
                    filter = EntityFilter.Album(listOf("Artist A", "Artist B"), "Disc"),
                ),
            ) is MalojaResult.Success,
        )
        val albumTracksRequest = server.takeRequest().requestUrl
        assertEquals("/apis/mlj_1/charts/tracks", albumTracksRequest?.encodedPath)
        assertEquals("2026", albumTracksRequest?.queryParameter("in"))
        assertEquals(
            listOf("Artist A", "Artist B"),
            albumTracksRequest?.queryParameterValues("albumartist"),
        )
        assertEquals("Disc", albumTracksRequest?.queryParameter("albumtitle"))
        assertNull(albumTracksRequest?.queryParameter("artist"))

        enqueueJson("charts_tracks.json")
        assertTrue(
            chartGateway.chartTracks(
                ChartQuery(
                    inRange = "2026",
                    filter = EntityFilter.Artist("Ado", associated = true),
                ),
            ) is MalojaResult.Success,
        )
        val artistTracksRequest = server.takeRequest().requestUrl
        assertEquals("Ado", artistTracksRequest?.queryParameter("artist"))
        assertEquals("yes", artistTracksRequest?.queryParameter("associated"))
        assertNull(artistTracksRequest?.queryParameter("albumtitle"))
    }

    @Test
    fun networkFailureIsTypedNetworkError() = runTest {
        val base = baseUrl
        server.shutdown()

        val result = MalojaClientGateway(MalojaClient(baseUrl = base, apiKey = null))
            .chartAlbums("thisweek")

        assertTrue(result is MalojaResult.NetworkError)
    }
}
