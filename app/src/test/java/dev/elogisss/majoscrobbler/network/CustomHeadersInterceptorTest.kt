package dev.elogisss.majoscrobbler.network

import dev.elogisss.majoscrobbler.maloja.MalojaClient
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CustomHeadersInterceptorTest {
    private lateinit var server: MockWebServer
    private lateinit var otherServer: MockWebServer
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        server = MockWebServer().also { it.start() }
        otherServer = MockWebServer().also { it.start() }
        baseUrl = server.url("/").toString().trimEnd('/')
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
        runCatching { otherServer.shutdown() }
    }

    private val headers = listOf(
        CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
        CustomHeader("X-Token", "token-secreto"),
    )

    private fun client(
        configuredBaseUrl: String = baseUrl,
        configuredHeaders: List<CustomHeader> = headers,
    ): OkHttpClient = ServerHttpClient.create(
        baseUrlProvider = { configuredBaseUrl },
        headersProvider = { configuredHeaders },
    )

    @Test
    fun addsHeadersToConfiguredHost() {
        server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))

        client().newCall(Request.Builder().url("$baseUrl/apis/mlj_1/pulse").build())
            .execute()
            .use { assertEquals(200, it.code) }

        val request = server.takeRequest()
        assertEquals("Basic dXNlcjpwYXNz", request.getHeader("Authorization"))
        assertEquals("token-secreto", request.getHeader("X-Token"))
    }

    @Test
    fun doesNotAddHeadersToAnotherHost() {
        otherServer.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        val otherUrl = otherServer.url("/apis/mlj_1/pulse").toString()

        client().newCall(Request.Builder().url(otherUrl).build())
            .execute()
            .use { assertEquals(200, it.code) }

        val request = otherServer.takeRequest()
        assertNull(request.getHeader("Authorization"))
        assertNull(request.getHeader("X-Token"))
    }

    @Test
    fun doesNotForwardHeadersAfterRedirectToAnotherHost() {
        otherServer.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .setHeader("Location", otherServer.url("/target").toString()),
        )

        client().newCall(Request.Builder().url("$baseUrl/apis/mlj_1/pulse").build())
            .execute()
            .use { assertEquals(200, it.code) }

        val firstRequest = server.takeRequest()
        assertEquals("Basic dXNlcjpwYXNz", firstRequest.getHeader("Authorization"))
        assertEquals("token-secreto", firstRequest.getHeader("X-Token"))

        val redirectedRequest = otherServer.takeRequest()
        assertNull(redirectedRequest.getHeader("Authorization"))
        assertNull(redirectedRequest.getHeader("X-Token"))
    }

    @Test
    fun deleteScrobbleMergesAdminCookieWithConfiguredProxyCookie() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody("""{"status":"success","desc":"Scrobble was deleted!"}"""),
        )
        val client = MalojaClient(
            baseUrl = baseUrl,
            apiKey = null,
            okHttpClient = client(configuredHeaders = listOf(CustomHeader("Cookie", "proxy=abc"))),
        )

        val result = client.deleteScrobble(
            sessionToken = "token-1",
            timestamp = 981173401L,
        )

        assertTrue(result is MalojaResult.Success)
        val request = server.takeRequest()
        assertEquals("maloja_sessiontoken=token-1; proxy=abc", request.getHeader("Cookie"))
    }

    @Test
    fun otherHostReceivesNoCookieWhenProxyCookieAndRequestCookieExist() {
        otherServer.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        val otherUrl = otherServer.url("/apis/mlj_1/pulse").toString()
        val request = Request.Builder()
            .url(otherUrl)
            .header("Cookie", "maloja_sessiontoken=token-1")
            .build()

        client(configuredHeaders = listOf(CustomHeader("Cookie", "proxy=abc")))
            .newCall(request)
            .execute()
            .use { assertEquals(200, it.code) }

        assertNull(otherServer.takeRequest().getHeader("Cookie"))
    }

    @Test
    fun deleteScrobbleWithoutConfiguredCookieSendsSingleAdminCookie() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody("""{"status":"success","desc":"Scrobble was deleted!"}"""),
        )
        val client = MalojaClient(
            baseUrl = baseUrl,
            apiKey = null,
            okHttpClient = client(configuredHeaders = emptyList()),
        )

        val result = client.deleteScrobble(
            sessionToken = "token-1",
            timestamp = 981173401L,
        )

        assertTrue(result is MalojaResult.Success)
        val request = server.takeRequest()
        assertEquals(
            listOf("maloja_sessiontoken=token-1"),
            request.headers.values("Cookie"),
        )
    }

    @Test
    fun otherHostReceivesNoRequestCookieWhenNoCookieHeaderConfigured() {
        otherServer.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        val otherUrl = otherServer.url("/apis/mlj_1/pulse").toString()
        val request = Request.Builder()
            .url(otherUrl)
            .header("Cookie", "maloja_sessiontoken=token-1")
            .build()

        client(configuredHeaders = emptyList())
            .newCall(request)
            .execute()
            .use { assertEquals(200, it.code) }

        assertNull(otherServer.takeRequest().getHeader("Cookie"))
    }

    @Test
    fun mergedCookieIsNotForwardedAfterRedirectToAnotherHost() {
        otherServer.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .setHeader("Location", otherServer.url("/target").toString()),
        )
        val request = Request.Builder()
            .url("$baseUrl/apis/mlj_1/pulse")
            .header("Cookie", "maloja_sessiontoken=token-1")
            .build()

        client(configuredHeaders = listOf(CustomHeader("Cookie", "proxy=abc")))
            .newCall(request)
            .execute()
            .use { assertEquals(200, it.code) }

        assertEquals(
            "maloja_sessiontoken=token-1; proxy=abc",
            server.takeRequest().getHeader("Cookie"),
        )
        assertNull(otherServer.takeRequest().getHeader("Cookie"))
    }
}
