package dev.elogisss.majoscrobbler.metadata

import dev.elogisss.majoscrobbler.viewer.ImageResolution
import java.io.IOException
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** Proveedor externo usado cuando Maloja no devuelve la portada de un álbum. */
enum class MetadataProvider(val storageName: String) {
    MUSICBRAINZ("MUSICBRAINZ"),
    LASTFM("LASTFM"),
    SPOTIFY("SPOTIFY"),
    DEEZER("DEEZER");

    companion object {
        fun fromStorage(value: String?): MetadataProvider =
            entries.firstOrNull { it.storageName == value } ?: MUSICBRAINZ
    }
}

data class MetadataFallbackConfig(
    val enabled: Boolean = false,
    /** Fuentes activas en orden de prioridad; se intentan de mayor a menor. */
    val sources: List<MetadataProvider> = listOf(MetadataProvider.MUSICBRAINZ),
    val lastfmApiKey: String = "",
    val spotifyClientId: String = "",
    val spotifyClientSecret: String = "",
    /** La fuente Maloja (servidor) está activa en la lista de prioridades. */
    val malojaEnabled: Boolean = true,
    /** Maloja se consulta antes que las fuentes externas. */
    val malojaFirst: Boolean = true,
)

/** Resuelve portadas alternativas cuando Maloja no tiene imagen para una entidad. */
interface MetadataFallbackRepository {
    suspend fun resolveAlbumImage(
        artists: List<String>,
        albumTitle: String,
        forceRefresh: Boolean = false,
    ): ImageResolution.Url?

    /** Si Maloja está habilitada como fuente de portadas. */
    suspend fun malojaImageEnabled(): Boolean = true

    /** Si las fuentes externas activas van antes que Maloja. */
    suspend fun externalSourcesBeforeMaloja(): Boolean = false
}

/**
 * Respaldo de portadas con MusicBrainz + Cover Art Archive, Last.fm, Spotify o Deezer.
 *
 * - Solo se usa si el ajuste está activo; las peticiones salen por un cliente limpio https sin
 *   cabeceras del servidor ni cookies y sin seguir redirecciones.
 * - Coalesce peticiones simultáneas de la misma búsqueda, limita MusicBrainz a una consulta por
 *   segundo y cachea aciertos y ausencias definitivas; los fallos transitorios no se cachean para
 *   que reintentar o refrescar pueda recuperarlos.
 * - Spotify usa el flujo Client Credentials (Client ID + Client Secret) y Last.fm su API key.
 */
