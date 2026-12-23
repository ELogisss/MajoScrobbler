package dev.elogisss.majoscrobbler.security

import dev.elogisss.majoscrobbler.maloja.MalojaResult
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

class AdminGatewayProviderTest {
    private lateinit var server: MockWebServer
    private lateinit var redirectTarget: MockWebServer
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        redirectTarget = MockWebServer()
        redirectTarget.start()
        baseUrl = server.url("/").toString().trimEnd('/')
    }

    @After
    fun tearDown() {
        server.shutdown()
        redirectTarget.shutdown()
    }

    @Test
    fun blankUrlReturnsNullGateway() = runTest {
        val provider = AdminGatewayProvider(
            baseUrlProvider = { "  " },
            okHttpClient = OkHttpClient(),
        )

        assertNull(provider.currentGateway())
    }

    @Test
    fun adminRequestsDoNotFollowRedirectsToAnotherHost() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(307)
                .setHeader("Location", redirectTarget.url("/evil").toString()),
        )
        val provider = AdminGatewayProvider(
            baseUrlProvider = { baseUrl },
            okHttpClient = OkHttpClient(),
        )

        val result = provider.currentGateway()!!.deleteScrobble("token-sensible", 981173401L)

        assertTrue(result is MalojaResult.ApiError)
        assertEquals(307, (result as MalojaResult.ApiError).error.statusCode)
        assertEquals(1, server.requestCount)
        assertEquals(0, redirectTarget.requestCount)
    }
}
