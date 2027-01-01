package dev.elogisss.majoscrobbler.ui.charts

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.metadata.MetadataFallbackRepository
import dev.elogisss.majoscrobbler.settings.DEFAULT_CHART_ENTITY
import dev.elogisss.majoscrobbler.settings.DEFAULT_CHART_PERIOD
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ChartEntity
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ChartQuery
import dev.elogisss.majoscrobbler.viewer.ChartRow
import dev.elogisss.majoscrobbler.viewer.ChartsFilterRequest
import dev.elogisss.majoscrobbler.viewer.ClientPagination
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerImageRepository
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import dev.elogisss.majoscrobbler.viewer.toRow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

data class ChartsUiState(
    val entity: ChartEntity = ChartEntity.ARTISTS,
    val period: ChartPeriod = ChartPeriod.WEEK,
    val section: ViewerSection<List<ChartRow>> = ViewerSection(loading = true),
    val pageIndex: Int = 0,
    val refreshing: Boolean = false,
    val images: Map<Long, ImageResolution> = emptyMap(),
    val filter: EntityFilter? = null,
    val separate: Boolean = false,
    val searchQuery: String = "",
    val searchSection: ViewerSection<SearchResponse>? = null,
) {
    val allRows: List<ChartRow> get() = section.data.orEmpty()
    val matchingRows: List<ChartRow>
        get() = allRows.filter { it.matchesChartQuery(searchQuery) }
    val visibleCount: Int
        get() = ClientPagination.visibleCount(pageIndex, ClientPagination.DEFAULT_PAGE_SIZE)
    val visibleRows: List<ChartRow>
        get() = matchingRows.take(visibleCount)
    val hasMore: Boolean get() = matchingRows.size > visibleCount
}

/** Filtro local de la tabla: todas las palabras escritas deben aparecer en la fila. */
internal fun ChartRow.matchesChartQuery(query: String): Boolean {
    val tokens = query.trim().lowercase()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return true
    val haystack = buildList {
        add(title)
        subtitle?.let(::add)
        addAll(artists)
        addAll(albumArtists)
        albumTitle?.let(::add)
    }.joinToString("\n").lowercase()
    return tokens.all { it in haystack }
}

