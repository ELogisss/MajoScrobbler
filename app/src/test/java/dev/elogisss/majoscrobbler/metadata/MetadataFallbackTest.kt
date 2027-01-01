package dev.elogisss.majoscrobbler.metadata

import dev.elogisss.majoscrobbler.viewer.ImageResolution
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetadataFallbackTest {
    @Test
    fun parsesMusicBrainzReleaseId() {
        val body = """{"releases":[{"id":"0f2d7c1e-1234-4abc-9def-1234567890ab","title":"XSCAPE"}]}"""
        assertEquals(
            "0f2d7c1e-1234-4abc-9def-1234567890ab",
            parseMusicBrainzReleaseId(body),
        )
        assertNull(parseMusicBrainzReleaseId("""{"releases":[]}"""))
        assertNull(parseMusicBrainzReleaseId("not json"))
    }

    @Test
    fun parsesCoverArtFrontThumbnail() {
        val body = """
            {
              "images": [
                {
                  "front": false,
                  "thumbnails": {"large": "https://archive.org/back.jpg"}
                },
                {
                  "front": true,
                  "thumbnails": {"large": "https://archive.org/front.jpg"},
                  "image": "https://archive.org/original.jpg"
                }
              ]
            }
        """.trimIndent()
        assertEquals("https://archive.org/front.jpg", parseCoverArtFrontUrl(body))
        assertNull(parseCoverArtFrontUrl("""{"images":[{"front":true,"image":"http://insecure"}]}"""))
    }

    @Test
    fun parsesLastFmLargestHttpsImageAndErrorCode() {
        val body = """
            {
              "album": {
                "image": [
                  {"#text": "https://img/small.jpg", "size": "small"},
                  {"#text": "https://img/large.jpg", "size": "extralarge"},
                  {"#text": "", "size": "mega"}
                ]
              }
            }
        """.trimIndent()
        assertEquals("https://img/large.jpg", parseLastFmImageUrl(body))
        assertNull(parseLastFmImageUrl("""{"error": 6}"""))
        assertEquals(6, parseLastFmErrorCode("""{"error": 6}"""))
        assertNull(parseLastFmErrorCode("""{"album": {}}"""))
    }

    @Test
    fun parsesSpotifyTokenAndLargestAlbumImage() {
        assertEquals(
            "tok" to 3600L,
            parseSpotifyToken("""{"access_token":"tok","expires_in":3600}"""),
        )
        val body = """
            {
              "albums": {
                "items": [
                  {
                    "images": [
                      {"url": "https://img/small.jpg", "width": 64},
                      {"url": "https://img/big.jpg", "width": 640},
                      {"url": "http://insecure/big.jpg", "width": 1000}
                    ]
                  }
                ]
              }
            }
        """.trimIndent()
        assertEquals("https://img/big.jpg", parseSpotifyAlbumImageUrl(body))
        assertEquals(true, spotifyHasAlbumItems(body))
    }

    @Test
    fun parsesDeezerCover() {
        val body = """
            {"data":[{"cover_medium":"https://img/medium.jpg","cover_xl":"https://img/xl.jpg"}]}
        """.trimIndent()
        assertEquals("https://img/xl.jpg", parseDeezerAlbumImageUrl(body))
        assertEquals(true, deezerHasAlbumData(body))
        assertFalse(deezerHasAlbumData("""{"data":[]}""")!!)
    }

    @Test
    fun disabledFallbackDoesNotRequestNetwork() = runBlocking {
        val repository = RemoteMetadataFallbackRepository(
            client = OkHttpClient(),
            configProvider = { MetadataFallbackConfig(enabled = false) },
        )
        assertNull(repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE"))
    }

    @Test
    fun lastFmWithoutKeyIsSkipped() = runBlocking {
        val repository = RemoteMetadataFallbackRepository(
            client = OkHttpClient(),
            configProvider = {
                MetadataFallbackConfig(
                    enabled = true,
                    sources = listOf(MetadataProvider.LASTFM),
                    lastfmApiKey = "",
                )
            },
        )
        assertNull(repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE"))
    }

    @Test
    fun escapeQueryRemovesQuotesAndBackslashes() {
        assertEquals("AC/DC", RemoteMetadataFallbackRepository.escapeQuery("\\AC/DC\""))
    }

    @Test
    fun musicBrainzResolvesCoverAndUsesCache() = runBlocking {
        withServer { server, base ->
            enqueueJson(server, """{"releases":[{"id":"mbid-1"}]}""")
            enqueueJson(
                server,
                """{"images":[{"front":true,"thumbnails":{"large":"https://archive.org/cover.jpg"}}]}""",
            )
            val repository = musicBrainzRepository(server, base)
            val first = repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE")
            assertEquals("https://archive.org/cover.jpg", first?.url)
            assertFalse(first!!.fromCache)
            assertEquals(2, server.requestCount)

            val second = repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE")
            assertTrue(second!!.fromCache)
            assertEquals(2, server.requestCount)
            assertEquals("ws/2/release", server.takeRequest().requestUrl?.encodedPath?.trimStart('/'))
            assertEquals("release/mbid-1", server.takeRequest().requestUrl?.encodedPath?.trimStart('/'))
        }
    }

    @Test
    fun transientFailureIsNotCachedAndRetrySucceeds() = runBlocking {
        withServer { server, base ->
            server.enqueue(MockResponse().setResponseCode(500))
            val repository = musicBrainzRepository(server, base)
            assertNull(repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE"))

            enqueueJson(server, """{"releases":[{"id":"mbid-1"}]}""")
            enqueueJson(
                server,
                """{"images":[{"front":true,"thumbnails":{"large":"https://archive.org/cover.jpg"}}]}""",
            )
            val retried = repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE")
            assertEquals("https://archive.org/cover.jpg", retried?.url)
            assertEquals(3, server.requestCount)
        }
    }

    @Test
    fun simultaneousRequestsForSameAlbumAreCoalesced() = runBlocking {
        withServer { server, base ->
            enqueueJson(server, """{"releases":[{"id":"mbid-1"}]}""")
            enqueueJson(
                server,
                """{"images":[{"front":true,"thumbnails":{"large":"https://archive.org/cover.jpg"}}]}""",
            )
            val repository = musicBrainzRepository(server, base)
            val results = coroutineScope {
                val first = async { repository.resolveAlbumImage(listOf("Ado"), "Album") }
                val second = async { repository.resolveAlbumImage(listOf("Ado"), "Album") }
                listOf(first.await(), second.await())
            }
            assertTrue(results.all { it?.url == "https://archive.org/cover.jpg" })
            assertEquals(2, server.requestCount)
        }
    }

    @Test
    fun spotifyUsesClientCredentialsAndSearch() = runBlocking {
        withServer { server, base ->
            enqueueJson(server, """{"access_token":"tok","expires_in":3600}""")
            enqueueJson(
                server,
                """{"albums":{"items":[{"images":[{"url":"https://img/big.jpg","width":640}]}]}}""",
            )
            val repository = RemoteMetadataFallbackRepository(
                client = cleanClient(),
                configProvider = {
                    MetadataFallbackConfig(
                        enabled = true,
                        sources = listOf(MetadataProvider.SPOTIFY),
                        spotifyClientId = "client-id",
                        spotifyClientSecret = "client-secret",
                    )
                },
                spotifyAccountsBaseUrl = base,
                spotifyApiBaseUrl = base,
            )
            val result = repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE")
            assertEquals("https://img/big.jpg", result?.url)
            val tokenRequest = server.takeRequest()
            assertEquals("api/token", tokenRequest.requestUrl?.encodedPath?.trimStart('/'))
            assertTrue(tokenRequest.getHeader("Authorization").orEmpty().startsWith("Basic "))
            assertEquals("grant_type=client_credentials", tokenRequest.body.readUtf8())
            val searchRequest = server.takeRequest()
            assertEquals("v1/search", searchRequest.requestUrl?.encodedPath?.trimStart('/'))
            assertEquals("album:\"XSCAPE\" artist:\"Michael Jackson\"", searchRequest.requestUrl?.queryParameter("q"))
            assertEquals("Bearer tok", searchRequest.getHeader("Authorization"))
        }
    }

    @Test
    fun deezerResolvesCoverWithoutCredentials() = runBlocking {
        withServer { server, base ->
            enqueueJson(server, """{"data":[{"cover_xl":"https://img/deezer.jpg"}]}""")
            val repository = RemoteMetadataFallbackRepository(
                client = cleanClient(),
                configProvider = {
                    MetadataFallbackConfig(enabled = true, sources = listOf(MetadataProvider.DEEZER))
                },
                deezerBaseUrl = base,
            )
            val result = repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE")
            assertEquals("https://img/deezer.jpg", result?.url)
            val request = server.takeRequest()
            assertEquals("search/album", request.requestUrl?.encodedPath?.trimStart('/'))
            assertEquals(
                "artist:\"Michael Jackson\" album:\"XSCAPE\"",
                request.requestUrl?.queryParameter("q"),
            )
        }
    }

    @Test
    fun multipleSourcesTryInPriorityOrderAndFallThroughOnMiss() = runBlocking {
        withServer { server, base ->
            enqueueJson(server, """{"error":6}""")
            enqueueJson(server, """{"data":[{"cover_xl":"https://img/deezer.jpg"}]}""")
            val repository = RemoteMetadataFallbackRepository(
                client = cleanClient(),
                configProvider = {
                    MetadataFallbackConfig(
                        enabled = true,
                        sources = listOf(MetadataProvider.LASTFM, MetadataProvider.DEEZER),
                        lastfmApiKey = "lastfm-key",
                    )
                },
                lastFmBaseUrl = base,
                deezerBaseUrl = base,
            )
            val result = repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE")
            assertEquals("https://img/deezer.jpg", result?.url)
            assertEquals(2, server.requestCount)
            assertEquals(
                "2.0",
                server.takeRequest().requestUrl?.encodedPath?.trimStart('/'),
            )
            assertEquals(
                "search/album",
                server.takeRequest().requestUrl?.encodedPath?.trimStart('/'),
            )
        }
    }

    @Test
    fun missingCredentialsSkipThatSourceAndContinueToNext() = runBlocking {
        withServer { server, base ->
            enqueueJson(server, """{"data":[{"cover_xl":"https://img/deezer.jpg"}]}""")
            val repository = RemoteMetadataFallbackRepository(
                client = cleanClient(),
                configProvider = {
                    MetadataFallbackConfig(
                        enabled = true,
                        sources = listOf(MetadataProvider.SPOTIFY, MetadataProvider.DEEZER),
                    )
                },
                spotifyAccountsBaseUrl = base,
                spotifyApiBaseUrl = base,
                deezerBaseUrl = base,
            )
            val result = repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE")
            assertEquals("https://img/deezer.jpg", result?.url)
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun higherPrioritySourceWinsWithoutCallingLowerPriority() = runBlocking {
        withServer { server, base ->
            enqueueJson(server, """{"data":[{"cover_xl":"https://img/deezer.jpg"}]}""")
            val repository = RemoteMetadataFallbackRepository(
                client = cleanClient(),
                configProvider = {
                    MetadataFallbackConfig(
                        enabled = true,
                        sources = listOf(MetadataProvider.DEEZER, MetadataProvider.MUSICBRAINZ),
                    )
                },
                deezerBaseUrl = base,
                musicBrainzBaseUrl = base,
                coverArtBaseUrl = base,
            )
            val result = repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE")
            assertEquals("https://img/deezer.jpg", result?.url)
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun redirectsAreNotFollowed() = runBlocking {
        withServer { server, base ->
            server.enqueue(
                MockResponse()
                    .setResponseCode(302)
                    .setHeader("Location", "http://example.invalid/other"),
            )
            val repository = musicBrainzRepository(server, base)
            assertNull(repository.resolveAlbumImage(listOf("Ado"), "Album"))
            assertEquals(1, server.requestCount)
        }
    }

    private suspend fun withServer(block: suspend (MockWebServer, String) -> Unit) {
        val server = MockWebServer()
        server.start()
        try {
            block(server, server.url("/").toString().trimEnd('/'))
        } finally {
            server.shutdown()
        }
    }

    private fun cleanClient(): OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private fun musicBrainzRepository(
        server: MockWebServer,
        base: String,
    ): RemoteMetadataFallbackRepository {
        assertNotNull(server)
        return RemoteMetadataFallbackRepository(
            client = cleanClient(),
            configProvider = {
                MetadataFallbackConfig(enabled = true, sources = listOf(MetadataProvider.MUSICBRAINZ))
            },
            musicBrainzBaseUrl = base,
            coverArtBaseUrl = base,
            musicBrainzIntervalMillis = 0L,
        )
    }

    private fun enqueueJson(server: MockWebServer, body: String, code: Int = 200) {
        server.enqueue(
            MockResponse()
                .setResponseCode(code)
                .setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody(body),
        )
    }
}
