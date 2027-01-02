package dev.elogisss.majoscrobbler.ui.admin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.ChartTrack
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.security.AdminCallResult
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ChartQuery
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.ScrobblesQuery
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Conserva el orden de los charts y deja solo los tracks sin álbum asociado. */
fun filterAlbumlessTracks(tracks: List<ChartTrack>): List<ChartTrack> =
    tracks.filter { it.track.album == null }

/** Clave estable de una fila de canciones sin álbum para selección múltiple. */
internal fun albumlessTrackKey(track: ChartTrack): String =
    track.trackId?.takeIf { it > 0L }?.let { "id:$it" }
        ?: "track:${track.track.artists.joinToString(",")}|${track.track.title}"

/** Progreso del borrado secuencial de canciones sin álbum. */
data class AlbumlessDeleteProgress(
    val currentIndex: Int,
    val total: Int,
    val currentTitle: String,
    val deleted: Int = 0,
    val failed: Int = 0,
)

/** Resultado de las operaciones administrativas de la lista. */
sealed interface AlbumlessActionMessage {
    data class Deleted(val deleted: Int, val failed: Int) : AlbumlessActionMessage
    data class Merged(val mergedCount: Int) : AlbumlessActionMessage
    data object InvalidTarget : AlbumlessActionMessage
    data object SameTarget : AlbumlessActionMessage
    data object NotConfigured : AlbumlessActionMessage
    data object AccessDenied : AlbumlessActionMessage
    data object ProxyAuthRequired : AlbumlessActionMessage
    data object NetworkError : AlbumlessActionMessage
    data class ServerError(val statusCode: Int) : AlbumlessActionMessage
    data class ApiError(val statusCode: Int) : AlbumlessActionMessage
}

/** Estado de la herramienta de tracks sin álbum. */
data class AlbumlessTracksUiState(
    val section: ViewerSection<List<ChartTrack>> = ViewerSection(loading = true),
    val adminAvailable: Boolean = false,
    val selectedKeys: Set<String> = emptySet(),
    val deleting: Boolean = false,
    val deleteProgress: AlbumlessDeleteProgress? = null,
    val merging: Boolean = false,
    val message: AlbumlessActionMessage? = null,
) {
    val count: Int get() = section.data?.size ?: 0
    val busy: Boolean get() = deleting || merging
    val selectedTracks: List<ChartTrack>
        get() = section.data.orEmpty().filter { albumlessTrackKey(it) in selectedKeys }
}

/**
 * Lista los tracks sin álbum de los charts de todos los tiempos y permite acciones de
 * administrador: selección múltiple, borrado secuencial de sus scrobbles y fusión de canciones.
 */
