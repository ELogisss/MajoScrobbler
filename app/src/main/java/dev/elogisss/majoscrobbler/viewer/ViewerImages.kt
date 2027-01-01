package dev.elogisss.majoscrobbler.viewer

import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaImages
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.builtins.serializer
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Resultado de resolver la URL de una imagen de entidad. */
sealed interface ImageResolution {
    data class Url(
        val url: String,
        val fromCache: Boolean,
        val external: Boolean = false,
    ) : ImageResolution

    data object Placeholder : ImageResolution
    data object Error : ImageResolution
}

/**
 * Resuelve y cachea URLs de imagen de Maloja.
 *
 * - Valida que el ID sea positivo antes de llamar al gateway.
 * - Guarda la URL resuelta en memoria y en Room ([CacheKind.IMAGE]) para no repetir `202` en cada
 *   scroll; los placeholders legítimos se cachean solo unos minutos
 *   ([CacheKind.IMAGE_PLACEHOLDER]).
 * - Los errores de red/HTTP/timeout no se cachean para permitir reintentar.
 * - Una URL externa solo se acepta si es https y el ajuste [externalImagesEnabledProvider] está
 *   activo; al desactivarlo tampoco se devuelven URLs externas antiguas de la caché.
 * - La resolución real ([ViewerGateway.resolveImage]) usa `MalojaImageResolver`: el cliente del
 *   servidor nunca sale de su host y los hosts externos solo se cargan con un cliente limpio.
 */
