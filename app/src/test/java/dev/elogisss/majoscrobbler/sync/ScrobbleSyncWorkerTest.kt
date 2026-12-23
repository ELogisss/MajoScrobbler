package dev.elogisss.majoscrobbler.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.PendingScrobbleDao
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import dev.elogisss.majoscrobbler.maloja.NewScrobbleResponse
import dev.elogisss.majoscrobbler.maloja.NewScrobbleResult
import dev.elogisss.majoscrobbler.send.ScrobbleSender
import dev.elogisss.majoscrobbler.send.ScrobbleTransport
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScrobbleSyncWorkerTest {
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

    @Test
    fun scrobbleInsertedDuringSendIsRescheduledAndSentWithoutExternalEvent() = runTest {
        val firstId = dao.insert(
            PendingScrobble(artists = listOf("Artista"), title = "Primera", time = 100L),
        )
        var secondId = 0L
        val sentTitles = mutableListOf<String>()
        val transport = ScrobbleTransport { scrobble ->
            sentTitles += scrobble.title
            if (scrobble.title == "Primera") {
                // Simula otro scrobble detectado mientras el envío está en marcha.
                secondId = dao.insert(
                    PendingScrobble(artists = listOf("Artista"), title = "Segunda", time = 200L),
                )
            }
            NewScrobbleResult.Success(NewScrobbleResponse())
        }
        val scheduler = RecordingScheduler()
        val sender = ScrobbleSender(dao, transport) { 5_000L }
        val runner = ScrobbleSyncRunner(dao, sender, scheduler)

        val firstRun = runner.run()

        assertEquals(SyncRunResult.Success, firstRun)
        assertEquals(ScrobbleStatus.SENT, dao.getById(firstId)!!.status)
        assertEquals(ScrobbleStatus.PENDING, dao.getById(secondId)!!.status)
        assertEquals(1, scheduler.enqueueCalls)

        // WorkManager ejecuta el trabajo encolado por el propio worker (APPEND_OR_REPLACE),
        // sin esperar a un nuevo evento de detección.
        val secondRun = runner.run()

        assertEquals(SyncRunResult.Success, secondRun)
        assertEquals(ScrobbleStatus.SENT, dao.getById(secondId)!!.status)
        assertEquals(listOf("Primera", "Segunda"), sentTitles)
        assertEquals(0, dao.countPending())
    }

    private class RecordingScheduler : SyncScheduler {
        var enqueueCalls = 0

        override fun enqueueSync() {
            enqueueCalls += 1
        }
    }
}
