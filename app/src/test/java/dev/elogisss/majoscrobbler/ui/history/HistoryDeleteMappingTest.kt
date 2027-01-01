package dev.elogisss.majoscrobbler.ui.history

import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.security.AdminCallResult
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryDeleteMappingTest {
    @Test
    fun successBecomesDeletedWithTitle() {
        val result: AdminCallResult<AdminActionResponse> =
            AdminCallResult.Success(AdminActionResponse(status = "success"))

        assertEquals(
            DeleteScrobbleMessage.Deleted("Canción"),
            result.toDeleteMessage("Canción"),
        )
    }

    @Test
    fun notConfiguredAndAccessDeniedStayDistinct() {
        assertEquals(
            DeleteScrobbleMessage.NotConfigured,
            (AdminCallResult.NotConfigured as AdminCallResult<AdminActionResponse>)
                .toDeleteMessage("Canción"),
        )
        assertEquals(
            DeleteScrobbleMessage.AccessDenied,
            (AdminCallResult.AccessDenied as AdminCallResult<AdminActionResponse>)
                .toDeleteMessage("Canción"),
        )
    }

    @Test
    fun networkFailureMapsToNetworkError() {
        val result: AdminCallResult<AdminActionResponse> =
            AdminCallResult.NetworkFailure(IOException("offline"))

        assertEquals(DeleteScrobbleMessage.NetworkError, result.toDeleteMessage("Canción"))
    }

    @Test
    fun api500MapsToServerErrorAndOtherApiFailuresKeepStatusCode() {
        val serverError: AdminCallResult<AdminActionResponse> = AdminCallResult.ApiFailure(
            MalojaApiError(statusCode = 500, type = "unknown_error"),
        )
        val forbidden: AdminCallResult<AdminActionResponse> = AdminCallResult.ApiFailure(
            MalojaApiError(statusCode = 403, type = "authentication_fail"),
        )

        assertEquals(
            DeleteScrobbleMessage.ServerError(500),
            serverError.toDeleteMessage("Canción"),
        )
        assertEquals(
            DeleteScrobbleMessage.ApiError(403),
            forbidden.toDeleteMessage("Canción"),
        )
    }

    @Test
    fun reparseMessagesMapSuccessNoChangeAndErrors() {
        val album = "Álbum"
        val track = "Canción"
        assertEquals(
            ReparseScrobbleMessage.Reparsed(album),
            AdminCallResult.Success(AdminActionResponse(status = "success"))
                .toReparseMessage(album),
        )
        assertEquals(
            ReparseScrobbleMessage.NoChange(track),
            AdminCallResult.Success(AdminActionResponse(status = "no_operation"))
                .toReparseMessage(track),
        )
        assertEquals(
            ReparseScrobbleMessage.NotConfigured,
            (AdminCallResult.NotConfigured as AdminCallResult<AdminActionResponse>)
                .toReparseMessage("x"),
        )
        assertEquals(
            ReparseScrobbleMessage.ServerError(500),
            (AdminCallResult.ApiFailure(
                MalojaApiError(statusCode = 500),
            ) as AdminCallResult<AdminActionResponse>).toReparseMessage("x"),
        )
        assertEquals(
            ReparseScrobbleMessage.ProxyAuthRequired,
            (AdminCallResult.ApiFailure(
                MalojaApiError(statusCode = 401),
            ) as AdminCallResult<AdminActionResponse>).toReparseMessage("x"),
        )
    }

    @Test
    fun api401MapsToProxyAuthRequired() {
        val unauthorized: AdminCallResult<AdminActionResponse> = AdminCallResult.ApiFailure(
            MalojaApiError(statusCode = 401),
        )

        assertEquals(
            DeleteScrobbleMessage.ProxyAuthRequired,
            unauthorized.toDeleteMessage("Canción"),
        )
    }
}
