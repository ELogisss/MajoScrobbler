package dev.elogisss.majoscrobbler.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.ImageReference
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.NumScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.security.AdminCallResult
import dev.elogisss.majoscrobbler.ui.search.buildSuggestionImageRequests
import dev.elogisss.majoscrobbler.ui.search.resolveSuggestionImage
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.HistoryFilterRequest
import dev.elogisss.majoscrobbler.viewer.HistoryPeriod
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ScrobblesQuery
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerImageRepository
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import dev.elogisss.majoscrobbler.viewer.resolveAlbumCoverArt
import dev.elogisss.majoscrobbler.viewer.resolveTrackCoverArt
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface DeleteScrobbleMessage {
    data class Deleted(val title: String) : DeleteScrobbleMessage
    data object NotConfigured : DeleteScrobbleMessage
    data object AccessDenied : DeleteScrobbleMessage
    data object ProxyAuthRequired : DeleteScrobbleMessage
    data object NetworkError : DeleteScrobbleMessage
    data class ServerError(val statusCode: Int) : DeleteScrobbleMessage
    data class ApiError(val statusCode: Int) : DeleteScrobbleMessage
}

sealed interface ReparseScrobbleMessage {
    data class Reparsed(val title: String) : ReparseScrobbleMessage
    data class NoChange(val title: String) : ReparseScrobbleMessage
    data object NotConfigured : ReparseScrobbleMessage
    data object AccessDenied : ReparseScrobbleMessage
    data object ProxyAuthRequired : ReparseScrobbleMessage
    data object NetworkError : ReparseScrobbleMessage
    data class ServerError(val statusCode: Int) : ReparseScrobbleMessage
    data class ApiError(val statusCode: Int) : ReparseScrobbleMessage
}

internal fun AdminCallResult<AdminActionResponse>.toReparseMessage(
    title: String,
): ReparseScrobbleMessage = when (this) {
    is AdminCallResult.Success ->
        if (value.status == "no_operation") {
            ReparseScrobbleMessage.NoChange(title)
        } else {
            ReparseScrobbleMessage.Reparsed(title)
        }

    AdminCallResult.NotConfigured -> ReparseScrobbleMessage.NotConfigured
    AdminCallResult.AccessDenied -> ReparseScrobbleMessage.AccessDenied
    is AdminCallResult.NetworkFailure -> ReparseScrobbleMessage.NetworkError
    is AdminCallResult.ApiFailure -> when {
        error.statusCode == 401 -> ReparseScrobbleMessage.ProxyAuthRequired
        error.statusCode >= 500 -> ReparseScrobbleMessage.ServerError(error.statusCode)
        else -> ReparseScrobbleMessage.ApiError(error.statusCode)
    }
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

internal fun Scrobble.stableKey(): String =
    "$time|${track.artists.joinToString(",")}|${track.title}"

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
    val reparsingTime: Long? = null,
    val reparseMessage: ReparseScrobbleMessage? = null,
    val searchQuery: String = "",
    val searchSection: ViewerSection<SearchResponse>? = null,
    val range: HistoryRange = HistoryRange.allTime(),
    val totalCount: Int? = null,
    val filter: EntityFilter? = null,
    val associated: Boolean = false,
    val filterLoading: Boolean = false,
    val images: Map<Track, ImageResolution> = emptyMap(),
    val suggestionImages: Map<ImageReference, ImageResolution> = emptyMap(),
) {
    val isSearchActive: Boolean
        get() = searchQuery.trim().isNotEmpty() || filter != null

    val visibleScrobbles: List<Scrobble>
        get() = scrobbles
}

