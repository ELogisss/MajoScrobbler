package dev.elogisss.majoscrobbler.viewer

import dev.elogisss.majoscrobbler.data.CachedResponse
import dev.elogisss.majoscrobbler.data.CachedResponseDao
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** Tipos de dato cacheados con su TTL de frescura. */
enum class CacheKind(val ttlMillis: Long) {
    HOME_PULSE(ViewerCachePolicy.HOME_TTL_MS),
    HOME_TOP(ViewerCachePolicy.HOME_TTL_MS),
    HOME_SCROBBLES(ViewerCachePolicy.HOME_TTL_MS),
    CHARTS(ViewerCachePolicy.CHARTS_TTL_MS),
    HISTORY(ViewerCachePolicy.HISTORY_TTL_MS),
    DETAIL(ViewerCachePolicy.DETAIL_TTL_MS),
    SEARCH(ViewerCachePolicy.SEARCH_TTL_MS),
    INSIGHTS(ViewerCachePolicy.INSIGHTS_TTL_MS),
    TOP_HISTORY(ViewerCachePolicy.TOP_HISTORY_TTL_MS),
    SCROBBLES_COUNT(ViewerCachePolicy.SCROBBLES_COUNT_TTL_MS),
    IMAGE(ViewerCachePolicy.IMAGE_TTL_MS),
    IMAGE_PLACEHOLDER(ViewerCachePolicy.IMAGE_PLACEHOLDER_TTL_MS),
}

/** Límites y TTL de la caché del viewer. */
object ViewerCachePolicy {
    const val HOME_TTL_MS: Long = 15 * 60 * 1000L
    const val CHARTS_TTL_MS: Long = 15 * 60 * 1000L
    const val HISTORY_TTL_MS: Long = 60 * 1000L
    const val DETAIL_TTL_MS: Long = 15 * 60 * 1000L
    const val SEARCH_TTL_MS: Long = 60 * 1000L
    const val INSIGHTS_TTL_MS: Long = 15 * 60 * 1000L
    const val TOP_HISTORY_TTL_MS: Long = 15 * 60 * 1000L
    const val SCROBBLES_COUNT_TTL_MS: Long = 60 * 1000L
    const val IMAGE_TTL_MS: Long = 24L * 60 * 60 * 1000L
    const val IMAGE_PLACEHOLDER_TTL_MS: Long = 60 * 1000L
    const val MAX_AGE_MS: Long = 30L * 24 * 60 * 60 * 1000L
    const val MAX_ENTRIES: Int = 200
    const val MAX_TOTAL_BYTES: Long = 5L * 1024 * 1024
}

/** JSON tolerante: ignora campos desconocidos de futuras versiones de Maloja. */
val viewerJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    encodeDefaults = true
}

/** Valor recuperado de caché con su antigüedad relativa al TTL del tipo. */
data class CachedValue<T>(
    val data: T,
    val fetchedAt: Long,
    val fresh: Boolean,
    val kind: CacheKind,
)

/** Resultado de una poda de caché. */
data class PruneResult(
    val removedByAge: Int,
    val removedByLimit: Int,
) {
    val removedTotal: Int get() = removedByAge + removedByLimit
}

/**
 * Caché de respuestas JSON en Room.
 *
 * La clave incluye endpoint y filtros; el tamaño se mide sobre el JSON UTF-8. Al escribir se
 * poda por antigüedad (retención máxima), número de entradas y bytes totales, eliminando primero
 * lo más antiguo.
 */
