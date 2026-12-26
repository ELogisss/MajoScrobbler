package dev.elogisss.majoscrobbler.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.NumScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.security.AdminCallResult
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.HistoryFilterRequest
import dev.elogisss.majoscrobbler.viewer.HistoryPeriod
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import dev.elogisss.majoscrobbler.viewer.ScrobblesQuery
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface DeleteScrobbleMessage {
    data class Deleted(val title: String) : DeleteScrobbleMessage
    data object NotConfigured : DeleteScrobbleMessage
    data object AccessDenied : DeleteScrobbleMessage
    data object ProxyAuthRequired : DeleteScrobbleMessage
    data object NetworkError : DeleteScrobbleMessage
    data class ServerError(val statusCode: Int) : DeleteScrobbleMessage
    data class ApiError(val statusCode: Int) : DeleteScrobbleMessage
}

internal fun AdminCallResult<AdminActionResponse>.toDeleteMessage(title: String): DeleteScrobbleMessage =
    when (this) {
        is AdminCallResult.Success -> DeleteScrobbleMessage.Deleted(title)
        AdminCallResult.NotConfigured -> DeleteScrobbleMessage.NotConfigured
        AdminCallResult.AccessDenied -> DeleteScrobbleMessage.AccessDenied
        is AdminCallResult.NetworkFailure -> DeleteScrobbleMessage.NetworkError
        is AdminCallResult.ApiFailure -> when {
            error.statusCode == 401 -> DeleteScrobbleMessage.ProxyAuthRequired
            error.statusCode >= 500 -> DeleteScrobbleMessage.ServerError(error.statusCode)
            else -> DeleteScrobbleMessage.ApiError(error.statusCode)
        }
    }

enum class HistorySearchField {
    ARTIST,
    TITLE,
}

internal fun Scrobble.stableKey(): String =
    "$time|${track.artists.joinToString(",")}|${track.title}"

internal fun Scrobble.matchesSearch(query: String, field: HistorySearchField): Boolean {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return true
    return when (field) {
        HistorySearchField.ARTIST ->
            track.artists.any { it.contains(trimmed, ignoreCase = true) }

        HistorySearchField.TITLE ->
            track.title.contains(trimmed, ignoreCase = true)
    }
}

data class HistoryUiState(
    val scrobbles: List<Scrobble> = emptyList(),
    val initialLoading: Boolean = true,
    val refreshing: Boolean = false,
    val searching: Boolean = false,
    val loadingMore: Boolean = false,
    val offline: Boolean = false,
    val fromCache: Boolean = false,
    val error: ViewerError? = null,
    val loadMoreError: ViewerError? = null,
    val endReached: Boolean = false,
    val nextPage: Int = 1,
    val adminAvailable: Boolean = false,
    val deletingTime: Long? = null,
    val deleteMessage: DeleteScrobbleMessage? = null,
    val searchQuery: String = "",
    val searchField: HistorySearchField = HistorySearchField.ARTIST,
    val range: HistoryRange = HistoryRange.allTime(),
    val totalCount: Int? = null,
    val filter: EntityFilter? = null,
    val associated: Boolean = false,
    val filterLoading: Boolean = false,
) {
    val isSearchActive: Boolean get() = searchQuery.trim().isNotEmpty()

    val visibleScrobbles: List<Scrobble>
        get() = scrobbles.filter { it.matchesSearch(searchQuery, searchField) }
}

