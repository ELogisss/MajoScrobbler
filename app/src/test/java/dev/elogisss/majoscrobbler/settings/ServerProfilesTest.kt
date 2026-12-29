package dev.elogisss.majoscrobbler.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.DEFAULT_SERVER_PROFILE_ID
import dev.elogisss.majoscrobbler.network.CustomHeader
import dev.elogisss.majoscrobbler.security.ApiKeyCipher
import dev.elogisss.majoscrobbler.security.ApiKeyStore
import dev.elogisss.majoscrobbler.security.SecretKeyProvider
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.flow.first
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
class ServerProfilesTest {
    private lateinit var context: Context
    private lateinit var store: ApiKeyStore
    private lateinit var repository: SettingsRepository
    private var callbacks = 0
    private val deletedProfiles = mutableListOf<String>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("majoscrobbler_secrets", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val cipher = ApiKeyCipher(
            object : SecretKeyProvider {
                override fun getOrCreateKey() = SecretKeySpec(ByteArray(32) { 5 }, "AES")
            },
        )
        store = ApiKeyStore(context, cipher)
        repository = newRepository()
        runTest { cleanupProfiles() }
        callbacks = 0
        deletedProfiles.clear()
    }

    @After
    fun tearDown() {
        runTest { cleanupProfiles() }
        callbacks = 0
        deletedProfiles.clear()
    }

    private fun newRepository(): SettingsRepository = SettingsRepository(
        context = context,
        apiKeyStore = store,
        onProfileDeleted = { id -> deletedProfiles += id },
        onServerUrlChanged = { callbacks += 1 },
    )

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
    fun migrationFromLegacyServerUrlCreatesDefaultProfile() {
        val state = parseServerProfiles(
            rawProfiles = null,
            legacyUrl = "https://legacy.example",
            savedActiveId = null,
        )

        assertEquals(1, state.profiles.size)
        val profile = state.profiles.single()
        assertEquals(DEFAULT_SERVER_PROFILE_ID, profile.id)
        assertEquals("https://legacy.example", profile.url)
        assertEquals(DEFAULT_SERVER_PROFILE_ID, state.activeProfileId)
    }

    @Test
    fun corruptProfilesJsonFallsBackToLegacyDefault() {
        val state = parseServerProfiles(
            rawProfiles = "{no-es-json",
            legacyUrl = "https://legacy.example",
            savedActiveId = "otro",
        )

        assertEquals(1, state.profiles.size)
        assertEquals(DEFAULT_SERVER_PROFILE_ID, state.activeProfileId)
        assertEquals("https://legacy.example", state.profiles.single().url)
    }

    @Test
    fun addSwitchAndDeleteProfilesAreIsolated() = runTest {
        repository.setServerUrl("https://default.example")
        val added = repository.addProfile("Casa", "https://casa.example")
        assertTrue(added.id != DEFAULT_SERVER_PROFILE_ID)
        assertEquals(2, repository.profiles.first().size)

        assertTrue(repository.setActiveProfile(added.id))
        assertEquals("https://casa.example", repository.currentServerUrl())
        repository.saveApiKey("key-casa")
        repository.saveCustomHeaders(listOf(CustomHeader("X-Casa", "casa")))
        repository.saveAdminPassword("admin-casa")

        assertTrue(repository.setActiveProfile(DEFAULT_SERVER_PROFILE_ID))
        assertEquals("https://default.example", repository.currentServerUrl())
        assertNull(repository.loadApiKey())
        assertEquals(emptyList<CustomHeader>(), repository.loadCustomHeaders())
        assertNull(repository.loadAdminPassword())
        repository.saveApiKey("key-default")

        assertTrue(repository.setActiveProfile(added.id))
        assertEquals("key-casa", repository.loadApiKey())
        assertEquals(listOf(CustomHeader("X-Casa", "casa")), repository.loadCustomHeaders())
        assertEquals("admin-casa", repository.loadAdminPassword())

        val callbackCountBefore = callbacks
        assertTrue(repository.deleteProfile(added.id))
        assertEquals(callbackCountBefore + 1, callbacks)
        assertEquals(DEFAULT_SERVER_PROFILE_ID, repository.activeProfileId.first())
        assertEquals("https://default.example", repository.currentServerUrl())
        assertEquals("key-default", repository.loadApiKey())
        assertNull(store.loadApiKey(added.id))
        assertNull(store.loadAdminPassword(added.id))
        assertEquals(emptyList<CustomHeader>(), store.loadCustomHeaders(added.id).headers)
    }

    @Test
    fun switchingProfilePurgesCacheOnlyWhenUrlChanges() = runTest {
        repository.setServerUrl("https://a.example")
        val same = repository.addProfile("Mismo", "https://a.example")
        val other = repository.addProfile("Otro", "https://b.example")
        callbacks = 0

        assertFalse(repository.setActiveProfile(DEFAULT_SERVER_PROFILE_ID))
        assertFalse(repository.setActiveProfile(same.id))
        assertEquals(0, callbacks)

        assertTrue(repository.setActiveProfile(other.id))
        assertEquals(1, callbacks)
        assertTrue(repository.setActiveProfile(DEFAULT_SERVER_PROFILE_ID))
        assertEquals(2, callbacks)
    }

    @Test
    fun cannotDeleteLastProfile() = runTest {
        val only = repository.profiles.first().single()

        assertFalse(repository.deleteProfile(only.id))
        assertEquals(1, repository.profiles.first().size)
    }

    @Test
    fun deletingProfileNotifiesCleanupForItsPendingQueue() = runTest {
        repository.setServerUrl("https://default.example")
        val added = repository.addProfile("Casa", "https://casa.example")
        deletedProfiles.clear()

        assertTrue(repository.deleteProfile(added.id))

        assertEquals(listOf(added.id), deletedProfiles)
    }

    @Test
    fun updatingActiveUrlUpdatesThatProfileOnly() = runTest {
        repository.setServerUrl("https://old.example")
        val second = repository.addProfile("Segundo", "https://second.example")
        repository.setServerUrl("https://new-path.example")
        val profiles = repository.profiles.first()

        assertEquals("https://new-path.example", profiles.first { it.id == DEFAULT_SERVER_PROFILE_ID }.url)
        assertEquals("https://second.example", profiles.first { it.id == second.id }.url)
    }
}