class RemoteMetadataFallbackRepository(
    private val client: OkHttpClient,
    private val configProvider: suspend () -> MetadataFallbackConfig,
    private val clock: () -> Long = System::currentTimeMillis,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MS,
    private val musicBrainzBaseUrl: String = "https://musicbrainz.org",
    private val coverArtBaseUrl: String = "https://coverartarchive.org",
    private val lastFmBaseUrl: String = "https://ws.audioscrobbler.com",
    private val spotifyAccountsBaseUrl: String = "https://accounts.spotify.com",
    private val spotifyApiBaseUrl: String = "https://api.spotify.com",
    private val deezerBaseUrl: String = "https://api.deezer.com",
    private val musicBrainzIntervalMillis: Long = 1_000L,
    private val delayMillis: suspend (Long) -> Unit = { delay(it) },
    maxConcurrentRequests: Int = DEFAULT_MAX_CONCURRENT_REQUESTS,
) : MetadataFallbackRepository {
    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ProviderOutcome>>()
    private val requestSemaphore = Semaphore(maxConcurrentRequests.coerceAtLeast(1))
    private val musicBrainzMutex = Mutex()
    private var lastMusicBrainzRequestAt = Long.MIN_VALUE / 2
    private val spotifyTokenMutex = Mutex()
    private var spotifyToken: CachedToken? = null

    override suspend fun resolveAlbumImage(
        artists: List<String>,
        albumTitle: String,
        forceRefresh: Boolean,
    ): ImageResolution.Url? {
        val config = configProvider()
        if (!config.enabled) return null
        val artist = artists.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val title = albumTitle.trim()
        if (artist.isEmpty() || title.isEmpty()) return null
        for (provider in config.sources.distinct()) {
            if (!providerHasCredentials(provider, config)) continue
            resolveWithProvider(provider, config, artist, title, forceRefresh)?.let { return it }
        }
        return null
    }

    override suspend fun malojaImageEnabled(): Boolean = configProvider().malojaEnabled

    override suspend fun externalSourcesBeforeMaloja(): Boolean {
        val config = configProvider()
        return config.enabled && !config.malojaFirst
    }

    private fun providerHasCredentials(
        provider: MetadataProvider,
        config: MetadataFallbackConfig,
    ): Boolean = when (provider) {
        MetadataProvider.LASTFM -> config.lastfmApiKey.isNotBlank()
        MetadataProvider.SPOTIFY -> config.spotifyClientId.isNotBlank() &&
            config.spotifyClientSecret.isNotBlank()
        MetadataProvider.MUSICBRAINZ,
        MetadataProvider.DEEZER,
        -> true
    }

    private suspend fun resolveWithProvider(
        provider: MetadataProvider,
        config: MetadataFallbackConfig,
        artist: String,
        title: String,
        forceRefresh: Boolean,
    ): ImageResolution.Url? {
        val cacheKey = "${provider.storageName}|${artist.lowercase()}|${title.lowercase()}"
        val now = clock()
        if (!forceRefresh) {
            cache[cacheKey]?.takeIf { it.expiresAt > now }?.let { entry ->
                return entry.url?.let {
                    ImageResolution.Url(it, fromCache = true, external = true)
                }
            }
        }

        val mine = CompletableDeferred<ProviderOutcome>()
        val existing = inFlight.putIfAbsent(cacheKey, mine)
        if (existing != null) {
            val outcome = existing.await()
            return (outcome as? ProviderOutcome.Found)?.let {
                ImageResolution.Url(it.url, fromCache = false, external = true)
            }
        }
        try {
            val outcome = withTimeoutOrNull(timeoutMillis) {
                requestSemaphore.withPermit {
                    resolveProvider(config, provider, artist, title)
                }
            } ?: ProviderOutcome.TransientFailure
            when (outcome) {
                is ProviderOutcome.Found -> putCache(cacheKey, outcome.url, now + POSITIVE_TTL_MS)
                ProviderOutcome.Miss -> putCache(cacheKey, null, now + NEGATIVE_TTL_MS)
                ProviderOutcome.TransientFailure -> Unit
            }
            mine.complete(outcome)
            return (outcome as? ProviderOutcome.Found)?.let {
                ImageResolution.Url(it.url, fromCache = false, external = true)
            }
        } catch (error: CancellationException) {
            mine.complete(ProviderOutcome.TransientFailure)
            throw error
        } finally {
            inFlight.remove(cacheKey, mine)
        }
    }

    private suspend fun resolveProvider(
        config: MetadataFallbackConfig,
        provider: MetadataProvider,
        artist: String,
        title: String,
    ): ProviderOutcome = when (provider) {
        MetadataProvider.MUSICBRAINZ -> resolveMusicBrainz(artist, title)
        MetadataProvider.LASTFM -> resolveLastFm(config.lastfmApiKey, artist, title)
        MetadataProvider.SPOTIFY -> resolveSpotify(
            config.spotifyClientId,
            config.spotifyClientSecret,
            artist,
            title,
        )
        MetadataProvider.DEEZER -> resolveDeezer(artist, title)
    }

    private suspend fun resolveMusicBrainz(artist: String, title: String): ProviderOutcome {
        val query = "release:\"${escapeQuery(title)}\" AND artist:\"${escapeQuery(artist)}\""
        val searchUrl = buildUrl(musicBrainzBaseUrl, "ws/2/release/") {
            addQueryParameter("query", query)
            addQueryParameter("fmt", "json")
            addQueryParameter("limit", "1")
        } ?: return ProviderOutcome.TransientFailure
        val searchResponse = musicBrainzGet(searchUrl, MUSICBRAINZ_HEADERS)
            ?: return ProviderOutcome.TransientFailure
        if (searchResponse.first !in 200..299) return ProviderOutcome.TransientFailure
        val releaseId = parseMusicBrainzReleaseId(searchResponse.second)
            ?: return ProviderOutcome.Miss
        val coverUrl = buildUrl(coverArtBaseUrl, "release/$releaseId")
            ?: return ProviderOutcome.TransientFailure
        val coverResponse = get(coverUrl, MUSICBRAINZ_HEADERS) ?: return ProviderOutcome.TransientFailure
        if (coverResponse.first == 404) return ProviderOutcome.Miss
        if (coverResponse.first !in 200..299) return ProviderOutcome.TransientFailure
        val url = parseCoverArtFrontUrl(coverResponse.second) ?: return ProviderOutcome.Miss
        return ProviderOutcome.Found(url)
    }

    private suspend fun resolveLastFm(
        apiKey: String,
        artist: String,
        title: String,
    ): ProviderOutcome {
        val url = buildUrl(lastFmBaseUrl, "2.0/") {
            addQueryParameter("method", "album.getinfo")
            addQueryParameter("api_key", apiKey)
            addQueryParameter("artist", artist)
            addQueryParameter("album", title)
            addQueryParameter("format", "json")
            addQueryParameter("autocorrect", "1")
        } ?: return ProviderOutcome.TransientFailure
        val response = get(url) ?: return ProviderOutcome.TransientFailure
        if (response.first !in 200..299) return ProviderOutcome.TransientFailure
        val errorCode = parseLastFmErrorCode(response.second)
        if (errorCode != null) {
            return if (errorCode == 6) ProviderOutcome.Miss else ProviderOutcome.TransientFailure
        }
        val imageUrl = parseLastFmImageUrl(response.second) ?: return ProviderOutcome.Miss
        return ProviderOutcome.Found(imageUrl)
    }

    private suspend fun resolveSpotify(
        clientId: String,
        clientSecret: String,
        artist: String,
        title: String,
    ): ProviderOutcome {
        val token = spotifyAccessToken(clientId, clientSecret)
            ?: return ProviderOutcome.TransientFailure
        val query = "album:\"${escapeQuery(title)}\" artist:\"${escapeQuery(artist)}\""
        val searchUrl = buildUrl(spotifyApiBaseUrl, "v1/search") {
            addQueryParameter("q", query)
            addQueryParameter("type", "album")
            addQueryParameter("limit", "1")
        } ?: return ProviderOutcome.TransientFailure
        var response = get(searchUrl, bearerHeaders(token))
            ?: return ProviderOutcome.TransientFailure
        if (response.first == 401) {
            clearSpotifyToken()
            val freshToken = spotifyAccessToken(clientId, clientSecret)
                ?: return ProviderOutcome.TransientFailure
            response = get(searchUrl, bearerHeaders(freshToken))
                ?: return ProviderOutcome.TransientFailure
        }
        if (response.first !in 200..299) return ProviderOutcome.TransientFailure
        val hasAlbums = spotifyHasAlbumItems(response.second)
        val imageUrl = parseSpotifyAlbumImageUrl(response.second) ?: return ProviderOutcome.Miss
        return ProviderOutcome.Found(imageUrl)
    }

    private suspend fun resolveDeezer(artist: String, title: String): ProviderOutcome {
        val query = "artist:\"${escapeQuery(artist)}\" album:\"${escapeQuery(title)}\""
        val url = buildUrl(deezerBaseUrl, "search/album") {
            addQueryParameter("q", query)
            addQueryParameter("limit", "1")
        } ?: return ProviderOutcome.TransientFailure
        val response = get(url) ?: return ProviderOutcome.TransientFailure
        if (response.first !in 200..299) return ProviderOutcome.TransientFailure
        val imageUrl = parseDeezerAlbumImageUrl(response.second)
        return if (imageUrl != null) {
            ProviderOutcome.Found(imageUrl)
        } else {
            val hasData = deezerHasAlbumData(response.second)
            if (hasData == false) ProviderOutcome.Miss else ProviderOutcome.TransientFailure
        }
    }

    private suspend fun spotifyAccessToken(clientId: String, clientSecret: String): String? =
        spotifyTokenMutex.withLock {
            val now = clock()
            spotifyToken?.takeIf { it.expiresAt > now + TOKEN_EXPIRY_MARGIN_MS }?.let {
                return it.token
            }
            val url = buildUrl(spotifyAccountsBaseUrl, "api/token")
                ?: return null
            val basic = Base64.getEncoder().encodeToString(
                "$clientId:$clientSecret".toByteArray(Charsets.UTF_8),
            )
            val headers = Headers.headersOf(
                "Authorization",
                "Basic $basic",
                "Accept",
                "application/json",
            )
            val response = postForm(url, headers, "grant_type=client_credentials")
                ?: return null
            if (response.first !in 200..299) return null
            val parsed = parseSpotifyToken(response.second) ?: return null
            spotifyToken = CachedToken(parsed.first, now + parsed.second * 1000L)
            parsed.first
        }

    private fun clearSpotifyToken() {
        spotifyToken = null
    }

    private suspend fun musicBrainzGet(
        url: HttpUrl,
        headers: Headers,
    ): Pair<Int, String>? = musicBrainzMutex.withLock {
        val now = clock()
        val wait = musicBrainzIntervalMillis - (now - lastMusicBrainzRequestAt)
        if (wait > 0) delayMillis(wait)
        val result = get(url, headers)
        lastMusicBrainzRequestAt = clock()
        result
    }

    private suspend fun get(
        url: HttpUrl,
        headers: Headers = Headers.headersOf(),
    ): Pair<Int, String>? = execute(
        Request.Builder().url(url).headers(headers).get().build(),
    )

    private suspend fun postForm(
        url: HttpUrl,
        headers: Headers,
        body: String,
    ): Pair<Int, String>? = execute(
        Request.Builder()
            .url(url)
            .headers(headers)
            .post(body.toRequestBody(FORM_MEDIA_TYPE))
            .build(),
    )

    private suspend fun execute(request: Request): Pair<Int, String>? =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use { it.code to it.body?.string().orEmpty() }
                    }.getOrNull()
                    if (continuation.isActive) continuation.resume(result)
                }
            })
        }

    private fun buildUrl(
        baseUrl: String,
        path: String,
        configure: HttpUrl.Builder.() -> Unit = {},
    ): HttpUrl? {
        val base = baseUrl.trimEnd('/').toHttpUrlOrNull() ?: return null
        val target = "$base/".toHttpUrlOrNull() ?: return null
        val builder = target.newBuilder()
        path.trim('/').split('/').filter { it.isNotEmpty() }.forEach {
            builder.addPathSegment(it)
        }
        builder.configure()
        return builder.build()
    }

    private fun putCache(key: String, url: String?, expiresAt: Long) {
        if (cache.size >= MAX_CACHE_ENTRIES) {
            val now = clock()
            cache.entries.forEach { entry ->
                if (entry.value.expiresAt <= now) cache.remove(entry.key, entry.value)
            }
            if (cache.size >= MAX_CACHE_ENTRIES) {
                cache.entries
                    .sortedBy { it.value.expiresAt }
                    .take(cache.size - MAX_CACHE_ENTRIES + 1)
                    .forEach { cache.remove(it.key, it.value) }
            }
        }
        cache[key] = CacheEntry(url, expiresAt)
    }

    private sealed interface ProviderOutcome {
        data class Found(val url: String) : ProviderOutcome
        data object Miss : ProviderOutcome
        data object TransientFailure : ProviderOutcome
    }

    private data class CacheEntry(
        val url: String?,
        val expiresAt: Long,
    )

    private data class CachedToken(
        val token: String,
        val expiresAt: Long,
    )

    companion object {
        const val DEFAULT_TIMEOUT_MS = 8_000L
        const val DEFAULT_MAX_CONCURRENT_REQUESTS = 4
        const val MAX_CACHE_ENTRIES = 256
        private const val POSITIVE_TTL_MS = 6 * 60 * 60 * 1000L
        private const val NEGATIVE_TTL_MS = 5 * 60 * 1000L
        private const val TOKEN_EXPIRY_MARGIN_MS = 60_000L
        private val FORM_MEDIA_TYPE = "application/x-www-form-urlencoded".toMediaType()
        private val MUSICBRAINZ_HEADERS = Headers.headersOf(
            "User-Agent",
            "MajoScrobbler/0.3 (https://github.com/ELogisss/MajoScrobbler)",
            "Accept",
            "application/json",
        )

        private fun bearerHeaders(token: String): Headers = Headers.headersOf(
            "Authorization",
            "Bearer $token",
            "Accept",
            "application/json",
        )

        internal fun escapeQuery(value: String): String =
            value.replace("\\", " ").replace("\"", " ").trim()
    }
}