class HistoryViewModel internal constructor(
    application: Application,
    private val repository: ViewerRepository,
    private val adminAvailable: suspend () -> Boolean,
    private val deleteAction: suspend (Long) -> AdminCallResult<AdminActionResponse>,
    private val reparseAction: suspend (Long) -> AdminCallResult<AdminActionResponse> = {
        AdminCallResult.NotConfigured
    },
    private val invalidateCache: suspend () -> Unit,
    private val profileChanges: Flow<String> = emptyFlow(),
    private val loadCount: suspend (ScrobblesQuery) -> ViewerResult<NumScrobblesResponse> = {
        repository.numScrobbles(it)
    },
    private val filterRequests: Flow<HistoryFilterRequest?> = emptyFlow(),
    private val consumeFilterRequest: () -> Unit = {},
    private val clearRequests: Flow<Unit> = emptyFlow(),
    private val search: suspend (String, Int) -> ViewerResult<SearchResponse> = { query, max ->
        repository.search(query = query, max = max)
    },
    private val today: () -> LocalDate = { LocalDate.now() },
    private val loadCover: suspend (Track) -> ImageResolution = { ImageResolution.Placeholder },
    private val resolveImage: suspend (ImageType, Long) -> ImageResolution = { _, _ ->
        ImageResolution.Placeholder
    },
    private val loadAlbumCover: suspend (List<String>, String) -> ImageResolution? = { _, _ -> null },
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
        reparseAction = { timestamp ->
            (application as MajoScrobblerApp).container.adminScrobbleService.reparseScrobble(timestamp)
        },
        invalidateCache = {
            (application as MajoScrobblerApp).container.viewerCache.invalidateData()
        },
        profileChanges = (application as MajoScrobblerApp).container.settingsRepository.activeProfileId,
        filterRequests = (application as MajoScrobblerApp).container.viewerFilterRequests.history,
        consumeFilterRequest = {
            (application as MajoScrobblerApp).container.viewerFilterRequests.consumeHistory()
        },
        clearRequests = (application as MajoScrobblerApp).container.viewerFilterRequests.clearRequests,
        loadCover = { track ->
            val container = (application as MajoScrobblerApp).container
            resolveTrackCoverArt(
                track = track,
                repository = container.viewerRepository,
                imageRepository = container.viewerImageRepository,
                metadataFallback = container.metadataFallbackRepository,
            )
        },
        resolveImage = { type, id ->
            (application as MajoScrobblerApp).container.viewerImageRepository.resolve(type, id)
        },
        loadAlbumCover = { artists, title ->
            val container = (application as MajoScrobblerApp).container
            val image = resolveAlbumCoverArt(
                artists = artists,
                title = title,
                repository = container.viewerRepository,
                imageRepository = container.viewerImageRepository,
                metadataFallback = container.metadataFallbackRepository,
            )
            image as? ImageResolution.Url
        },
    )

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var countJob: Job? = null
    private var searchJob: Job? = null
    private var searchImageJob: Job? = null
    private var imageJob: Job? = null
    private var imageTracks: Set<Track> = emptySet()
    private val imageSemaphore = Semaphore(MAX_CONCURRENT_IMAGES)
    private val searchImageSemaphore = Semaphore(MAX_CONCURRENT_IMAGES)
    private val deletedTimestamps = mutableSetOf<Long>()
    private var profileEpoch = 0L
    private var searchEpoch = 0L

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
        viewModelScope.launch {
            clearRequests.collect {
                if (_uiState.value.filter != null || _uiState.value.associated) {
                    applyFilter(null)
                } else if (_uiState.value.searchQuery.isNotEmpty()) {
                    clearSearch()
                }
            }
        }
    }

    private fun applyFilterRequest(request: HistoryFilterRequest) {
        val current = _uiState.value
        val range = request.range ?: current.range
        cancelSearchJob()
        _uiState.update {
            it.copy(
                range = range,
                filter = request.filter,
                associated = request.associated ?: false,
                searchQuery = "",
                searchSection = null,
                searching = false,
                suggestionImages = emptyMap(),
                scrobbles = emptyList(),
                totalCount = null,
            )
        }
        consumeFilterRequest()
        loadFirstPage(forceRefresh = true, mode = FirstPageMode.REFRESH)
    }

    private suspend fun onProfileChanged() {
        profileEpoch += 1
        cancelSearchJob()
        loadJob?.cancel()
        countJob?.cancel()
        imageJob?.cancel()
        imageTracks = emptySet()
        deletedTimestamps.clear()
        _uiState.value = HistoryUiState()
        repository.clearCache()
        refreshAdminAvailability()
        loadFirstPage(forceRefresh = true, mode = FirstPageMode.INITIAL)
    }

    fun refresh() {
        cancelSearchJob()
        loadFirstPage(forceRefresh = true, mode = FirstPageMode.REFRESH)
    }

    fun selectPeriod(period: HistoryPeriod) {
        val range = HistoryRange.chips(today()).getValue(period)
        selectRange(range)
    }

    /** Salta directamente a un rango elegido en el selector de fecha (día/semana/mes/año). */
    fun selectRange(range: HistoryRange) {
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

    /** Aplica el mismo filtro de entidad que llega desde una ficha o desde las sugerencias. */
    fun applyFilter(filter: EntityFilter?) {
        val current = _uiState.value
        if (current.filter == filter && (filter != null || !current.associated)) return
        cancelSearchJob()
        _uiState.update {
            it.copy(
                filter = filter,
                associated = if (filter is EntityFilter.Artist) current.associated else false,
                searchQuery = "",
                searchSection = null,
                searching = false,
                suggestionImages = emptyMap(),
                scrobbles = emptyList(),
                totalCount = null,
            )
        }
        reloadForFilterChange()
    }

    fun clearFilter() {
        val current = _uiState.value
        if (current.filter == null && !current.associated) return
        applyFilter(null)
    }

    private fun clearSearch() {
        cancelSearchJob()
        _uiState.update {
            it.copy(
                searchQuery = "",
                searchSection = null,
                searching = false,
                suggestionImages = emptyMap(),
            )
        }
    }

    private fun reloadForFilterChange() {
        cancelSearchJob()
        _uiState.update { it.copy(scrobbles = emptyList(), totalCount = null) }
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
        cancelSearchJob()
        val trimmed = value.trim()
        val epoch = searchEpoch
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(
                    searchQuery = value,
                    searchSection = null,
                    searching = false,
                    suggestionImages = emptyMap(),
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                searchQuery = value,
                searchSection = ViewerSection(loading = true),
                searching = true,
                suggestionImages = emptyMap(),
            )
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            if (epoch != searchEpoch) return@launch
            val result = try {
                search(trimmed, SEARCH_SUGGESTIONS_MAX)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                ViewerResult.Failure(ViewerError.Network)
            }
            if (epoch != searchEpoch) return@launch
            _uiState.update { state ->
                val section = state.searchSection ?: ViewerSection(loading = true)
                state.copy(
                    searchSection = section.withResult(result),
                    searching = false,
                )
            }
            val data = when (result) {
                is ViewerResult.Success -> result.data
                is ViewerResult.Failure -> result.cachedData
            }
            if (data != null) scheduleSuggestionImages(data, epoch)
        }
    }

    private fun scheduleSuggestionImages(data: SearchResponse, epoch: Long) {
        val requests = buildSuggestionImageRequests(data)
        searchImageJob?.cancel()
        searchImageJob = null
        if (requests.isEmpty()) {
            _uiState.update { it.copy(suggestionImages = emptyMap()) }
            return
        }
        searchImageJob = viewModelScope.launch {
            coroutineScope {
                requests.forEach { request ->
                    launch {
                        val resolution = withTimeoutOrNull(
                            ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS,
                        ) {
                            searchImageSemaphore.withPermit {
                                resolveSuggestionImage(
                                    request = request,
                                    resolveImage = resolveImage,
                                    loadAlbumCover = loadAlbumCover,
                                )
                            }
                        } ?: ImageResolution.Error
                        if (epoch != searchEpoch) return@launch
                        _uiState.update { state ->
                            state.copy(
                                suggestionImages = state.suggestionImages + (request.ref to resolution),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun cancelSearchJob() {
        searchJob?.cancel()
        searchJob = null
        searchImageJob?.cancel()
        searchImageJob = null
        searchEpoch += 1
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

    fun clearReparseMessage() {
        _uiState.update { it.copy(reparseMessage = null) }
    }

    fun reparseScrobble(scrobble: Scrobble) {
        if (_uiState.value.reparsingTime != null || _uiState.value.deletingTime != null) return
        viewModelScope.launch {
            if (_uiState.value.reparsingTime != null || _uiState.value.deletingTime != null) {
                return@launch
            }
            if (!adminAvailable()) {
                _uiState.update {
                    it.copy(
                        adminAvailable = false,
                        reparseMessage = ReparseScrobbleMessage.NotConfigured,
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(reparsingTime = scrobble.time, reparseMessage = null)
            }
            val result = reparseAction(scrobble.time)
            val message = result.toReparseMessage(scrobble.track.title)
            val changed = result is AdminCallResult.Success &&
                result.value.status != "no_operation"
            if (result is AdminCallResult.Success) {
                invalidateCache()
            }
            val availableAfter = adminAvailable()
            _uiState.update {
                it.copy(
                    reparsingTime = null,
                    reparseMessage = message,
                    adminAvailable = availableAfter,
                )
            }
            if (changed) {
                refresh()
            }
        }
    }

    fun deleteScrobble(scrobble: Scrobble) {
        if (_uiState.value.deletingTime != null || _uiState.value.reparsingTime != null) return
        viewModelScope.launch {
            if (_uiState.value.deletingTime != null || _uiState.value.reparsingTime != null) return@launch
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
                    val latest = _uiState.value
                    if (sameRequest(latest, range, filter, associated)) {
                        scheduleImages(latest.scrobbles)
                    }
                }

                is ViewerResult.Failure -> {
                    if (epoch != profileEpoch) return@launch
                    _uiState.update { current ->
                        if (!sameRequest(
                                current = current,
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
        range: HistoryRange,
        filter: EntityFilter?,
        associated: Boolean,
    ): Boolean =
        current.range == range &&
            current.filter == filter &&
            current.associated == associated

    private fun loadFirstPage(forceRefresh: Boolean, mode: FirstPageMode) {
        loadJob?.cancel()
        countJob?.cancel()
        val state = _uiState.value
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
                    searching = false,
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
                            if (!sameRequest(s, range, filter, associated)) {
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
                        if (sameRequest(_uiState.value, range, filter, associated)) {
                            scheduleImages(visible)
                        }
                    },
                )
                if (epoch != profileEpoch || generation != loadGeneration) return@launch
                when (result) {
                    is ViewerResult.Success -> {
                        val hasMore = hasNextPage(result.data)
                        val visible = result.data.list.filterNot { it.time in deletedTimestamps }
                        _uiState.update { s ->
                            if (!sameRequest(s, range, filter, associated)) {
                                return@update s
                            }
                            s.copy(
                                scrobbles = visible,
                                initialLoading = false,
                                refreshing = false,
                                searching = false,
                                offline = result.offline,
                                fromCache = result.fromCache,
                                error = null,
                                endReached = !hasMore,
                                nextPage = if (hasMore) 1 else 0,
                            )
                        }
                        if (sameRequest(_uiState.value, range, filter, associated)) {
                            scheduleImages(visible)
                        }
                    }

                    is ViewerResult.Failure -> {
                        _uiState.update { s ->
                            if (!sameRequest(s, range, filter, associated)) {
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
                        val latest = _uiState.value
                        if (latest.scrobbles.isNotEmpty() &&
                            sameRequest(latest, range, filter, associated)
                        ) {
                            scheduleImages(latest.scrobbles)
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

    private fun hasNextPage(response: ScrobblesResponse): Boolean {
        if (response.list.isEmpty()) return false
        val pagination = response.pagination ?: return response.list.size >= ViewerRepository.HISTORY_PAGE_SIZE
        return pagination.nextPage != null || response.list.size >= (pagination.perpage ?: ViewerRepository.HISTORY_PAGE_SIZE)
    }

    private fun scheduleImages(rows: List<Scrobble>) {
        val tracks = rows.map { it.track }
            .filter { it.title.isNotBlank() && it.artists.isNotEmpty() }
            .distinct()
        imageTracks = tracks.toSet()
        imageJob?.cancel()
        val existing = _uiState.value.images.filterKeys { it in imageTracks }
        _uiState.update { it.copy(images = existing) }
        val pending = tracks.filter { existing[it] !is ImageResolution.Url }
        if (pending.isEmpty()) return
        val epoch = profileEpoch
        imageJob = viewModelScope.launch {
            coroutineScope {
                pending.forEach { track ->
                    launch {
                        val image = withTimeoutOrNull(
                            ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS,
                        ) {
                            imageSemaphore.withPermit { loadCover(track) }
                        } ?: ImageResolution.Error
                        if (epoch != profileEpoch || track !in imageTracks) return@launch
                        _uiState.update { state ->
                            if (track in imageTracks) {
                                state.copy(images = state.images + (track to image))
                            } else {
                                state
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS = 350L
        const val SEARCH_SUGGESTIONS_MAX = 8
        const val MAX_CONCURRENT_IMAGES = 3
    }
}
