package dev.elogisss.majoscrobbler.maloja

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Cliente de la API nativa de Maloja 3.2.12 (`/apis/mlj_1`).
 *
 * Las lecturas devuelven [MalojaResult] y nunca lanzan excepciones de red o HTTP sin control.
 * La API key solo se envía en `test` y `newScrobble`, como parámetro de consulta `key`.
 *
 * @param baseUrl URL raíz del servidor Maloja (por ejemplo `https://maloja.example`).
 * @param apiKey API key opcional usada para validar conexión y enviar scrobbles.
 * @param okHttpClient cliente HTTP opcional; se recomienda uno compartido con la app.
 */
public class MalojaClient(
    baseUrl: String,
    private val apiKey: String? = null,
    private val okHttpClient: OkHttpClient = OkHttpClient(),
    private val externalImageClient: OkHttpClient? = null,
    private val allowExternalImages: Boolean = false,
    private val imageLogger: (code: Int, host: String) -> Unit = { _, _ -> },
) {
    /** URL raíz normalizada, sin barra final. */
    public val baseUrl: String = baseUrlString(baseUrl)

    init {
        normalizeBaseUrl(baseUrl)
    }

    /** Comprueba la conexión y, si hay API key configurada, su validez (`GET /test`). */
    public suspend fun test(): MalojaResult<TestResponse> =
        getEndpoint("test", TestResponse.serializer()) {
            apiKey?.let { addQueryParameter("key", it) }
        }

    /** Obtiene nombre, versión y estado de la base de datos (`GET /serverinfo`). */
    public suspend fun serverInfo(): MalojaResult<ServerInfo> =
        getEndpoint("serverinfo", ServerInfo.serializer())

    /** Busca artistas, tracks y álbumes (`GET /search`). */
    public suspend fun search(query: String, max: Int = 5): MalojaResult<SearchResponse> =
        getEndpoint("search", SearchResponse.serializer()) {
            addQueryParameter("query", query)
            addQueryParameter("max", max.toString())
        }

    /**
     * Lista scrobbles (`GET /scrobbles`) con paginación, rango temporal y filtros de entidad.
     *
     * @param inRange parámetro `in` de Maloja (año, mes, día, `alltime`, etc.).
     * @param trackArtists se envía como `trackartist` repetido.
     * @param albumArtists se envía como `albumartist` repetido.
     * @param reverse `yes`/`no`; por defecto el servidor ordena más reciente primero.
     */
    public suspend fun scrobbles(
        page: Int? = null,
        perpage: Int? = null,
        from: String? = null,
        until: String? = null,
        inRange: String? = null,
        artist: String? = null,
        associated: Boolean? = null,
        trackArtists: List<String> = emptyList(),
        title: String? = null,
        albumArtists: List<String> = emptyList(),
        albumTitle: String? = null,
        reverse: Boolean? = null,
    ): MalojaResult<ScrobblesResponse> =
        getEndpoint("scrobbles", ScrobblesResponse.serializer()) {
            page?.let { addQueryParameter("page", it.toString()) }
            perpage?.let { addQueryParameter("perpage", it.toString()) }
            addTimeRange(from, until, inRange)
            addEntityFilters(artist, associated, trackArtists, title, albumArtists, albumTitle)
            addFlag("reverse", reverse)
        }

    /** Cuenta scrobbles con los mismos filtros que [scrobbles] (`GET /numscrobbles`). */
    public suspend fun numScrobbles(
        from: String? = null,
        until: String? = null,
        inRange: String? = null,
        artist: String? = null,
        associated: Boolean? = null,
        trackArtists: List<String> = emptyList(),
        title: String? = null,
        albumArtists: List<String> = emptyList(),
        albumTitle: String? = null,
    ): MalojaResult<NumScrobblesResponse> =
        getEndpoint("numscrobbles", NumScrobblesResponse.serializer()) {
            addTimeRange(from, until, inRange)
            addEntityFilters(artist, associated, trackArtists, title, albumArtists, albumTitle)
        }

    /** Obtiene el chart de artistas (`GET /charts/artists`). */
    public suspend fun chartArtists(
        from: String? = null,
        until: String? = null,
        inRange: String? = null,
        separate: Boolean? = null,
    ): MalojaResult<ChartsArtistsResponse> =
        getEndpoint("charts/artists", ChartsArtistsResponse.serializer()) {
            addTimeRange(from, until, inRange)
            addFlag("separate", separate)
        }

    /**
     * Obtiene el chart de tracks (`GET /charts/tracks`).
     *
     * Según Maloja 3.2.12 acepta `artist` (con `associated`) o `albumartist`+`albumtitle`;
     * ignora `trackartist`+`title`.
     */
    public suspend fun chartTracks(
        from: String? = null,
        until: String? = null,
        inRange: String? = null,
        artist: String? = null,
        associated: Boolean? = null,
        albumArtists: List<String> = emptyList(),
        albumTitle: String? = null,
    ): MalojaResult<ChartsTracksResponse> =
        getEndpoint("charts/tracks", ChartsTracksResponse.serializer()) {
            addTimeRange(from, until, inRange)
            addText("artist", artist)
            addFlag("associated", associated)
            addRepeated("albumartist", albumArtists)
            addText("albumtitle", albumTitle)
        }

    /** Obtiene el chart de álbumes (`GET /charts/albums`). */
    public suspend fun chartAlbums(
        from: String? = null,
        until: String? = null,
        inRange: String? = null,
        artist: String? = null,
        associated: Boolean? = null,
    ): MalojaResult<ChartsAlbumsResponse> =
        getEndpoint("charts/albums", ChartsAlbumsResponse.serializer()) {
            addTimeRange(from, until, inRange)
            addText("artist", artist)
            addFlag("associated", associated)
        }

    /**
     * Obtiene puntos de `GET /pulse` con rango, filtros, paso temporal y paginación.
     *
     * @param step `year`, `month`, `week` o `day`.
     * @param stepN tamaño del paso (`stepn`).
     */
    public suspend fun pulse(
        from: String? = null,
        until: String? = null,
        inRange: String? = null,
        artist: String? = null,
        associated: Boolean? = null,
        trackArtists: List<String> = emptyList(),
        title: String? = null,
        albumArtists: List<String> = emptyList(),
        albumTitle: String? = null,
        step: String? = null,
        stepN: Int? = null,
        trail: Int? = null,
        cumulative: Boolean? = null,
        reverse: Boolean? = null,
        page: Int? = null,
        perpage: Int? = null,
    ): MalojaResult<PulseResponse> =
        getEndpoint("pulse", PulseResponse.serializer()) {
            addTimeRange(from, until, inRange)
            addEntityFilters(artist, associated, trackArtists, title, albumArtists, albumTitle)
            addText("step", step)
            stepN?.let { addQueryParameter("stepn", it.toString()) }
            trail?.let { addQueryParameter("trail", it.toString()) }
            if (cumulative == true) addQueryParameter("cumulative", "yes")
            addFlag("reverse", reverse)
            page?.let { addQueryParameter("page", it.toString()) }
            perpage?.let { addQueryParameter("perpage", it.toString()) }
        }

    /**
     * Obtiene la evolución del ranking de una entidad (`GET /performance`).
     *
     * Acepta los mismos filtros, rango y paso temporal que [pulse].
     */
    public suspend fun performance(
        from: String? = null,
        until: String? = null,
        inRange: String? = null,
        artist: String? = null,
        associated: Boolean? = null,
        trackArtists: List<String> = emptyList(),
        title: String? = null,
        albumArtists: List<String> = emptyList(),
        albumTitle: String? = null,
        step: String? = null,
        stepN: Int? = null,
        trail: Int? = null,
        cumulative: Boolean? = null,
        separate: Boolean? = null,
    ): MalojaResult<PerformanceResponse> =
        getEndpoint("performance", PerformanceResponse.serializer()) {
            addTimeRange(from, until, inRange)
            addEntityFilters(artist, associated, trackArtists, title, albumArtists, albumTitle)
            addText("step", step)
            stepN?.let { addQueryParameter("stepn", it.toString()) }
            trail?.let { addQueryParameter("trail", it.toString()) }
            if (cumulative == true) addQueryParameter("cumulative", "yes")
            addFlag("separate", separate)
        }

    /** Obtiene el histórico de artistas #1 (`GET /top/artists`). */
    public suspend fun topArtists(
        from: String? = null,
        until: String? = null,
        inRange: String? = null,
        step: String? = null,
        stepN: Int? = null,
        trail: Int? = null,
        cumulative: Boolean? = null,
        separate: Boolean? = null,
        page: Int? = null,
        perpage: Int? = null,
    ): MalojaResult<TopArtistsResponse> =
        getEndpoint("top/artists", TopArtistsResponse.serializer()) {
            addTimeRange(from, until, inRange)
            addText("step", step)
            stepN?.let { addQueryParameter("stepn", it.toString()) }
            trail?.let { addQueryParameter("trail", it.toString()) }
            if (cumulative == true) addQueryParameter("cumulative", "yes")
            addFlag("separate", separate)
            page?.let { addQueryParameter("page", it.toString()) }
            perpage?.let { addQueryParameter("perpage", it.toString()) }
        }

    /** Obtiene el histórico de tracks #1 (`GET /top/tracks`). */
    public suspend fun topTracks(
        from: String? = null,
        until: String? = null,
        inRange: String? = null,
        step: String? = null,
        stepN: Int? = null,
        trail: Int? = null,
        cumulative: Boolean? = null,
        page: Int? = null,
        perpage: Int? = null,
    ): MalojaResult<TopTracksResponse> =
        getEndpoint("top/tracks", TopTracksResponse.serializer()) {
            addTimeRange(from, until, inRange)
            addText("step", step)
            stepN?.let { addQueryParameter("stepn", it.toString()) }
            trail?.let { addQueryParameter("trail", it.toString()) }
            if (cumulative == true) addQueryParameter("cumulative", "yes")
            page?.let { addQueryParameter("page", it.toString()) }
            perpage?.let { addQueryParameter("perpage", it.toString()) }
        }

    /** Obtiene el histórico de álbumes #1 (`GET /top/albums`). */
    public suspend fun topAlbums(
        from: String? = null,
        until: String? = null,
        inRange: String? = null,
        step: String? = null,
        stepN: Int? = null,
        trail: Int? = null,
        cumulative: Boolean? = null,
        page: Int? = null,
        perpage: Int? = null,
    ): MalojaResult<TopAlbumsResponse> =
        getEndpoint("top/albums", TopAlbumsResponse.serializer()) {
            addTimeRange(from, until, inRange)
            addText("step", step)
            stepN?.let { addQueryParameter("stepn", it.toString()) }
            trail?.let { addQueryParameter("trail", it.toString()) }
            if (cumulative == true) addQueryParameter("cumulative", "yes")
            page?.let { addQueryParameter("page", it.toString()) }
            perpage?.let { addQueryParameter("perpage", it.toString()) }
        }

    /** Obtiene la ficha de un artista (`GET /artistinfo`). */
    public suspend fun artistInfo(artist: String): MalojaResult<ArtistInfo> =
        getEndpoint("artistinfo", ArtistInfo.serializer()) {
            addQueryParameter("artist", artist)
        }

    /** Obtiene la ficha de un track (`GET /trackinfo`). */
    public suspend fun trackInfo(
        trackArtists: List<String>,
        title: String,
    ): MalojaResult<TrackInfo> =
        getEndpoint("trackinfo", TrackInfo.serializer()) {
            addRepeated("trackartist", trackArtists)
            addQueryParameter("title", title)
        }

    /** Atajo de [trackInfo] para un único artista de track. */
    public suspend fun trackInfo(
        trackArtist: String,
        title: String,
    ): MalojaResult<TrackInfo> = trackInfo(listOf(trackArtist), title)

    /** Obtiene la ficha de un álbum (`GET /albuminfo`). */
    public suspend fun albumInfo(
        albumArtists: List<String>,
        albumTitle: String,
    ): MalojaResult<AlbumInfo> =
        getEndpoint("albuminfo", AlbumInfo.serializer()) {
            addRepeated("albumartist", albumArtists)
            addQueryParameter("albumtitle", albumTitle)
        }

    /** Atajo de [albumInfo] para un único artista de álbum. */
    public suspend fun albumInfo(
        albumArtist: String,
        albumTitle: String,
    ): MalojaResult<AlbumInfo> = albumInfo(listOf(albumArtist), albumTitle)

    /**
     * Envía un scrobble con `POST /newscrobble`.
     *
     * La API key se envía siempre en la query `key` (si está configurada) y el timestamp [time]
     * se incluye siempre en el cuerpo JSON para que los reintentos sean idempotentes.
     *
     * @param nofix si es `true`, envía el flag `nofix` para desactivar la normalización del servidor.
     */
    public suspend fun newScrobble(
        artists: List<String>,
        title: String,
        time: Long,
        album: String? = null,
        albumArtists: List<String>? = null,
        duration: Int? = null,
        length: Int? = null,
        nofix: Boolean = false,
    ): NewScrobbleResult {
        val payload: JsonObject = buildJsonObject {
            putJsonArray("artists") { artists.forEach { add(it) } }
            put("title", title)
            album?.let { put("album", it) }
            albumArtists?.let { values ->
                putJsonArray("albumartists") { values.forEach { add(it) } }
            }
            duration?.let { put("duration", it) }
            length?.let { put("length", it) }
            put("time", time)
            if (nofix) put("nofix", true)
        }
        val body = malojaJson.encodeToString(JsonObject.serializer(), payload)
            .toRequestBody(JSON_MEDIA_TYPE)
        val url = apiUrl(baseUrl, "newscrobble")
            .apply { apiKey?.let { addQueryParameter("key", it) } }
            .build()
        val request = Request.Builder().url(url).post(body).build()
        return when (val outcome = executeRequest(okHttpClient, request)) {
            is HttpOutcome.Failure -> NewScrobbleResult.NetworkError(outcome.cause)
            is HttpOutcome.Response -> mapNewScrobbleResponse(outcome)
        }
    }

    /**
     * Inicia sesión de administrador con `POST /auth/authenticate`.
     *
     * Envía siempre `user=admin` y `password` en JSON. El token devuelto es sensible y debe
     * permanecer solo en memoria.
     */
    public suspend fun authenticateAdmin(password: String): MalojaResult<AdminSession> {
        val payload = buildJsonObject {
            put("user", "admin")
            put("password", password)
        }
        val body = malojaJson.encodeToString(JsonObject.serializer(), payload)
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url("$baseUrl/auth/authenticate".toHttpUrl())
            .post(body)
            .build()
        return decodeApiResponse(executeRequest(okHttpClient, request), AdminSession.serializer())
    }

    /**
     * Borra un scrobble con `POST /delete_scrobble` usando una sesión de administrador.
     *
     * Envía el `timestamp` como número JSON y la cookie explícita
     * `maloja_sessiontoken=<sessionToken>`. No incluye la API key.
     */
    public suspend fun deleteScrobble(
        sessionToken: String,
        timestamp: Long,
    ): MalojaResult<AdminActionResponse> =
        postAdmin(
            endpoint = "delete_scrobble",
            payload = buildJsonObject { put("timestamp", timestamp) },
            sessionToken = sessionToken,
        )

    /** Renombra un artista con `POST /edit_artist` y sesión de administrador. */
    public suspend fun editArtist(
        sessionToken: String,
        id: Long,
        name: String,
    ): MalojaResult<AdminActionResponse> =
        postAdmin(
            endpoint = "edit_artist",
            payload = buildJsonObject {
                put("id", id)
                put("name", name)
            },
            sessionToken = sessionToken,
        )

    /** Renombra una canción con `POST /edit_track` y sesión de administrador. */
    public suspend fun editTrack(
        sessionToken: String,
        id: Long,
        title: String,
    ): MalojaResult<AdminActionResponse> =
        postAdmin(
            endpoint = "edit_track",
            payload = buildJsonObject {
                put("id", id)
                put("title", title)
            },
            sessionToken = sessionToken,
        )

    /** Renombra un álbum con `POST /edit_album` y sesión de administrador. */
    public suspend fun editAlbum(
        sessionToken: String,
        id: Long,
        albumTitle: String,
    ): MalojaResult<AdminActionResponse> =
        postAdmin(
            endpoint = "edit_album",
            payload = buildJsonObject {
                put("id", id)
                put("albumtitle", albumTitle)
            },
            sessionToken = sessionToken,
        )

    /** Fusiona artistas origen en el artista destino. */
    public suspend fun mergeArtists(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
    ): MalojaResult<AdminActionResponse> =
        mergeEntities("merge_artists", sessionToken, targetId, sourceIds)

    /** Fusiona canciones origen en la canción destino. */
    public suspend fun mergeTracks(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
    ): MalojaResult<AdminActionResponse> =
        mergeEntities("merge_tracks", sessionToken, targetId, sourceIds)

    /** Fusiona álbumes origen en el álbum destino. */
    public suspend fun mergeAlbums(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
    ): MalojaResult<AdminActionResponse> =
        mergeEntities("merge_albums", sessionToken, targetId, sourceIds)

    /** Asocia o desasocia álbumes de un artista (`associate_albums_to_artist`). */
    public suspend fun associateAlbumsToArtist(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
        remove: Boolean,
    ): MalojaResult<AdminActionResponse> =
        associateEntities("associate_albums_to_artist", sessionToken, targetId, sourceIds, remove)

    /** Asocia o desasocia canciones de un artista (`associate_tracks_to_artist`). */
    public suspend fun associateTracksToArtist(
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
        remove: Boolean,
    ): MalojaResult<AdminActionResponse> =
        associateEntities("associate_tracks_to_artist", sessionToken, targetId, sourceIds, remove)

    /** Sube una imagen en base64 para un artista (`addpicture`). */
    public suspend fun addArtistImage(
        sessionToken: String,
        artist: String,
        b64: String,
    ): MalojaResult<AdminActionResponse> =
        postAdmin(
            endpoint = "addpicture",
            payload = buildJsonObject {
                put("artist", artist)
                put("b64", b64)
            },
            sessionToken = sessionToken,
        )

    /** Vuelve a procesar un scrobble guardado (`reparse_scrobble`). */
    public suspend fun reparseScrobble(
        sessionToken: String,
        timestamp: Long,
    ): MalojaResult<AdminActionResponse> =
        postAdmin(
            endpoint = "reparse_scrobble",
            payload = buildJsonObject { put("timestamp", timestamp) },
            sessionToken = sessionToken,
        )

    private suspend fun associateEntities(
        endpoint: String,
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
        remove: Boolean,
    ): MalojaResult<AdminActionResponse> =
        postAdmin(
            endpoint = endpoint,
            payload = buildJsonObject {
                put("target_id", targetId)
                putJsonArray("source_ids") { sourceIds.forEach { add(it) } }
                if (remove) put("remove", true)
            },
            sessionToken = sessionToken,
        )

    private suspend fun mergeEntities(
        endpoint: String,
        sessionToken: String,
        targetId: Long,
        sourceIds: List<Long>,
    ): MalojaResult<AdminActionResponse> =
        postAdmin(
            endpoint = endpoint,
            payload = buildJsonObject {
                put("target_id", targetId)
                putJsonArray("source_ids") { sourceIds.forEach { add(it) } }
            },
            sessionToken = sessionToken,
        )

    private suspend fun postAdmin(
        endpoint: String,
        payload: JsonObject,
        sessionToken: String,
    ): MalojaResult<AdminActionResponse> {
        val body = malojaJson.encodeToString(JsonObject.serializer(), payload)
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(apiUrl(baseUrl, endpoint).build())
            .header("Cookie", "maloja_sessiontoken=$sessionToken")
            .post(body)
            .build()
        return decodeApiResponse(executeRequest(okHttpClient, request), AdminActionResponse.serializer())
    }

    /**
     * Resuelve la URL de una imagen siguiendo `202` y `307`.
     *
     * Las redirecciones fuera del servidor solo se siguen con un cliente limpio y https si
     * [allowExternalImages] está activo; el cliente del servidor nunca sale de su host.
     */
    public suspend fun resolveImage(type: ImageType, id: Long): MalojaImageResult =
        MalojaImageResolver(
            baseUrl = baseUrl,
            okHttpClient = okHttpClient,
            externalImageClient = externalImageClient,
            allowExternalImages = allowExternalImages,
            logResponse = imageLogger,
        ).resolve(type, id)

    /**
     * Igual que [resolveImage] pero valida el ID como cadena numérica.
     */
    public suspend fun resolveImage(type: ImageType, id: String): MalojaImageResult =
        MalojaImageResolver(
            baseUrl = baseUrl,
            okHttpClient = okHttpClient,
            externalImageClient = externalImageClient,
            allowExternalImages = allowExternalImages,
            logResponse = imageLogger,
        ).resolve(type, id)

    private suspend fun <T> getEndpoint(
        endpoint: String,
        deserializer: DeserializationStrategy<T>,
        configure: HttpUrl.Builder.() -> Unit = {},
    ): MalojaResult<T> {
        val url = apiUrl(baseUrl, endpoint).apply(configure).build()
        val request = Request.Builder().url(url).get().build()
        return decodeApiResponse(executeRequest(okHttpClient, request), deserializer)
    }

    private fun mapNewScrobbleResponse(outcome: HttpOutcome.Response): NewScrobbleResult {
        val shortBody = outcome.body.take(MAX_RESPONSE_BODY_LENGTH)
        if (outcome.code in 200..299) {
            val response = try {
                malojaJson.decodeFromString(NewScrobbleResponse.serializer(), outcome.body)
            } catch (e: Exception) {
                return NewScrobbleResult.ServerError(
                    MalojaApiError(
                        statusCode = outcome.code,
                        type = "invalid_response",
                        desc = e.message ?: "Invalid JSON response",
                        rawBody = shortBody,
                    ),
                )
            }
            return when {
                response.warnings.any { it.type == "scrobble_exists" } ->
                    NewScrobbleResult.AlreadyExists(response)

                response.status == "success" || response.status == "ok" ->
                    NewScrobbleResult.Success(response)

                else -> NewScrobbleResult.UnexpectedResponse(
                    MalojaApiError(
                        statusCode = outcome.code,
                        type = "invalid_response",
                        desc = "Unexpected scrobble status: ${response.status}",
                        rawBody = shortBody,
                    ),
                )
            }
        }

        val error = parseApiError(outcome.code, outcome.body)
        val jsonBody = isJsonObjectBody(outcome.body)
        return when {
            outcome.code == 401 -> NewScrobbleResult.UnexpectedResponse(error)
            outcome.code == 403 -> NewScrobbleResult.AuthFailed(error)
            outcome.code == 409 && error.type == "duplicate_timestamp" ->
                NewScrobbleResult.Conflict(error)

            !jsonBody -> NewScrobbleResult.ServerError(error)
            outcome.code == 404 || outcome.code == 429 || outcome.code in 500..599 ->
                NewScrobbleResult.ServerError(error)

            else -> NewScrobbleResult.UnexpectedResponse(error)
        }
    }

    private fun HttpUrl.Builder.addTimeRange(from: String?, until: String?, inRange: String?) {
        addText("from", from)
        addText("until", until)
        addText("in", inRange)
    }

    private fun HttpUrl.Builder.addEntityFilters(
        artist: String?,
        associated: Boolean?,
        trackArtists: List<String>,
        title: String?,
        albumArtists: List<String>,
        albumTitle: String?,
    ) {
        addText("artist", artist)
        addFlag("associated", associated)
        addRepeated("trackartist", trackArtists)
        addText("title", title)
        addRepeated("albumartist", albumArtists)
        addText("albumtitle", albumTitle)
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val MAX_RESPONSE_BODY_LENGTH = 1024
    }
}
