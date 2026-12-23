package dev.elogisss.majoscrobbler.network

import dev.elogisss.majoscrobbler.maloja.MalojaClient
import dev.elogisss.majoscrobbler.maloja.NewScrobbleResult
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NewScrobbleHeadersTest {
    private lateinit var server: MockWebServer
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        server = MockWebServer().also { it.start() }
        baseUrl = server.url("/").toString().trimEnd('/')
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun enqueueSuccess() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody(
                    """
                    {
                      "status": "success",
                      "track": { "artists": ["Artista"], "title": "Tema" },
                      "desc": "Scrobbled Tema by Artista"
                    }
                    """.trimIndent(),
                ),
        )
    }

    private fun client(headers: List<CustomHeader>): OkHttpClient =
        ServerHttpClient.create(
            baseUrlProvider = { baseUrl },
            headersProvider = { headers },
        )

    @Test
    fun newScrobbleWorksWithoutConfiguredHeaders() = runTest {
        enqueueSuccess()
        val client = MalojaClient(
            baseUrl = baseUrl,
            apiKey = "key",
            okHttpClient = client(emptyList()),
        )

        val result = client.newScrobble(artists = listOf("Artista"), title = "Tema", time = 123L)

        assertTrue(result is NewScrobbleResult.Success)
        val request = server.takeRequest()
        assertNull(request.getHeader("Authorization"))
        assertNull(request.getHeader("X-Token"))
    }

    @Test
    fun newScrobbleSendsConfiguredHeaders() = runTest {
        enqueueSuccess()
        val client = MalojaClient(
            baseUrl = baseUrl,
            apiKey = "key",
            okHttpClient = client(
                listOf(
                    CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
                    CustomHeader("X-Token", "token-secreto"),
                ),
            ),
        )

        val result = client.newScrobble(artists = listOf("Artista"), title = "Tema", time = 123L)

        assertTrue(result is NewScrobbleResult.Success)
        val request = server.takeRequest()
        assertEquals("Basic dXNlcjpwYXNz", request.getHeader("Authorization"))
        assertEquals("token-secreto", request.getHeader("X-Token"))
    }
}
