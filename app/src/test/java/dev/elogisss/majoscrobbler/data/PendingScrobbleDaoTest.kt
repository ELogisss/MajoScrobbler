package dev.elogisss.majoscrobbler.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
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
class PendingScrobbleDaoTest {
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var dao: PendingScrobbleDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.pendingScrobbleDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun scrobble(
        artists: List<String> = listOf("Artista"),
        title: String = "Canción",
        album: String? = "Álbum",
        durationSeconds: Long? = 120L,
        lengthSeconds: Long? = 200L,
        time: Long = 1_700_000_000L,
        status: ScrobbleStatus = ScrobbleStatus.PENDING,
        lastError: String? = null,
        lastAttemptAt: Long? = null,
        attempts: Int = 0,
        albumArtists: List<String> = emptyList(),
        profileId: String = "default",
    ) = PendingScrobble(
        artists = artists,
        title = title,
        album = album,
        durationSeconds = durationSeconds,
        lengthSeconds = lengthSeconds,
        time = time,
        status = status,
        lastError = lastError,
        lastAttemptAt = lastAttemptAt,
        attempts = attempts,
        albumArtists = albumArtists,
        profileId = profileId,
    )

    @Test
    fun insertAndGetByIdRoundTripsAllFields() = runTest {
        val inserted = scrobble(
            artists = listOf("Artista Uno", "Artista Dos"),
            title = "Título con ñ y comillas \"raras\"",
            album = null,
            durationSeconds = 125L,
            lengthSeconds = 250L,
            time = 1_650_000_000L,
        )
        val id = dao.insert(inserted)
        assertTrue(id > 0L)

        val loaded = dao.getById(id)
        assertNotNull(loaded)
        assertEquals(inserted.copy(id = id), loaded)
        assertEquals(listOf("Artista Uno", "Artista Dos"), loaded!!.artists)
        assertNull(loaded.album)
    }

    @Test
    fun defaultStatusIsPendingAndAttemptsStartAtZero() = runTest {
        val id = dao.insert(scrobble())
        val loaded = dao.getById(id)!!
        assertEquals(ScrobbleStatus.PENDING, loaded.status)
        assertEquals(0, loaded.attempts)
        assertNull(loaded.lastError)
        assertNull(loaded.lastAttemptAt)
    }

    @Test
    fun listPendingReturnsOnlyPendingOrderedByTime() = runTest {
        val pendingLate = dao.insert(scrobble(title = "Tarde", time = 300L))
        val pendingEarly = dao.insert(scrobble(title = "Temprano", time = 100L))
        val sent = dao.insert(scrobble(title = "Enviado", time = 200L, status = ScrobbleStatus.SENT))
        val failed = dao.insert(scrobble(title = "Fallido", time = 150L, status = ScrobbleStatus.FAILED))

        val pending = dao.listPending()
        assertEquals(listOf(pendingEarly, pendingLate), pending.map { it.id })
        assertEquals(listOf("Temprano", "Tarde"), pending.map { it.title })

        assertEquals(listOf(sent), dao.listByStatus(ScrobbleStatus.SENT).map { it.id })
        assertEquals(listOf(failed), dao.listByStatus(ScrobbleStatus.FAILED).map { it.id })
        assertEquals(2, dao.listByStatus(ScrobbleStatus.PENDING).size)
    }

    @Test
    fun markSentUpdatesStatusAndClearsError() = runTest {
        val id = dao.insert(
            scrobble(
                status = ScrobbleStatus.PENDING,
                lastError = "timeout",
                lastAttemptAt = 1_000L,
                attempts = 2,
            ),
        )

        val updated = dao.markSent(id, attemptedAtEpochSeconds = 2_000L)

        assertEquals(1, updated)
        val loaded = dao.getById(id)!!
        assertEquals(ScrobbleStatus.SENT, loaded.status)
        assertNull(loaded.lastError)
        assertEquals(2_000L, loaded.lastAttemptAt)
        assertEquals(3, loaded.attempts)
        assertTrue(dao.listPending().isEmpty())
        assertEquals(1, dao.countByStatus(ScrobbleStatus.SENT))
        assertEquals(0, dao.countPending())
    }

