package dev.elogisss.majoscrobbler.security

import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.MalojaResult

/**
 * Ediciones y fusiones de entidades con sesión de administrador.
 *
 * Reutiliza [AdminSessionManager.withSession]: un 403 `authentication_fail` reloguea una sola vez
 * y reintenta la operación; el resto de errores se devuelve tal cual.
 */
class AdminEntityService(
    private val sessionManager: AdminSessionManager,
    private val gatewayProvider: suspend () -> AdminGateway?,
) {
    fun isAvailable(): Boolean =
        sessionManager.hasSavedPassword() || sessionManager.hasActiveSession()

    suspend fun editArtist(id: Long, name: String): AdminCallResult<AdminActionResponse> =
        withGateway { token, gateway ->
            gateway.editArtist(sessionToken = token, id = id, name = name)
        }

    suspend fun editTrack(id: Long, title: String): AdminCallResult<AdminActionResponse> =
        withGateway { token, gateway ->
            gateway.editTrack(sessionToken = token, id = id, title = title)
        }

    suspend fun editAlbum(id: Long, albumTitle: String): AdminCallResult<AdminActionResponse> =
        withGateway { token, gateway ->
            gateway.editAlbum(sessionToken = token, id = id, albumTitle = albumTitle)
        }

    suspend fun mergeArtists(
        targetId: Long,
        sourceIds: List<Long>,
    ): AdminCallResult<AdminActionResponse> = withGateway { token, gateway ->
        gateway.mergeArtists(sessionToken = token, targetId = targetId, sourceIds = sourceIds)
    }

    suspend fun mergeTracks(
        targetId: Long,
        sourceIds: List<Long>,
    ): AdminCallResult<AdminActionResponse> = withGateway { token, gateway ->
        gateway.mergeTracks(sessionToken = token, targetId = targetId, sourceIds = sourceIds)
    }

    suspend fun mergeAlbums(
        targetId: Long,
        sourceIds: List<Long>,
    ): AdminCallResult<AdminActionResponse> = withGateway { token, gateway ->
        gateway.mergeAlbums(sessionToken = token, targetId = targetId, sourceIds = sourceIds)
    }

    suspend fun associateAlbumsToArtist(
        artistId: Long,
        albumIds: List<Long>,
        remove: Boolean,
    ): AdminCallResult<AdminActionResponse> = withGateway { token, gateway ->
        gateway.associateAlbumsToArtist(
            sessionToken = token,
            targetId = artistId,
            sourceIds = albumIds,
            remove = remove,
        )
    }

    suspend fun associateTracksToArtist(
        artistId: Long,
        trackIds: List<Long>,
        remove: Boolean,
    ): AdminCallResult<AdminActionResponse> = withGateway { token, gateway ->
        gateway.associateTracksToArtist(
            sessionToken = token,
            targetId = artistId,
            sourceIds = trackIds,
            remove = remove,
        )
    }

    suspend fun addArtistImage(
        artist: String,
        b64: String,
    ): AdminCallResult<AdminActionResponse> = withGateway { token, gateway ->
        gateway.addArtistImage(sessionToken = token, artist = artist, b64 = b64)
    }

    private suspend fun withGateway(
        operation: suspend (token: String, gateway: AdminGateway) -> MalojaResult<AdminActionResponse>,
    ): AdminCallResult<AdminActionResponse> {
        if (!isAvailable()) return AdminCallResult.NotConfigured
        val gateway = gatewayProvider() ?: return AdminCallResult.NotConfigured
        return sessionManager.withSession { token ->
            operation(token, gateway)
        }
    }
}
