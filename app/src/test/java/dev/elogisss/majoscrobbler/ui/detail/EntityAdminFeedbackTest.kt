package dev.elogisss.majoscrobbler.ui.detail

import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.security.AdminCallResult
import java.io.IOException
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

class EntityAdminFeedbackTest {
    @Test
    fun successMapsToSuccess() {
        val result: AdminCallResult<AdminActionResponse> =
            AdminCallResult.Success(AdminActionResponse(status = "success"))

        assertEquals(EntityAdminOutcome.Success, result.toEntityAdminOutcome())
    }

    @Test
    fun conflictEntityExistsExtractsStringValue() {
        val result: AdminCallResult<AdminActionResponse> = AdminCallResult.ApiFailure(
            MalojaApiError(
                statusCode = 409,
                type = "entity_exists",
                value = JsonPrimitive("Nuevo nombre"),
                desc = "This entity already exists in the database. Consider merging instead.",
            ),
        )

        assertEquals(EntityAdminOutcome.EntityExists("Nuevo nombre"), result.toEntityAdminOutcome())
    }

    @Test
    fun conflictEntityExistsWithObjectValueStillMapsEntityExists() {
        val result: AdminCallResult<AdminActionResponse> = AdminCallResult.ApiFailure(
            MalojaApiError(
                statusCode = 409,
                type = "entity_exists",
                value = buildJsonObject { put("title", "Canción") },
            ),
        )

        assertEquals(EntityAdminOutcome.EntityExists(null), result.toEntityAdminOutcome())
    }

    @Test
    fun failuresMapToDistinctOutcomes() {
        val failure: AdminCallResult<AdminActionResponse> =
            AdminCallResult.ApiFailure(MalojaApiError(statusCode = 500, type = "unknown_error"))
        assertEquals(EntityAdminOutcome.ServerError(500), failure.toEntityAdminOutcome())

        val proxy: AdminCallResult<AdminActionResponse> =
            AdminCallResult.ApiFailure(MalojaApiError(statusCode = 401))
        assertEquals(EntityAdminOutcome.ProxyAuthRequired, proxy.toEntityAdminOutcome())

        val forbidden: AdminCallResult<AdminActionResponse> =
            AdminCallResult.ApiFailure(MalojaApiError(statusCode = 403, type = "authentication_fail"))
        assertEquals(EntityAdminOutcome.ApiError(403), forbidden.toEntityAdminOutcome())

        val network: AdminCallResult<AdminActionResponse> =
            AdminCallResult.NetworkFailure(IOException("offline"))
        assertEquals(EntityAdminOutcome.NetworkError, network.toEntityAdminOutcome())

        val notConfigured: AdminCallResult<AdminActionResponse> = AdminCallResult.NotConfigured
        assertEquals(EntityAdminOutcome.NotConfigured, notConfigured.toEntityAdminOutcome())

        val denied: AdminCallResult<AdminActionResponse> = AdminCallResult.AccessDenied
        assertEquals(EntityAdminOutcome.AccessDenied, denied.toEntityAdminOutcome())
    }
}