    @Test
    fun markFailedStoresReasonTimestampAndIncrementsAttempts() = runTest {
        val id = dao.insert(scrobble())

        val first = dao.markFailed(id, reason = "409 duplicate_timestamp", attemptedAtEpochSeconds = 1_000L)
        assertEquals(1, first)
        val afterFirst = dao.getById(id)!!
        assertEquals(ScrobbleStatus.FAILED, afterFirst.status)
        assertEquals("409 duplicate_timestamp", afterFirst.lastError)
        assertEquals(1_000L, afterFirst.lastAttemptAt)
        assertEquals(1, afterFirst.attempts)

        val second = dao.markFailed(id, reason = "500 server error", attemptedAtEpochSeconds = 2_000L)
        assertEquals(1, second)
        val afterSecond = dao.getById(id)!!
        assertEquals(ScrobbleStatus.FAILED, afterSecond.status)
        assertEquals("500 server error", afterSecond.lastError)
        assertEquals(2_000L, afterSecond.lastAttemptAt)
        assertEquals(2, afterSecond.attempts)
        assertEquals(0, dao.countPending())
        assertEquals(1, dao.countByStatus(ScrobbleStatus.FAILED))
    }

    @Test
    fun markSentAndMarkFailedReturnZeroForUnknownId() = runTest {
        assertEquals(0, dao.markSent(id = 999L, attemptedAtEpochSeconds = 1_000L))
        assertEquals(0, dao.markFailed(id = 999L, reason = "x", attemptedAtEpochSeconds = 1_000L))
        assertNull(dao.getById(999L))
    }

    @Test
    fun countsByStatusAreAccurate() = runTest {
        dao.insert(scrobble(title = "P1", time = 1L))
        dao.insert(scrobble(title = "P2", time = 2L))
        dao.insert(scrobble(title = "P3", time = 3L))
        dao.insert(scrobble(title = "S1", time = 4L, status = ScrobbleStatus.SENT))
        dao.insert(scrobble(title = "F1", time = 5L, status = ScrobbleStatus.FAILED))
        dao.insert(scrobble(title = "F2", time = 6L, status = ScrobbleStatus.FAILED))

        assertEquals(3, dao.countPending())
        assertEquals(3, dao.countByStatus(ScrobbleStatus.PENDING))
        assertEquals(1, dao.countByStatus(ScrobbleStatus.SENT))
        assertEquals(2, dao.countByStatus(ScrobbleStatus.FAILED))
    }

    @Test
    fun albumArtistsRoundTripWithSpecialCharactersAndDefaultEmpty() = runTest {
        val albumArtists = listOf("Various Artists", "Sigur Rós")
        val id = dao.insert(scrobble(albumArtists = albumArtists))
        assertEquals(albumArtists, dao.getById(id)!!.albumArtists)

        val defaultId = dao.insert(scrobble())
        assertEquals(emptyList<String>(), dao.getById(defaultId)!!.albumArtists)
    }

    @Test
    fun artistsWithSpecialCharactersSurviveConversion() = runTest {
        val artists = listOf("AC/DC", "Sigur Rós", "A, B", "日本語")
        val id = dao.insert(scrobble(artists = artists))
        assertEquals(artists, dao.getById(id)!!.artists)
    }

    @Test
    fun recordRetryKeepsPendingAndRecordsReason() = runTest {
        val id = dao.insert(scrobble())

        assertEquals(1, dao.recordRetry(id, reason = "sin red", attemptedAtEpochSeconds = 1_000L))
        val loaded = dao.getById(id)!!
        assertEquals(ScrobbleStatus.PENDING, loaded.status)
        assertEquals("sin red", loaded.lastError)
        assertEquals(1_000L, loaded.lastAttemptAt)
        assertEquals(1, loaded.attempts)
    }

