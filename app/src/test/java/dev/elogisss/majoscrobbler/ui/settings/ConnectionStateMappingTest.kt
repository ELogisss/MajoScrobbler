package dev.elogisss.majoscrobbler.ui.settings

import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ConnectionStateMappingTest {
    @Test
    fun status401MapsToProxyAuthRequired() {
        val result = MalojaResult.ApiError(MalojaApiError(statusCode = 401))

        assertEquals(ConnectionState.ProxyAuthRequired, result.toConnectionState())
    }

    @Test
    fun status403MapsToApiKeyAuthFailed() {
        val result = MalojaResult.ApiError(MalojaApiError(statusCode = 403))

        assertEquals(ConnectionState.AuthFailed, result.toConnectionState())
        assertNotEquals(ConnectionState.ProxyAuthRequired, result.toConnectionState())
    }

    @Test
    fun otherStatusMapsToServerError() {
        val result = MalojaResult.ApiError(MalojaApiError(statusCode = 500))

        assertEquals(ConnectionState.ServerError(500), result.toConnectionState())
    }
}
