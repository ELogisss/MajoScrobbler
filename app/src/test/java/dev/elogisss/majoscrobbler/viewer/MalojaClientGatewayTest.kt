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
    fun networkFailureIsTypedNetworkError() = runTest {
        val base = baseUrl
        server.shutdown()

        val result = MalojaClientGateway(MalojaClient(baseUrl = base, apiKey = null))
            .chartAlbums("thisweek")

        assertTrue(result is MalojaResult.NetworkError)
    }
}
