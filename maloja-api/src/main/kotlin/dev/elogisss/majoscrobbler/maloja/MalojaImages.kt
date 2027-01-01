package dev.elogisss.majoscrobbler.maloja

import kotlinx.coroutines.delay
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** Tipo de entidad para la que se pide una imagen a `/image`. */
public enum class ImageType(public val queryName: String) {
    /** Imagen de artista (`artist_id`). */
    ARTIST("artist_id"),

    /** Imagen de track (`track_id`). */
    TRACK("track_id"),

    /** Imagen de álbum (`album_id`). */
    ALBUM("album_id"),
}

/** Referencia tipada a una imagen de Maloja (`/image?<tipo>_id=<id>`). */
public data class ImageReference(
    public val type: ImageType,
    public val id: Long,
)

/** Resultado de resolver `/image`: URL final, ausencia de imagen o error real. */
public sealed interface MalojaImageResult {
    /** URL final utilizable por Coil; [external] indica que apunta fuera del servidor. */
    public data class Url(
        public val url: String,
        public val external: Boolean = false,
    ) : MalojaImageResult

    /** Maloja no tiene imagen (o la política de privacidad no permite cargarla). */
    public data object Placeholder : MalojaImageResult

    /** Error de red, HTTP o de resolución; no debe cachearse como placeholder. */
    public data object Error : MalojaImageResult
}

/** Utilidades para construir URLs de imagen validadas. */
public object MalojaImages {
    /** Valor histórico de placeholder; se conserva por compatibilidad. */
    public const val PLACEHOLDER: String = "placeholder"

    private val parseBase: HttpUrl? = "https://maloja.invalid/".toHttpUrlOrNull()

    /**
     * Extrae tipo e ID de un campo `image` devuelto por Maloja, por ejemplo
     * `/image?artist_id=688`. Acepta rutas relativas o URLs absolutas y solo admite IDs
     * numéricos positivos.
     */
    public fun parseImageReference(image: String?): ImageReference? {
        val raw = image?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val parsed = parseBase?.resolve(raw) ?: return null
        if (!parsed.isHttpScheme() || parsed.encodedPath != "/image") return null
        val found = ImageType.entries.mapNotNull { type ->
            parsed.queryParameter(type.queryName)?.let { value -> type to value }
        }
        if (found.size != 1) return null
        val (type, value) = found.single()
        if (value.isEmpty() || !value.all { it in '0'..'9' }) return null
        val id = value.toLongOrNull() ?: return null
        if (id <= 0L) return null
        return ImageReference(type, id)
    }

    /**
     * Construye `GET /image?<tipo>_id=<id>` validando que el ID sea numérico y positivo.
     *
     * @throws IllegalArgumentException si el ID no es numérico o es menor o igual que cero.
     */
    public fun buildImageUrl(baseUrl: String, type: ImageType, id: String): String {
        val normalized = id.trim()
        require(normalized.isNotEmpty() && normalized.all { it in '0'..'9' }) {
            "Image ID must be numeric"
        }
        val value = normalized.toLongOrNull()
            ?: throw IllegalArgumentException("Image ID is out of range")
        require(value > 0) { "Image ID must be positive" }
        return buildImageUrl(baseUrl, type, value)
    }

    /**
     * Construye `GET /image?<tipo>_id=<id>` validando que el ID sea positivo.
     *
     * @throws IllegalArgumentException si el ID es menor o igual que cero.
     */
    public fun buildImageUrl(baseUrl: String, type: ImageType, id: Long): String {
        require(id > 0) { "Image ID must be positive" }
        val base = normalizeBaseUrl(baseUrl)
        return base.newBuilder()
            .addPathSegment("image")
            .addQueryParameter(type.queryName, id.toString())
            .build()
            .toString()
    }

    /** Atajo para `buildImageUrl(baseUrl, ImageType.ARTIST, id)`. */
    public fun artistImageUrl(baseUrl: String, id: Long): String =
        buildImageUrl(baseUrl, ImageType.ARTIST, id)

    /** Atajo para `buildImageUrl(baseUrl, ImageType.TRACK, id)`. */
    public fun trackImageUrl(baseUrl: String, id: Long): String =
        buildImageUrl(baseUrl, ImageType.TRACK, id)

    /** Atajo para `buildImageUrl(baseUrl, ImageType.ALBUM, id)`. */
    public fun albumImageUrl(baseUrl: String, id: Long): String =
        buildImageUrl(baseUrl, ImageType.ALBUM, id)
}

/**
 * Resuelve la URL final de una imagen siguiendo `202 Retry-After` y redirecciones `307`.
 *
 * - Las peticiones al servidor usan [okHttpClient] (puede llevar cabeceras del proxy/custom).
 * - Una redirección fuera del host solo se sigue si [allowExternalImages] está activo, con
 *   [externalImageClient] (cliente limpio sin cabeceras, cookies ni credenciales) y solo `https`.
 * - El cliente del servidor nunca visita un host externo.
 * - [logResponse] recibe solo el código y el host de destino, nunca cabeceras ni query/keys.
 *
 * @param baseUrl URL raíz del servidor Maloja.
 * @param okHttpClient cliente base del servidor; se deriva uno sin seguimiento automático.
 * @param maxRetries número máximo de reintentos tras un `202`.
 * @param maxRedirects número máximo de redirecciones seguidas.
 * @param delayMillis espera inyectable para tests; por defecto usa `kotlinx.coroutines.delay`.
 * @param externalImageClient cliente limpio para hosts externos; obligatorio si se permiten.
 * @param allowExternalImages ajuste de privacidad (por defecto desactivado).
 * @param logResponse callback de diagnóstico (código HTTP, host de destino).
 */
