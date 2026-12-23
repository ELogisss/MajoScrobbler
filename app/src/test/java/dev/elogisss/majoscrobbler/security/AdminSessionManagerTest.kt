package dev.elogisss.majoscrobbler.security

import dev.elogisss.majoscrobbler.maloja.AdminSession
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminSessionManagerTest {
    private var storedPassword: String? = null
    private val loginPasswords = mutableListOf<String>()
    private var nextLogin: suspend (String) -> MalojaResult<AdminSession> = {
        MalojaResult.Success(AdminSession(token = "token-1"))
    }

    private fun manager(isInsecureHttp: suspend () -> Boolean = { false }) = AdminSessionManager(
        loadPassword = { storedPassword },
        savePassword = { storedPassword = it },
        clearPassword = { storedPassword = null },
        login = { password ->
            loginPasswords += password
            nextLogin(password)
        },
        isInsecureHttp = isInsecureHttp,
    )

    @Test
    fun loginWithRememberSavesEncryptedPasswordAndLogoutClearsIt() = runTest {
        val manager = manager()

        val result = manager.login("secreta", remember = true)

        assertEquals(AdminLoginResult.Success, result)
        assertEquals("secreta", storedPassword)
        assertTrue(manager.hasActiveSession())
        assertEquals(listOf("secreta"), loginPasswords)

        manager.logout()

        assertNull(storedPassword)
        assertFalse(manager.hasActiveSession())
    }

    @Test
    fun clearSessionKeepsSavedPasswordForProfileSwitch() = runTest {
        val manager = manager()
        manager.login("secreta", remember = true)

        manager.clearSession()

        assertFalse(manager.hasActiveSession())
        assertTrue(manager.hasSavedPassword())
        assertEquals("secreta", storedPassword)
    }

    @Test
    fun loginWithoutRememberDoesNotStorePassword() = runTest {
        storedPassword = "antigua"
        val manager = manager()

        val result = manager.login("nueva", remember = false)

        assertEquals(AdminLoginResult.Success, result)
        assertNull(storedPassword)
        assertTrue(manager.hasActiveSession())
    }

    @Test
    fun wrongPasswordMapsToAccessDenied() = runTest {
        nextLogin = {
            MalojaResult.ApiError(MalojaApiError(statusCode = 403, desc = "Access denied."))
        }
        val manager = manager()

        assertEquals(AdminLoginResult.AccessDenied, manager.login("mala", remember = true))
        assertFalse(manager.hasActiveSession())
        assertNull(storedPassword)
    }

    @Test
    fun expiredSessionRelogsOnceAndRetries() = runTest {
        val manager = manager()
        manager.login("secreta", remember = true)
        var loginCount = 0
        nextLogin = {
            loginCount += 1
            MalojaResult.Success(AdminSession(token = "token-nuevo-$loginCount"))
        }
        var operationCalls = 0
        val tokensSeen = mutableListOf<String>()

        val result = manager.withSession { token ->
            operationCalls += 1
            tokensSeen += token
            if (operationCalls == 1) {
                MalojaResult.ApiError(
                    MalojaApiError(statusCode = 403, type = "authentication_fail"),
                )
            } else {
                MalojaResult.Success("ok")
            }
        }

        assertEquals(AdminCallResult.Success("ok"), result)
        assertEquals(2, operationCalls)
        assertEquals(2, loginPasswords.size)
        assertEquals(listOf("token-1", "token-nuevo-1"), tokensSeen)
    }

    @Test
    fun stillForbiddenAfterRetryStopsWithoutLooping() = runTest {
        val manager = manager()
        manager.login("secreta", remember = true)
        var operationCalls = 0

        val result = manager.withSession {
            operationCalls += 1
            MalojaResult.ApiError(
                MalojaApiError(statusCode = 403, type = "authentication_fail"),
            )
        }

        assertEquals(AdminCallResult.AccessDenied, result)
        assertEquals(2, operationCalls)
        assertEquals(2, loginPasswords.size)
    }

    @Test
    fun withSessionWithoutSavedPasswordIsNotConfigured() = runTest {
        val manager = manager()
        var called = false

        val result = manager.withSession {
            called = true
            MalojaResult.Success("ok")
        }

        assertEquals(AdminCallResult.NotConfigured, result)
        assertFalse(called)
    }

    @Test
    fun savedPasswordLoginOverHttpIsNotSentAutomatically() = runTest {
        storedPassword = "secreta"
        val manager = manager(isInsecureHttp = { true })
        var operationCalled = false

        val result = manager.withSession {
            operationCalled = true
            MalojaResult.Success("ok")
        }

        assertEquals(AdminCallResult.NotConfigured, result)
        assertTrue(loginPasswords.isEmpty())
        assertFalse(operationCalled)
        assertFalse(manager.hasActiveSession())
    }

    @Test
    fun expiredSessionReloginOverHttpRequiresManualLogin() = runTest {
        storedPassword = "secreta"
        val manager = manager(isInsecureHttp = { true })
        manager.login("secreta", remember = true)
        assertEquals(listOf("secreta"), loginPasswords)
        var operationCalls = 0

        val result = manager.withSession {
            operationCalls += 1
            MalojaResult.ApiError(
                MalojaApiError(statusCode = 403, type = "authentication_fail"),
            )
        }

        assertEquals(AdminCallResult.NotConfigured, result)
        assertEquals(1, operationCalls)
        assertEquals(1, loginPasswords.size)
        assertFalse(manager.hasActiveSession())
    }
}
