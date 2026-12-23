package dev.elogisss.majoscrobbler.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.data.PendingScrobbleDao
import dev.elogisss.majoscrobbler.send.ScrobbleSender
import dev.elogisss.majoscrobbler.send.SendOutcome

/** Resultado de una pasada del worker, independiente de WorkManager para poder probarlo. */
enum class SyncRunResult {
    Success,
    Retry,
    Failure,
}

/**
 * Una pasada de vaciado de la cola. Si tras enviar quedan pendientes (por ejemplo, un scrobble
 * insertado mientras el envío estaba en marcha), encola otro trabajo para no perderlo.
 */
class ScrobbleSyncRunner(
    private val dao: PendingScrobbleDao,
    private val sender: ScrobbleSender,
    private val scheduler: SyncScheduler,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun run(): SyncRunResult {
        val cutoff = clock() / 1000L - SENT_RETENTION_SECONDS
        dao.deleteSentOlderThan(cutoff)

        return when (sender.sendAll()) {
            SendOutcome.Synced -> {
                if (dao.countPending() > 0) scheduler.enqueueSync()
                SyncRunResult.Success
            }
            SendOutcome.Retry -> SyncRunResult.Retry
            // Con 401/403 reintentar en bucle no sirve: el próximo scrobble o el botón
            // "Reintentar" volverá a programar el trabajo cuando se arreglen las credenciales.
            SendOutcome.AuthFailed, SendOutcome.ProxyAuthFailed -> SyncRunResult.Failure
        }
    }

    private companion object {
        const val SENT_RETENTION_SECONDS = 30L * 24 * 60 * 60
    }
}

/** Vacía la cola local con restricción de red y backoff gestionados por WorkManager. */
class ScrobbleSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as MajoScrobblerApp).container
        val runner = ScrobbleSyncRunner(
            dao = container.pendingScrobbleDao,
            sender = container.scrobbleSender,
            scheduler = container.syncScheduler,
        )
        return when (runner.run()) {
            SyncRunResult.Success -> Result.success()
            SyncRunResult.Retry -> Result.retry()
            SyncRunResult.Failure -> Result.failure()
        }
    }
}