internal fun parseMusicBrainzReleaseId(body: String): String? {
    val root = runCatching { jsonObjectOf(body) }.getOrNull() ?: return null
    val releases = root["releases"] as? JsonArray ?: return null
    val first = releases.firstOrNull() as? JsonObject ?: return null
    return (first["id"] as? JsonPrimitive)?.contentOrNull
        ?.takeIf { it.isNotBlank() && it.all { ch -> ch.isLetterOrDigit() || ch == '-' } }
}

internal fun parseCoverArtFrontUrl(body: String): String? {
    val root = runCatching { jsonObjectOf(body) }.getOrNull() ?: return null
    val images = root["images"] as? JsonArray ?: return null
    val front = images.mapNotNull { it as? JsonObject }
        .firstOrNull { (it["front"] as? JsonPrimitive)?.booleanOrNull == true }
        ?: images.firstOrNull() as? JsonObject
        ?: return null
    val thumbnails = front["thumbnails"] as? JsonObject
    val candidates = listOf(
        (thumbnails?.get("large") as? JsonPrimitive)?.contentOrNull,
        (thumbnails?.get("small") as? JsonPrimitive)?.contentOrNull,
        (front["image"] as? JsonPrimitive)?.contentOrNull,
    )
    return candidates.firstOrNull { it != null && it.startsWith("https://") }
}

