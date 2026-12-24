package dev.elogisss.majoscrobbler.ui.charts

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.settings.DEFAULT_CHART_ENTITY
import dev.elogisss.majoscrobbler.settings.DEFAULT_CHART_PERIOD
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ChartEntity
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ChartRow
import dev.elogisss.majoscrobbler.viewer.ClientPagination
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import dev.elogisss.majoscrobbler.viewer.toRow
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class ChartsUiState(
    val entity: ChartEntity = ChartEntity.ARTISTS,
    val period: ChartPeriod = ChartPeriod.WEEK,
    val section: ViewerSection<List<ChartRow>> = ViewerSection(loading = true),
    val pageIndex: Int = 0,
    val refreshing: Boolean = false,
    val images: Map<Long, ImageResolution> = emptyMap(),
) {
    val allRows: List<ChartRow> get() = section.data.orEmpty()
    val visibleCount: Int
        get() = ClientPagination.visibleCount(pageIndex, ClientPagination.DEFAULT_PAGE_SIZE)
    val visibleRows: List<ChartRow>
        get() = allRows.take(visibleCount)
    val hasMore: Boolean get() = allRows.size > visibleCount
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
    private val profileChanges: Flow<String> = emptyFlow(),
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
        profileChanges = (application as MajoScrobblerApp).container.settingsRepository.activeProfileId,
    )

    private val _uiState = MutableStateFlow(ChartsUiState())
    val uiState: StateFlow<ChartsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val imageJobs = mutableMapOf<Long, Job>()
    private val imageSemaphore = Semaphore(MAX_CONCURRENT_IMAGES)
    private var profileEpoch = 0L

    init {
        viewModelScope.launch {
            val (periodName, entityName) = loadDefaults()
            val period = ChartPeriod.entries.firstOrNull { it.name == periodName }
                ?: ChartPeriod.WEEK
            val entity = ChartEntity.entries.firstOrNull { it.name == entityName }
                ?: ChartEntity.ARTISTS
            _uiState.update { it.copy(period = period, entity = entity) }
            load(forceRefresh = true)
        }
        viewModelScope.launch {
            profileChanges.drop(1).distinctUntilChanged().collect {
                onProfileChanged()
            }
        }
    }

    private suspend fun onProfileChanged() {
        profileEpoch += 1
        cancelImageJobs()
        loadJob?.cancel()
        _uiState.update {
            it.copy(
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
        if (_uiState.value.entity == entity) return
        cancelImageJobs()
        _uiState.update {
            it.copy(
                entity = entity,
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
                section = it.section.copy(loading = true, error = null),
                refreshing = false,
            )
        }
        load(forceRefresh = true)
    }

    fun refresh() {
        if (loadJob?.isActive == true) loadJob?.cancel()
        _uiState.update { it.copy(refreshing = true, pageIndex = 0) }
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
    fun requestImage(row: ChartRow) {
        val id = row.entityId?.takeIf { it > 0L } ?: return
        if (_uiState.value.images.containsKey(id) || imageJobs.containsKey(id)) return
        val entity = _uiState.value.entity
        val epoch = profileEpoch
        val type = entity.toImageType()
        var job: Job? = null
        job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                imageSemaphore.withPermit {
                    if (epoch != profileEpoch || _uiState.value.entity != entity) return@withPermit
                    val resolution = loadImage(type, id)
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

    /** Reintenta una imagen en estado de error (o atascada) desde su fila. */
    fun retryImage(row: ChartRow) {
        val id = row.entityId?.takeIf { it > 0L } ?: return
        val entity = _uiState.value.entity
        if (_uiState.value.entity != entity) return
        imageJobs.remove(id)?.cancel()
        _uiState.update { it.copy(images = it.images - id) }
        requestImage(row)
    }

    private fun cancelImageJobs() {
        val jobs = imageJobs.values.toList()
        imageJobs.clear()
        jobs.forEach { it.cancel() }
    }

    private var loadGeneration = 0L

    private fun load(forceRefresh: Boolean) {
        loadJob?.cancel()
        val entity = _uiState.value.entity
        val period = _uiState.value.period
        val epoch = profileEpoch
        val generation = ++loadGeneration

        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(section = it.section.copy(loading = true, error = null))
            }
            try {
                val result = when (entity) {
                    ChartEntity.ARTISTS -> repository.chartArtists(
                        inRange = period.apiRange,
                        forceRefresh = forceRefresh,
                        onCached = { cached ->
                            updateRows(epoch, entity, cached.data.list.map { it.toRow() }, cached.fetchedAt)
                        },
                    ).mapData { it.list.map { row -> row.toRow() } }

                    ChartEntity.ALBUMS -> repository.chartAlbums(
                        inRange = period.apiRange,
                        forceRefresh = forceRefresh,
                        onCached = { cached ->
                            updateRows(epoch, entity, cached.data.list.map { it.toRow() }, cached.fetchedAt)
                        },
                    ).mapData { it.list.map { row -> row.toRow() } }

                    ChartEntity.TRACKS -> repository.chartTracks(
                        inRange = period.apiRange,
                        forceRefresh = forceRefresh,
                        onCached = { cached ->
                            updateRows(epoch, entity, cached.data.list.map { it.toRow() }, cached.fetchedAt)
                        },
                    ).mapData { it.list.map { row -> row.toRow() } }
                }
                if (epoch != profileEpoch ||
                    _uiState.value.entity != entity ||
                    _uiState.value.period != period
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
        rows: List<ChartRow>,
        fetchedAt: Long,
    ) {
        if (epoch != profileEpoch || _uiState.value.entity != entity) return
        _uiState.update { state ->
            state.copy(
                section = state.section.withCached(rows, fetchedAt, loading = true),
            )
        }
    }

    private companion object {
        const val MAX_CONCURRENT_IMAGES = 3
    }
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
