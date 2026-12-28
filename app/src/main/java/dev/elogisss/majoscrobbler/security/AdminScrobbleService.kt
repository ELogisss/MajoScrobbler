package dev.elogisss.majoscrobbler.security

import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Servicio para borrar scrobbles con la sesión de administrador.
 *
 * Requiere contraseña guardada o sesión activa en memoria. La sesión caducada se renueva y se
 * reintenta una sola vez dentro de [AdminSessionManager.withSession].
 */
class AdminScrobbleService(
    private val sessionManager: AdminSessionManager,
    private val gatewayProvider: suspend () -> AdminGateway?,
) {
    fun isAvailable(): Boolean =
        sessionManager.hasSavedPassword() || sessionManager.hasActiveSession()

    suspend fun deleteScrobble(timestamp: Long): AdminCallResult<AdminActionResponse> =
        withGateway { token, gateway ->
            gateway.deleteScrobble(sessionToken = token, timestamp = timestamp)
        }

    suspend fun reparseScrobble(timestamp: Long): AdminCallResult<AdminActionResponse> =
        withGateway { token, gateway ->
            gateway.reparseScrobble(sessionToken = token, timestamp = timestamp)
        }

    private suspend fun withGateway(
        operation: suspend (String, AdminGateway) -> MalojaResult<AdminActionResponse>,
    ): AdminCallResult<AdminActionResponse> {
        if (!withContext(Dispatchers.IO) { isAvailable() }) return AdminCallResult.NotConfigured
        val gateway = gatewayProvider() ?: return AdminCallResult.NotConfigured
        return sessionManager.withSession { token ->
            operation(token, gateway)
        }
    }
}
