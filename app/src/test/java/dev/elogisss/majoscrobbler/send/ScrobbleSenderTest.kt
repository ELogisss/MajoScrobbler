package dev.elogisss.majoscrobbler.send

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.PendingScrobbleDao
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.NewScrobbleResponse
import dev.elogisss.majoscrobbler.maloja.NewScrobbleResult
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScrobbleSenderTest {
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

    private suspend fun insert(
        title: String,
        time: Long = 100L,
        profileId: String = "default",
    ): Long = dao.insert(
        PendingScrobble(
            artists = listOf("Artista"),
            title = title,
            time = time,
            profileId = profileId,
        ),
    )

    private fun sender(transport: ScrobbleTransport) = ScrobbleSender(dao, transport) { 5_000L }

    @Test
    fun successAndAlreadyExistsMarkSent() = runTest {
        val first = insert("Una", 1L)
        val second = insert("Dos", 2L)
        val transport = ScrobbleTransport { scrobble ->
            if (scrobble.title == "Una") {
                NewScrobbleResult.Success(NewScrobbleResponse())
            } else {
                NewScrobbleResult.AlreadyExists(NewScrobbleResponse())
            }
        }

        assertEquals(SendOutcome.Synced, sender(transport).sendAll())

        assertEquals(ScrobbleStatus.SENT, dao.getById(first)!!.status)
        assertEquals(ScrobbleStatus.SENT, dao.getById(second)!!.status)
        assertNull(dao.getById(first)!!.lastError)
        assertEquals(1, dao.getById(first)!!.attempts)
    }

    @Test
    fun conflictMarksFailedWithoutRetryAndContinues() = runTest {
        val conflict = insert("Conflicto", 1L)
        val ok = insert("Buena", 2L)
        val transport = ScrobbleTransport { scrobble ->
            if (scrobble.title == "Conflicto") {
                NewScrobbleResult.Conflict(MalojaApiError(409, type = "duplicate_timestamp"))
            } else {
                NewScrobbleResult.Success(NewScrobbleResponse())
            }
        }

        assertEquals(SendOutcome.Synced, sender(transport).sendAll())

        val failed = dao.getById(conflict)!!
        assertEquals(ScrobbleStatus.FAILED, failed.status)
        assertEquals(ScrobbleSender.REASON_CONFLICT, failed.lastError)
        assertEquals(ScrobbleStatus.SENT, dao.getById(ok)!!.status)
    }

    @Test
    fun authFailureStopsQueueAndLeavesPendingWithReason() = runTest {
        val first = insert("Primera", 1L)
        val second = insert("Segunda", 2L)
        var calls = 0
        val transport = ScrobbleTransport {
            calls++
            NewScrobbleResult.AuthFailed(MalojaApiError(403))
        }

        assertEquals(SendOutcome.AuthFailed, sender(transport).sendAll())

        assertEquals(1, calls)
        val loaded = dao.getById(first)!!
        assertEquals(ScrobbleStatus.PENDING, loaded.status)
        assertEquals(ScrobbleSender.REASON_AUTH, loaded.lastError)
        assertEquals(5_000L, loaded.lastAttemptAt)
        assertEquals(ScrobbleStatus.PENDING, dao.getById(second)!!.status)
        assertNull(dao.getById(second)!!.lastError)
    }

    @Test
    fun authFailureInOneProfileDoesNotStopOtherProfiles() = runTest {
        val failing = insert("Perfil roto", 1L, profileId = "p-a")
        val failingNext = insert("Perfil roto 2", 2L, profileId = "p-a")
        val otherProfile = insert("Perfil bueno", 3L, profileId = "p-b")
        val transport = ScrobbleTransport { scrobble ->
            if (scrobble.profileId == "p-a") {
                NewScrobbleResult.AuthFailed(MalojaApiError(403))
            } else {
                NewScrobbleResult.Success(NewScrobbleResponse())
            }
        }

        assertEquals(SendOutcome.AuthFailed, sender(transport).sendAll())

        assertEquals(ScrobbleStatus.PENDING, dao.getById(failing)!!.status)
        assertEquals(ScrobbleSender.REASON_AUTH, dao.getById(failing)!!.lastError)
        assertEquals(ScrobbleStatus.PENDING, dao.getById(failingNext)!!.status)
        assertNull(dao.getById(failingNext)!!.lastError)
        assertEquals(ScrobbleStatus.SENT, dao.getById(otherProfile)!!.status)
    }

    @Test
    fun networkErrorInOneProfileDoesNotStopOtherProfiles() = runTest {
        val failing = insert("Sin red", 1L, profileId = "p-a")
        val otherProfile = insert("Perfil bueno", 2L, profileId = "p-b")
        val transport = ScrobbleTransport { scrobble ->
            if (scrobble.profileId == "p-a") {
                NewScrobbleResult.NetworkError(IOException("timeout"))
            } else {
                NewScrobbleResult.Success(NewScrobbleResponse())
            }
        }

        assertEquals(SendOutcome.Retry, sender(transport).sendAll())

        assertEquals(ScrobbleStatus.PENDING, dao.getById(failing)!!.status)
        assertEquals(ScrobbleSender.REASON_NETWORK, dao.getById(failing)!!.lastError)
        assertEquals(ScrobbleStatus.SENT, dao.getById(otherProfile)!!.status)
    }

    @Test
    fun proxy401StopsQueueWithHeadersReasonAndDistinctOutcome() = runTest {
        val first = insert("Proxy 401", 1L)
        val second = insert("Segunda", 2L)
        var calls = 0
        val transport = ScrobbleTransport {
            calls++
            NewScrobbleResult.UnexpectedResponse(MalojaApiError(401))
        }

        assertEquals(SendOutcome.ProxyAuthFailed, sender(transport).sendAll())

        assertEquals(1, calls)
        val loaded = dao.getById(first)!!
        assertEquals(ScrobbleStatus.PENDING, loaded.status)
        assertEquals(ScrobbleSender.REASON_PROXY_AUTH, loaded.lastError)
        assertEquals(ScrobbleStatus.PENDING, dao.getById(second)!!.status)
        assertNull(dao.getById(second)!!.lastError)
    }

    @Test
    fun serverErrorKeepsPendingForRetry() = runTest {
        val id = insert("Error", 1L)
        val transport = ScrobbleTransport {
            NewScrobbleResult.ServerError(MalojaApiError(500))
        }

        assertEquals(SendOutcome.Retry, sender(transport).sendAll())

        val loaded = dao.getById(id)!!
        assertEquals(ScrobbleStatus.PENDING, loaded.status)
        assertEquals("error del servidor (HTTP 500)", loaded.lastError)
        assertEquals(1, loaded.attempts)
    }

    @Test
    fun networkErrorKeepsPendingForRetry() = runTest {
        val id = insert("Sin red", 1L)
        val transport = ScrobbleTransport {
            NewScrobbleResult.NetworkError(IOException("timeout"))
        }

        assertEquals(SendOutcome.Retry, sender(transport).sendAll())

        val loaded = dao.getById(id)!!
        assertEquals(ScrobbleStatus.PENDING, loaded.status)
        assertEquals(ScrobbleSender.REASON_NETWORK, loaded.lastError)
    }

    @Test
    fun unexpected404KeepsPendingForRetry() = runTest {
        val id = insert("404", 1L)
        val transport = ScrobbleTransport {
            NewScrobbleResult.UnexpectedResponse(MalojaApiError(404))
        }

        assertEquals(SendOutcome.Retry, sender(transport).sendAll())

        val loaded = dao.getById(id)!!
        assertEquals(ScrobbleStatus.PENDING, loaded.status)
        assertEquals(1, loaded.attempts)
        assertNotNull(loaded.lastError)
    }

    @Test
    fun unexpected429KeepsPendingForRetry() = runTest {
        val id = insert("429", 1L)
        val transport = ScrobbleTransport {
            NewScrobbleResult.UnexpectedResponse(MalojaApiError(429))
        }

        assertEquals(SendOutcome.Retry, sender(transport).sendAll())

        val loaded = dao.getById(id)!!
        assertEquals(ScrobbleStatus.PENDING, loaded.status)
        assertEquals(1, loaded.attempts)
    }

    @Test
    fun invalidResponseKeepsPendingForRetry() = runTest {
        val id = insert("No JSON", 1L)
        val transport = ScrobbleTransport {
            NewScrobbleResult.UnexpectedResponse(
                MalojaApiError(200, type = "invalid_response", desc = "Invalid JSON response"),
            )
        }

        assertEquals(SendOutcome.Retry, sender(transport).sendAll())

        val loaded = dao.getById(id)!!
        assertEquals(ScrobbleStatus.PENDING, loaded.status)
        assertEquals(1, loaded.attempts)
    }

    @Test
    fun unexpectedResponseMarksFailedAndContinues() = runTest {
        val bad = insert("Mala", 1L)
        val good = insert("Buena", 2L)
        val transport = ScrobbleTransport { scrobble ->
            if (scrobble.title == "Mala") {
                NewScrobbleResult.UnexpectedResponse(MalojaApiError(400))
            } else {
                NewScrobbleResult.Success(NewScrobbleResponse())
            }
        }

        assertEquals(SendOutcome.Synced, sender(transport).sendAll())

        assertEquals(ScrobbleStatus.FAILED, dao.getById(bad)!!.status)
        assertEquals("respuesta inesperada (HTTP 400)", dao.getById(bad)!!.lastError)
        assertEquals(ScrobbleStatus.SENT, dao.getById(good)!!.status)
    }

    @Test
    fun unconfiguredServerMarksFailedWithHelpfulReason() = runTest {
        val id = insert("Sin servidor", 1L)
        val transport = MalojaScrobbleTransport { null }

        assertEquals(SendOutcome.Synced, sender(transport).sendAll())

        val loaded = dao.getById(id)!!
        assertEquals(ScrobbleStatus.FAILED, loaded.status)
        assertNotNull(loaded.lastError)
        assertEquals("Configura el servidor y la API key", loaded.lastError)
    }
}
