package dev.elogisss.majoscrobbler.maloja

import java.io.IOException
import kotlinx.serialization.json.JsonElement

/** Error tipado devuelto por la API nativa o por una respuesta no válida. */
public data class MalojaApiError(
    /** Código HTTP de la respuesta. */
    public val statusCode: Int,
    /** `error.type` cuando el servidor lo incluye. */
    public val type: String? = null,
    /** `error.value` original cuando existe. */
    public val value: JsonElement? = null,
    /** `error.desc` o el texto del error. */
    public val desc: String? = null,
    /** Cuerpo recibido, recortado, para diagnóstico. */
    public val rawBody: String? = null,
)

/** Resultado tipado de las lecturas de la API. */
public sealed interface MalojaResult<out T> {
    /** Respuesta HTTP correcta ya deserializada. */
    public data class Success<T>(public val value: T) : MalojaResult<T>

    /** El servidor respondió con error HTTP o con un JSON de éxito inválido. */
    public data class ApiError(public val error: MalojaApiError) : MalojaResult<Nothing>

    /** No hubo respuesta del servidor (red caída, timeout, etc.). */
    public data class NetworkError(public val cause: IOException) : MalojaResult<Nothing>
}

/** Resultado tipado de `POST /newscrobble`. */
public sealed interface NewScrobbleResult {
    /** Scrobble insertado correctamente. */
    public data class Success(public val response: NewScrobbleResponse) : NewScrobbleResult

    /** HTTP 200 con warning `scrobble_exists`: ya existía y no se duplicó. */
    public data class AlreadyExists(public val response: NewScrobbleResponse) : NewScrobbleResult

    /** HTTP 409 `duplicate_timestamp`: otro track ocupa ese timestamp. */
    public data class Conflict(public val error: MalojaApiError) : NewScrobbleResult

    /** HTTP 403: API key ausente o incorrecta. */
    public data class AuthFailed(public val error: MalojaApiError? = null) : NewScrobbleResult

    /** Error temporal del servidor (5xx, 404, 429 o respuesta no-JSON); se reintenta. */
    public data class ServerError(public val error: MalojaApiError) : NewScrobbleResult

    /** Error de transporte sin respuesta HTTP. */
    public data class NetworkError(public val cause: IOException) : NewScrobbleResult

    /** Otro estado HTTP no previsto (por ejemplo 400 o una respuesta ilegible). */
    public data class UnexpectedResponse(public val error: MalojaApiError) : NewScrobbleResult
}