class AlbumlessTracksViewModel internal constructor(
    application: Application,
    private val repository: ViewerRepository,
    private val adminAvailable: suspend () -> Boolean = { false },
    private val deleteAction: suspend (Long) -> AdminCallResult<AdminActionResponse> = {
        AdminCallResult.NotConfigured
    },
    private val mergeAction: suspend (Long, List<Long>) -> AdminCallResult<AdminActionResponse> =
        { _, _ -> AdminCallResult.NotConfigured },
    private val invalidateCache: suspend () -> Unit = {},
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application = application,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
        adminAvailable = {
            (application as MajoScrobblerApp).container.adminScrobbleService.isAvailable()
        },
        deleteAction = { timestamp ->
            (application as MajoScrobblerApp).container.adminScrobbleService.deleteScrobble(timestamp)
        },
        mergeAction = { targetId, sourceIds ->
            (application as MajoScrobblerApp).container.adminEntityService.mergeTracks(
                targetId = targetId,
                sourceIds = sourceIds,
            )
        },
        invalidateCache = {
            (application as MajoScrobblerApp).container.viewerCache.invalidateData()
        },
    )

    private val _uiState = MutableStateFlow(AlbumlessTracksUiState())
    val uiState: StateFlow<AlbumlessTracksUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0L
    private var actionJob: Job? = null

    init {
        refreshAdminAvailability()
        load(forceRefresh = true)
    }

    fun refreshAdminAvailability() {
        viewModelScope.launch {
            val available = adminAvailable()
            _uiState.update { it.copy(adminAvailable = available) }
        }
    }

    fun refresh() {
        if (_uiState.value.busy) return
        load(forceRefresh = true)
    }

    fun retry() {
        if (_uiState.value.busy) return
        load(forceRefresh = true)
    }

    fun toggleSelection(track: ChartTrack) {
        if (_uiState.value.busy) return
        val key = albumlessTrackKey(track)
        _uiState.update { state ->
            val selected = if (key in state.selectedKeys) {
                state.selectedKeys - key
            } else {
                state.selectedKeys + key
            }
            state.copy(selectedKeys = selected)
        }
    }

    fun clearSelection() {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(selectedKeys = emptySet()) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    /**
     * Borra las canciones seleccionadas en cola, una por una. Para cada canción pide sus
     * scrobbles al servidor y los elimina secuencialmente; si una falla se conserva seleccionada
     * para poder reintentarla y se continúa con la siguiente.
     */
    fun deleteSelected() {
        val selected = _uiState.value.selectedTracks
        if (selected.isEmpty() || _uiState.value.busy) return
        actionJob = viewModelScope.launch {
            if (!checkAdmin()) return@launch
            _uiState.update {
                it.copy(
                    deleting = true,
                    deleteProgress = AlbumlessDeleteProgress(
                        currentIndex = 1,
                        total = selected.size,
                        currentTitle = selected.first().track.title,
                    ),
                    message = null,
                )
            }
            var deleted = 0
            var failed = 0
            val failedKeys = mutableSetOf<String>()
            var stopQueue = false
            selected.forEachIndexed { index, track ->
                val key = albumlessTrackKey(track)
                if (stopQueue) {
                    failed += 1
                    failedKeys += key
                    return@forEachIndexed
                }
                _uiState.update {
                    it.copy(
                        deleteProgress = AlbumlessDeleteProgress(
                            currentIndex = index + 1,
                            total = selected.size,
                            currentTitle = track.track.title,
                            deleted = deleted,
                            failed = failed,
                        ),
                    )
                }
                when (deleteTrackScrobbles(track)) {
                    DeleteTrackResult.Deleted -> deleted += 1
                    DeleteTrackResult.Failed -> {
                        failed += 1
                        failedKeys += key
                    }
                    DeleteTrackResult.StopQueue -> {
                        failed += 1
                        failedKeys += key
                        stopQueue = true
                    }
                }
                _uiState.update {
                    it.copy(
                        deleteProgress = AlbumlessDeleteProgress(
                            currentIndex = index + 1,
                            total = selected.size,
                            currentTitle = track.track.title,
                            deleted = deleted,
                            failed = failed,
                        ),
                    )
                }
            }
            if (deleted > 0) {
                invalidateCache()
            }
            val availableAfter = adminAvailable()
            _uiState.update {
                it.copy(
                    deleting = false,
                    deleteProgress = null,
                    selectedKeys = failedKeys,
                    adminAvailable = availableAfter,
                    message = AlbumlessActionMessage.Deleted(deleted = deleted, failed = failed),
                )
            }
            if (deleted > 0) {
                load(forceRefresh = true)
            }
        }
    }

    /**
     * Fusiona las canciones seleccionadas en la entidad destino indicada. Si el destino coincide
     * con una de las seleccionadas, el resto se fusiona en ella.
     */
    fun mergeSelected(targetArtists: List<String>, targetTitle: String) {
        val cleanArtists = targetArtists.map { it.trim() }.filter { it.isNotEmpty() }
        val cleanTitle = targetTitle.trim()
        val selected = _uiState.value.selectedTracks
        if (cleanArtists.isEmpty() || cleanTitle.isEmpty() || selected.isEmpty()) {
            _uiState.update { it.copy(message = AlbumlessActionMessage.InvalidTarget) }
            return
        }
        if (_uiState.value.busy) return
        actionJob = viewModelScope.launch {
            if (!checkAdmin()) return@launch
            _uiState.update { it.copy(merging = true, message = null) }
            val selectedIds = selected.mapNotNull { track ->
                val id = track.trackId?.takeIf { it > 0L } ?: resolveTrackId(
                    track.track.artists,
                    track.track.title,
                )
                if (id != null) albumlessTrackKey(track) to id else null
            }.toMap()
            val selectedIdSet = selectedIds.values.toSet()
            val matchingSelected = selected.firstOrNull {
                it.track.artists == cleanArtists && it.track.title == cleanTitle
            }
            val targetId = matchingSelected?.trackId?.takeIf { it > 0L }
                ?: resolveTrackId(cleanArtists, cleanTitle)
            if (targetId == null || targetId <= 0L) {
                _uiState.update {
                    it.copy(
                        merging = false,
                        message = AlbumlessActionMessage.InvalidTarget,
                        adminAvailable = adminAvailable(),
                    )
                }
                return@launch
            }
            val sourceKeys = selected.map { albumlessTrackKey(it) }
            val sourceIds = sourceKeys.mapNotNull { selectedIds[it] }
                .filter { it != targetId }
                .distinct()
            if (sourceIds.isEmpty()) {
                _uiState.update {
                    it.copy(
                        merging = false,
                        message = if (targetId in selectedIdSet) {
                            AlbumlessActionMessage.SameTarget
                        } else {
                            AlbumlessActionMessage.InvalidTarget
                        },
                        adminAvailable = adminAvailable(),
                    )
                }
                return@launch
            }
            val result = mergeAction(targetId, sourceIds)
            val outcomeMessage = result.toAlbumlessMessage(
                success = AlbumlessActionMessage.Merged(sourceIds.size),
            )
            val success = result is AdminCallResult.Success
            if (success) invalidateCache()
            _uiState.update {
                it.copy(
                    merging = false,
                    selectedKeys = if (success) emptySet() else it.selectedKeys,
                    message = outcomeMessage,
                    adminAvailable = adminAvailable(),
                )
            }
            if (success) load(forceRefresh = true)
        }
    }

    private suspend fun checkAdmin(): Boolean {
        val available = adminAvailable()
        if (!available) {
            _uiState.update {
                it.copy(
                    adminAvailable = false,
                    message = AlbumlessActionMessage.NotConfigured,
                )
            }
            return false
        }
        return true
    }

    private suspend fun resolveTrackId(artists: List<String>, title: String): Long? {
        val result = runCatching {
            repository.trackDetail(artists = artists, title = title, forceRefresh = true)
        }.getOrNull()
        val id = when (result) {
            is ViewerResult.Success -> result.data.id
            is ViewerResult.Failure -> result.cachedData?.id
            null -> null
        }
        return id?.takeIf { it > 0L }
    }

    private enum class DeleteTrackResult { Deleted, Failed, StopQueue }

    private suspend fun deleteTrackScrobbles(track: ChartTrack): DeleteTrackResult {
        val timestamps = mutableListOf<Long>()
        var page = 0
        while (true) {
            val query = ScrobblesQuery(
                page = page,
                perpage = DELETE_FETCH_PAGE_SIZE,
                filter = EntityFilter.Track(track.track.artists, track.track.title),
                reverse = null,
            )
            val result = try {
                repository.scrobbles(query, forceRefresh = true)
            } catch (_: Exception) {
                return DeleteTrackResult.Failed
            }
            val response: ScrobblesResponse = when (result) {
                is ViewerResult.Success -> result.data
                is ViewerResult.Failure -> return DeleteTrackResult.Failed
            }
            timestamps += response.list.map { it.time }
            val hasMore = response.list.isNotEmpty() && (
                response.pagination?.nextPage != null ||
                    (response.pagination == null &&
                        response.list.size >= DELETE_FETCH_PAGE_SIZE)
                )
            if (!hasMore) break
            page += 1
        }
        timestamps.distinct().forEach { timestamp ->
            val result = try {
                deleteAction(timestamp)
            } catch (_: Exception) {
                return DeleteTrackResult.Failed
            }
            when (result) {
                is AdminCallResult.Success -> Unit
                AdminCallResult.NotConfigured,
                AdminCallResult.AccessDenied -> return DeleteTrackResult.StopQueue
                is AdminCallResult.NetworkFailure -> return DeleteTrackResult.Failed
                is AdminCallResult.ApiFailure -> return DeleteTrackResult.Failed
            }
        }
        return DeleteTrackResult.Deleted
    }

    private fun AdminCallResult<AdminActionResponse>.toAlbumlessMessage(
        success: AlbumlessActionMessage,
    ): AlbumlessActionMessage = when (this) {
        is AdminCallResult.Success -> success
        AdminCallResult.NotConfigured -> AlbumlessActionMessage.NotConfigured
        AdminCallResult.AccessDenied -> AlbumlessActionMessage.AccessDenied
        is AdminCallResult.NetworkFailure -> AlbumlessActionMessage.NetworkError
        is AdminCallResult.ApiFailure -> when {
            error.statusCode == 401 -> AlbumlessActionMessage.ProxyAuthRequired
            error.statusCode >= 500 -> AlbumlessActionMessage.ServerError(error.statusCode)
            else -> AlbumlessActionMessage.ApiError(error.statusCode)
        }
    }

    private fun load(forceRefresh: Boolean) {
        loadJob?.cancel()
        val generation = ++loadGeneration
        _uiState.update { it.copy(section = it.section.copy(loading = true, error = null)) }
        loadJob = viewModelScope.launch {
            val result = repository.chartTracks(
                query = ChartQuery(inRange = "alltime"),
                forceRefresh = forceRefresh,
                onCached = { cached ->
                    if (generation == loadGeneration) {
                        _uiState.update { state ->
                            state.copy(
                                section = state.section.withCached(
                                    value = filterAlbumlessTracks(cached.data.list),
                                    fetchedAt = cached.fetchedAt,
                                    loading = true,
                                ),
                            )
                        }
                    }
                },
            )
            if (generation != loadGeneration) return@launch
            val mapped: ViewerResult<List<ChartTrack>> = when (result) {
                is ViewerResult.Success -> ViewerResult.Success(
                    data = filterAlbumlessTracks(result.data.list),
                    fromCache = result.fromCache,
                    offline = result.offline,
                    fetchedAt = result.fetchedAt,
                )

                is ViewerResult.Failure -> ViewerResult.Failure<List<ChartTrack>>(
                    error = result.error,
                    cachedData = result.cachedData?.let { filterAlbumlessTracks(it.list) },
                    cachedFetchedAt = result.cachedFetchedAt,
                )
            }
            _uiState.update { state ->
                state.copy(section = state.section.withResult(mapped))
            }
        }
    }

    companion object {
        private const val DELETE_FETCH_PAGE_SIZE = 100
    }
}
