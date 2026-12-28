package dev.elogisss.majoscrobbler.maloja

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MalojaClientTest {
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
        server.shutdown()
    }

    private fun client(apiKey: String? = "test-key"): MalojaClient =
        MalojaClient(baseUrl = baseUrl, apiKey = apiKey)

    private fun enqueueJson(file: String, code: Int = 200) {
        server.enqueue(
            MockResponse()
                .setResponseCode(code)
                .setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody(resource(file)),
        )
    }

    private fun resource(file: String): String =
        checkNotNull(javaClass.classLoader?.getResource(file)) { "Missing test resource: $file" }
            .readText()

    @Test
    fun testSuccessSendsKeyAsQueryParameter() = runTest {
        enqueueJson("test_ok.json")

        val result = client().test()

        assertTrue(result is MalojaResult.Success)
        assertEquals("ok", (result as MalojaResult.Success).value.status)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/apis/mlj_1/test", request.requestUrl?.encodedPath)
        assertEquals("test-key", request.requestUrl?.queryParameter("key"))
    }

    @Test
    fun testWrongKeyIsTypedApiError() = runTest {
        enqueueJson("test_forbidden.json", code = 403)

        val result = client().test()

        assertTrue(result is MalojaResult.ApiError)
        val error = (result as MalojaResult.ApiError).error
        assertEquals(403, error.statusCode)
        assertEquals("Wrong API key", error.desc)
    }

    @Test
    fun serverInfoParsesResponse() = runTest {
        enqueueJson("serverinfo.json")

        val result = client().serverInfo()

        assertTrue(result is MalojaResult.Success)
        val info = (result as MalojaResult.Success).value
        assertEquals("<NOMBRE>", info.name)
        assertEquals(listOf("3", "2", "12"), info.version)
        assertEquals("3.2.12", info.versionString)
        assertTrue(info.dbStatus.healthy == true)
        assertTrue(info.dbStatus.rebuildInProgress == false)
        assertTrue(info.dbStatus.complete == true)
        assertEquals("/apis/mlj_1/serverinfo", server.takeRequest().requestUrl?.encodedPath)
    }

    @Test
    fun scrobblesParsesPaginationAndEmptyNextPage() = runTest {
        enqueueJson("scrobbles_page0.json")
        val first = client().scrobbles(page = 0, perpage = 1, inRange = "2001")

        assertTrue(first is MalojaResult.Success)
        val page = (first as MalojaResult.Success).value
        assertEquals(1, page.list.size)
        val scrobble = page.list.single()
        assertEquals(981173106L, scrobble.time)
        assertEquals("API Spike Probe", scrobble.track.title)
        assertEquals("H0 Test Album", scrobble.track.album?.albumtitle)
        assertEquals(123, scrobble.track.length)
        assertEquals(60, scrobble.duration)
        assertEquals("client:<NOMBRE_DE_KEY>", scrobble.origin)
        assertEquals(0, page.pagination?.page)
        assertEquals(1, page.pagination?.perpage)
        assertEquals(
            "/apis/mlj_1/scrobbles?in=2001&page=1&perpage=1",
            page.pagination?.nextPage,
        )
        assertNull(page.pagination?.prevPage)

        val firstRequest = server.takeRequest()
        assertEquals("0", firstRequest.requestUrl?.queryParameter("page"))
        assertEquals("1", firstRequest.requestUrl?.queryParameter("perpage"))
        assertEquals("2001", firstRequest.requestUrl?.queryParameter("in"))

        enqueueJson("scrobbles_page1_empty.json")
        val second = client().scrobbles(page = 1, perpage = 1, inRange = "2001")

        assertTrue(second is MalojaResult.Success)
        val emptyPage = (second as MalojaResult.Success).value
        assertTrue(emptyPage.list.isEmpty())
        assertNull(emptyPage.pagination?.nextPage)
        assertNotNull(emptyPage.pagination?.prevPage)
        assertEquals("1", server.takeRequest().requestUrl?.queryParameter("page"))
    }

    @Test
    fun scrobblesSendsFiltersRangesAndReverse() = runTest {
        enqueueJson("scrobbles_page0.json")

        val result = client().scrobbles(
            from = "2001/02/01",
            until = "2001/02/28",
            artist = "MajoScrobbler H0 Test",
            associated = true,
            trackArtists = listOf("Artist A", "Artist B"),
            title = "API Spike Probe",
            albumArtists = listOf("Album Artist"),
            albumTitle = "H0 Test Album",
            reverse = true,
        )

        assertTrue(result is MalojaResult.Success)
        val request = server.takeRequest()
        val url = checkNotNull(request.requestUrl)
        assertEquals("2001/02/01", url.queryParameter("from"))
        assertEquals("2001/02/28", url.queryParameter("until"))
        assertEquals("MajoScrobbler H0 Test", url.queryParameter("artist"))
        assertEquals("yes", url.queryParameter("associated"))
        assertEquals(listOf("Artist A", "Artist B"), url.queryParameterValues("trackartist"))
        assertEquals("API Spike Probe", url.queryParameter("title"))
        assertEquals(listOf("Album Artist"), url.queryParameterValues("albumartist"))
        assertEquals("H0 Test Album", url.queryParameter("albumtitle"))
        assertEquals("yes", url.queryParameter("reverse"))
    }

    @Test
    fun scrobblesToleratesUnknownFieldsAndNullOptionals() = runTest {
        enqueueJson("scrobbles_unknown_fields.json")

        val result = client().scrobbles(inRange = "2001")

        assertTrue(result is MalojaResult.Success)
        val response = (result as MalojaResult.Success).value
        val scrobble = response.list.single()
        assertEquals("API Spike Probe", scrobble.track.title)
        assertNull(scrobble.track.album)
        assertNull(scrobble.track.length)
        assertNull(scrobble.duration)
        assertNull(response.pagination)
    }

    @Test
    fun numScrobblesParsesAmountAndSendsFilters() = runTest {
        enqueueJson("numscrobbles.json")

        val result = client().numScrobbles(
            artist = "MajoScrobbler H0 Test",
            inRange = "2001",
        )

        assertTrue(result is MalojaResult.Success)
        assertEquals(1, (result as MalojaResult.Success).value.amount)
        val request = server.takeRequest()
        assertEquals("/apis/mlj_1/numscrobbles", request.requestUrl?.encodedPath)
        assertEquals("MajoScrobbler H0 Test", request.requestUrl?.queryParameter("artist"))
        assertEquals("2001", request.requestUrl?.queryParameter("in"))
    }

    @Test
    fun chartsParseArtistsTracksAndAlbums() = runTest {
        enqueueJson("charts_artists.json")
        val artists = client().chartArtists(inRange = "2001")

        assertTrue(artists is MalojaResult.Success)
        val artist = (artists as MalojaResult.Success).value.list.single()
        assertEquals("MajoScrobbler H0 Test", artist.artist)
        assertEquals(688L, artist.artistId)
        assertEquals(1, artist.scrobbles)
        assertEquals(1, artist.realScrobbles)
        assertEquals(1, artist.rank)
        val artistsRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/charts/artists", artistsRequest.requestUrl?.encodedPath)
        assertEquals("2001", artistsRequest.requestUrl?.queryParameter("in"))

        enqueueJson("charts_tracks.json")
        val tracks = client().chartTracks(
            inRange = "2001",
            artist = "MajoScrobbler H0 Test",
            associated = true,
        )

        assertTrue(tracks is MalojaResult.Success)
        val track = (tracks as MalojaResult.Success).value.list.single()
        assertEquals(1008L, track.trackId)
        assertEquals("API Spike Probe", track.track.title)
        assertEquals(1, track.rank)
        val tracksRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/charts/tracks", tracksRequest.requestUrl?.encodedPath)
        assertEquals("2001", tracksRequest.requestUrl?.queryParameter("in"))
        assertEquals("yes", tracksRequest.requestUrl?.queryParameter("associated"))

        enqueueJson("charts_albums.json")
        val albums = client().chartAlbums(inRange = "2001", artist = "MajoScrobbler H0 Test")

        assertTrue(albums is MalojaResult.Success)
        val album = (albums as MalojaResult.Success).value.list.single()
        assertEquals(719L, album.albumId)
        assertEquals("H0 Test Album", album.album.albumtitle)
        assertEquals(1, album.rank)
        val albumsRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/charts/albums", albumsRequest.requestUrl?.encodedPath)
        assertEquals("MajoScrobbler H0 Test", albumsRequest.requestUrl?.queryParameter("artist"))
    }

    @Test
    fun pulseParsesRangesAndSendsStepOptions() = runTest {
        enqueueJson("pulse.json")

        val result = client().pulse(
            inRange = "2001",
            step = "month",
            stepN = 2,
            trail = 1,
            cumulative = true,
            page = 0,
            perpage = 2,
        )

        assertTrue(result is MalojaResult.Success)
        val points = (result as MalojaResult.Success).value.list
        assertEquals(2, points.size)
        assertEquals("January 2001", points[0].range.description)
        assertEquals(0, points[0].scrobbles)
        assertEquals("February 2001", points[1].range.description)
        assertEquals(1, points[1].scrobbles)
        val request = server.takeRequest()
        val url = checkNotNull(request.requestUrl)
        assertEquals("/apis/mlj_1/pulse", url.encodedPath)
        assertEquals("2001", url.queryParameter("in"))
        assertEquals("month", url.queryParameter("step"))
        assertEquals("2", url.queryParameter("stepn"))
        assertEquals("1", url.queryParameter("trail"))
        assertEquals("yes", url.queryParameter("cumulative"))
        assertEquals("0", url.queryParameter("page"))
        assertEquals("2", url.queryParameter("perpage"))
    }

    @Test
    fun artistInfoParsesResponseAndSendsArtist() = runTest {
        enqueueJson("artistinfo.json")

        val result = client().artistInfo("MajoScrobbler H0 Test")

        assertTrue(result is MalojaResult.Success)
        val info = (result as MalojaResult.Success).value
        assertEquals("MajoScrobbler H0 Test", info.artist)
        assertEquals(688L, info.id)
        assertEquals(true, info.isAlbumArtist)
        assertNull(info.position)
        assertNull(info.certification)
        assertEquals(0, info.topweeks)
        val request = server.takeRequest()
        assertEquals("/apis/mlj_1/artistinfo", request.requestUrl?.encodedPath)
        assertEquals("MajoScrobbler H0 Test", request.requestUrl?.queryParameter("artist"))
    }

    @Test
    fun artistInfo404IsTypedApiError() = runTest {
        enqueueJson("artistinfo_404.json", code = 404)

        val result = client().artistInfo("__MajoScrobbler_NoSuch__")

        assertTrue(result is MalojaResult.ApiError)
        val error = (result as MalojaResult.ApiError).error
        assertEquals(404, error.statusCode)
        assertEquals("entity_does_not_exist", error.type)
        assertEquals("This entity does not exist in the database.", error.desc)
    }

    @Test
    fun trackInfoParsesResponseAndRepeatsTrackArtist() = runTest {
        enqueueJson("trackinfo.json")

        val result = client().trackInfo(
            trackArtists = listOf("Artist One", "Artist Two"),
            title = "Track Title",
        )

        assertTrue(result is MalojaResult.Success)
        val info = (result as MalojaResult.Success).value
        assertEquals(123L, info.id)
        assertEquals(12, info.scrobbles)
        assertEquals(34, info.position)
        assertNull(info.track.length)
        val request = server.takeRequest()
        val url = checkNotNull(request.requestUrl)
        assertEquals("/apis/mlj_1/trackinfo", url.encodedPath)
        assertEquals(listOf("Artist One", "Artist Two"), url.queryParameterValues("trackartist"))
        assertEquals("Track Title", url.queryParameter("title"))
    }

    @Test
    fun albumInfoParsesResponseAndRepeatsAlbumArtist() = runTest {
        enqueueJson("albuminfo.json")

        val result = client().albumInfo(
            albumArtists = listOf("Artist One", "Artist Two"),
            albumTitle = "Album Title",
        )

        assertTrue(result is MalojaResult.Success)
        val info = (result as MalojaResult.Success).value
        assertEquals(456L, info.id)
        assertEquals(12, info.scrobbles)
        assertEquals(78, info.position)
        assertEquals("<ÁLBUM>", info.album.albumtitle)
        val request = server.takeRequest()
        val url = checkNotNull(request.requestUrl)
        assertEquals("/apis/mlj_1/albuminfo", url.encodedPath)
        assertEquals(listOf("Artist One", "Artist Two"), url.queryParameterValues("albumartist"))
        assertEquals("Album Title", url.queryParameter("albumtitle"))
    }

    @Test
    fun read500ReturnsTypedErrorForJsonAndHtml() = runTest {
        enqueueJson("error_500.json", code = 500)

        val jsonResult = client().scrobbles(inRange = "banana")

        assertTrue(jsonResult is MalojaResult.ApiError)
        val jsonError = (jsonResult as MalojaResult.ApiError).error
        assertEquals(500, jsonError.statusCode)
        assertEquals("unknown_error", jsonError.type)
        assertEquals("The server has encountered an exception.", jsonError.desc)
        server.takeRequest()

        server.enqueue(
            MockResponse()
                .setResponseCode(500)
                .setHeader("Content-Type", "text/html; charset=UTF-8")
                .setBody("<!DOCTYPE html><html><title>Maloja - Error</title></html>"),
        )

        val htmlResult = client().artistInfo("X")

        assertTrue(htmlResult is MalojaResult.ApiError)
        val htmlError = (htmlResult as MalojaResult.ApiError).error
        assertEquals(500, htmlError.statusCode)
        assertNull(htmlError.type)
        assertEquals("HTTP 500", htmlError.desc)
    }

    @Test
    fun readNetworkDownReturnsTypedError() = runTest {
        val deadServer = MockWebServer()
        deadServer.start()
        val deadUrl = deadServer.url("/").toString().trimEnd('/')
        deadServer.shutdown()
        val shortTimeoutClient = OkHttpClient.Builder()
            .connectTimeout(1, TimeUnit.SECONDS)
            .readTimeout(1, TimeUnit.SECONDS)
            .build()

        val result = MalojaClient(deadUrl, okHttpClient = shortTimeoutClient).test()

        assertTrue(result is MalojaResult.NetworkError)
        assertNotNull((result as MalojaResult.NetworkError).cause)
    }

    @Test
    fun newScrobbleSuccessSendsJsonAndKeyInQuery() = runTest {
        enqueueJson("newscrobble_success.json")

        val result = client().newScrobble(
            artists = listOf("MajoScrobbler H0 Test"),
            title = "API Spike Probe",
            time = 981173106L,
            album = "H0 Test Album",
            albumArtists = listOf("MajoScrobbler H0 Test"),
            duration = 60,
            length = 123,
        )

        assertTrue(result is NewScrobbleResult.Success)
        val response = (result as NewScrobbleResult.Success).response
        assertEquals("success", response.status)
        assertEquals("API Spike Probe", response.track.title)
        assertEquals("Scrobbled API Spike Probe by MajoScrobbler H0 Test", response.desc)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/apis/mlj_1/newscrobble", request.requestUrl?.encodedPath)
        assertEquals("test-key", request.requestUrl?.queryParameter("key"))
        assertTrue(request.getHeader("Content-Type").orEmpty().startsWith("application/json"))
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals(
            "MajoScrobbler H0 Test",
            body["artists"]!!.jsonArray.single().jsonPrimitive.content,
        )
        assertEquals("API Spike Probe", body["title"]!!.jsonPrimitive.content)
        assertEquals("H0 Test Album", body["album"]!!.jsonPrimitive.content)
        assertEquals(
            "MajoScrobbler H0 Test",
            body["albumartists"]!!.jsonArray.single().jsonPrimitive.content,
        )
        assertEquals(60, body["duration"]!!.jsonPrimitive.int)
        assertEquals(123, body["length"]!!.jsonPrimitive.int)
        assertEquals(981173106L, body["time"]!!.jsonPrimitive.long)
        assertNull(body["key"])
        assertNull(body["nofix"])
    }

    @Test
    fun newScrobbleAlwaysIncludesTimeOnMinimalPayload() = runTest {
        enqueueJson("newscrobble_success.json")

        client().newScrobble(
            artists = listOf("MajoScrobbler H0 Test"),
            title = "API Spike Probe",
            time = 981173106L,
        )

        val request = server.takeRequest()
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals(981173106L, body["time"]!!.jsonPrimitive.long)
        assertNull(body["album"])
        assertNull(body["albumartists"])
        assertNull(body["duration"])
        assertNull(body["length"])
    }

    @Test
    fun newScrobbleDuplicateReturnsAlreadyExists() = runTest {
        enqueueJson("newscrobble_exists.json")

        val result = client().newScrobble(
            artists = listOf("MajoScrobbler H0 Test"),
            title = "API Spike Probe",
            time = 981173106L,
        )

        assertTrue(result is NewScrobbleResult.AlreadyExists)
        val response = (result as NewScrobbleResult.AlreadyExists).response
        assertEquals("scrobble_exists", response.warnings.single().type)
        assertEquals("The scrobble is present in the database.", response.desc)
        assertEquals("POST", server.takeRequest().method)
    }

    @Test
    fun newScrobbleConflictReturnsConflict() = runTest {
        enqueueJson("newscrobble_conflict.json", code = 409)

        val result = client().newScrobble(
            artists = listOf("MajoScrobbler H0 Test"),
            title = "Different Track",
            time = 981173106L,
        )

        assertTrue(result is NewScrobbleResult.Conflict)
        val error = (result as NewScrobbleResult.Conflict).error
        assertEquals(409, error.statusCode)
        assertEquals("duplicate_timestamp", error.type)
        assertEquals("A scrobble is already registered with this timestamp.", error.desc)
    }

    @Test
    fun newScrobble403ReturnsAuthFailed() = runTest {
        enqueueJson("newscrobble_forbidden.json", code = 403)

        val result = client(apiKey = null).newScrobble(
            artists = listOf("MajoScrobbler H0 Test"),
            title = "API Spike Probe",
            time = 981173106L,
        )

        assertTrue(result is NewScrobbleResult.AuthFailed)
        val error = (result as NewScrobbleResult.AuthFailed).error
        assertEquals(403, error?.statusCode)
        assertEquals("authentication_fail", error?.type)
        val request = server.takeRequest()
        assertEquals("/apis/mlj_1/newscrobble", request.requestUrl?.encodedPath)
        assertNull(request.requestUrl?.queryParameter("key"))
    }

    @Test
    fun newScrobble404ReturnsServerErrorForRetry() = runTest {
        enqueueJson("newscrobble_forbidden.json", code = 404)

        val result = client().newScrobble(
            artists = listOf("MajoScrobbler H0 Test"),
            title = "API Spike Probe",
            time = 981173106L,
        )

        assertTrue(result is NewScrobbleResult.ServerError)
        assertEquals(404, (result as NewScrobbleResult.ServerError).error.statusCode)
    }

    @Test
    fun newScrobble429ReturnsServerErrorForRetry() = runTest {
        enqueueJson("newscrobble_forbidden.json", code = 429)

        val result = client().newScrobble(
            artists = listOf("MajoScrobbler H0 Test"),
            title = "API Spike Probe",
            time = 981173106L,
        )

        assertTrue(result is NewScrobbleResult.ServerError)
        assertEquals(429, (result as NewScrobbleResult.ServerError).error.statusCode)
    }

    @Test
    fun newScrobbleNonJsonResponseReturnsServerErrorForRetry() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/html; charset=UTF-8")
                .setBody("<html>Proxy</html>"),
        )
        val ok200 = client().newScrobble(
            artists = listOf("MajoScrobbler H0 Test"),
            title = "API Spike Probe",
            time = 981173106L,
        )
        assertTrue(ok200 is NewScrobbleResult.ServerError)
        assertEquals("invalid_response", (ok200 as NewScrobbleResult.ServerError).error.type)
        server.takeRequest()

        server.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setHeader("Content-Type", "text/plain")
                .setBody("Bad request"),
        )
        val bad400 = client().newScrobble(
            artists = listOf("MajoScrobbler H0 Test"),
            title = "API Spike Probe",
            time = 981173106L,
        )
        assertTrue(bad400 is NewScrobbleResult.ServerError)
        assertEquals(400, (bad400 as NewScrobbleResult.ServerError).error.statusCode)
    }

    @Test
    fun newScrobble500ReturnsServerError() = runTest {
        enqueueJson("error_500.json", code = 500)

        val result = client().newScrobble(
            artists = listOf("MajoScrobbler H0 Test"),
            title = "API Spike Probe",
            time = 981173106L,
        )

        assertTrue(result is NewScrobbleResult.ServerError)
        val error = (result as NewScrobbleResult.ServerError).error
        assertEquals(500, error.statusCode)
        assertEquals("unknown_error", error.type)
        assertEquals("The server has encountered an exception.", error.desc)
    }

    @Test
    fun newScrobbleNetworkDownReturnsNetworkError() = runTest {
        val deadServer = MockWebServer()
        deadServer.start()
        val deadUrl = deadServer.url("/").toString().trimEnd('/')
        deadServer.shutdown()
        val shortTimeoutClient = OkHttpClient.Builder()
            .connectTimeout(1, TimeUnit.SECONDS)
            .readTimeout(1, TimeUnit.SECONDS)
            .build()

        val result = MalojaClient(deadUrl, okHttpClient = shortTimeoutClient).newScrobble(
            artists = listOf("MajoScrobbler H0 Test"),
            title = "API Spike Probe",
            time = 981173106L,
        )

        assertTrue(result is NewScrobbleResult.NetworkError)
        assertNotNull((result as NewScrobbleResult.NetworkError).cause)
    }

    @Test
    fun authenticateAdminPostsJsonAndReturnsToken() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"token":"abc123","cookie_name":"maloja_sessiontoken"}"""),
        )

        val result = client(apiKey = null).authenticateAdmin("secreta")

        assertTrue(result is MalojaResult.Success)
        val session = (result as MalojaResult.Success).value
        assertEquals("abc123", session.token)
        assertEquals("maloja_sessiontoken", session.cookieName)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/auth/authenticate", request.requestUrl?.encodedPath)
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("admin", body["user"]?.jsonPrimitive?.content)
        assertEquals("secreta", body["password"]?.jsonPrimitive?.content)
    }

    @Test
    fun authenticateAdminWrongPasswordReturnsApiError() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"error":"Access denied."}"""),
        )

        val result = client(apiKey = null).authenticateAdmin("mala")

        assertTrue(result is MalojaResult.ApiError)
        val error = (result as MalojaResult.ApiError).error
        assertEquals(403, error.statusCode)
    }

    @Test
    fun deleteScrobblePostsNumericTimestampWithAdminCookieAndNoApiKey() = runTest {
        enqueueJson("delete_scrobble_success.json")

        val result = client(apiKey = "test-key").deleteScrobble(
            sessionToken = "token-abc",
            timestamp = 981173401L,
        )

        assertTrue(result is MalojaResult.Success)
        val response = (result as MalojaResult.Success).value
        assertEquals("success", response.status)
        assertEquals("Scrobble was deleted!", response.desc)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/apis/mlj_1/delete_scrobble", request.requestUrl?.encodedPath)
        assertNull(request.requestUrl?.queryParameter("key"))
        assertEquals("maloja_sessiontoken=token-abc", request.getHeader("Cookie"))
        assertTrue(request.getHeader("Content-Type").orEmpty().startsWith("application/json"))
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        val timestamp = body["timestamp"]!!.jsonPrimitive
        assertTrue(!timestamp.isString)
        assertEquals(981173401L, timestamp.long)
    }

    @Test
    fun deleteScrobble403AuthenticationFailIsTypedApiError() = runTest {
        enqueueJson("newscrobble_forbidden.json", code = 403)

        val result = client(apiKey = null).deleteScrobble(
            sessionToken = "expired",
            timestamp = 981173401L,
        )

        assertTrue(result is MalojaResult.ApiError)
        val error = (result as MalojaResult.ApiError).error
        assertEquals(403, error.statusCode)
        assertEquals("authentication_fail", error.type)
    }

    @Test
    fun editArtistPostsNumericIdAndNameWithAdminCookieAndNoApiKey() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"status":"success"}"""),
        )

        val result = client(apiKey = "test-key").editArtist(
            sessionToken = "token-abc",
            id = 688L,
            name = "Nuevo nombre",
        )

        assertTrue(result is MalojaResult.Success)
        assertEquals("success", (result as MalojaResult.Success).value.status)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/apis/mlj_1/edit_artist", request.requestUrl?.encodedPath)
        assertNull(request.requestUrl?.queryParameter("key"))
        assertEquals("maloja_sessiontoken=token-abc", request.getHeader("Cookie"))
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        val id = body["id"]!!.jsonPrimitive
        assertTrue(!id.isString)
        assertEquals(688L, id.long)
        assertEquals("Nuevo nombre", body["name"]?.jsonPrimitive?.content)
    }

    @Test
    fun editTrackAndAlbumUseExactPayloadFields() = runTest {
        repeat(2) {
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"status":"success"}"""),
            )
        }

        val trackResult = client(apiKey = null).editTrack(
            sessionToken = "token-abc",
            id = 1008L,
            title = "Nuevo título",
        )
        val albumResult = client(apiKey = null).editAlbum(
            sessionToken = "token-abc",
            id = 719L,
            albumTitle = "Nuevo álbum",
        )

        assertTrue(trackResult is MalojaResult.Success)
        assertTrue(albumResult is MalojaResult.Success)
        val trackRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/edit_track", trackRequest.requestUrl?.encodedPath)
        val trackBody = Json.parseToJsonElement(trackRequest.body.readUtf8()).jsonObject
        assertEquals(1008L, trackBody["id"]?.jsonPrimitive?.long)
        assertEquals("Nuevo título", trackBody["title"]?.jsonPrimitive?.content)
        val albumRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/edit_album", albumRequest.requestUrl?.encodedPath)
        val albumBody = Json.parseToJsonElement(albumRequest.body.readUtf8()).jsonObject
        assertEquals(719L, albumBody["id"]?.jsonPrimitive?.long)
        assertEquals("Nuevo álbum", albumBody["albumtitle"]?.jsonPrimitive?.content)
    }

    @Test
    fun editEntityConflictReturnsTypedEntityExistsError() = runTest {
        enqueueJson("entity_exists.json", code = 409)

        val result = client(apiKey = null).editArtist(
            sessionToken = "token-abc",
            id = 693L,
            name = "MajoScrobbler H0 Test Artist Target",
        )

        assertTrue(result is MalojaResult.ApiError)
        val error = (result as MalojaResult.ApiError).error
        assertEquals(409, error.statusCode)
        assertEquals("entity_exists", error.type)
        assertEquals("MajoScrobbler H0 Test Artist Target", error.value?.jsonPrimitive?.content)
    }

    @Test
    fun mergeEntitiesSendNumericTargetAndArrayOfSourceIds() = runTest {
        repeat(3) {
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"status":"success","desc":"merged"}"""),
            )
        }

        assertTrue(
            client(apiKey = "test-key").mergeArtists(
                sessionToken = "token-abc",
                targetId = 688L,
                sourceIds = listOf(689L, 690L),
            ) is MalojaResult.Success,
        )
        assertTrue(
            client(apiKey = "test-key").mergeTracks(
                sessionToken = "token-abc",
                targetId = 1008L,
                sourceIds = listOf(1009L),
            ) is MalojaResult.Success,
        )
        assertTrue(
            client(apiKey = "test-key").mergeAlbums(
                sessionToken = "token-abc",
                targetId = 719L,
                sourceIds = listOf(720L),
            ) is MalojaResult.Success,
        )

        val expected = listOf(
            "/apis/mlj_1/merge_artists" to listOf(689L, 690L),
            "/apis/mlj_1/merge_tracks" to listOf(1009L),
            "/apis/mlj_1/merge_albums" to listOf(720L),
        )
        expected.forEach { (path, sourceIds) ->
            val request = server.takeRequest()
            assertEquals(path, request.requestUrl?.encodedPath)
            assertNull(request.requestUrl?.queryParameter("key"))
            assertEquals("maloja_sessiontoken=token-abc", request.getHeader("Cookie"))
            val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
            val target = body["target_id"]!!.jsonPrimitive
            assertTrue(!target.isString)
            val sources = body["source_ids"]!!.jsonArray
            assertEquals(sourceIds, sources.map { it.jsonPrimitive.long })
            assertTrue(sources.all { !it.jsonPrimitive.isString })
        }
    }

    @Test
    fun associateEntitiesUploadImageAndReparseSendExactPayloads() = runTest {
        repeat(4) {
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"status":"success"}"""),
            )
        }

        val client = client(apiKey = "test-key")
        assertTrue(
            client.associateAlbumsToArtist(
                sessionToken = "token-abc",
                targetId = 688L,
                sourceIds = listOf(719L, 720L),
                remove = true,
            ) is MalojaResult.Success,
        )
        assertTrue(
            client.associateTracksToArtist(
                sessionToken = "token-abc",
                targetId = 688L,
                sourceIds = listOf(1008L),
                remove = false,
            ) is MalojaResult.Success,
        )
        assertTrue(
            client.addArtistImage(
                sessionToken = "token-abc",
                artist = "Sigur Rós",
                b64 = "data:image/png;base64,AAAA",
            ) is MalojaResult.Success,
        )
        assertTrue(
            client.reparseScrobble(
                sessionToken = "token-abc",
                timestamp = 981173401L,
            ) is MalojaResult.Success,
        )

        val albumRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/associate_albums_to_artist", albumRequest.requestUrl?.encodedPath)
        assertNull(albumRequest.requestUrl?.queryParameter("key"))
        assertEquals("maloja_sessiontoken=token-abc", albumRequest.getHeader("Cookie"))
        val albumBody = Json.parseToJsonElement(albumRequest.body.readUtf8()).jsonObject
        assertEquals(688L, albumBody["target_id"]?.jsonPrimitive?.long)
        assertEquals(
            listOf<Long>(719L, 720L),
            albumBody["source_ids"]?.jsonArray?.map { it.jsonPrimitive.long },
        )
        assertEquals("true", albumBody["remove"]?.jsonPrimitive?.content)

        val trackRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/associate_tracks_to_artist", trackRequest.requestUrl?.encodedPath)
        val trackBody = Json.parseToJsonElement(trackRequest.body.readUtf8()).jsonObject
        assertEquals(688L, trackBody["target_id"]?.jsonPrimitive?.long)
        assertEquals(
            listOf<Long>(1008L),
            trackBody["source_ids"]?.jsonArray?.map { it.jsonPrimitive.long },
        )
        assertNull(trackBody["remove"])

        val imageRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/addpicture", imageRequest.requestUrl?.encodedPath)
        val imageBody = Json.parseToJsonElement(imageRequest.body.readUtf8()).jsonObject
        assertEquals("Sigur Rós", imageBody["artist"]?.jsonPrimitive?.content)
        assertEquals("data:image/png;base64,AAAA", imageBody["b64"]?.jsonPrimitive?.content)

        val reparseRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/reparse_scrobble", reparseRequest.requestUrl?.encodedPath)
        val reparseBody = Json.parseToJsonElement(reparseRequest.body.readUtf8()).jsonObject
        assertEquals(981173401L, reparseBody["timestamp"]?.jsonPrimitive?.long)
    }

    @Test
    fun searchParsesEntitiesAndSendsQueryAndMax() = runTest {
        enqueueJson("search.json")

        val result = client().search(query = "Demo", max = 3)

        assertTrue(result is MalojaResult.Success)
        val response = (result as MalojaResult.Success).value
        val artist = response.artists.single()
        assertEquals("Demo Artist", artist.artist)
        assertEquals("/artist?artist=Demo+Artist", artist.link)
        assertEquals("/image?artist_id=1", artist.image)
        val track = response.tracks.single()
        assertEquals("Demo Track", track.track.title)
        assertEquals(listOf("Demo Artist"), track.track.artists)
        assertEquals("Demo Album", track.track.album?.albumtitle)
        assertEquals("Demo Artist", track.track.album?.displayArtist)
        assertEquals("/track?artist=Demo+Artist&title=Demo+Track", track.link)
        assertEquals("/image?track_id=2", track.image)
        val album = response.albums.single()
        assertEquals("Demo Album", album.album.albumtitle)
        assertEquals("Demo Artist", album.album.displayArtist)
        assertEquals("/album?albumartist=Demo+Artist&albumtitle=Demo+Album", album.link)
        assertEquals("/image?album_id=1", album.image)
        val request = server.takeRequest()
        val url = checkNotNull(request.requestUrl)
        assertEquals("/apis/mlj_1/search", url.encodedPath)
        assertEquals("Demo", url.queryParameter("query"))
        assertEquals("3", url.queryParameter("max"))
    }

    @Test
    fun performanceParsesRangesAndSendsFiltersAndDelimiters() = runTest {
        enqueueJson("performance.json")

        val result = client().performance(
            from = "2001/01/01",
            until = "2001/12/31",
            inRange = "2001",
            artist = "Demo Artist",
            associated = true,
            trackArtists = listOf("Demo Artist"),
            title = "Demo Track",
            albumArtists = listOf("Demo Album Artist"),
            albumTitle = "Demo Album",
            step = "month",
            stepN = 1,
            trail = 1,
            cumulative = true,
            separate = true,
        )

        assertTrue(result is MalojaResult.Success)
        val points = (result as MalojaResult.Success).value.list
        assertEquals(2, points.size)
        assertEquals("January 2001", points[0].range.description)
        assertNull(points[0].rank)
        assertEquals("February 2001", points[1].range.description)
        assertEquals(2, points[1].rank)
        val request = server.takeRequest()
        val url = checkNotNull(request.requestUrl)
        assertEquals("/apis/mlj_1/performance", url.encodedPath)
        assertEquals("2001/01/01", url.queryParameter("from"))
        assertEquals("2001/12/31", url.queryParameter("until"))
        assertEquals("2001", url.queryParameter("in"))
        assertEquals("month", url.queryParameter("step"))
        assertEquals("1", url.queryParameter("stepn"))
        assertEquals("1", url.queryParameter("trail"))
        assertEquals("yes", url.queryParameter("cumulative"))
        assertEquals("yes", url.queryParameter("separate"))
        assertEquals("Demo Artist", url.queryParameter("artist"))
        assertEquals("yes", url.queryParameter("associated"))
        assertEquals(listOf("Demo Artist"), url.queryParameterValues("trackartist"))
        assertEquals("Demo Track", url.queryParameter("title"))
        assertEquals(listOf("Demo Album Artist"), url.queryParameterValues("albumartist"))
        assertEquals("Demo Album", url.queryParameter("albumtitle"))
    }

    @Test
    fun topHistoryEndpointsParseRangesAndSendPagination() = runTest {
        enqueueJson("top_artists.json")
        enqueueJson("top_tracks.json")
        enqueueJson("top_albums.json")

        val artistsResult = client().topArtists(
            inRange = "2001",
            step = "month",
            stepN = 2,
            trail = 1,
            cumulative = true,
            separate = true,
            page = 0,
            perpage = 100,
        )
        assertTrue(artistsResult is MalojaResult.Success)
        val artistPoints = (artistsResult as MalojaResult.Success).value.list
        assertEquals(2, artistPoints.size)
        assertEquals("January 2001", artistPoints[0].range.description)
        assertEquals("Demo Artist", artistPoints[0].artist)
        assertEquals(2, artistPoints[0].scrobbles)
        assertEquals(2, artistPoints[0].realScrobbles)
        assertEquals(listOf("Demo Associate"), artistPoints[0].associatedArtists)
        assertNull(artistPoints[1].artist)
        assertEquals(0, artistPoints[1].scrobbles)

        val tracksResult = client().topTracks(
            inRange = "2001",
            step = "month",
            stepN = 2,
            trail = 1,
            cumulative = true,
            page = 0,
            perpage = 100,
        )
        assertTrue(tracksResult is MalojaResult.Success)
        val trackPoint = (tracksResult as MalojaResult.Success).value.list.single()
        assertEquals("January 2001", trackPoint.range.description)
        assertEquals("Demo Track", trackPoint.track?.title)
        assertEquals("Demo Album", trackPoint.track?.album?.albumtitle)
        assertEquals(2, trackPoint.scrobbles)

        val albumsResult = client().topAlbums(
            inRange = "2001",
            step = "month",
            stepN = 2,
            trail = 1,
            cumulative = true,
            page = 0,
            perpage = 100,
        )
        assertTrue(albumsResult is MalojaResult.Success)
        val albumPoint = (albumsResult as MalojaResult.Success).value.list.single()
        assertEquals("January 2001", albumPoint.range.description)
        assertEquals("Demo Album", albumPoint.album?.albumtitle)
        assertNull(albumPoint.album?.displayArtist)
        assertEquals(2, albumPoint.scrobbles)

        val expectedPaths = listOf(
            "/apis/mlj_1/top/artists" to true,
            "/apis/mlj_1/top/tracks" to false,
            "/apis/mlj_1/top/albums" to false,
        )
        expectedPaths.forEach { (path, expectSeparate) ->
            val request = server.takeRequest()
            val url = checkNotNull(request.requestUrl)
            assertEquals(path, url.encodedPath)
            assertEquals("2001", url.queryParameter("in"))
            assertEquals("month", url.queryParameter("step"))
            assertEquals("2", url.queryParameter("stepn"))
            assertEquals("1", url.queryParameter("trail"))
            assertEquals("yes", url.queryParameter("cumulative"))
            assertEquals("0", url.queryParameter("page"))
            assertEquals("100", url.queryParameter("perpage"))
            if (expectSeparate) {
                assertEquals("yes", url.queryParameter("separate"))
            } else {
                assertNull(url.queryParameter("separate"))
            }
        }
    }

    @Test
    fun chartArtistsSendsSeparateFlagAndChartAlbumsSendsAssociated() = runTest {
        enqueueJson("charts_artists.json")
        enqueueJson("charts_albums.json")

        val artistsResult = client().chartArtists(inRange = "2001", separate = true)
        val albumsResult = client().chartAlbums(inRange = "2001", associated = true)

        assertTrue(artistsResult is MalojaResult.Success)
        assertTrue(albumsResult is MalojaResult.Success)
        val artistsRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/charts/artists", artistsRequest.requestUrl?.encodedPath)
        assertEquals("yes", artistsRequest.requestUrl?.queryParameter("separate"))
        val albumsRequest = server.takeRequest()
        assertEquals("/apis/mlj_1/charts/albums", albumsRequest.requestUrl?.encodedPath)
        assertEquals("yes", albumsRequest.requestUrl?.queryParameter("associated"))
    }
}
