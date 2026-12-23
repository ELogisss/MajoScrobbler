package dev.elogisss.majoscrobbler.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.rules.RulesRepository
import dev.elogisss.majoscrobbler.security.ApiKeyCipher
import dev.elogisss.majoscrobbler.security.ApiKeyStore
import dev.elogisss.majoscrobbler.security.SecretKeyProvider
import dev.elogisss.majoscrobbler.settings.SettingsRepository
import dev.elogisss.majoscrobbler.viewer.CacheKind
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ServerUrlCachePurgeTest {
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var cache: ViewerCache
    private lateinit var settings: SettingsRepository
    private lateinit var backupManager: ConfigBackupManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        cache = ViewerCache(database.cachedResponseDao(), clock = { NOW })
        val cipher = ApiKeyCipher(
            object : SecretKeyProvider {
                override fun getOrCreateKey() = SecretKeySpec(ByteArray(32) { 7 }, "AES")
            },
        )
        settings = SettingsRepository(
            context = context,
            apiKeyStore = ApiKeyStore(context, cipher),
            onServerUrlChanged = { cache.clear() },
        )
        backupManager = ConfigBackupManager(settings, RulesRepository(context))
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun changingServerUrlInSettingsPurgesViewerCache() = runTest {
        settings.setServerUrl("https://old.example")
        cache.putRaw("pulse?in=thisyear&step=month", CacheKind.HOME_PULSE, "{}", now = NOW)
        assertEquals(1, database.cachedResponseDao().count())

        settings.setServerUrl("https://new.example")

        assertEquals("https://new.example", settings.currentServerUrl())
        assertEquals(0, database.cachedResponseDao().count())
        assertNull(database.cachedResponseDao().getByKey("pulse?in=thisyear&step=month"))
    }

    @Test
    fun savingSameServerUrlKeepsViewerCache() = runTest {
        settings.setServerUrl("https://same.example")
        cache.putRaw("pulse", CacheKind.HOME_PULSE, "{}", now = NOW)

        settings.setServerUrl("https://same.example")

        assertNotNull(database.cachedResponseDao().getByKey("pulse"))
    }

    @Test
    fun importingYamlWithDifferentServerUrlPurgesViewerCache() = runTest {
        settings.setServerUrl("https://old.example")
        cache.putRaw("pulse", CacheKind.HOME_PULSE, "{}", now = NOW)
        val yaml = """
            version: 1
            settings:
              server_url: https://imported.example
            apps:
              allowed: []
              blocked: []
            rules: []
        """.trimIndent()

        val outcome = backupManager.importYaml(yaml, ImportMode.REPLACE)

        assertTrue(outcome is ImportOutcome.Success)
        assertEquals("https://imported.example", settings.currentServerUrl())
        assertEquals(0, database.cachedResponseDao().count())
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
