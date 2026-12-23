package dev.elogisss.majoscrobbler.send

import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaClient
import dev.elogisss.majoscrobbler.maloja.NewScrobbleResult

/** Envío de un scrobble concreto a Maloja. Interfaz para poder probar la cola sin red. */
fun interface ScrobbleTransport {
    suspend fun send(scrobble: PendingScrobble): NewScrobbleResult
}

/**
 * Implementación real: obtiene un [MalojaClient] con los ajustes actuales y llama a
 * `POST /apis/mlj_1/newscrobble`.
 */
class MalojaScrobbleTransport(
    private val clientProvider: suspend (profileId: String) -> MalojaClient?,
) : ScrobbleTransport {
    override suspend fun send(scrobble: PendingScrobble): NewScrobbleResult {
        val client = clientProvider(scrobble.profileId)
            ?: return NewScrobbleResult.UnexpectedResponse(
                MalojaApiError(statusCode = 0, desc = "Configura el servidor y la API key"),
            )
        return client.newScrobble(
            artists = scrobble.artists,
            title = scrobble.title,
            time = scrobble.time,
            album = scrobble.album,
            albumArtists = scrobble.albumArtists.takeIf { it.isNotEmpty() },
            duration = scrobble.durationSeconds?.toInt(),
            length = scrobble.lengthSeconds?.toInt(),
        )
    }
}
