package dev.elogisss.majoscrobbler.maloja

import java.net.InetAddress
import kotlinx.coroutines.test.runTest
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MalojaImagesTest {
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

    @Test
    fun buildImageUrlSupportsArtistTrackAndAlbum() {
        val base = "https://maloja.example"
        assertEquals(
            "https://maloja.example/image?artist_id=688",
            MalojaImages.buildImageUrl(base, ImageType.ARTIST, 688L),
        )
        assertEquals(
            "https://maloja.example/image?track_id=1008",
            MalojaImages.buildImageUrl(base, ImageType.TRACK, "1008"),
        )
        assertEquals(
            "https://maloja.example/image?album_id=719",
            MalojaImages.buildImageUrl(base, ImageType.ALBUM, 719L),
        )
        assertEquals(
            "https://maloja.example/image?artist_id=688",
            MalojaImages.artistImageUrl("https://maloja.example/", 688L),
        )
    }

    @Test
    fun parseImageReferenceReadsMalojaSearchImagePaths() {
        assertEquals(
            ImageReference(ImageType.ARTIST, 688L),
            MalojaImages.parseImageReference("/image?artist_id=688"),
        )
        assertEquals(
            ImageReference(ImageType.TRACK, 1008L),
            MalojaImages.parseImageReference("/image?track_id=1008"),
        )
        assertEquals(
            ImageReference(ImageType.ALBUM, 719L),
            MalojaImages.parseImageReference("/image?album_id=719"),
        )
        assertEquals(
            ImageReference(ImageType.ARTIST, 688L),
            MalojaImages.parseImageReference("https://maloja.example/image?artist_id=688"),
        )
    }

    @Test
    fun parseImageReferenceRejectsInvalidPathsAndIds() {
        listOf(
            null,
            "",
            "   ",
            "/img/artists/1",
            "/image",
            "/image?artist_id=",
            "/image?artist_id=abc",
            "/image?artist_id=0",
            "/image?artist_id=-1",
            "/image?track_id=12x",
            "/image?foo=1",
            "/image?artist_id=1&track_id=2",
        ).forEach { raw ->
            assertNull(raw, MalojaImages.parseImageReference(raw))
        }
    }

    @Test
    fun buildImageUrlRejectsNonNumericAndInvalidIds() {
        val base = "https://maloja.example"
        listOf("abc", "", "12x", "-1", "0", "1/2", "12 34").forEach { bad ->
            assertThrows(IllegalArgumentException::class.java) {
                MalojaImages.buildImageUrl(base, ImageType.ARTIST, bad)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            MalojaImages.buildImageUrl(base, ImageType.TRACK, 0L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MalojaImages.buildImageUrl(base, ImageType.ALBUM, -5L)
        }
    }

    @Test
    fun resolverFollowsSameHost307ToFinalImage() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(307)
                .setHeader("Location", "/cacheimages/uuid-1"),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/jpeg")
                .setBody("synthetic-image-bytes"),
        )
        val resolver = MalojaImageResolver(
            baseUrl = baseUrl,
            okHttpClient = OkHttpClient(),
            delayMillis = { },
        )

        val result = resolver.resolve(ImageType.ARTIST, 688)

        assertEquals(
            MalojaImageResult.Url(server.url("/cacheimages/uuid-1").toString()),
            result,
        )
        val first = server.takeRequest()
        assertEquals("/image", first.requestUrl?.encodedPath)
        assertEquals("688", first.requestUrl?.queryParameter("artist_id"))
        val second = server.takeRequest()
        assertEquals("/cacheimages/uuid-1", second.requestUrl?.encodedPath)
    }

    @Test
    fun resolverReturnsPlaceholderForDifferentHostRedirect() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(307)
                .setHeader("Location", "https://external.invalid/image?artist=1"),
        )
        val resolver = MalojaImageResolver(
            baseUrl = baseUrl,
            okHttpClient = OkHttpClient(),
            delayMillis = { },
        )

        val result = resolver.resolve(ImageType.ALBUM, 719)

        assertEquals(MalojaImageResult.Placeholder, result)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun resolverRetries202RespectingRetryAfter() = runTest {
        val sleeps = mutableListOf<Long>()
        server.enqueue(
            MockResponse()
                .setResponseCode(202)
                .setHeader("Retry-After", "15")
                .setBody(""),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/svg+xml")
                .setBody("<svg/>"),
        )
        val resolver = MalojaImageResolver(
            baseUrl = baseUrl,
            okHttpClient = OkHttpClient(),
            delayMillis = { sleeps += it },
        )

        val result = resolver.resolve(ImageType.TRACK, "1008")

        assertEquals(
            MalojaImageResult.Url(MalojaImages.buildImageUrl(baseUrl, ImageType.TRACK, 1008L)),
            result,
        )
        assertEquals(listOf(15_000L), sleeps)
        assertEquals(2, server.requestCount)
        assertEquals("1008", server.takeRequest().requestUrl?.queryParameter("track_id"))
        assertEquals("1008", server.takeRequest().requestUrl?.queryParameter("track_id"))
    }

    @Test
    fun resolverCombines202AndSameHostRedirect() = runTest {
        val sleeps = mutableListOf<Long>()
        server.enqueue(
            MockResponse()
                .setResponseCode(202)
                .setHeader("Retry-After", "1")
                .setBody(""),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(307)
                .setHeader("Location", "/cacheimages/uuid-2"),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/png")
                .setBody("synthetic-image-bytes"),
        )
        val resolver = MalojaImageResolver(
            baseUrl = baseUrl,
            okHttpClient = OkHttpClient(),
            delayMillis = { sleeps += it },
        )

        val result = resolver.resolve(ImageType.ALBUM, "719")

        assertEquals(
            MalojaImageResult.Url(server.url("/cacheimages/uuid-2").toString()),
            result,
        )
        assertEquals(listOf(1_000L), sleeps)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun resolverReturnsPlaceholderOnHttpErrorOrMissingLocation() = runTest {
        server.enqueue(MockResponse().setResponseCode(500).setBody("<html/>"))
        val resolver = MalojaImageResolver(
            baseUrl = baseUrl,
            okHttpClient = OkHttpClient(),
            delayMillis = { },
        )

        assertEquals(MalojaImageResult.Error, resolver.resolve(ImageType.ARTIST, 688))

        server.enqueue(MockResponse().setResponseCode(307))
        assertEquals(MalojaImageResult.Error, resolver.resolve(ImageType.ARTIST, 688))
    }

    @Test
    fun resolverReturnsPlaceholderOn404() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("not found"))
        val resolver = MalojaImageResolver(
            baseUrl = baseUrl,
            okHttpClient = OkHttpClient(),
            delayMillis = { },
        )

        assertEquals(MalojaImageResult.Error, resolver.resolve(ImageType.TRACK, 1008))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun resolverGivesUpAfterMax202Retries() = runTest {
        repeat(9) {
            server.enqueue(
                MockResponse()
                    .setResponseCode(202)
                    .setHeader("Retry-After", "1")
                    .setBody(""),
            )
        }
        val sleeps = mutableListOf<Long>()
        val resolver = MalojaImageResolver(
            baseUrl = baseUrl,
            okHttpClient = OkHttpClient(),
            delayMillis = { sleeps += it },
        )

        val result = resolver.resolve(ImageType.ALBUM, 719)

        assertEquals(MalojaImageResult.Error, result)
        assertEquals(9, server.requestCount)
        assertEquals(List(8) { 1_000L }, sleeps)
    }

    @Test
    fun resolverAllowsExternalHttpsUsingCleanClientWithoutLeakingServerHeaders() = runTest {
        val external = MockWebServer()
        val certificate = HeldCertificate.Builder()
            .addSubjectAlternativeName("external.test")
            .build()
        val serverHandshake = HandshakeCertificates.Builder()
            .heldCertificate(certificate)
            .build()
        val clientHandshake = HandshakeCertificates.Builder()
            .addTrustedCertificate(certificate.certificate)
            .build()
        external.useHttps(serverHandshake.sslSocketFactory(), false)
        external.start()
        try {
            external.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "image/png")
                    .setBody("synthetic-image-bytes"),
            )
            server.enqueue(
                MockResponse()
                    .setResponseCode(307)
                    .setHeader("Location", "https://external.test:${external.port}/img.png"),
            )
            val serverClient = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("Authorization", "Basic c2VjcmV0")
                        .header("Cookie", "session=secret")
                        .header("X-Token", "token-secreto")
                        .build()
                    chain.proceed(request)
                }
                .build()
            val dns = object : Dns {
                override fun lookup(hostname: String): List<InetAddress> =
                    if (hostname == "external.test") {
                        listOf(InetAddress.getByName("127.0.0.1"))
                    } else {
                        Dns.SYSTEM.lookup(hostname)
                    }
            }
            val cleanClient = OkHttpClient.Builder()
                .sslSocketFactory(clientHandshake.sslSocketFactory(), clientHandshake.trustManager)
                .dns(dns)
                .build()
            val logs = mutableListOf<Pair<Int, String>>()
            val resolver = MalojaImageResolver(
                baseUrl = baseUrl,
                okHttpClient = serverClient,
                delayMillis = { },
                externalImageClient = cleanClient,
                allowExternalImages = true,
                logResponse = { code, host -> logs += code to host },
            )

            val result = resolver.resolve(ImageType.ARTIST, 688)

            assertEquals(
                MalojaImageResult.Url("https://external.test:${external.port}/img.png", external = true),
                result,
            )
            val serverRequest = server.takeRequest()
            assertEquals("Basic c2VjcmV0", serverRequest.getHeader("Authorization"))
            assertEquals("session=secret", serverRequest.getHeader("Cookie"))
            assertEquals("token-secreto", serverRequest.getHeader("X-Token"))
            val externalRequest = external.takeRequest()
            assertNull(externalRequest.getHeader("Authorization"))
            assertNull(externalRequest.getHeader("Cookie"))
            assertNull(externalRequest.getHeader("X-Token"))
            assertEquals("/img.png", externalRequest.requestUrl?.encodedPath)
            assertEquals(listOf(307 to "external.test", 200 to "external.test"), logs)
        } finally {
            external.shutdown()
        }
    }

    @Test
    fun resolverDoesNotContactExternalHostWhenExternalImagesSettingIsDisabled() = runTest {
        val external = MockWebServer().also { it.start() }
        try {
            server.enqueue(
                MockResponse()
                    .setResponseCode(307)
                    .setHeader("Location", "https://external.test:${external.port}/img.png"),
            )
            val logs = mutableListOf<Pair<Int, String>>()
            val resolver = MalojaImageResolver(
                baseUrl = baseUrl,
                okHttpClient = OkHttpClient(),
                delayMillis = { },
                externalImageClient = OkHttpClient(),
                allowExternalImages = false,
                logResponse = { code, host -> logs += code to host },
            )

            assertEquals(MalojaImageResult.Placeholder, resolver.resolve(ImageType.ARTIST, 688))
            assertEquals(0, external.requestCount)
            assertEquals(listOf(307 to "external.test"), logs)
        } finally {
            external.shutdown()
        }
    }

    @Test
    fun resolverRejectsHttpExternalRedirectEvenWhenExternalImagesAreEnabled() = runTest {
        val external = MockWebServer().also { it.start() }
        try {
            server.enqueue(
                MockResponse()
                    .setResponseCode(307)
                    .setHeader("Location", "http://external.test:${external.port}/img.png"),
            )
            val resolver = MalojaImageResolver(
                baseUrl = baseUrl,
                okHttpClient = OkHttpClient(),
                delayMillis = { },
                externalImageClient = OkHttpClient(),
                allowExternalImages = true,
            )

            assertEquals(MalojaImageResult.Error, resolver.resolve(ImageType.ARTIST, 688))
            assertEquals(1, server.requestCount)
            assertEquals(0, external.requestCount)
        } finally {
            external.shutdown()
        }
    }

    @Test
    fun resolverReturnsErrorOnNetworkFailure() = runTest {
        val client = OkHttpClient.Builder().build()
        val resolver = MalojaImageResolver(
            baseUrl = baseUrl,
            okHttpClient = client,
            delayMillis = { },
        )
        server.shutdown()

        assertEquals(MalojaImageResult.Error, resolver.resolve(ImageType.ARTIST, 688))
    }

    @Test
    fun clientResolveImageUsesSameRedirectPolicy() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(307)
                .setHeader("Location", "https://external.invalid/placeholder.svg"),
        )
        val client = MalojaClient(baseUrl = baseUrl)

        val result = client.resolveImage(ImageType.ARTIST, 688L)

        assertEquals(MalojaImageResult.Placeholder, result)
        assertEquals(1, server.requestCount)
    }
}
