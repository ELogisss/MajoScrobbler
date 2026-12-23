package dev.elogisss.majoscrobbler.send

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.maloja.NewScrobbleResult
import dev.elogisss.majoscrobbler.network.CustomHeader
import dev.elogisss.majoscrobbler.security.ApiKeyCipher
import dev.elogisss.majoscrobbler.security.ApiKeyStore
import dev.elogisss.majoscrobbler.security.SecretKeyProvider
import dev.elogisss.majoscrobbler.settings.DEFAULT_SERVER_PROFILE_ID
import dev.elogisss.majoscrobbler.settings.SettingsRepository
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileScrobbleRoutingTest {
    private lateinit var context: Context
    private lateinit var repository: SettingsRepository
    private lateinit var serverA: MockWebServer
    private lateinit var serverB: MockWebServer
    private lateinit var provider: ProfileMalojaClientProvider

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("majoscrobbler_secrets", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val cipher = ApiKeyCipher(
            object : SecretKeyProvider {
                override fun getOrCreateKey() = SecretKeySpec(ByteArray(32) { 7 }, "AES")
            },
        )
        repository = SettingsRepository(context, ApiKeyStore(context, cipher))
        serverA = MockWebServer().also { it.start() }
        serverB = MockWebServer().also { it.start() }
        provider = ProfileMalojaClientProvider(repository)
        runBlocking {
            cleanupProfiles()
            repository.setServerUrl(serverA.url("/").toString().trimEnd('/'))
        }
    }

    @After
    fun tearDown() {
        runBlocking { cleanupProfiles() }
        runCatching { serverA.shutdown() }
        runCatching { serverB.shutdown() }
    }

    private suspend fun cleanupProfiles() {
        val ids = repository.profiles.first().map { it.id }.filter { it != DEFAULT_SERVER_PROFILE_ID }
        ids.forEach { repository.deleteProfile(it) }
        repository.setActiveProfile(DEFAULT_SERVER_PROFILE_ID)
        repository.setServerUrl("")
        repository.clearApiKey()
        repository.clearAdminPassword()
        repository.saveCustomHeaders(emptyList())
    }

    @Test
    fun sendUsesProfileServerKeyAndHeadersInsteadOfActiveProfile() = runTest {
        repository.saveApiKey("key-a")
        repository.saveCustomHeaders(listOf(CustomHeader("X-Profile", "a")))
        val profileB = repository.addProfile("Casa", serverB.url("/").toString().trimEnd('/'))
        repository.setActiveProfile(profileB.id)
        repository.saveApiKey("key-b")
        repository.saveCustomHeaders(listOf(CustomHeader("X-Profile", "b")))
        repository.setActiveProfile(DEFAULT_SERVER_PROFILE_ID)

        serverB.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"status":"success","track":{"artists":["Artista"],"title":"Tema"},"desc":"ok"}""",
                ),
        )

        val client = provider.clientFor(profileB.id)
        assertTrue(client != null)
        val result = client!!.newScrobble(
            artists = listOf("Artista"),
            title = "Tema",
            time = 123L,
        )

        assertTrue(result is NewScrobbleResult.Success)
        val request = serverB.takeRequest()
        assertEquals("key-b", request.requestUrl?.queryParameter("key"))
        assertEquals("b", request.getHeader("X-Profile"))
        assertEquals(0, serverA.requestCount)
    }

    @Test
    fun missingProfileDoesNotFallBackToActiveServer() = runTest {
        val profileB = repository.addProfile("Casa", serverB.url("/").toString().trimEnd('/'))
        repository.deleteProfile(profileB.id)

        assertNull(provider.clientFor(profileB.id))
    }
}
