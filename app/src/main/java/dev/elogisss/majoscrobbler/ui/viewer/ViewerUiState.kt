package dev.elogisss.majoscrobbler.ui.viewer

import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerResult

/** Estado de una sección remota del viewer (datos, carga, error y origen). */
data class ViewerSection<T>(
    val data: T? = null,
    val loading: Boolean = false,
    val offline: Boolean = false,
    val fromCache: Boolean = false,
    val error: ViewerError? = null,
    val fetchedAt: Long? = null,
) {
    val hasData: Boolean get() = data != null
}

fun <T> ViewerSection<T>.withCached(value: T, fetchedAt: Long, loading: Boolean): ViewerSection<T> =
    copy(
        data = value,
        loading = loading,
        offline = false,
        fromCache = true,
        error = null,
        fetchedAt = fetchedAt,
    )

fun <T> ViewerSection<T>.withResult(result: ViewerResult<T>): ViewerSection<T> = when (result) {
    is ViewerResult.Success -> copy(
        data = result.data,
        loading = false,
        offline = result.offline,
        fromCache = result.fromCache,
        error = null,
        fetchedAt = result.fetchedAt,
    )

    is ViewerResult.Failure -> {
        val fallback = data ?: result.cachedData
        copy(
            data = fallback,
            loading = false,
            offline = false,
            fromCache = if (fallback != null) true else fromCache,
            error = result.error,
            fetchedAt = result.cachedFetchedAt ?: fetchedAt,
        )
    }
}
