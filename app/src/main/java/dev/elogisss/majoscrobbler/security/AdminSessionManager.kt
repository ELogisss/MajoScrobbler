package dev.elogisss.majoscrobbler.security

import dev.elogisss.majoscrobbler.maloja.AdminSession
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Resultado de iniciar sesión como administrador. */
sealed interface AdminLoginResult {
    data object Success : AdminLoginResult
    data object NotConfigured : AdminLoginResult
    data object AccessDenied : AdminLoginResult
    data class ServerError(val statusCode: Int) : AdminLoginResult
    data object NetworkError : AdminLoginResult
    data object InvalidResponse : AdminLoginResult
}

/** Resultado de ejecutar una operación administrativa con sesión. */
sealed interface AdminCallResult<out T> {
    data class Success<T>(val value: T) : AdminCallResult<T>
    data object NotConfigured : AdminCallResult<Nothing>
    data object AccessDenied : AdminCallResult<Nothing>
    data class ApiFailure(val error: MalojaApiError) : AdminCallResult<Nothing>
    data class NetworkFailure(val cause: IOException) : AdminCallResult<Nothing>
}

/**
 * Gestiona la sesión de administrador de Maloja.
 *
 * - El token de sesión vive solo en memoria y nunca se escribe en disco.
 * - La contraseña se guarda cifrada (mediante los callbacks recibidos) solo si el usuario lo pide.
 * - Ante un 403 `authentication_fail`, se reloguea una única vez y se reintenta la operación.
 */
class AdminSessionManager(
    private val loadPassword: () -> String?,
    private val savePassword: (String) -> Unit,
    private val clearPassword: () -> Unit,
    private val login: suspend (String) -> MalojaResult<AdminSession>,
    private val isInsecureHttp: suspend () -> Boolean = { false },
) {
    private val mutex = Mutex()
    private var token: String? = null

    fun hasActiveSession(): Boolean = token != null

    fun hasSavedPassword(): Boolean = loadPassword() != null

    suspend fun login(password: String, remember: Boolean): AdminLoginResult = mutex.withLock {
        performLogin(password, remember)
    }

    suspend fun loginWithSavedPassword(): AdminLoginResult = mutex.withLock {
        if (isInsecureHttp()) return@withLock AdminLoginResult.NotConfigured
        val password = loadPasswordFromStore() ?: return@withLock AdminLoginResult.NotConfigured
        performLogin(password, remember = true)
    }

    /** Cierra la sesión en memoria sin borrar la contraseña guardada (cambio de perfil). */
    suspend fun clearSession() = mutex.withLock {
        token = null
    }

    /** Cierra la sesión en memoria y borra la contraseña guardada. */
    suspend fun logout() = mutex.withLock {
        token = null
        clearPasswordFromStore()
    }

    suspend fun <T> withSession(
        operation: suspend (token: String) -> MalojaResult<T>,
    ): AdminCallResult<T> = mutex.withLock {
        val active = token ?: run {
            if (isInsecureHttp()) return@withLock AdminCallResult.NotConfigured
            val password = loadPasswordFromStore() ?: return@withLock AdminCallResult.NotConfigured
            when (val result = performLogin(password, remember = true)) {
                AdminLoginResult.Success -> token ?: return@withLock AdminCallResult.AccessDenied
                AdminLoginResult.NotConfigured -> return@withLock AdminCallResult.NotConfigured
                AdminLoginResult.AccessDenied -> return@withLock AdminCallResult.AccessDenied
                is AdminLoginResult.ServerError -> {
                    return@withLock AdminCallResult.ApiFailure(
                        MalojaApiError(statusCode = result.statusCode, desc = "Admin login failed"),
                    )
                }
                AdminLoginResult.NetworkError -> {
                    return@withLock AdminCallResult.NetworkFailure(IOException("Admin login failed"))
                }
                AdminLoginResult.InvalidResponse -> {
                    return@withLock AdminCallResult.ApiFailure(
                        MalojaApiError(statusCode = 0, type = "invalid_response"),
                    )
                }
            }
        }

        when (val first = operation(active)) {
            is MalojaResult.Success -> return@withLock AdminCallResult.Success(first.value)
            is MalojaResult.NetworkError -> return@withLock AdminCallResult.NetworkFailure(first.cause)
            is MalojaResult.ApiError -> {
                if (!isSessionExpired(first.error)) {
                    return@withLock AdminCallResult.ApiFailure(first.error)
                }
                token = null
                if (isInsecureHttp()) return@withLock AdminCallResult.NotConfigured
                val password = loadPasswordFromStore() ?: return@withLock AdminCallResult.AccessDenied
                when (val relogin = performLogin(password, remember = true)) {
                    AdminLoginResult.Success -> {
                        val renewed = token ?: return@withLock AdminCallResult.AccessDenied
                        when (val retry = operation(renewed)) {
                            is MalojaResult.Success -> AdminCallResult.Success(retry.value)
                            is MalojaResult.NetworkError -> AdminCallResult.NetworkFailure(retry.cause)
                            is MalojaResult.ApiError -> if (isSessionExpired(retry.error)) {
                                AdminCallResult.AccessDenied
                            } else {
                                AdminCallResult.ApiFailure(retry.error)
                            }
                        }
                    }
                    AdminLoginResult.NotConfigured -> AdminCallResult.NotConfigured
                    AdminLoginResult.AccessDenied -> AdminCallResult.AccessDenied
                    is AdminLoginResult.ServerError -> AdminCallResult.ApiFailure(
                        MalojaApiError(statusCode = relogin.statusCode, desc = "Admin login failed"),
                    )
                    AdminLoginResult.NetworkError -> AdminCallResult.NetworkFailure(
                        IOException("Admin login failed"),
                    )
                    AdminLoginResult.InvalidResponse -> AdminCallResult.ApiFailure(
                        MalojaApiError(statusCode = 0, type = "invalid_response"),
                    )
                }
            }
        }
    }

    private suspend fun performLogin(password: String, remember: Boolean): AdminLoginResult =
        when (val result = withContext(Dispatchers.IO) { login(password) }) {
            is MalojaResult.Success -> {
                token = result.value.token
                if (remember) savePasswordToStore(password) else clearPasswordFromStore()
                AdminLoginResult.Success
            }
            is MalojaResult.ApiError -> when (result.error.statusCode) {
                0 -> AdminLoginResult.NotConfigured
                401, 403 -> AdminLoginResult.AccessDenied
                else -> AdminLoginResult.ServerError(result.error.statusCode)
            }
            is MalojaResult.NetworkError -> AdminLoginResult.NetworkError
        }

    private suspend fun loadPasswordFromStore(): String? =
        withContext(Dispatchers.IO) { loadPassword() }

    private suspend fun savePasswordToStore(password: String) {
        withContext(Dispatchers.IO) { savePassword(password) }
    }

    private suspend fun clearPasswordFromStore() {
        withContext(Dispatchers.IO) { clearPassword() }
    }

    private fun isSessionExpired(error: MalojaApiError): Boolean =
        error.statusCode == 403 && error.type == "authentication_fail"
}
