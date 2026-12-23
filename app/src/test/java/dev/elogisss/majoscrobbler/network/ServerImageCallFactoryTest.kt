package dev.elogisss.majoscrobbler.network

import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerImageCallFactoryTest {
    private fun okResponse(request: Request): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
        .body("ok".toResponseBody(null))
        .build()

    @Test
    fun sameServerOriginUsesServerClientWithItsHeaders() {
        var serverRequest: Request? = null
        var externalRequest: Request? = null
        val serverClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                serverRequest = chain.request()
                okResponse(chain.request())
            }
            .build()
        val externalClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                externalRequest = chain.request()
                okResponse(chain.request())
            }
            .build()
        val factory = ServerImageCallFactory(
            baseUrlProvider = { "https://maloja.example" },
            serverClient = serverClient,
            externalClient = externalClient,
        )
        val request = Request.Builder()
            .url("https://maloja.example/cacheimages/uuid-1")
            .header("Authorization", "Basic c2VjcmV0")
            .header("X-Token", "token-secreto")
            .build()

        factory.newCall(request).execute().use { assertEquals(200, it.code) }

        assertEquals("Basic c2VjcmV0", serverRequest?.header("Authorization"))
        assertEquals("token-secreto", serverRequest?.header("X-Token"))
        assertNull(externalRequest)
    }

    @Test
    fun externalHttpsStripsAllRequestHeadersAndUsesExternalClient() {
        var serverRequest: Request? = null
        var externalRequest: Request? = null
        val serverClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                serverRequest = chain.request()
                okResponse(chain.request())
            }
            .build()
        val externalClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                externalRequest = chain.request()
                okResponse(chain.request())
            }
            .build()
        val factory = ServerImageCallFactory(
            baseUrlProvider = { "https://maloja.example" },
            serverClient = serverClient,
            externalClient = externalClient,
        )
        val request = Request.Builder()
            .url("https://cdn.other.example/image.png")
            .header("Authorization", "Basic c2VjcmV0")
            .header("Cookie", "session=secret")
            .header("X-Token", "token-secreto")
            .build()

        factory.newCall(request).execute().use { assertEquals(200, it.code) }

        assertNull(serverRequest)
        val captured = externalRequest
        assertTrue(captured != null)
        assertEquals("https://cdn.other.example/image.png", captured?.url?.toString())
        assertEquals(0, captured?.headers?.size)
        assertNull(captured?.header("Authorization"))
        assertNull(captured?.header("Cookie"))
        assertNull(captured?.header("X-Token"))
    }

    @Test
    fun externalHttpIsRejectedBeforeAnyRequest() {
        val factory = ServerImageCallFactory(
            baseUrlProvider = { "https://maloja.example" },
            serverClient = OkHttpClient(),
            externalClient = OkHttpClient(),
        )
        val request = Request.Builder()
            .url("http://cdn.other.example/image.png")
            .build()

        assertThrows(IllegalArgumentException::class.java) {
            factory.newCall(request)
        }
    }

    @Test
    fun cleanExternalClientHasNoInterceptorsCookiesOrCredentialsAndSendsNoAuth() {
        val client = ExternalImageHttpClient.create()
        assertTrue(client.interceptors.isEmpty())
        assertTrue(client.networkInterceptors.isEmpty())
        assertSame(CookieJar.NO_COOKIES, client.cookieJar)
        assertSame(Authenticator.NONE, client.authenticator)

        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
            client.newCall(Request.Builder().url(server.url("/image.png")).build())
                .execute()
                .use { assertEquals(200, it.code) }

            val received = server.takeRequest()
            assertNull(received.getHeader("Authorization"))
            assertNull(received.getHeader("Cookie"))
            assertNull(received.getHeader("X-Token"))
        } finally {
            server.shutdown()
        }
    }
}