class HistoryViewModel internal constructor(
    application: Application,
    private val repository: ViewerRepository,
    private val adminAvailable: suspend () -> Boolean,
    private val deleteAction: suspend (Long) -> AdminCallResult<AdminActionResponse>,
    private val invalidateCache: suspend () -> Unit,
    private val profileChanges: Flow<String> = emptyFlow(),
    private val loadCount: suspend (ScrobblesQuery) -> ViewerResult<NumScrobblesResponse> = {
        repository.numScrobbles(it)
    },
    private val filterRequests: Flow<HistoryFilterRequest?> = emptyFlow(),
    private val consumeFilterRequest: () -> Unit = {},
    private val today: () -> LocalDate = { LocalDate.now() },
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application = application,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
        adminAvailable = {
            withContext(Dispatchers.IO) {
                (application as MajoScrobblerApp).container.adminScrobbleService.isAvailable()
            }
        },
        deleteAction = { timestamp ->
            (application as MajoScrobblerApp).container.adminScrobbleService.deleteScrobble(timestamp)
        },
        invalidateCache = {
            (application as MajoScrobblerApp).container.viewerCache.invalidateData()
        },
        profileChanges = (application as MajoScrobblerApp).container.settingsRepository.activeProfileId,
        filterRequests = (application as MajoScrobblerApp).container.viewerFilterRequests.history,
        consumeFilterRequest = {
            (application as MajoScrobblerApp).container.viewerFilterRequests.consumeHistory()
        },
    )

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var countJob: Job? = null
    private var searchJob: Job? = null
    private val deletedTimestamps = mutableSetOf<Long>()
    private var profileEpoch = 0L

    private enum class FirstPageMode { INITIAL, REFRESH, SEARCH }

    private var loadGeneration = 0L

    init {
        refreshAdminAvailability()
        loadFirstPage(forceRefresh = true, mode = FirstPageMode.INITIAL)
        viewModelScope.launch {
            profileChanges.drop(1).distinctUntilChanged().collect {
                onProfileChanged()
            }
        }
        viewModelScope.launch {
            filterRequests.filterNotNull().collect { request ->
                applyFilterRequest(request)
            }
        }
    }

    private fun applyFilterRequest(request: HistoryFilterRequest) {
        val current = _uiState.value
        val range = request.range ?: current.range
        _uiState.update {
            it.copy(
                range = range,
                filter = request.filter,
                associated = request.associated ?: false,
            )
        }
        consumeFilterRequest()
        searchJob?.cancel()
        loadFirstPage(forceRefresh = true, mode = FirstPageMode.REFRESH)
    }

    private suspend fun onProfileChanged() {
        profileEpoch += 1
        searchJob?.cancel()
        loadJob?.cancel()
        countJob?.cancel()
        deletedTimestamps.clear()
        _uiState.value = HistoryUiState()
        repository.clearCache()
        refreshAdminAvailability()
        loadFirstPage(forceRefresh = true, mode = FirstPageMode.INITIAL)
    }

    fun refresh() {
        searchJob?.cancel()
        loadFirstPage(forceRefresh = true, mode = FirstPageMode.REFRESH)
    }

    fun selectPeriod(period: HistoryPeriod) {
        val range = HistoryRange.chips(today()).getValue(period)
        if (_uiState.value.range == range) return
        _uiState.update { it.copy(range = range) }
        reloadForFilterChange()
    }

    fun previousPeriod() {
        val current = _uiState.value.range
        val previous = current.previous()
        if (previous == current) return
        _uiState.update { it.copy(range = previous) }
        reloadForFilterChange()
    }

    fun nextPeriod() {
        val current = _uiState.value.range
        val next = current.next()
        if (next == current) return
        _uiState.update { it.copy(range = next) }
        reloadForFilterChange()
    }

    fun setAssociated(associated: Boolean) {
        if (_uiState.value.associated == associated) return
        _uiState.update { it.copy(associated = associated) }
        reloadForFilterChange()
    }

    fun clearFilter() {
        val current = _uiState.value
        if (current.filter == null && !current.associated) return
        _uiState.update { it.copy(filter = null, associated = false) }
        reloadForFilterChange()
    }

    private fun reloadForFilterChange() {
        searchJob?.cancel()
        loadFirstPage(forceRefresh = true, mode = FirstPageMode.REFRESH)
    }

    private fun currentListQuery(page: Int, state: HistoryUiState = _uiState.value): ScrobblesQuery =
        ScrobblesQuery(
            page = page,
            perpage = ViewerRepository.HISTORY_PAGE_SIZE,
            inRange = state.range.apiIn(),
            filter = state.filter,
            associated = state.associated.takeIf { state.filter is EntityFilter.Artist },
            reverse = null,
        )

    private fun currentCountQuery(state: HistoryUiState = _uiState.value): ScrobblesQuery =
        ScrobblesQuery(
            inRange = state.range.apiIn(),
            filter = state.filter,
            associated = state.associated.takeIf { state.filter is EntityFilter.Artist },
        )

    fun onSearchQueryChange(value: String) {
        _uiState.update { it.copy(searchQuery = value) }
        scheduleSearch()
    }

    fun onSearchFieldChange(field: HistorySearchField) {
        if (_uiState.value.searchField == field) return
        _uiState.update { it.copy(searchField = field) }
        scheduleSearch(immediate = true)
    }

    private fun scheduleSearch(immediate: Boolean = false) {
        searchJob?.cancel()
        _uiState.update { it.copy(searching = true) }
        searchJob = viewModelScope.launch {
            if (!immediate) delay(SEARCH_DEBOUNCE_MS)
            loadFirstPage(forceRefresh = false, mode = FirstPageMode.SEARCH)
        }
    }

    fun refreshAdminAvailability() {
        val epoch = profileEpoch
        viewModelScope.launch {
            val available = adminAvailable()
            if (epoch != profileEpoch) return@launch
            _uiState.update { it.copy(adminAvailable = available) }
        }
    }

    fun clearDeleteMessage() {
        _uiState.update { it.copy(deleteMessage = null) }
    }

    fun deleteScrobble(scrobble: Scrobble) {
        if (_uiState.value.deletingTime != null) return
        viewModelScope.launch {
            if (_uiState.value.deletingTime != null) return@launch
            if (!adminAvailable()) {
                _uiState.update {
                    it.copy(
                        adminAvailable = false,
                        deleteMessage = DeleteScrobbleMessage.NotConfigured,
                    )
                }
                return@launch
            }
            if (_uiState.value.deletingTime != null) return@launch
            _uiState.update {
                it.copy(deletingTime = scrobble.time, deleteMessage = null)
            }
            val result = deleteAction(scrobble.time)
            val message = result.toDeleteMessage(scrobble.track.title)
            if (result is AdminCallResult.Success) {
                deletedTimestamps += scrobble.time
            }
            if (result is AdminCallResult.Success ||
                (message is DeleteScrobbleMessage.ServerError && message.statusCode == 500)
            ) {
                invalidateCache()
            }
            val availableAfter = adminAvailable()
            _uiState.update { current ->
                current.copy(
                    scrobbles = if (result is AdminCallResult.Success) {
                        current.scrobbles.filterNot { it.time == scrobble.time }
                    } else {
                        current.scrobbles
                    },
                    deletingTime = null,
                    deleteMessage = message,
                    adminAvailable = availableAfter,
                )
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.initialLoading ||
            state.refreshing ||
            state.searching ||
            state.loadingMore ||
            state.endReached
        ) {
            return
        }
        val page = state.nextPage
        val query = state.searchQuery.trim()
        val field = state.searchField
        val range = state.range
        val filter = state.filter
        val associated = state.associated
        val listQuery = currentListQuery(page, state)
        val epoch = profileEpoch
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(loadingMore = true, loadMoreError = null) }
            val result = repository.scrobbles(
                query = listQuery,
                forceRefresh = false,
            )
            if (epoch != profileEpoch) return@launch
            when (result) {
                is ViewerResult.Success -> {
                    val incoming = result.data.list.filterNot { it.time in deletedTimestamps }
                    val hasMore = hasNextPage(result.data)
                    _uiState.update { current ->
                        if (epoch != profileEpoch ||
                            !sameRequest(
                                current = current,
                                query = query,
                                field = field,
                                range = range,
                                filter = filter,
                                associated = associated,
                            )
                        ) {
                            return@update current.copy(loadingMore = false)
                        }
                        val merged = (current.scrobbles + incoming).distinctBy { it.stableKey() }
                        current.copy(
                            scrobbles = merged,
                            loadingMore = false,
                            offline = result.offline,
                            fromCache = result.fromCache,
                            loadMoreError = null,
                            endReached = !hasMore,
                            nextPage = if (hasMore) page + 1 else page,
                        )
                    }
                }

                is ViewerResult.Failure -> {
                    if (epoch != profileEpoch) return@launch
                    _uiState.update { current ->
                        if (!sameRequest(
                                current = current,
                                query = query,
                                field = field,
                                range = range,
                                filter = filter,
                                associated = associated,
                            )
                        ) {
                            return@update current
                        }
                        current.copy(
                            loadingMore = false,
                            loadMoreError = result.error,
                        )
                    }
                }
            }
        }
    }

    private fun sameRequest(
        current: HistoryUiState,
        query: String,
        field: HistorySearchField,
        range: HistoryRange,
        filter: EntityFilter?,
        associated: Boolean,
    ): Boolean =
        current.searchQuery.trim() == query &&
            current.searchField == field &&
            current.range == range &&
            current.filter == filter &&
            current.associated == associated

    private fun loadFirstPage(forceRefresh: Boolean, mode: FirstPageMode) {
        loadJob?.cancel()
        countJob?.cancel()
        val state = _uiState.value
        val query = state.searchQuery.trim()
        val field = state.searchField
        val range = state.range
        val filter = state.filter
        val associated = state.associated
        val listQuery = currentListQuery(page = 0, state = state)
        val countQuery = currentCountQuery(state = state)
        val epoch = profileEpoch
        val generation = ++loadGeneration
        loadJob = viewModelScope.launch {
            _uiState.update { s ->
                s.copy(
                    initialLoading = mode == FirstPageMode.INITIAL,
                    refreshing = mode == FirstPageMode.REFRESH,
                    searching = mode == FirstPageMode.SEARCH,
                    loadingMore = false,
                    error = null,
                    loadMoreError = null,
                    endReached = false,
                    nextPage = 1,
                    totalCount = null,
                    filterLoading = true,
                )
            }
            countJob = viewModelScope.launch {
                val countResult = try {
                    loadCount(countQuery)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                if (epoch != profileEpoch || generation != loadGeneration) return@launch
                _uiState.update { s ->
                    if (s.range != range || s.filter != filter || s.associated != associated) {
                        return@update s
                    }
                    when (countResult) {
                        is ViewerResult.Success -> s.copy(
                            totalCount = countResult.data.amount,
                            filterLoading = false,
                        )

                        is ViewerResult.Failure -> s.copy(
                            totalCount = null,
                            filterLoading = false,
                        )

                        null -> s.copy(totalCount = null, filterLoading = false)
                    }
                }
            }
            try {
                val result = repository.scrobbles(
                    query = listQuery,
                    forceRefresh = forceRefresh,
                    onCached = { cached ->
                        if (epoch != profileEpoch || generation != loadGeneration) {
                            return@scrobbles
                        }
                        val visible = cached.data.list.filterNot { it.time in deletedTimestamps }
                        _uiState.update { s ->
                            if (!sameRequest(s, query, field, range, filter, associated)) {
                                return@update s
                            }
                            s.copy(
                                scrobbles = visible,
                                offline = false,
                                fromCache = true,
                                error = null,
                                endReached = !hasNextPage(cached.data),
                                nextPage = if (hasNextPage(cached.data)) 1 else 0,
                            )
                        }
                    },
                )
                if (epoch != profileEpoch || generation != loadGeneration) return@launch
                when (result) {
                    is ViewerResult.Success -> {
                        val hasMore = hasNextPage(result.data)
                        val visible = result.data.list.filterNot { it.time in deletedTimestamps }
                        _uiState.update { s ->
                            if (!sameRequest(s, query, field, range, filter, associated)) {
                                return@update s
                            }
                            s.copy(
                                scrobbles = visible,
                                initialLoading = false,
                                refreshing = false,
                                searching = mode == FirstPageMode.SEARCH,
                                offline = result.offline,
                                fromCache = result.fromCache,
                                error = null,
                                endReached = !hasMore,
                                nextPage = if (hasMore) 1 else 0,
                            )
                        }
                        if (query.isNotEmpty() &&
                            hasMore &&
                            visible.none { it.matchesSearch(query, field) }
                        ) {
                            loadSearchMatchesUntilFound(
                                query = query,
                                field = field,
                                epoch = epoch,
                                generation = generation,
                                startPage = 1,
                                range = range,
                                filter = filter,
                                associated = associated,
                            )
                        }
                    }

                    is ViewerResult.Failure -> {
                        _uiState.update { s ->
                            if (!sameRequest(s, query, field, range, filter, associated)) {
                                return@update s
                            }
                            val fallback = s.scrobbles.ifEmpty {
                                result.cachedData?.list.orEmpty().filterNot {
                                    it.time in deletedTimestamps
                                }
                            }
                            s.copy(
                                scrobbles = fallback,
                                initialLoading = false,
                                refreshing = false,
                                searching = false,
                                offline = false,
                                fromCache = fallback.isNotEmpty(),
                                error = result.error,
                            )
                        }
                    }
                }
            } finally {
                if (epoch == profileEpoch && generation == loadGeneration) {
                    _uiState.update {
                        it.copy(initialLoading = false, refreshing = false, searching = false)
                    }
                }
            }
        }
    }

    /**
     * Maloja solo filtra `/scrobbles` por entidad exacta (`artist` o `trackartist` + `title`),
     * no por texto parcial. Mientras una búsqueda local no encuentra coincidencias en las
     * páginas ya cargadas, se siguen pidiendo páginas sin filtros hasta encontrar alguna o
     * agotar el historial. Al cambiar la consulta o el campo se cancela por generación.
     */
    private suspend fun loadSearchMatchesUntilFound(
        query: String,
        field: HistorySearchField,
        epoch: Long,
        generation: Long,
        startPage: Int,
        range: HistoryRange,
        filter: EntityFilter?,
        associated: Boolean,
    ) {
        var page = startPage
        var hasMore = true
        while (hasMore && epoch == profileEpoch && generation == loadGeneration) {
            val current = _uiState.value
            if (!sameRequest(current, query, field, range, filter, associated) ||
                current.scrobbles.any { it.matchesSearch(query, field) }
            ) {
                return
            }
            val listQuery = ScrobblesQuery(
                page = page,
                perpage = ViewerRepository.HISTORY_PAGE_SIZE,
                inRange = range.apiIn(),
                filter = filter,
                associated = associated.takeIf { filter is EntityFilter.Artist },
                reverse = null,
            )
            when (val result = repository.scrobbles(query = listQuery, forceRefresh = false)) {
                is ViewerResult.Success -> {
                    if (epoch != profileEpoch || generation != loadGeneration) return
                    val incoming = result.data.list.filterNot { it.time in deletedTimestamps }
                    hasMore = hasNextPage(result.data)
                    _uiState.update { s ->
                        if (epoch != profileEpoch ||
                            !sameRequest(s, query, field, range, filter, associated)
                        ) {
                            return@update s
                        }
                        val merged = (s.scrobbles + incoming).distinctBy { it.stableKey() }
                        s.copy(
                            scrobbles = merged,
                            offline = result.offline,
                            fromCache = result.fromCache,
                            endReached = !hasMore,
                            nextPage = if (hasMore) page + 1 else page,
                        )
                    }
                    page += 1
                }

                is ViewerResult.Failure -> {
                    _uiState.update { s ->
                        if (epoch != profileEpoch ||
                            !sameRequest(s, query, field, range, filter, associated)
                        ) {
                            return@update s
                        }
                        s.copy(loadMoreError = result.error)
                    }
                    return
                }
            }
        }
    }

    private fun hasNextPage(response: ScrobblesResponse): Boolean {
        if (response.list.isEmpty()) return false
        val pagination = response.pagination ?: return response.list.size >= ViewerRepository.HISTORY_PAGE_SIZE
        return pagination.nextPage != null || response.list.size >= (pagination.perpage ?: ViewerRepository.HISTORY_PAGE_SIZE)
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS = 350L
    }
}
