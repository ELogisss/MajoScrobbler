package dev.elogisss.majoscrobbler.metadata

import dev.elogisss.majoscrobbler.viewer.ImageResolution
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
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
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** Proveedor externo usado cuando Maloja no devuelve la portada de un álbum. */
enum class MetadataProvider(val storageName: String) {
    MUSICBRAINZ("MUSICBRAINZ"),
    LASTFM("LASTFM");

    companion object {
        fun fromStorage(value: String?): MetadataProvider =
            entries.firstOrNull { it.storageName == value } ?: MUSICBRAINZ
    }
}

data class MetadataFallbackConfig(
    val enabled: Boolean = false,
    val provider: MetadataProvider = MetadataProvider.MUSICBRAINZ,
    val lastfmApiKey: String = "",
)

/** Resuelve portadas alternativas cuando Maloja no tiene imagen para una entidad. */
interface MetadataFallbackRepository {
    suspend fun resolveAlbumImage(
        artists: List<String>,
        albumTitle: String,
    ): ImageResolution.Url?
}

/**
 * Respaldo de portadas con MusicBrainz + Cover Art Archive (sin clave) o Last.fm (API key).
 *
 * Solo se usa si el ajuste está activo; las peticiones salen por un cliente limpio https sin
 * cabeceras del servidor ni cookies. Cachea aciertos en memoria y fallos breves para no repetir
 * búsquedas en cada recomposición o scroll.
 */
class RemoteMetadataFallbackRepository(
    private val client: OkHttpClient,
    private val configProvider: suspend () -> MetadataFallbackConfig,
    private val clock: () -> Long = System::currentTimeMillis,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MS,
) : MetadataFallbackRepository {
    private val cache = ConcurrentHashMap<String, CacheEntry>()

    override suspend fun resolveAlbumImage(
        artists: List<String>,
        albumTitle: String,
    ): ImageResolution.Url? {
        val config = configProvider()
        if (!config.enabled) return null
        val artist = artists.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val title = albumTitle.trim()
        if (artist.isEmpty() || title.isEmpty()) return null
        if (config.provider == MetadataProvider.LASTFM && config.lastfmApiKey.isBlank()) return null
        val cacheKey = "${config.provider.storageName}|${artist.lowercase()}|${title.lowercase()}"
        val now = clock()
        cache[cacheKey]?.takeIf { it.expiresAt > now }?.let { entry ->
            return entry.url?.let { ImageResolution.Url(it, fromCache = true, external = true) }
        }
        val url = withTimeoutOrNull(timeoutMillis) {
            when (config.provider) {
                MetadataProvider.MUSICBRAINZ -> resolveMusicBrainz(artist, title)
                MetadataProvider.LASTFM -> resolveLastFm(config.lastfmApiKey, artist, title)
            }
        }
        val ttl = if (url != null) POSITIVE_TTL_MS else NEGATIVE_TTL_MS
        cache[cacheKey] = CacheEntry(url, now + ttl)
        return url?.let { ImageResolution.Url(it, fromCache = false, external = true) }
    }

    private suspend fun resolveMusicBrainz(artist: String, title: String): String? {
        val query = "release:\"${escapeQuery(title)}\" AND artist:\"${escapeQuery(artist)}\""
        val searchUrl = "https://musicbrainz.org/ws/2/release/".toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("query", query)
            ?.addQueryParameter("fmt", "json")
            ?.addQueryParameter("limit", "1")
            ?.build()
            ?: return null
        val searchResponse = get(searchUrl, MUSICBRAINZ_HEADERS) ?: return null
        if (searchResponse.first !in 200..299) return null
        val releaseId = parseMusicBrainzReleaseId(searchResponse.second) ?: return null
        val coverUrl = "https://coverartarchive.org/release/$releaseId".toHttpUrlOrNull()
            ?: return null
        val coverResponse = get(coverUrl, MUSICBRAINZ_HEADERS) ?: return null
        if (coverResponse.first !in 200..299) return null
        return parseCoverArtFrontUrl(coverResponse.second)
    }

    private suspend fun resolveLastFm(
        apiKey: String,
        artist: String,
        title: String,
    ): String? {
        val url = "https://ws.audioscrobbler.com/2.0/".toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("method", "album.getinfo")
            ?.addQueryParameter("api_key", apiKey)
            ?.addQueryParameter("artist", artist)
            ?.addQueryParameter("album", title)
            ?.addQueryParameter("format", "json")
            ?.addQueryParameter("autocorrect", "1")
            ?.build()
            ?: return null
        val response = get(url) ?: return null
        if (response.first !in 200..299) return null
        return parseLastFmImageUrl(response.second)
    }

    private suspend fun get(
        url: okhttp3.HttpUrl,
        headers: Headers = Headers.headersOf(),
    ): Pair<Int, String>? = suspendCancellableCoroutine { continuation ->
        val request = Request.Builder().url(url).headers(headers).get().build()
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

    private data class CacheEntry(
        val url: String?,
        val expiresAt: Long,
    )

    companion object {
        const val DEFAULT_TIMEOUT_MS = 8_000L
        private const val POSITIVE_TTL_MS = 6 * 60 * 60 * 1000L
        private const val NEGATIVE_TTL_MS = 5 * 60 * 1000L
        private val MUSICBRAINZ_HEADERS = Headers.headersOf(
            "User-Agent",
            "MajoScrobbler/0.3 (https://github.com/ELogisss/MajoScrobbler)",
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

private val json = Json { ignoreUnknownKeys = true }

private fun jsonObjectOf(body: String): JsonObject =
    json.parseToJsonElement(body).jsonObject
