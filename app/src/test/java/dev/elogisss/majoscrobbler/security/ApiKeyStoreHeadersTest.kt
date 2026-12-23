package dev.elogisss.majoscrobbler.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.network.CustomHeader
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ApiKeyStoreHeadersTest {
    private lateinit var context: Context
    private lateinit var store: ApiKeyStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("majoscrobbler_secrets", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val key = SecretKeySpec(ByteArray(32) { 3 }, "AES")
        val cipher = ApiKeyCipher(
            object : SecretKeyProvider {
                override fun getOrCreateKey() = key
            },
        )
        store = ApiKeyStore(context, cipher)
    }

    @Test
    fun headerValuesRoundTripAndAreNotStoredInClear() {
        val secret = "Basic dXNlcjpwYXNzLXNlY3Jeto"
        val token = "token-secreto-123"
        val headers = listOf(
            CustomHeader("Authorization", secret),
            CustomHeader("X-Token", token),
        )

        store.saveCustomHeaders(headers)

        assertEquals(headers, store.loadCustomHeaders().headers)
        val prefs = context.getSharedPreferences("majoscrobbler_secrets", Context.MODE_PRIVATE)
        val stored = prefs.all.values.joinToString("\n")
        assertTrue(stored.contains("Authorization"))
        assertTrue(stored.contains("X-Token"))
        assertFalse(stored.contains(secret))
        assertFalse(stored.contains(token))
    }

    @Test
    fun adminPasswordRoundTripsEncryptedAndCanBeCleared() {
        val password = "admin-super-secreto"

        store.saveAdminPassword(password)

        assertEquals(password, store.loadAdminPassword())
        val prefs = context.getSharedPreferences("majoscrobbler_secrets", Context.MODE_PRIVATE)
        val stored = prefs.all.values.joinToString("\n")
        assertFalse(stored.contains(password))

        store.clearAdminPassword()

        assertEquals(null, store.loadAdminPassword())
    }

    @Test
    fun corruptHeaderCipherIsReportedInsteadOfSilentlyDiscarded() {
        store.saveCustomHeaders(
            listOf(
                CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
                CustomHeader("X-Token", "token-secreto"),
            ),
        )
        val prefs = context.getSharedPreferences("majoscrobbler_secrets", Context.MODE_PRIVATE)
        val raw = prefs.getString("custom_headers", null)!!
        val array = Json.parseToJsonElement(raw).jsonArray
        val corrupted = JsonArray(
            array.mapIndexed { index, element ->
                if (index == 0) {
                    JsonObject(
                        element.jsonObject + ("encryptedValue" to JsonPrimitive("no-es-cifrado")),
                    )
                } else {
                    element
                }
            },
        )
        prefs.edit().putString("custom_headers", corrupted.toString()).commit()

        val loaded = store.loadCustomHeaders()

        assertEquals(1, loaded.unreadableCount)
        assertEquals(
            listOf(CustomHeader("X-Token", "token-secreto")),
            loaded.headers,
        )
    }

    @Test
    fun clearAdminPasswordDoesNotRemoveApiKey() {
        store.saveApiKey("api-key")
        store.saveAdminPassword("admin-pass")

        store.clearAdminPassword()

        assertEquals("api-key", store.loadApiKey())
        assertEquals(null, store.loadAdminPassword())
    }
}