class ViewerImageRepository(
    private val cache: ViewerCache,
    private val gatewayProvider: suspend () -> ViewerGateway?,
    private val baseUrlProvider: suspend () -> String = { "" },
    private val clock: () -> Long = System::currentTimeMillis,
    private val resolveTimeoutMillis: Long = DEFAULT_RESOLVE_TIMEOUT_MS,
    private val externalImagesEnabledProvider: suspend () -> Boolean = { false },
    private val malojaEnabledProvider: suspend () -> Boolean = { true },
    maxConcurrentResolves: Int = DEFAULT_MAX_CONCURRENT_RESOLVES,
) {
    private val memory = ConcurrentHashMap<String, MemoryEntry>()
    private val keyMutexes = ConcurrentHashMap<String, Mutex>()
    private val resolveSemaphore = Semaphore(maxConcurrentResolves.coerceAtLeast(1))
    private val stringSerializer = String.serializer()

    suspend fun resolve(type: ImageType, id: Long?): ImageResolution {
        if (id == null || id <= 0L) return ImageResolution.Placeholder
        val baseUrl = baseUrlProvider()
        val key = ViewerCacheKeys.image(baseUrl, type, id)
        // Varias pantallas pueden pedir la misma imagen a la vez (p. ej. Inicio y el detalle):
        // se serializa por clave para que solo haya una resolución en curso y los demás
        // reutilicen el resultado cacheado.
        val mutex = keyMutexes.computeIfAbsent(key) { Mutex() }
        return mutex.withLock {
            resolveLocked(type, id, baseUrl, key)
        }
    }

    /** Olvida la URL cacheada de una entidad para volver a resolverla (p. ej. tras subir imagen). */
    suspend fun invalidate(type: ImageType, id: Long) {
        if (id <= 0L) return
        val baseUrl = baseUrlProvider()
        val key = ViewerCacheKeys.image(baseUrl, type, id)
        memory.remove(key)
        val mutex = keyMutexes.computeIfAbsent(key) { Mutex() }
        mutex.withLock {
            cache.remove(key)
        }
    }

    private suspend fun resolveLocked(
        type: ImageType,
        id: Long,
        baseUrl: String,
        key: String,
    ): ImageResolution {
        val now = clock()
        val externalEnabled = externalImagesEnabledProvider()
        if (!malojaEnabledProvider()) {
            return ImageResolution.Placeholder
        }

        val fromMemory = memory[key]
        if (fromMemory != null && now - fromMemory.fetchedAt <= fromMemory.ttlMillis) {
            return fromMemory.value.toResolution(fromCache = true, baseUrl, externalEnabled)
        }

        val cached = cache.get(key, stringSerializer, now)
        if (cached != null && cached.fresh) {
            memory[key] = MemoryEntry(cached.data, cached.fetchedAt, cached.kind.ttlMillis)
            return cached.data.toResolution(fromCache = true, baseUrl, externalEnabled)
        }

        val gateway = gatewayProvider()
        if (gateway == null) {
            return cached?.data?.toResolution(fromCache = true, baseUrl, externalEnabled)
                ?: ImageResolution.Placeholder
        }

        val resolved = withTimeoutOrNull(resolveTimeoutMillis) {
            resolveSemaphore.withPermit {
                try {
                    gateway.resolveImage(type, id)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    ImageResolution.Error
                }
            }
        } ?: ImageResolution.Error
        when (resolved) {
            ImageResolution.Error -> {
                // Error real (red, HTTP, timeout): no se cachea para permitir reintentar.
                return ImageResolution.Error
            }

            ImageResolution.Placeholder -> {
                return storePlaceholder(key, now)
            }

            is ImageResolution.Url -> {
                val validated = resolved.url.toResolution(
                    fromCache = false,
                    baseUrl = baseUrl,
                    externalEnabled = externalEnabled,
                )
                if (validated !is ImageResolution.Url) {
                    // URL vacía, esquema no permitido, host externo con ajuste apagado o http.
                    return storePlaceholder(key, now)
                }
                val storedValue = validated.url
                val fetchedAt = cache.put(key, CacheKind.IMAGE, stringSerializer, storedValue, now)
                memory[key] = MemoryEntry(storedValue, fetchedAt, CacheKind.IMAGE.ttlMillis)
                return validated
            }
        }
    }

    private suspend fun storePlaceholder(key: String, now: Long): ImageResolution.Placeholder {
        val fetchedAt = cache.put(
            key,
            CacheKind.IMAGE_PLACEHOLDER,
            stringSerializer,
            MalojaImages.PLACEHOLDER,
            now,
        )
        memory[key] = MemoryEntry(
            MalojaImages.PLACEHOLDER,
            fetchedAt,
            CacheKind.IMAGE_PLACEHOLDER.ttlMillis,
        )
        return ImageResolution.Placeholder
    }

    private fun String.toResolution(
        fromCache: Boolean,
        baseUrl: String,
        externalEnabled: Boolean,
    ): ImageResolution {
        if (isBlank() || this == MalojaImages.PLACEHOLDER) {
            return ImageResolution.Placeholder
        }
        val url = toHttpUrlOrNull() ?: return ImageResolution.Placeholder
        val base = baseUrl.toHttpUrlOrNull() ?: return ImageResolution.Placeholder
        if (url.scheme != "http" && url.scheme != "https") return ImageResolution.Placeholder
        val sameServer = url.scheme.equals(base.scheme, ignoreCase = true) &&
            url.host.equals(base.host, ignoreCase = true) &&
            url.port == base.port
        if (sameServer) return ImageResolution.Url(this, fromCache, external = false)
        if (url.scheme != "https" || !externalEnabled) return ImageResolution.Placeholder
        return ImageResolution.Url(this, fromCache, external = true)
    }

    private data class MemoryEntry(
        val value: String,
        val fetchedAt: Long,
        val ttlMillis: Long,
    )

    companion object {
        // Maloja responde 202 con Retry-After: 15 mientras descarga la imagen; 8 reintentos
        // pueden tardar varios minutos. Mientras tanto la UI muestra el placeholder (no un
        // spinner eterno) y la imagen aparece en cuanto Maloja termina de cachearla.
        const val DEFAULT_RESOLVE_TIMEOUT_MS = 180_000L

        /** Límite global de resoluciones simultáneas de portadas/metadatos. */
        const val DEFAULT_MAX_CONCURRENT_RESOLVES = 4
    }
}