public class MalojaImageResolver(
    baseUrl: String,
    okHttpClient: OkHttpClient,
    private val maxRetries: Int = 8,
    private val maxRedirects: Int = 5,
    private val delayMillis: suspend (Long) -> Unit = { delay(it) },
    private val externalImageClient: OkHttpClient? = null,
    private val allowExternalImages: Boolean = false,
    private val logResponse: (code: Int, host: String) -> Unit = { _, _ -> },
) {
    private val baseUrl: String = baseUrlString(baseUrl)
    private val base: HttpUrl = normalizeBaseUrl(baseUrl)
    private val baseHost: String = base.host
    private val baseScheme: String = base.scheme
    private val basePort: Int = base.port
    private val client: OkHttpClient = okHttpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
    private val cleanExternalClient: OkHttpClient? = externalImageClient?.newBuilder()
        ?.followRedirects(false)
        ?.followSslRedirects(false)
        ?.build()

    /**
     * Construye la URL de imagen para [type] e [id] y la resuelve.
     */
    public suspend fun resolve(type: ImageType, id: Long): MalojaImageResult =
        resolveUrl(MalojaImages.buildImageUrl(baseUrl, type, id))

    /**
     * Igual que [resolve] pero valida el ID como cadena numérica.
     *
     * @throws IllegalArgumentException si el ID no es numérico.
     */
    public suspend fun resolve(type: ImageType, id: String): MalojaImageResult =
        resolveUrl(MalojaImages.buildImageUrl(baseUrl, type, id))

    /**
     * Sigue `202` (respetando `Retry-After`) y redirecciones hasta obtener una respuesta 2xx.
     */
    public suspend fun resolveUrl(imageUrl: String): MalojaImageResult {
        val parsed = imageUrl.toHttpUrlOrNull() ?: return MalojaImageResult.Error
        if (!parsed.isHttpScheme() || parsed.host != baseHost) {
            return MalojaImageResult.Error
        }
        var current: HttpUrl = sameOrigin(parsed)

        var retries = 0
        var redirects = 0
        while (true) {
            val isServer = current.host == baseHost &&
                current.scheme == baseScheme &&
                current.port == basePort
            val requestClient = if (isServer) {
                client
            } else {
                if (!allowExternalImages || current.scheme != "https" || current.hasCredentials()) {
                    return MalojaImageResult.Error
                }
                cleanExternalClient ?: return MalojaImageResult.Error
            }
            val request = Request.Builder().url(current).get().build()
            val outcome = executeRequest(requestClient, request, readBody = false)
            when (outcome) {
                is HttpOutcome.Failure -> return MalojaImageResult.Error
                is HttpOutcome.Response -> {
                    val location = outcome.headers["Location"]
                    val next = if (outcome.code in 300..399 && location != null) {
                        current.resolve(location)
                    } else {
                        null
                    }
                    val destinationHost = when {
                        outcome.code in 300..399 && next != null -> next.host
                        else -> current.host
                    }
                    logResponse(outcome.code, destinationHost)
                    when {
                        outcome.code == 202 -> {
                            if (retries >= maxRetries) return MalojaImageResult.Error
                            retries++
                            val seconds = parseRetryAfterSeconds(outcome.headers["Retry-After"])
                            delayMillis(seconds * 1000L)
                        }

                        outcome.code in 300..399 -> {
                            val target = next ?: return MalojaImageResult.Error
                            if (!target.isHttpScheme()) return MalojaImageResult.Error
                            if (target.host == baseHost) {
                                // Mismo servidor: se mantiene el origen base para no degradar a http
                                // ni golpear otro puerto; las cabeceras del servidor siguen siendo válidas.
                                redirects++
                                if (redirects > maxRedirects) return MalojaImageResult.Error
                                current = sameOrigin(target)
                            } else {
                                if (!allowExternalImages) return MalojaImageResult.Placeholder
                                if (target.scheme != "https" || target.hasCredentials()) {
                                    return MalojaImageResult.Error
                                }
                                if (cleanExternalClient == null) return MalojaImageResult.Error
                                redirects++
                                if (redirects > maxRedirects) return MalojaImageResult.Error
                                current = target
                            }
                        }

                        outcome.code in 200..299 -> return MalojaImageResult.Url(
                            url = current.toString(),
                            external = !isServer,
                        )

                        else -> return MalojaImageResult.Error
                    }
                }
            }
        }
    }

    private fun sameOrigin(url: HttpUrl): HttpUrl =
        if (url.scheme == baseScheme && url.host == baseHost && url.port == basePort) {
            url
        } else {
            url.newBuilder()
                .scheme(baseScheme)
                .host(baseHost)
                .port(basePort)
                .build()
        }

    private fun HttpUrl.hasCredentials(): Boolean =
        username.isNotEmpty() || password.isNotEmpty()
}