class ViewerCache(
    private val dao: CachedResponseDao,
    private val clock: () -> Long = System::currentTimeMillis,
    private val json: Json = viewerJson,
    private val maxAgeMs: Long = ViewerCachePolicy.MAX_AGE_MS,
    private val maxEntries: Int = ViewerCachePolicy.MAX_ENTRIES,
    private val maxTotalBytes: Long = ViewerCachePolicy.MAX_TOTAL_BYTES,
) {
    private val mutex = Mutex()
    private var generation: Long = 0L

    /** Generación actual de la caché; cambia con cada [clear]. */
    suspend fun currentGeneration(): Long = mutex.withLock { generation }

    suspend fun <T> get(
        key: String,
        deserializer: KSerializer<T>,
        now: Long = clock(),
    ): CachedValue<T>? {
        val row = dao.getByKey(key) ?: return null
        val kind = CacheKind.entries.firstOrNull { it.name == row.kind } ?: run {
            dao.deleteByKey(key)
            return null
        }
        val data = try {
            json.decodeFromString(deserializer, row.payloadJson)
        } catch (_: Exception) {
            dao.deleteByKey(key)
            return null
        }
        val age = (now - row.fetchedAt).coerceAtLeast(0L)
        return CachedValue(
            data = data,
            fetchedAt = row.fetchedAt,
            fresh = age <= kind.ttlMillis,
            kind = kind,
        )
    }

    suspend fun <T> put(
        key: String,
        kind: CacheKind,
        serializer: KSerializer<T>,
        value: T,
        now: Long = clock(),
    ): Long = mutex.withLock {
        store(key, kind, serializer, value, now)
    }

    /**
     * Guarda solo si la generación no cambió desde [expectedGeneration].
     * Devuelve `null` si la caché se limpió mientras la petición estaba en curso.
     */
    suspend fun <T> putIfGeneration(
        key: String,
        kind: CacheKind,
        serializer: KSerializer<T>,
        value: T,
        expectedGeneration: Long,
        now: Long = clock(),
    ): Long? = mutex.withLock {
        if (generation != expectedGeneration) return@withLock null
        store(key, kind, serializer, value, now)
    }

    private suspend fun <T> store(
        key: String,
        kind: CacheKind,
        serializer: KSerializer<T>,
        value: T,
        now: Long,
    ): Long {
        val payload = json.encodeToString(serializer, value)
        val size = payload.toByteArray(Charsets.UTF_8).size.toLong()
        dao.upsert(
            CachedResponse(
                cacheKey = key,
                kind = kind.name,
                payloadJson = payload,
                fetchedAt = now,
                sizeBytes = size,
            ),
        )
        prune(now)
        return now
    }

    /** Guarda un JSON ya serializado; útil para migraciones o datos de prueba. */
    suspend fun putRaw(
        key: String,
        kind: CacheKind,
        payloadJson: String,
        now: Long = clock(),
    ): Long = mutex.withLock {
        putRawLocked(key, kind, payloadJson, now)
    }

    private suspend fun putRawLocked(
        key: String,
        kind: CacheKind,
        payloadJson: String,
        now: Long,
    ): Long {
        val size = payloadJson.toByteArray(Charsets.UTF_8).size.toLong()
        dao.upsert(
            CachedResponse(
                cacheKey = key,
                kind = kind.name,
                payloadJson = payloadJson,
                fetchedAt = now,
                sizeBytes = size,
            ),
        )
        prune(now)
        return now
    }

    suspend fun remove(key: String): Int = mutex.withLock { dao.deleteByKey(key) }

    /** Vacía toda la caché e invalida escrituras de peticiones anteriores. */
    suspend fun clear() {
        mutex.withLock {
            generation += 1
            dao.clear()
        }
    }

    /**
     * Invalida las respuestas de datos tras una mutación, conservando las imágenes.
     * También sube la generación para descartar escrituras de peticiones ya iniciadas.
     */
    suspend fun invalidateData() {
        mutex.withLock {
            generation += 1
            dao.deleteDataEntries()
        }
    }

    suspend fun prune(now: Long = clock()): PruneResult {
        val removedByAge = dao.deleteOlderThan(now - maxAgeMs)
        var count = dao.count()
        var totalBytes = dao.totalSizeBytes()
        var removedByLimit = 0
        if (count > maxEntries || totalBytes > maxTotalBytes) {
            for (row in dao.listOldestFirst()) {
                if (count <= maxEntries && totalBytes <= maxTotalBytes) break
                removedByLimit += dao.deleteByKey(row.cacheKey)
                count -= 1
                totalBytes -= row.sizeBytes
            }
        }
        return PruneResult(removedByAge = removedByAge, removedByLimit = removedByLimit)
    }
}
