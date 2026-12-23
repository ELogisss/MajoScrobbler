package dev.elogisss.majoscrobbler.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.network.CustomHeader
import dev.elogisss.majoscrobbler.rules.RulesRepository
import dev.elogisss.majoscrobbler.maloja.AdminSession
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.security.AdminSessionManager
import dev.elogisss.majoscrobbler.security.ApiKeyCipher
import dev.elogisss.majoscrobbler.security.ApiKeyStore
import dev.elogisss.majoscrobbler.security.SecretKeyProvider
import dev.elogisss.majoscrobbler.settings.SettingsRepository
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
class ConfigBackupCredentialIsolationTest {
    private lateinit var context: Context
    private lateinit var settings: SettingsRepository
    private lateinit var manager: ConfigBackupManager
    private lateinit var adminSessions: AdminSessionManager
    private var onServerUrlChanged: suspend () -> Unit = {}

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("majoscrobbler_secrets", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val cipher = ApiKeyCipher(
            object : SecretKeyProvider {
                override fun getOrCreateKey() = SecretKeySpec(ByteArray(32) { 9 }, "AES")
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
        manager = ConfigBackupManager(
            settingsRepository = settings,
            rulesRepository = RulesRepository(context),
            adminSessionManager = adminSessions,
        )
    }

    @After
    fun tearDown() {
        onServerUrlChanged = {}
        runTest {
            settings.setServerUrl("")
            settings.clearApiKey()
            settings.clearAdminPassword()
            settings.saveCustomHeaders(emptyList())
        }
    }

    @Test
    fun importingYamlForAnotherHostClearsSavedCredentials() = runTest {
        settings.setServerUrl("https://old.example")
        settings.saveApiKey("old-key")
        settings.saveCustomHeaders(
            listOf(
                CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
                CustomHeader("X-Old", "viejo"),
            ),
        )
        settings.saveAdminPassword("admin-secreta")
        val yaml = """
            version: 1
            settings:
              server_url: https://new.example
            headers:
              - name: Authorization
            rules: []
        """.trimIndent()

        val outcome = manager.importYaml(yaml, ImportMode.MERGE)

        assertTrue(outcome is ImportOutcome.Success)
        assertEquals("https://new.example", settings.currentServerUrl())
        assertNull(settings.loadApiKey())
        assertEquals(
            listOf(CustomHeader("Authorization", "")),
            settings.loadCustomHeaders(),
        )
        assertNull(settings.loadAdminPassword())
    }

    @Test
    fun importingYamlForAnotherHostLogsOutAdminSession() = runTest {
        settings.setServerUrl("https://old.example")
        adminSessions.login("admin-secreta", remember = true)
        assertTrue(adminSessions.hasActiveSession())
        val yaml = """
            version: 1
            settings:
              server_url: https://new.example
            rules: []
        """.trimIndent()

        val outcome = manager.importYaml(yaml, ImportMode.REPLACE)

        assertTrue(outcome is ImportOutcome.Success)
        assertFalse(adminSessions.hasActiveSession())
        assertNull(settings.loadAdminPassword())
    }

    @Test
    fun importingYamlForSameHostKeepsSavedCredentials() = runTest {
        settings.setServerUrl("https://same.example")
        settings.saveApiKey("old-key")
        settings.saveCustomHeaders(listOf(CustomHeader("Authorization", "Basic dXNlcjpwYXNz")))
        settings.saveAdminPassword("admin-secreta")
        val yaml = """
            version: 1
            settings:
              server_url: https://same.example/otra-ruta
            headers:
              - name: Authorization
            rules: []
        """.trimIndent()

        val outcome = manager.importYaml(yaml, ImportMode.REPLACE)

        assertTrue(outcome is ImportOutcome.Success)
        assertEquals("https://same.example/otra-ruta", settings.currentServerUrl())
        assertEquals("old-key", settings.loadApiKey())
        assertEquals(
            listOf(CustomHeader("Authorization", "Basic dXNlcjpwYXNz")),
            settings.loadCustomHeaders(),
        )
        assertEquals("admin-secreta", settings.loadAdminPassword())
    }

    @Test
    fun importingYamlForCurrentServerAfterBlankOrInvalidUrlDoesNotInheritCredentials() = runTest {
        for (brokenUrl in listOf("", "x")) {
            settings.setServerUrl("https://old.example")
            settings.saveApiKey("old-key")
            settings.saveCustomHeaders(
                listOf(
                    CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
                    CustomHeader("X-Old", "viejo"),
                ),
            )
            settings.saveAdminPassword("admin-secreta")
            settings.setServerUrl(brokenUrl)
            val yaml = """
                version: 1
                settings:
                  server_url: https://new.example
                headers:
                  - name: Authorization
                rules: []
            """.trimIndent()

            val outcome = manager.importYaml(yaml, ImportMode.MERGE)

            assertTrue("url previa '$brokenUrl'", outcome is ImportOutcome.Success)
            assertEquals("https://new.example", settings.currentServerUrl())
            assertNull("apiKey con previa '$brokenUrl'", settings.loadApiKey())
            assertEquals(
                listOf(CustomHeader("Authorization", "")),
                settings.loadCustomHeaders(),
            )
            assertNull(settings.loadAdminPassword())
        }
    }

    @Test
    fun importingYamlForAnotherHostUsesImportedSecretsWhenPresent() = runTest {
        settings.setServerUrl("https://old.example")
        settings.saveApiKey("old-key")
        settings.saveCustomHeaders(listOf(CustomHeader("X-Old", "viejo")))
        val yaml = """
            version: 1
            settings:
              server_url: https://new.example
              api_key: nueva-key
            headers:
              - name: X-Nuevo
                value: nuevo
            rules: []
        """.trimIndent()

        val outcome = manager.importYaml(yaml, ImportMode.REPLACE)

        assertTrue(outcome is ImportOutcome.Success)
        assertEquals("nueva-key", settings.loadApiKey())
        assertEquals(listOf(CustomHeader("X-Nuevo", "nuevo")), settings.loadCustomHeaders())
        assertFalse(settings.loadCustomHeaders().any { it.name == "X-Old" })
    }

    @Test
    fun importingYamlForAnotherHostClearsOldCredentialsAndSessionBeforeChangingServerUrl() = runTest {
        settings.setServerUrl("https://old.example")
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
        val yaml = """
            version: 1
            settings:
              server_url: https://new.example
              api_key: nueva-key
            headers:
              - name: X-Nuevo
                value: nuevo
            rules: []
        """.trimIndent()

        val outcome = manager.importYaml(yaml, ImportMode.REPLACE)

        assertTrue(outcome is ImportOutcome.Success)
        assertEquals(1, callbackCalls)
        assertEquals("https://new.example", settings.currentServerUrl())
        assertEquals("nueva-key", settings.loadApiKey())
        assertEquals(listOf(CustomHeader("X-Nuevo", "nuevo")), settings.loadCustomHeaders())
        assertNull(settings.loadAdminPassword())
        assertFalse(adminSessions.hasActiveSession())
    }
}