    @Test
    fun resetFailedToPendingOnlyAffectsFailed() = runTest {
        val failed = dao.insert(scrobble(title = "F", status = ScrobbleStatus.FAILED, lastError = "409"))
        val pending = dao.insert(scrobble(title = "P", lastError = "timeout"))
        val sent = dao.insert(scrobble(title = "S", status = ScrobbleStatus.SENT))

        assertEquals(1, dao.resetFailedToPending())

        assertEquals(ScrobbleStatus.PENDING, dao.getById(failed)!!.status)
        assertNull(dao.getById(failed)!!.lastError)
        assertEquals(ScrobbleStatus.PENDING, dao.getById(pending)!!.status)
        assertEquals("timeout", dao.getById(pending)!!.lastError)
        assertEquals(ScrobbleStatus.SENT, dao.getById(sent)!!.status)
    }

    @Test
    fun deleteByIdAndDeleteSentOlderThan() = runTest {
        val oldSent = dao.insert(scrobble(title = "old", status = ScrobbleStatus.SENT, lastAttemptAt = 100L))
        val newSent = dao.insert(scrobble(title = "new", status = ScrobbleStatus.SENT, lastAttemptAt = 500L))
        val pending = dao.insert(scrobble(title = "p", lastAttemptAt = 100L))

        assertEquals(1, dao.deleteSentOlderThan(cutoffEpochSeconds = 300L))
        assertNull(dao.getById(oldSent))
        assertNotNull(dao.getById(newSent))
        assertNotNull(dao.getById(pending))

        assertEquals(1, dao.deleteById(pending))
        assertNull(dao.getById(pending))
        assertEquals(0, dao.deleteById(pending))
    }

    @Test
    fun observeQueueEmitsPendingAndFailedOnly() = runTest {
        dao.insert(scrobble(title = "P", status = ScrobbleStatus.PENDING, time = 1L))
        dao.insert(scrobble(title = "F", status = ScrobbleStatus.FAILED, time = 2L))
        dao.insert(scrobble(title = "S", status = ScrobbleStatus.SENT, time = 3L))

        val queue = dao.observeQueue().first()
        assertEquals(listOf("P", "F"), queue.map { it.title })
        assertEquals(listOf("P"), dao.observePending().first().map { it.title })
    }

    @Test
    fun profileIdRoundTripsAndDefaultsToDefault() = runTest {
        val custom = dao.insert(scrobble(title = "Casa", profileId = "p-casa"))
        assertEquals("p-casa", dao.getById(custom)!!.profileId)

        val defaultId = dao.insert(scrobble(title = "Default"))
        assertEquals("default", dao.getById(defaultId)!!.profileId)
    }

    @Test
    fun markPendingFailedForProfileOnlyMarksPendingRowsOfThatProfile() = runTest {
        val removedPending = dao.insert(
            scrobble(title = "Pendiente fuera", profileId = "p-viejo"),
        )
        val removedFailed = dao.insert(
            scrobble(
                title = "Fallido fuera",
                profileId = "p-viejo",
                status = ScrobbleStatus.FAILED,
                lastError = "timeout",
            ),
        )
        val removedSent = dao.insert(
            scrobble(title = "Enviado fuera", profileId = "p-viejo", status = ScrobbleStatus.SENT),
        )
        val otherPending = dao.insert(scrobble(title = "Otra", profileId = "default"))

        assertEquals(1, dao.markPendingFailedForProfile("p-viejo", "perfil eliminado"))

        val failed = dao.getById(removedPending)!!
        assertEquals(ScrobbleStatus.FAILED, failed.status)
        assertEquals("perfil eliminado", failed.lastError)
        assertEquals("timeout", dao.getById(removedFailed)!!.lastError)
        assertEquals(ScrobbleStatus.SENT, dao.getById(removedSent)!!.status)
        assertEquals(ScrobbleStatus.PENDING, dao.getById(otherPending)!!.status)
    }
}
