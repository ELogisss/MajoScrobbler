package dev.elogisss.majoscrobbler.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.network.CustomHeader
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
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
class ApiKeyStoreCacheTest {
    private lateinit var context: Context
    private var keyRequests = 0
    private lateinit var cipher: ApiKeyCipher
    private lateinit var store: ApiKeyStore
    private val key = SecretKeySpec(ByteArray(32) { 5 }, "AES")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("majoscrobbler_secrets", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        keyRequests = 0
        cipher = ApiKeyCipher(
            object : SecretKeyProvider {
                override fun getOrCreateKey(): SecretKey {
                    keyRequests += 1
                    return key
                }
            },
        )
        store = ApiKeyStore(context, cipher)
    }

    /** Simula un arranque en frío con la caché vacía sobre las mismas preferencias. */
    private fun freshStore(): ApiKeyStore = ApiKeyStore(context, cipher)

    @Test
    fun apiKeyIsDecryptedOnceAndReusedFromCache() {
        store.saveApiKey("api-key-1")
        val cold = freshStore()
        keyRequests = 0

        assertEquals("api-key-1", cold.loadApiKey())
        assertEquals(1, keyRequests)
        assertEquals("api-key-1", cold.loadApiKey())
        assertEquals("api-key-1", cold.loadApiKey())
        assertEquals(1, keyRequests)
    }

    @Test
    fun savingOrClearingApiKeyUpdatesCacheWithoutDecrypting() {
        store.saveApiKey("api-key-1")
        store.loadApiKey()
        store.saveApiKey("api-key-2")
        keyRequests = 0

        assertEquals("api-key-2", store.loadApiKey())
        assertEquals(0, keyRequests)

        store.clear()

        assertNull(store.loadApiKey())
        assertEquals(0, keyRequests)
    }

    @Test
    fun adminPasswordIsDecryptedOnceAndUpdatedOnSaveAndClear() {
        store.saveAdminPassword("admin-1")
        val cold = freshStore()
        keyRequests = 0

        assertEquals("admin-1", cold.loadAdminPassword())
        assertEquals(1, keyRequests)
        assertEquals("admin-1", cold.loadAdminPassword())
        assertEquals(1, keyRequests)

        store.saveAdminPassword("admin-2")
        keyRequests = 0

        assertEquals("admin-2", store.loadAdminPassword())
        assertEquals(0, keyRequests)

        store.clearAdminPassword()

        assertNull(store.loadAdminPassword())
        assertEquals(0, keyRequests)
    }

    @Test
    fun customHeadersAreDecryptedOnceAndCacheIsUpdatedOnSave() {
        val headers = listOf(
            CustomHeader("Authorization", "Basic a"),
            CustomHeader("X-Token", "b"),
        )
        store.saveCustomHeaders(headers)
        val cold = freshStore()
        keyRequests = 0

        assertEquals(LoadedCustomHeaders(headers, unreadableCount = 0), cold.loadCustomHeaders())
        assertEquals(2, keyRequests)
        assertEquals(headers, cold.loadCustomHeaders().headers)
        assertEquals(2, keyRequests)

        val updated = listOf(CustomHeader("X-New", "c"))
        store.saveCustomHeaders(updated)
        keyRequests = 0

        assertEquals(LoadedCustomHeaders(updated, unreadableCount = 0), store.loadCustomHeaders())
        assertEquals(0, keyRequests)

        store.saveCustomHeaders(emptyList())
        keyRequests = 0

        assertEquals(
            LoadedCustomHeaders(emptyList(), unreadableCount = 0),
            store.loadCustomHeaders(),
        )
        assertEquals(0, keyRequests)
    }

    @Test
    fun lastfmAndSpotifySecretsAreEncryptedAndClearable() {
        store.saveLastfmApiKey("lastfm-key")
        store.saveSpotifyClientSecret("spotify-secret")
        val cold = freshStore()

        assertEquals("lastfm-key", cold.loadLastfmApiKey())
        assertEquals("spotify-secret", cold.loadSpotifyClientSecret())

        store.clearLastfmApiKey()
        store.clearSpotifyClientSecret()

        assertNull(cold.loadLastfmApiKey())
        assertNull(cold.loadSpotifyClientSecret())
    }

    @Test
    fun concurrentReadsShareSingleDecryption() {
        store.saveApiKey("api-key-concurrent")
        val cold = freshStore()
        keyRequests = 0
        val threadCount = 8
        val start = CountDownLatch(1)
        val done = CountDownLatch(threadCount)
        val results = Collections.synchronizedList(mutableListOf<String?>())

        repeat(threadCount) {
            Thread {
                start.await()
                results += cold.loadApiKey()
                done.countDown()
            }.start()
        }
        start.countDown()

        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertEquals(1, keyRequests)
        assertEquals(List(threadCount) { "api-key-concurrent" }, results.toList())
    }
}
