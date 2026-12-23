package dev.elogisss.majoscrobbler.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.network.CustomHeader
import dev.elogisss.majoscrobbler.network.ServerHttpClient
import dev.elogisss.majoscrobbler.security.ApiKeyCipher
import dev.elogisss.majoscrobbler.security.ApiKeyStore
import dev.elogisss.majoscrobbler.security.SecretKeyProvider
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StartupHeadersTest {
    private lateinit var server: MockWebServer
    private lateinit var context: Context
    private lateinit var store: ApiKeyStore
    private lateinit var cleanupRepo: SettingsRepository

    @Before
    fun setUp() {
        server = MockWebServer().also { it.start() }
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("majoscrobbler_secrets", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val cipher = ApiKeyCipher(
            object : SecretKeyProvider {
                override fun getOrCreateKey() = SecretKeySpec(ByteArray(32) { 4 }, "AES")
            },
        )
        store = ApiKeyStore(context, cipher)
        cleanupRepo = SettingsRepository(context, store)
    }

    @After
    fun tearDown() {
        runTest { cleanupRepo.setServerUrl("") }
        runCatching { server.shutdown() }
    }

    @Test
    fun firstRequestAfterStartupSendsStoredHeaders() = runTest {
        val baseUrl = server.url("/").toString().trimEnd('/')
        val writer = SettingsRepository(context, store)
        writer.setServerUrl(baseUrl)
        writer.saveCustomHeaders(listOf(CustomHeader("Authorization", "Basic dXNlcjpwYXNz")))

        val restarted = SettingsRepository(context, store)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val preload = scope.launch { restarted.loadServerUrlSnapshot() }

        server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        val client = ServerHttpClient.create(
            baseUrlProvider = { restarted.awaitServerUrlSnapshot() },
            headersProvider = { restarted.loadCustomHeaders() },
        )
        client.newCall(Request.Builder().url("$baseUrl/apis/mlj_1/test").build())
            .execute()
            .use { assertEquals(200, it.code) }

        val request = server.takeRequest()
        assertEquals("Basic dXNlcjpwYXNz", request.getHeader("Authorization"))
        assertEquals(baseUrl, restarted.awaitServerUrlSnapshot())
        preload.join()
        scope.cancel()
    }
}
