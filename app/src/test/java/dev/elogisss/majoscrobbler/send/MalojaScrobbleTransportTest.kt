package dev.elogisss.majoscrobbler.send

import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.maloja.MalojaClient
import dev.elogisss.majoscrobbler.maloja.NewScrobbleResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MalojaScrobbleTransportTest {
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

    private fun transport(): MalojaScrobbleTransport {
        val client = MalojaClient(
            baseUrl = baseUrl,
            apiKey = "key",
            okHttpClient = OkHttpClient.Builder().build(),
        )
        return MalojaScrobbleTransport { client }
    }

    @Test
    fun sendIncludesAlbumArtistsAsJsonArray() = runTest {
        enqueueSuccess()
        val result = transport().send(
            PendingScrobble(
                artists = listOf("Artista"),
                title = "Tema",
                album = "Álbum",
                time = 123L,
                albumArtists = listOf("Artista del álbum", "Otro"),
            ),
        )

        assertTrue(result is NewScrobbleResult.Success)
        val request = server.takeRequest()
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals(
            listOf("Artista del álbum", "Otro"),
            body["albumartists"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun sendResolvesClientForScrobbleProfileAndUsesItsServer() = runTest {
        val requestedProfiles = mutableListOf<String>()
        val result = MalojaScrobbleTransport { profileId ->
            requestedProfiles += profileId
            MalojaClient(
                baseUrl = baseUrl,
                apiKey = "key-$profileId",
                okHttpClient = OkHttpClient.Builder().build(),
            )
        }.let { transport ->
            enqueueSuccess()
            transport.send(
                PendingScrobble(
                    artists = listOf("Artista"),
                    title = "Tema",
                    time = 123L,
                    profileId = "p-casa",
                ),
            )
        }

        assertTrue(result is NewScrobbleResult.Success)
        assertEquals(listOf("p-casa"), requestedProfiles)
        val request = server.takeRequest()
        assertEquals("key-p-casa", request.requestUrl?.queryParameter("key"))
        assertEquals("/apis/mlj_1/newscrobble", request.requestUrl?.encodedPath)
    }

    @Test
    fun sendOmitsAlbumArtistsWhenEmpty() = runTest {
        enqueueSuccess()
        val result = transport().send(
            PendingScrobble(
                artists = listOf("Artista"),
                title = "Tema",
                album = "Álbum",
                time = 123L,
            ),
        )

        assertTrue(result is NewScrobbleResult.Success)
        val request = server.takeRequest()
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertNull(body["albumartists"])
    }
}
