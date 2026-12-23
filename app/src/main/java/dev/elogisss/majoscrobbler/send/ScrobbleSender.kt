package dev.elogisss.majoscrobbler.send

import dev.elogisss.majoscrobbler.data.PendingScrobbleDao
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.NewScrobbleResult

/** Resultado global de una pasada de envío de la cola. */
sealed interface SendOutcome {
    /** Se procesó la cola; no quedan pendientes reintentables por ahora. */
    data object Synced : SendOutcome

    /** La API key fue rechazada (403): se detuvo el envío. */
    data object AuthFailed : SendOutcome

    /** Error temporal (red o 5xx): quedan pendientes para reintentar con backoff. */
    data object Retry : SendOutcome

    /** El proxy o la auth del servidor rechazaron la petición (401): revisar cabeceras. */
    data object ProxyAuthFailed : SendOutcome
}

/**
 * Vacía la cola de pendientes contra Maloja aplicando la política de resultados de H1b:
 * éxito/duplicado → SENT; conflicto/inesperado no reintentable → FAILED sin reintento;
 * 403 → PENDING con aviso y se detiene; red/5xx/404/429/no-JSON → PENDING y se reintenta.
 */
class ScrobbleSender(
    private val dao: PendingScrobbleDao,
    private val transport: ScrobbleTransport,
    private val clock: () -> Long = { System.currentTimeMillis() / 1000L },
) {
    suspend fun sendAll(): SendOutcome {
        val pending = dao.listPending()
        val stoppedProfiles = mutableSetOf<String>()
        var outcome: SendOutcome = SendOutcome.Synced
        for (scrobble in pending) {
            if (scrobble.profileId in stoppedProfiles) continue
            val now = clock()
            when (val result = transport.send(scrobble)) {
                is NewScrobbleResult.Success,
                is NewScrobbleResult.AlreadyExists,
                -> dao.markSent(scrobble.id, now)

                is NewScrobbleResult.Conflict -> {
                    dao.markFailed(scrobble.id, REASON_CONFLICT, now)
                }

                is NewScrobbleResult.AuthFailed -> {
                    dao.recordRetry(scrobble.id, REASON_AUTH, now)
                    stoppedProfiles += scrobble.profileId
                    outcome = outcome.combine(SendOutcome.AuthFailed)
                }

                is NewScrobbleResult.ServerError -> {
                    dao.recordRetry(scrobble.id, reasonForServerError(result.error), now)
                    stoppedProfiles += scrobble.profileId
                    outcome = outcome.combine(SendOutcome.Retry)
                }

                is NewScrobbleResult.NetworkError -> {
                    dao.recordRetry(scrobble.id, REASON_NETWORK, now)
                    stoppedProfiles += scrobble.profileId
                    outcome = outcome.combine(SendOutcome.Retry)
                }

                is NewScrobbleResult.UnexpectedResponse -> {
                    if (result.error.statusCode == 401) {
                        dao.recordRetry(scrobble.id, REASON_PROXY_AUTH, now)
                        stoppedProfiles += scrobble.profileId
                        outcome = outcome.combine(SendOutcome.ProxyAuthFailed)
                    } else if (isRetryableUnexpected(result.error)) {
                        dao.recordRetry(scrobble.id, reasonForUnexpected(result.error), now)
                        stoppedProfiles += scrobble.profileId
                        outcome = outcome.combine(SendOutcome.Retry)
                    } else {
                        dao.markFailed(scrobble.id, reasonForUnexpected(result.error), now)
                    }
                }
            }
        }
        return outcome
    }

    private fun SendOutcome.combine(other: SendOutcome): SendOutcome = when {
        this == SendOutcome.AuthFailed || other == SendOutcome.AuthFailed -> SendOutcome.AuthFailed
        this == SendOutcome.ProxyAuthFailed || other == SendOutcome.ProxyAuthFailed ->
            SendOutcome.ProxyAuthFailed
        this == SendOutcome.Retry || other == SendOutcome.Retry -> SendOutcome.Retry
        else -> SendOutcome.Synced
    }

    private fun reasonForServerError(error: MalojaApiError): String =
        "error del servidor (HTTP ${error.statusCode})"

    private fun reasonForUnexpected(error: MalojaApiError): String =
        if (error.statusCode <= 0) {
            error.desc ?: REASON_UNEXPECTED
        } else {
            "respuesta inesperada (HTTP ${error.statusCode})"
        }

    private fun isRetryableUnexpected(error: MalojaApiError): Boolean =
        error.statusCode == 404 ||
            error.statusCode == 429 ||
            error.type == "invalid_response"

    companion object {
        const val REASON_CONFLICT = "conflicto de timestamp"
        const val REASON_AUTH = "revisa tu API key"
        const val REASON_PROXY_AUTH = "revisa las cabeceras de autenticación (401)"
        const val REASON_NETWORK = "sin conexión"
        const val REASON_UNEXPECTED = "respuesta inesperada"
    }
}
