package dev.elogisss.majoscrobbler.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
class PendingHistoryManagerTest {
    private lateinit var database: MajoScrobblerDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun manager() = PendingHistoryManager(database.pendingScrobbleDao())

    private fun scrobble(
        title: String,
        time: Long,
        status: ScrobbleStatus = ScrobbleStatus.PENDING,
    ) = PendingScrobble(
        artists = listOf("Ado"),
        title = title,
        album = "Kyougen",
        durationSeconds = 100L,
        lengthSeconds = 180L,
        time = time,
        status = status,
        lastError = if (status == ScrobbleStatus.FAILED) "timeout" else null,
        attempts = if (status == ScrobbleStatus.FAILED) 2 else 0,
        albumArtists = listOf("Ado"),
    )

    @Test
    fun exportIncludesPendingAndFailedOrderedByTimeButExcludesSent() = runTest {
        val dao = database.pendingScrobbleDao()
        dao.insert(scrobble("Fallida", 200L, ScrobbleStatus.FAILED))
        dao.insert(scrobble("Pendiente", 100L, ScrobbleStatus.PENDING))
        dao.insert(scrobble("Enviada", 150L, ScrobbleStatus.SENT))

        val exported = manager().export()
        val parsed = PendingHistoryJsonl.parse(exported) as PendingHistoryParseResult.Success

        assertEquals(listOf("Pendiente", "Fallida"), parsed.entries.map { it.title })
        assertEquals(listOf(100L, 200L), parsed.entries.map { it.time })
    }

    @Test
    fun importInsertsAsPendingWithZeroAttemptsAndSkipsDuplicates() = runTest {
        val dao = database.pendingScrobbleDao()
        dao.insert(scrobble("Existente", 100L, ScrobbleStatus.FAILED))
        val text = PendingHistoryJsonl.export(
            listOf(
                scrobble("Existente", 100L, ScrobbleStatus.FAILED),
                scrobble("Nueva", 200L, ScrobbleStatus.FAILED),
            ),
        )

        val outcome = manager().import(text)

        assertTrue(outcome is PendingHistoryImportOutcome.Success)
        assertEquals(1, (outcome as PendingHistoryImportOutcome.Success).imported)
        assertEquals(1, outcome.skippedDuplicates)
        val queue = dao.observeQueue().first()
        assertEquals(2, queue.size)
        val imported = queue.first { it.title == "Nueva" }
        assertEquals(ScrobbleStatus.PENDING, imported.status)
        assertEquals(0, imported.attempts)
        assertNull(imported.lastError)
        assertEquals("Kyougen", imported.album)
        assertEquals(100L, imported.durationSeconds)
        assertEquals(180L, imported.lengthSeconds)
        assertEquals(listOf("Ado"), imported.albumArtists)
    }

    @Test
    fun importAssignsActiveProfileIdToImportedScrobbles() = runTest {
        val dao = database.pendingScrobbleDao()
        val text = PendingHistoryJsonl.export(listOf(scrobble("Nueva", 200L)))
        val manager = PendingHistoryManager(dao) { "p-casa" }

        val outcome = manager.import(text)

        assertTrue(outcome is PendingHistoryImportOutcome.Success)
        val imported = dao.observeQueue().first().single()
        assertEquals("p-casa", imported.profileId)
    }

    @Test
    fun invalidJsonlReturnsErrorAndInsertsNothing() = runTest {
        val text = PendingHistoryJsonl.export(listOf(scrobble("Válida", 100L))) +
            "\n{no-es-json"

        val outcome = manager().import(text)

        assertTrue(outcome is PendingHistoryImportOutcome.Error)
        assertTrue((outcome as PendingHistoryImportOutcome.Error).message.contains("2"))
        assertTrue(database.pendingScrobbleDao().observeQueue().first().isEmpty())
    }
}
