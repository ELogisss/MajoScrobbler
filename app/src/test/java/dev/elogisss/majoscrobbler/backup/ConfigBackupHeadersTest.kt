package dev.elogisss.majoscrobbler.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.network.CustomHeader
import dev.elogisss.majoscrobbler.rules.RulesRepository
import dev.elogisss.majoscrobbler.security.ApiKeyCipher
import dev.elogisss.majoscrobbler.security.ApiKeyStore
import dev.elogisss.majoscrobbler.security.SecretKeyProvider
import dev.elogisss.majoscrobbler.settings.SettingsRepository
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConfigBackupHeadersTest {
    private lateinit var settings: SettingsRepository
    private lateinit var manager: ConfigBackupManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = SecretKeySpec(ByteArray(32) { 5 }, "AES")
        val cipher = ApiKeyCipher(
            object : SecretKeyProvider {
                override fun getOrCreateKey() = key
            },
        )
        settings = SettingsRepository(context, ApiKeyStore(context, cipher))
        manager = ConfigBackupManager(settings, RulesRepository(context))
    }

    @Test
    fun legacyImportWithoutHeadersKeepsCurrentHeaders() = runTest {
        val headers = listOf(
            CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
            CustomHeader("X-Token", "token-secreto"),
        )
        settings.setServerUrl("https://legacy.example")
        settings.saveCustomHeaders(headers)
        val legacy = """
            version: 1
            settings:
              server_url: https://legacy.example
            apps:
              allowed: []
              blocked: []
            rules: []
        """.trimIndent()

        val outcome = manager.importYaml(legacy, ImportMode.REPLACE)

        assertTrue(outcome is ImportOutcome.Success)
        assertEquals(headers, settings.loadCustomHeaders())
    }

    @Test
    fun exportOmitsHeaderValuesUnlessSecretsExplicitlyIncluded() = runTest {
        settings.saveCustomHeaders(listOf(CustomHeader("X-Token", "token-secreto")))

        val withoutSecrets = manager.exportYaml(includeApiKey = false)
        assertTrue(withoutSecrets.contains("X-Token"))
        assertTrue(!withoutSecrets.contains("token-secreto"))

        val withSecrets = manager.exportYaml(includeApiKey = true)
        assertTrue(withSecrets.contains("token-secreto"))
    }

    @Test
    fun exportNeverIncludesAdminPasswordEvenWhenSecretsIncluded() = runTest {
        settings.saveAdminPassword("admin-password-secreto")

        val withSecrets = manager.exportYaml(includeApiKey = true)

        assertTrue(!withSecrets.contains("admin-password-secreto"))
    }
}
