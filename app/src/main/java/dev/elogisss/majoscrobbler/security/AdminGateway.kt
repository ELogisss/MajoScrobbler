package dev.elogisss.majoscrobbler.security

import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.MalojaClient
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import okhttp3.OkHttpClient

/** Operaciones administrativas mutantes autenticadas con la cookie de sesión. */
interface AdminGateway {
    suspend fun deleteScrobble(
        sessionToken: String,
        timestamp: Long,
    ): MalojaResult<AdminActionResponse>

    suspend fun reparseScrobble(
        sessionToken: String,
        timestamp: Long,
    ): MalojaResult<AdminActionResponse> = error("reparseScrobble no implementado")

    suspend fun editArtist(
        sessionToken: String,
        id: Long,
        name: String,
    ): MalojaResult<AdminActionResponse> = error("editArtist no implementado")

    suspend fun editTrack(
        sessionToken: String,
        id: Long,
        title: String,
    ): MalojaResult<AdminActionResponse> = error("editTrack no implementado")

    suspend fun editAlbum(
        sessionToken: String,
        id: Long,
        albumTitle: String,
    ): MalojaResult<AdminActionResponse> = error("editAlbum no implementado")

    suspend fun mergeArtists(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
    ): MalojaResult<AdminActionResponse> = error("mergeArtists no implementado")

    suspend fun mergeTracks(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
    ): MalojaResult<AdminActionResponse> = error("mergeTracks no implementado")

    suspend fun mergeAlbums(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
    ): MalojaResult<AdminActionResponse> = error("mergeAlbums no implementado")

    suspend fun associateAlbumsToArtist(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
        remove: Boolean,
    ): MalojaResult<AdminActionResponse> = error("associateAlbumsToArtist no implementado")

    suspend fun associateTracksToArtist(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
        remove: Boolean,
    ): MalojaResult<AdminActionResponse> = error("associateTracksToArtist no implementado")

    suspend fun addArtistImage(
        sessionToken: String,
        artist: String,
        b64: String,
    ): MalojaResult<AdminActionResponse> = error("addArtistImage no implementado")
}

/** Implementación real sobre [MalojaClient]; nunca envía la API key. */
class MalojaAdminGateway(private val client: MalojaClient) : AdminGateway {
    override suspend fun deleteScrobble(
        sessionToken: String,
        timestamp: Long,
    ): MalojaResult<AdminActionResponse> =
        client.deleteScrobble(sessionToken = sessionToken, timestamp = timestamp)

    override suspend fun reparseScrobble(
        sessionToken: String,
        timestamp: Long,
    ): MalojaResult<AdminActionResponse> =
        client.reparseScrobble(sessionToken = sessionToken, timestamp = timestamp)

    override suspend fun editArtist(
        sessionToken: String,
        id: Long,
        name: String,
    ): MalojaResult<AdminActionResponse> =
        client.editArtist(sessionToken = sessionToken, id = id, name = name)

    override suspend fun editTrack(
        sessionToken: String,
        id: Long,
        title: String,
    ): MalojaResult<AdminActionResponse> =
        client.editTrack(sessionToken = sessionToken, id = id, title = title)

    override suspend fun editAlbum(
        sessionToken: String,
        id: Long,
        albumTitle: String,
    ): MalojaResult<AdminActionResponse> =
        client.editAlbum(sessionToken = sessionToken, id = id, albumTitle = albumTitle)

    override suspend fun mergeArtists(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
    ): MalojaResult<AdminActionResponse> =
        client.mergeArtists(
            sessionToken = sessionToken,
            targetId = targetId,
            sourceIds = sourceIds,
        )

    override suspend fun mergeTracks(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
    ): MalojaResult<AdminActionResponse> =
        client.mergeTracks(
            sessionToken = sessionToken,
            targetId = targetId,
            sourceIds = sourceIds,
        )

    override suspend fun mergeAlbums(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
    ): MalojaResult<AdminActionResponse> =
        client.mergeAlbums(
            sessionToken = sessionToken,
            targetId = targetId,
            sourceIds = sourceIds,
        )

    override suspend fun associateAlbumsToArtist(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
        remove: Boolean,
    ): MalojaResult<AdminActionResponse> =
        client.associateAlbumsToArtist(
            sessionToken = sessionToken,
            targetId = targetId,
            sourceIds = sourceIds,
            remove = remove,
        )

    override suspend fun associateTracksToArtist(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
        remove: Boolean,
    ): MalojaResult<AdminActionResponse> =
        client.associateTracksToArtist(
            sessionToken = sessionToken,
            targetId = targetId,
            sourceIds = sourceIds,
            remove = remove,
        )

    override suspend fun addArtistImage(
        sessionToken: String,
        artist: String,
        b64: String,
    ): MalojaResult<AdminActionResponse> =
        client.addArtistImage(
            sessionToken = sessionToken,
            artist = artist,
            b64 = b64,
        )
}

/**
 * Crea el gateway admin con la URL guardada en ajustes.
 *
 * Usa un cliente sin redirecciones para que la cookie de sesión nunca se reenvíe a otro host.
 */
class AdminGatewayProvider(
    private val baseUrlProvider: suspend () -> String,
    okHttpClient: OkHttpClient,
) {
    private val adminHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    suspend fun currentGateway(): AdminGateway? {
        val url = baseUrlProvider().trim()
        if (url.isBlank()) return null
        return runCatching {
            MalojaAdminGateway(
                MalojaClient(
                    baseUrl = url,
                    apiKey = null,
                    okHttpClient = adminHttpClient,
                ),
            )
        }.getOrNull()
    }
}
