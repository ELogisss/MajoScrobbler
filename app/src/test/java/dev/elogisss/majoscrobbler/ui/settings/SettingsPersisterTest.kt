package dev.elogisss.majoscrobbler.ui.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.maloja.AdminSession
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.network.CustomHeader
import dev.elogisss.majoscrobbler.security.AdminSessionManager
import dev.elogisss.majoscrobbler.security.ApiKeyCipher
import dev.elogisss.majoscrobbler.security.ApiKeyStore
import dev.elogisss.majoscrobbler.security.SecretKeyProvider
import dev.elogisss.majoscrobbler.settings.SettingsRepository
import java.util.Base64
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsPersisterTest {
    private lateinit var context: Context
    private lateinit var settings: SettingsRepository
    private lateinit var adminSessions: AdminSessionManager
    private lateinit var persister: SettingsPersister
    private var onServerUrlChanged: suspend () -> Unit = {}
    private var syncEnqueues = 0

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("majoscrobbler_secrets", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val cipher = ApiKeyCipher(
            object : SecretKeyProvider {
                override fun getOrCreateKey() = SecretKeySpec(ByteArray(32) { 11 }, "AES")
            },
        )
        onServerUrlChanged = {}
        settings = SettingsRepository(
            context,
            ApiKeyStore(context, cipher),
            onServerUrlChanged = { onServerUrlChanged() },
        )
        adminSessions = AdminSessionManager(
            loadPassword = { settings.loadAdminPassword() },
            savePassword = { settings.saveAdminPassword(it) },
            clearPassword = { settings.clearAdminPassword() },
            login = { MalojaResult.Success(AdminSession(token = "token-prueba")) },
        )
        persister = SettingsPersister(settings, adminSessions) { syncEnqueues += 1 }
        syncEnqueues = 0
    }

    @After
    fun tearDown() {
        onServerUrlChanged = {}
        syncEnqueues = 0
        runTest {
            settings.setServerUrl("")
            settings.clearApiKey()
            settings.clearAdminPassword()
            settings.saveCustomHeaders(emptyList())
        }
    }

    private fun basic(user: String, password: String): String =
        "Basic " + Base64.getEncoder().encodeToString("$user:$password".toByteArray(Charsets.UTF_8))

    @Test
    fun savingNewServerUrlEnqueuesPendingSync() = runTest {
        settings.setServerUrl("https://a.example")
        val draft = SettingsDraft(
            serverUrl = "https://b.example",
            apiKeyInput = "",
            headers = emptyList(),
            basicUserInput = "",
            basicPasswordInput = "",
        )

        val result = persister.persist(draft)

        assertTrue(result is SettingsPersistResult.Persisted)
        assertEquals(1, syncEnqueues)
    }

    @Test
    fun savingNewApiKeyEnqueuesPendingSync() = runTest {
        settings.setServerUrl("https://a.example")
        val draft = SettingsDraft(
            serverUrl = "https://a.example",
            apiKeyInput = "new-key",
            headers = emptyList(),
            basicUserInput = "",
            basicPasswordInput = "",
        )

        val result = persister.persist(draft)

        assertTrue(result is SettingsPersistResult.Persisted)
        assertEquals("new-key", settings.loadApiKey())
        assertEquals(1, syncEnqueues)
    }

    @Test
    fun savingWithoutUrlOrKeyChangeDoesNotEnqueueSync() = runTest {
        settings.setServerUrl("https://a.example")
        val draft = SettingsDraft(
            serverUrl = "https://a.example",
            apiKeyInput = "",
            headers = emptyList(),
            basicUserInput = "",
            basicPasswordInput = "",
        )

        val result = persister.persist(draft)

        assertTrue(result is SettingsPersistResult.Persisted)
        assertEquals(0, syncEnqueues)
    }

    @Test
    fun originChangeWithoutStoredCredentialsSavesNewBasicAuthTypedOnScreen() = runTest {
        settings.setServerUrl("https://a.example")
        val draft = SettingsDraft(
            serverUrl = "https://b.example",
            apiKeyInput = "",
            headers = emptyList(),
            basicUserInput = "nuevo",
            basicPasswordInput = "secreto",
        )

        val result = persister.persist(draft)

        assertTrue(result is SettingsPersistResult.Persisted)
        assertEquals("https://b.example", settings.currentServerUrl())
        assertEquals(
            listOf(CustomHeader("Authorization", basic("nuevo", "secreto"))),
            settings.loadCustomHeaders(),
        )
        val persisted = result as SettingsPersistResult.Persisted
        assertEquals(
            listOf(HeaderDraft("Authorization", basic("nuevo", "secreto"))),
            persisted.headers,
        )
        assertTrue(persisted.usedBasicInput)
    }

    @Test
    fun originChangeWithStoredCredentialsAndConfirmationKeepsOnlyNewHeaders() = runTest {
        settings.setServerUrl("https://a.example")
        settings.saveApiKey("old-key")
        settings.saveCustomHeaders(
            listOf(
                CustomHeader("X-Old", "viejo"),
                CustomHeader("X-Replaced", "anterior"),
            ),
        )
        adminSessions.login("admin-secreta", remember = true)
        assertTrue(adminSessions.hasActiveSession())
        val draft = SettingsDraft(
            serverUrl = "https://b.example",
            apiKeyInput = "",
            headers = listOf(
                HeaderDraft("X-Old", "viejo"),
                HeaderDraft("X-Replaced", "nuevo-valor"),
                HeaderDraft("X-New", "nuevo"),
            ),
            basicUserInput = "nuevo",
            basicPasswordInput = "secreto",
        )

        val pending = persister.persist(draft)
        assertEquals(SettingsPersistResult.ConfirmationRequired, pending)
        assertEquals("https://a.example", settings.currentServerUrl())
        assertEquals("old-key", settings.loadApiKey())

        val result = persister.persist(draft, originChangeConfirmed = true)

        assertTrue(result is SettingsPersistResult.Persisted)
        assertEquals("https://b.example", settings.currentServerUrl())
        assertNull(settings.loadApiKey())
        assertNull(settings.loadAdminPassword())
        assertFalse(adminSessions.hasActiveSession())
        val expectedHeaders = listOf(
            CustomHeader("X-Replaced", "nuevo-valor"),
            CustomHeader("X-New", "nuevo"),
            CustomHeader("Authorization", basic("nuevo", "secreto")),
        )
        assertEquals(expectedHeaders, settings.loadCustomHeaders())
        val persisted = result as SettingsPersistResult.Persisted
        assertEquals(
            expectedHeaders.map { HeaderDraft(it.name, it.value) },
            persisted.headers,
        )
        assertTrue(persisted.usedBasicInput)
    }

    @Test
    fun originChangeClearsOldCredentialsAndAdminSessionBeforeChangingServerUrl() = runTest {
        settings.setServerUrl("https://a.example")
        settings.saveApiKey("old-key")
        settings.saveCustomHeaders(listOf(CustomHeader("X-Old", "viejo")))
        adminSessions.login("admin-secreta", remember = true)
        assertTrue(adminSessions.hasActiveSession())
        var callbackCalls = 0
        onServerUrlChanged = {
            callbackCalls++
            assertNull("API key anterior", settings.loadApiKey())
            assertEquals(
                "cabeceras anteriores",
                emptyList<CustomHeader>(),
                settings.loadCustomHeaders(),
            )
            assertNull("contraseña de admin anterior", settings.loadAdminPassword())
            assertFalse("sesión de admin anterior", adminSessions.hasActiveSession())
        }
        val draft = SettingsDraft(
            serverUrl = "https://b.example",
            apiKeyInput = "new-key",
            headers = listOf(HeaderDraft("X-Nuevo", "nuevo")),
            basicUserInput = "",
            basicPasswordInput = "",
        )

        val result = persister.persist(draft, originChangeConfirmed = true)

        assertTrue(result is SettingsPersistResult.Persisted)
        assertEquals(1, callbackCalls)
        assertEquals("https://b.example", settings.currentServerUrl())
        assertEquals("new-key", settings.loadApiKey())
        assertEquals(listOf(CustomHeader("X-Nuevo", "nuevo")), settings.loadCustomHeaders())
        assertNull(settings.loadAdminPassword())
        assertFalse(adminSessions.hasActiveSession())
    }
}
