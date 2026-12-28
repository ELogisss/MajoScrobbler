package dev.elogisss.majoscrobbler.security

import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.AdminSession
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminScrobbleServiceTest {
    private var storedPassword: String? = null
    private val loginPasswords = mutableListOf<String>()
    private var nextLogin: suspend (String) -> MalojaResult<AdminSession> = {
        MalojaResult.Success(AdminSession(token = "token-1"))
    }
    private val deleteCalls = mutableListOf<Pair<String, Long>>()
    private val reparseCalls = mutableListOf<Pair<String, Long>>()
    private var deleteResult: MalojaResult<AdminActionResponse> =
        MalojaResult.Success(AdminActionResponse(status = "success", desc = "Scrobble was deleted!"))
    private var reparseResult: MalojaResult<AdminActionResponse> =
        MalojaResult.Success(AdminActionResponse(status = "success", desc = "Scrobble was reparsed!"))
    private var gatewayAvailable = true

    private val manager = AdminSessionManager(
        loadPassword = { storedPassword },
        savePassword = { storedPassword = it },
        clearPassword = { storedPassword = null },
        login = { password ->
            loginPasswords += password
            nextLogin(password)
        },
    )

    private val gateway = object : AdminGateway {
        override suspend fun deleteScrobble(
            sessionToken: String,
            timestamp: Long,
        ): MalojaResult<AdminActionResponse> {
            deleteCalls += sessionToken to timestamp
            return deleteResult
        }

        override suspend fun reparseScrobble(
            sessionToken: String,
            timestamp: Long,
        ): MalojaResult<AdminActionResponse> {
            reparseCalls += sessionToken to timestamp
            return reparseResult
        }
    }

    private fun service() = AdminScrobbleService(
        sessionManager = manager,
        gatewayProvider = { if (gatewayAvailable) gateway else null },
    )

    @Test
    fun deleteUsesSavedPasswordToLoginAndSendsTimestampWithSessionToken() = runTest {
        storedPassword = "secreta"

        val result = service().deleteScrobble(981173401L)

        assertTrue(result is AdminCallResult.Success)
        assertEquals(listOf("secreta"), loginPasswords)
        assertEquals(listOf("token-1" to 981173401L), deleteCalls)
    }

    @Test
    fun deleteWithoutSavedPasswordOrSessionIsNotConfigured() = runTest {
        var called = false
        val service = AdminScrobbleService(
            sessionManager = manager,
            gatewayProvider = {
                called = true
                gateway
            },
        )

        val result = service.deleteScrobble(981173401L)

        assertEquals(AdminCallResult.NotConfigured, result)
        assertFalse(called)
        assertFalse(service.isAvailable())
    }

    @Test
    fun deleteWithoutServerUrlIsNotConfigured() = runTest {
        storedPassword = "secreta"
        gatewayAvailable = false

        val result = service().deleteScrobble(981173401L)

        assertEquals(AdminCallResult.NotConfigured, result)
        assertTrue(loginPasswords.isEmpty())
        assertTrue(deleteCalls.isEmpty())
    }

    @Test
    fun expiredSessionRelogsOnceAndRetriesDeleteWithSameTimestamp() = runTest {
        storedPassword = "secreta"
        var calls = 0
        val retryingGateway = object : AdminGateway {
            override suspend fun deleteScrobble(
                sessionToken: String,
                timestamp: Long,
            ): MalojaResult<AdminActionResponse> {
                calls += 1
                deleteCalls += sessionToken to timestamp
                return if (calls == 1) {
                    MalojaResult.ApiError(
                        MalojaApiError(statusCode = 403, type = "authentication_fail"),
                    )
                } else {
                    MalojaResult.Success(AdminActionResponse(status = "success"))
                }
            }
        }
        nextLogin = { password ->
            MalojaResult.Success(AdminSession(token = "renovado-${loginPasswords.size}"))
        }
        val service = AdminScrobbleService(
            sessionManager = manager,
            gatewayProvider = { retryingGateway },
        )

        val result = service.deleteScrobble(981173401L)

        assertTrue(result is AdminCallResult.Success)
        assertEquals(
            listOf("renovado-1" to 981173401L, "renovado-2" to 981173401L),
            deleteCalls,
        )
        assertEquals(listOf("secreta", "secreta"), loginPasswords)
    }

    @Test
    fun stillForbiddenAfterRetryIsAccessDeniedWithoutLooping() = runTest {
        storedPassword = "secreta"
        deleteResult = MalojaResult.ApiError(
            MalojaApiError(statusCode = 403, type = "authentication_fail"),
        )
        nextLogin = { MalojaResult.Success(AdminSession(token = "token-nuevo")) }

        val result = service().deleteScrobble(981173401L)

        assertEquals(AdminCallResult.AccessDenied, result)
        assertEquals(2, deleteCalls.size)
        assertEquals(2, loginPasswords.size)
    }

    @Test
    fun reparseUsesSavedPasswordAndSessionCookie() = runTest {
        storedPassword = "secreta"

        val result = service().reparseScrobble(981173401L)

        assertTrue(result is AdminCallResult.Success)
        assertEquals(listOf("token-1" to 981173401L), reparseCalls)
    }

    @Test
    fun activeSessionWithoutSavedPasswordIsAvailable() = runTest {
        val service = service()
        manager.login("secreta", remember = false)

        assertTrue(service.isAvailable())
        val result = service.deleteScrobble(981173401L)

        assertTrue(result is AdminCallResult.Success)
        assertEquals(listOf("token-1" to 981173401L), deleteCalls)
    }
}