class ChartsViewModel internal constructor(
    application: Application,
    private val repository: ViewerRepository,
    private val loadDefaults: suspend () -> Pair<String, String> = {
        DEFAULT_CHART_PERIOD to DEFAULT_CHART_ENTITY
    },
    private val loadImage: suspend (ImageType, Long) -> ImageResolution = { _, _ ->
        ImageResolution.Placeholder
    },
    private val loadAlbumImage: suspend (List<String>, String) -> ImageResolution? = { _, _ -> null },
    private val metadataFallback: MetadataFallbackRepository? = null,
    private val profileChanges: Flow<String> = emptyFlow(),
    private val filterRequests: Flow<ChartsFilterRequest?> = emptyFlow(),
    private val consumeFilterRequest: () -> Unit = {},
    private val clearRequests: Flow<Unit> = emptyFlow(),
    private val search: suspend (String, Int) -> ViewerResult<SearchResponse> = { query, max ->
        repository.search(query = query, max = max)
    },
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application = application,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
        loadDefaults = {
            val settings = (application as MajoScrobblerApp).container.settingsRepository
            settings.chartPeriod.first() to settings.chartEntity.first()
        },
        loadImage = { type, id ->
            (application as MajoScrobblerApp).container.viewerImageRepository.resolve(type, id)
        },
        loadAlbumImage = { artists, title ->
            val container = (application as MajoScrobblerApp).container
            val albumId = when (val result = container.viewerRepository.albumDetail(artists, title)) {
                is ViewerResult.Success -> result.data.id
                is ViewerResult.Failure -> result.cachedData?.id
            }?.takeIf { it > 0L }
            albumId?.let { container.viewerImageRepository.resolve(ImageType.ALBUM, it) }
        },
        metadataFallback = (application as MajoScrobblerApp).container.metadataFallbackRepository,
        profileChanges = (application as MajoScrobblerApp).container.settingsRepository.activeProfileId,
        filterRequests = (application as MajoScrobblerApp).container.viewerFilterRequests.charts,
        consumeFilterRequest = {
            (application as MajoScrobblerApp).container.viewerFilterRequests.consumeCharts()
        },
        clearRequests = (application as MajoScrobblerApp).container.viewerFilterRequests.clearRequests,
    )

    private val _uiState = MutableStateFlow(ChartsUiState())
    val uiState: StateFlow<ChartsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var searchEpoch = 0L
    private val imageJobs = mutableMapOf<Long, Job>()
    private val imageSemaphore = Semaphore(MAX_CONCURRENT_IMAGES)
    private var profileEpoch = 0L
    private val defaultsReady = CompletableDeferred<Unit>()

    init {
        viewModelScope.launch {
            val (periodName, entityName) = loadDefaults()
            val period = ChartPeriod.entries.firstOrNull { it.name == periodName }
                ?: ChartPeriod.WEEK
            val entity = ChartEntity.entries.firstOrNull { it.name == entityName }
                ?: ChartEntity.ARTISTS
            _uiState.update { it.copy(period = period, entity = entity) }
            load(forceRefresh = true)
            defaultsReady.complete(Unit)
        }
        viewModelScope.launch {
            defaultsReady.await()
            profileChanges.drop(1).distinctUntilChanged().collect {
                onProfileChanged()
            }
        }
        viewModelScope.launch {
            defaultsReady.await()
            filterRequests.filterNotNull().collect { request ->
                applyFilterRequest(request)
            }
        }
        viewModelScope.launch {
            defaultsReady.await()
            clearRequests.collect {
                clearForTabChange()
            }
        }
    }

    private fun cancelSearchJob() {
        searchJob?.cancel()
        searchJob = null
        searchEpoch += 1
    }

    private fun clearForTabChange() {
        val state = _uiState.value
        val hadFilter = state.filter != null
        if (!hadFilter && state.searchQuery.isEmpty() && state.searchSection == null) return
        cancelSearchJob()
        _uiState.update {
            it.copy(
                filter = null,
                searchQuery = "",
                searchSection = null,
                pageIndex = 0,
                section = if (hadFilter) ViewerSection(loading = true) else it.section,
                refreshing = false,
            )
        }
        if (hadFilter) load(forceRefresh = true)
    }

    fun onSearchQueryChange(value: String) {
        cancelSearchJob()
        val state = _uiState.value
        if (state.searchQuery == value && state.searchSection == null) return
        _uiState.update {
            it.copy(
                searchQuery = value,
                searchSection = null,
                pageIndex = 0,
            )
        }
    }

    /** Aplica un filtro de entidad elegido en las sugerencias del buscador. */
    fun applyFilter(filter: EntityFilter?) {
        val current = _uiState.value
        val targetEntity = chartEntityForFilter(filter, current.entity)
        if (current.filter == filter && current.entity == targetEntity) return
        val entityChanged = targetEntity != current.entity
        if (entityChanged) cancelImageJobs()
        cancelSearchJob()
        _uiState.update {
            it.copy(
                entity = targetEntity,
                filter = filter,
                searchQuery = "",
                searchSection = null,
                pageIndex = 0,
                section = ViewerSection(loading = true),
                refreshing = false,
                images = if (entityChanged) emptyMap() else it.images,
            )
        }
        load(forceRefresh = true)
    }

    private fun applyFilterRequest(request: ChartsFilterRequest) {
        val current = _uiState.value
        val entityChanged = current.entity != request.entity
        val period = request.period ?: current.period
        if (entityChanged) cancelImageJobs()
        cancelSearchJob()
        _uiState.update {
            it.copy(
                entity = request.entity,
                period = period,
                filter = request.filter,
                searchQuery = "",
                searchSection = null,
                pageIndex = 0,
                section = ViewerSection(loading = true),
                refreshing = false,
                images = if (entityChanged) emptyMap() else it.images,
            )
        }
        consumeFilterRequest()
        load(forceRefresh = true)
    }

    private suspend fun onProfileChanged() {
        profileEpoch += 1
        cancelImageJobs()
        loadJob?.cancel()
        cancelSearchJob()
        _uiState.update {
            it.copy(
                filter = null,
                separate = false,
                searchQuery = "",
                searchSection = null,
                pageIndex = 0,
                section = ViewerSection(loading = true),
                refreshing = false,
                images = emptyMap(),
            )
        }
        repository.clearCache()
        load(forceRefresh = true)
    }

    fun selectEntity(entity: ChartEntity) {
        val state = _uiState.value
        if (state.entity == entity && state.filter == null) return
        cancelImageJobs()
        cancelSearchJob()
        _uiState.update {
            it.copy(
                entity = entity,
                filter = null,
                searchQuery = "",
                searchSection = null,
                pageIndex = 0,
                section = ViewerSection(loading = true),
                refreshing = false,
                images = emptyMap(),
            )
        }
        load(forceRefresh = true)
    }

    fun selectPeriod(period: ChartPeriod) {
        if (_uiState.value.period == period) return
        _uiState.update {
            it.copy(
                period = period,
                pageIndex = 0,
                section = ViewerSection(loading = true),
                refreshing = false,
            )
        }
        load(forceRefresh = true)
    }

    fun selectSeparate(separate: Boolean) {
        if (_uiState.value.separate == separate) return
        _uiState.update {
            it.copy(
                separate = separate,
                pageIndex = 0,
                section = ViewerSection(loading = true),
                refreshing = false,
            )
        }
        load(forceRefresh = true)
    }

    fun clearFilter() {
        if (_uiState.value.filter == null) return
        applyFilter(null)
    }

    fun refresh() {
        if (loadJob?.isActive == true) loadJob?.cancel()
        _uiState.update {
            it.copy(
                refreshing = true,
                pageIndex = 0,
                // Las portadas placeholder/error se vuelven a pedir al refrescar, por si se
                // activó el respaldo de metadatos o falló una petición transitoria.
                images = it.images.filterValues { image -> image is ImageResolution.Url },
            )
        }
        load(forceRefresh = true)
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.hasMore) return
        _uiState.update { it.copy(pageIndex = it.pageIndex + 1) }
    }

    /**
     * Pide la imagen de una fila visible. La llama la LazyColumn al componer cada fila, así que
     * las filas fuera de pantalla no se piden. El semáforo limita la concurrencia.
     */
    fun requestImage(row: ChartRow, forceMetadataRefresh: Boolean = false) {
        val id = row.entityId?.takeIf { it > 0L } ?: return
        val existing = _uiState.value.images[id]
        if (existing is ImageResolution.Url || imageJobs.containsKey(id)) {
            return
        }
        val entity = _uiState.value.entity
        val epoch = profileEpoch
        val type = entity.toImageType()
        var job: Job? = null
        job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                imageSemaphore.withPermit {
                    if (epoch != profileEpoch || _uiState.value.entity != entity) return@withPermit
                    val resolution = resolveRowImage(
                        row = row,
                        entity = entity,
                        type = type,
                        id = id,
                        forceMetadataRefresh = forceMetadataRefresh,
                    )
                    if (epoch == profileEpoch && _uiState.value.entity == entity) {
                        _uiState.update { it.copy(images = it.images + (id to resolution)) }
                    }
                }
            } finally {
                if (imageJobs[id] == job) imageJobs.remove(id)
            }
        }
        imageJobs[id] = job
        job.start()
    }

    /**
     * Resuelve la portada de una fila:
     * - Canciones: reutiliza primero la portada del álbum (la misma que carga el detalle y que
     *   queda cacheada por id de álbum) y solo después intenta la imagen propia del track.
     * - Álbumes: imagen de Maloja y, si falta, su detalle de álbum o las fuentes alternativas.
     * - Artistas: su imagen de Maloja.
     */
    private suspend fun resolveRowImage(
        row: ChartRow,
        entity: ChartEntity,
        type: ImageType,
        id: Long,
        forceMetadataRefresh: Boolean,
    ): ImageResolution {
        val albumArtists = row.albumArtists.ifEmpty { row.artists }
        val albumTitle = row.albumTitle

        suspend fun albumCover(): ImageResolution? {
            val title = albumTitle?.takeIf { it.isNotBlank() } ?: return null
            if (albumArtists.isEmpty()) return null
            return withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                loadAlbumImage(albumArtists, title)
            }
        }

        suspend fun metadataCover(): ImageResolution? {
            val title = albumTitle?.takeIf { it.isNotBlank() } ?: return null
            if (albumArtists.isEmpty()) return null
            return withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                metadataFallback?.resolveAlbumImage(
                    albumArtists,
                    title,
                    forceRefresh = forceMetadataRefresh,
                )
            }
        }

        suspend fun ownImage(): ImageResolution =
            withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                loadImage(type, id)
            } ?: ImageResolution.Error

        val malojaEnabled = metadataFallback?.malojaImageEnabled() ?: true
        val externalFirst = metadataFallback?.externalSourcesBeforeMaloja() ?: false

        if (entity == ChartEntity.TRACKS) {
            if (!externalFirst) {
                if (malojaEnabled) {
                    albumCover()?.takeIf { it is ImageResolution.Url }?.let { return it }
                    val own = ownImage()
                    if (own is ImageResolution.Url) return own
                    metadataCover()?.takeIf { it is ImageResolution.Url }?.let { return it }
                    return own
                }
                metadataCover()?.takeIf { it is ImageResolution.Url }?.let { return it }
                return ImageResolution.Placeholder
            }
            metadataCover()?.takeIf { it is ImageResolution.Url }?.let { return it }
            if (malojaEnabled) {
                albumCover()?.takeIf { it is ImageResolution.Url }?.let { return it }
                val own = ownImage()
                if (own is ImageResolution.Url) return own
                return own
            }
            return ImageResolution.Placeholder
        }

        if (!externalFirst) {
            var own: ImageResolution = ImageResolution.Placeholder
            if (malojaEnabled) {
                own = ownImage()
                if (own is ImageResolution.Url) return own
                albumCover()?.takeIf { it is ImageResolution.Url }?.let { return it }
            }
            metadataCover()?.takeIf { it is ImageResolution.Url }?.let { return it }
            return own
        }
        metadataCover()?.takeIf { it is ImageResolution.Url }?.let { return it }
        if (malojaEnabled) {
            val own = ownImage()
            if (own is ImageResolution.Url) return own
            albumCover()?.takeIf { it is ImageResolution.Url }?.let { return it }
            return own
        }
        return ImageResolution.Placeholder
    }

    /** Reintenta una imagen en estado de error (o atascada) desde su fila. */
    fun retryImage(row: ChartRow) {
        val id = row.entityId?.takeIf { it > 0L } ?: return
        val entity = _uiState.value.entity
        if (_uiState.value.entity != entity) return
        imageJobs.remove(id)?.cancel()
        _uiState.update { it.copy(images = it.images - id) }
        requestImage(row, forceMetadataRefresh = true)
    }

    private fun cancelImageJobs() {
        val jobs = imageJobs.values.toList()
        imageJobs.clear()
        jobs.forEach { it.cancel() }
    }

    private var loadGeneration = 0L

    private fun load(forceRefresh: Boolean) {
        loadJob?.cancel()
        val state = _uiState.value
        val entity = state.entity
        val period = state.period
        val filter = state.filter
        val separate = state.separate
        val epoch = profileEpoch
        val generation = ++loadGeneration

        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(section = it.section.copy(loading = true, error = null))
            }
            try {
                val result = when (entity) {
                    ChartEntity.ARTISTS -> repository.chartArtists(
                        ChartQuery(
                            inRange = period.apiRange,
                            separate = separate.takeIf { entity == ChartEntity.ARTISTS },
                        ),
                        forceRefresh = forceRefresh,
                        onCached = { cached ->
                            updateRows(
                                epoch = epoch,
                                entity = entity,
                                period = period,
                                filter = filter,
                                separate = separate,
                                rows = cached.data.list.map { it.toRow() },
                                fetchedAt = cached.fetchedAt,
                            )
                        },
                    ).mapData { it.list.map { row -> row.toRow() } }

                    ChartEntity.ALBUMS -> repository.chartAlbums(
                        ChartQuery(
                            inRange = period.apiRange,
                            filter = filter.takeIf { it is EntityFilter.Artist },
                        ),
                        forceRefresh = forceRefresh,
                        onCached = { cached ->
                            updateRows(
                                epoch = epoch,
                                entity = entity,
                                period = period,
                                filter = filter,
                                separate = separate,
                                rows = cached.data.list.map { it.toRow() },
                                fetchedAt = cached.fetchedAt,
                            )
                        },
                    ).mapData { it.list.map { row -> row.toRow() } }

                    ChartEntity.TRACKS -> repository.chartTracks(
                        ChartQuery(
                            inRange = period.apiRange,
                            filter = filter.takeIf {
                                it is EntityFilter.Artist || it is EntityFilter.Album
                            },
                        ),
                        forceRefresh = forceRefresh,
                        onCached = { cached ->
                            updateRows(
                                epoch = epoch,
                                entity = entity,
                                period = period,
                                filter = filter,
                                separate = separate,
                                rows = cached.data.list.map { it.toRow() },
                                fetchedAt = cached.fetchedAt,
                            )
                        },
                    ).mapData { it.list.map { row -> row.toRow() } }
                }
                if (epoch != profileEpoch ||
                    _uiState.value.entity != entity ||
                    _uiState.value.period != period ||
                    _uiState.value.filter != filter ||
                    _uiState.value.separate != separate
                ) return@launch
                _uiState.update { state ->
                    state.copy(section = state.section.withResult(result), refreshing = false)
                }
            } finally {
                if (generation == loadGeneration) {
                    _uiState.update { it.copy(refreshing = false) }
                }
            }
        }
    }

    private fun updateRows(
        epoch: Long,
        entity: ChartEntity,
        period: ChartPeriod,
        filter: EntityFilter?,
        separate: Boolean,
        rows: List<ChartRow>,
        fetchedAt: Long,
    ) {
        val state = _uiState.value
        if (epoch != profileEpoch ||
            state.entity != entity ||
            state.period != period ||
            state.filter != filter ||
            state.separate != separate
        ) return
        _uiState.update { state ->
            state.copy(
                section = state.section.withCached(rows, fetchedAt, loading = true),
            )
        }
    }

    companion object {
        private const val MAX_CONCURRENT_IMAGES = 3
        const val SEARCH_DEBOUNCE_MS = 350L
        const val SEARCH_SUGGESTIONS_MAX = 8
    }
}

internal fun chartEntityForFilter(
    filter: EntityFilter?,
    current: ChartEntity,
): ChartEntity = when (filter) {
    is EntityFilter.Artist -> if (current == ChartEntity.ARTISTS) ChartEntity.ALBUMS else current
    is EntityFilter.Album -> if (current == ChartEntity.TRACKS) current else ChartEntity.TRACKS
    is EntityFilter.Track, null -> current
}

private fun ChartEntity.toImageType(): ImageType = when (this) {
    ChartEntity.ARTISTS -> ImageType.ARTIST
    ChartEntity.ALBUMS -> ImageType.ALBUM
    ChartEntity.TRACKS -> ImageType.TRACK
}

private fun <T> ViewerResult<T>.mapData(transform: (T) -> List<ChartRow>): ViewerResult<List<ChartRow>> =
    when (this) {
        is ViewerResult.Success -> ViewerResult.Success(
            data = transform(data),
            fromCache = fromCache,
            offline = offline,
            fetchedAt = fetchedAt,
        )

        is ViewerResult.Failure -> ViewerResult.Failure(
            error = error,
            cachedData = cachedData?.let(transform),
            cachedFetchedAt = cachedFetchedAt,
        )
    }
