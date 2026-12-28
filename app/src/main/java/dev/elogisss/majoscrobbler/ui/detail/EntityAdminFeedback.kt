package dev.elogisss.majoscrobbler.ui.detail

import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.security.AdminCallResult
import kotlinx.serialization.json.jsonPrimitive

/** Resultado normalizado de una operación admin de edición o fusión. */
sealed interface EntityAdminOutcome {
    data object Success : EntityAdminOutcome
    data class EntityExists(val value: String?) : EntityAdminOutcome
    data object NotConfigured : EntityAdminOutcome
    data object AccessDenied : EntityAdminOutcome
    data object ProxyAuthRequired : EntityAdminOutcome
    data object NetworkError : EntityAdminOutcome
    data class ServerError(val statusCode: Int) : EntityAdminOutcome
    data class ApiError(val statusCode: Int) : EntityAdminOutcome
}

internal fun AdminCallResult<AdminActionResponse>.toEntityAdminOutcome(): EntityAdminOutcome =
    when (this) {
        is AdminCallResult.Success -> EntityAdminOutcome.Success
        AdminCallResult.NotConfigured -> EntityAdminOutcome.NotConfigured
        AdminCallResult.AccessDenied -> EntityAdminOutcome.AccessDenied
        is AdminCallResult.NetworkFailure -> EntityAdminOutcome.NetworkError
        is AdminCallResult.ApiFailure -> when {
            error.statusCode == 401 -> EntityAdminOutcome.ProxyAuthRequired
            error.statusCode == 409 && error.type == "entity_exists" ->
                EntityAdminOutcome.EntityExists(
                    error.value?.let { value ->
                        runCatching { value.jsonPrimitive.content }.getOrNull()
                    },
                )

            error.statusCode >= 500 -> EntityAdminOutcome.ServerError(error.statusCode)
            else -> EntityAdminOutcome.ApiError(error.statusCode)
        }
    }

/** Mensaje que muestran las fichas tras editar o fusionar. */
sealed interface EntityAdminMessage {
    data object Renamed : EntityAdminMessage
    data object Merged : EntityAdminMessage
    data object AlbumAssociated : EntityAdminMessage
    data object AlbumDissociated : EntityAdminMessage
    data object TrackAssociated : EntityAdminMessage
    data object TrackDissociated : EntityAdminMessage
    data object ImageUploaded : EntityAdminMessage
    data object ImageInvalid : EntityAdminMessage
    data class EntityExists(val value: String?) : EntityAdminMessage
    data object InvalidTarget : EntityAdminMessage
    data object SameTarget : EntityAdminMessage
    data object NotConfigured : EntityAdminMessage
    data object AccessDenied : EntityAdminMessage
    data object ProxyAuthRequired : EntityAdminMessage
    data object NetworkError : EntityAdminMessage
    data class ServerError(val statusCode: Int) : EntityAdminMessage
    data class ApiError(val statusCode: Int) : EntityAdminMessage
}

internal fun EntityAdminOutcome.toMessage(success: EntityAdminMessage): EntityAdminMessage =
    when (this) {
        EntityAdminOutcome.Success -> success
        is EntityAdminOutcome.EntityExists -> EntityAdminMessage.EntityExists(value)
        EntityAdminOutcome.NotConfigured -> EntityAdminMessage.NotConfigured
        EntityAdminOutcome.AccessDenied -> EntityAdminMessage.AccessDenied
        EntityAdminOutcome.ProxyAuthRequired -> EntityAdminMessage.ProxyAuthRequired
        EntityAdminOutcome.NetworkError -> EntityAdminMessage.NetworkError
        is EntityAdminOutcome.ServerError -> EntityAdminMessage.ServerError(statusCode)
        is EntityAdminOutcome.ApiError -> EntityAdminMessage.ApiError(statusCode)
    }