internal fun parseLastFmErrorCode(body: String): Int? {
    val root = runCatching { jsonObjectOf(body) }.getOrNull() ?: return null
    val error = root["error"] as? JsonPrimitive ?: return null
    return error.contentOrNull?.toIntOrNull()
}

internal fun parseLastFmImageUrl(body: String): String? {
    val root = runCatching { jsonObjectOf(body) }.getOrNull() ?: return null
    val album = root["album"] as? JsonObject ?: return null
    val images = album["image"] as? JsonArray ?: return null
    val bySize = images.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        val size = (obj["size"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val url = (obj["#text"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        size to url
    }.toMap()
    return listOf("mega", "extralarge", "large", "medium", "small")
        .mapNotNull { bySize[it] }
        .firstOrNull { it.startsWith("https://") }
}

internal fun parseSpotifyToken(body: String): Pair<String, Long>? {
    val root = runCatching { jsonObjectOf(body) }.getOrNull() ?: return null
    val token = (root["access_token"] as? JsonPrimitive)?.contentOrNull
        ?.takeIf { it.isNotBlank() } ?: return null
    val expiresIn = (root["expires_in"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 3600L
    return token to expiresIn
}

internal fun spotifyHasAlbumItems(body: String): Boolean? {
    val root = runCatching { jsonObjectOf(body) }.getOrNull() ?: return null
    val albums = root["albums"] as? JsonObject ?: return null
    val items = albums["items"] as? JsonArray ?: return null
    return items.isNotEmpty()
}

internal fun parseSpotifyAlbumImageUrl(body: String): String? {
    val root = runCatching { jsonObjectOf(body) }.getOrNull() ?: return null
    val albums = root["albums"] as? JsonObject ?: return null
    val items = albums["items"] as? JsonArray ?: return null
    val first = items.firstOrNull() as? JsonObject ?: return null
    val images = first["images"] as? JsonArray ?: return null
    return images.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        val url = (obj["url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val width = (obj["width"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0
        if (url.startsWith("https://")) width to url else null
    }.maxByOrNull { it.first }?.second
}

internal fun deezerHasAlbumData(body: String): Boolean? {
    val root = runCatching { jsonObjectOf(body) }.getOrNull() ?: return null
    val data = root["data"] as? JsonArray ?: return null
    return data.isNotEmpty()
}

internal fun parseDeezerAlbumImageUrl(body: String): String? {
    val root = runCatching { jsonObjectOf(body) }.getOrNull() ?: return null
    val data = root["data"] as? JsonArray ?: return null
    val first = data.firstOrNull() as? JsonObject ?: return null
    return listOf("cover_xl", "cover_big", "cover_medium", "cover_small", "cover")
        .mapNotNull { key ->
            (first[key] as? JsonPrimitive)?.contentOrNull
                ?.takeIf { it.startsWith("https://") }
        }
        .firstOrNull()
}

private val json = Json { ignoreUnknownKeys = true }

private fun jsonObjectOf(body: String): JsonObject =
    json.parseToJsonElement(body).jsonObject
