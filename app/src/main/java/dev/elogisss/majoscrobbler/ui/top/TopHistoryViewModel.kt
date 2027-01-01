package dev.elogisss.majoscrobbler.ui.top

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.TopAlbumsPoint
import dev.elogisss.majoscrobbler.maloja.TopArtistsPoint
import dev.elogisss.majoscrobbler.maloja.TopTracksPoint
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ReportMode
import dev.elogisss.majoscrobbler.viewer.ReportStep
import dev.elogisss.majoscrobbler.viewer.TopHistoryEntity
import dev.elogisss.majoscrobbler.viewer.TopHistoryQuery
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Parámetros seleccionables de los históricos de #1. */
data class TopHistoryParams(
    val range: ChartPeriod = ChartPeriod.ALL,
    val step: ReportStep = ReportStep.YEARLY,
    val mode: ReportMode = ReportMode.STANDARD,
    val separate: Boolean = false,
) {
    fun toQuery(entity: TopHistoryEntity): TopHistoryQuery = TopHistoryQuery(
        inRange = range.apiRange,
        step = step.apiStep,
        stepN = step.apiStepN,
        trail = mode.trail,
        cumulative = mode.cumulative,
        separate = separate.takeIf { entity == TopHistoryEntity.ARTISTS },
        page = 0,
        perpage = 100,
    )
}

/** Fila normalizada de un histórico de #1. */
data class TopHistoryRow(
    val periodLabel: String,
    val title: String,
    val subtitle: String?,
    val scrobbles: Int,
    val entity: TopHistoryEntity,
    val artist: String? = null,
    val track: Track? = null,
    val album: Album? = null,
)

@JvmName("toArtistRows")
fun List<TopArtistsPoint>.toRows(): List<TopHistoryRow> = map { point ->
    val artist = point.artist
    TopHistoryRow(
        periodLabel = point.range.description,
        title = artist ?: "n/a",
        subtitle = null,
        scrobbles = if (artist == null) 0 else point.scrobbles,
        entity = TopHistoryEntity.ARTISTS,
        artist = artist,
    )
}

@JvmName("toTrackRows")
fun List<TopTracksPoint>.toRows(): List<TopHistoryRow> = map { point ->
    val track = point.track
    TopHistoryRow(
        periodLabel = point.range.description,
        title = track?.title ?: "n/a",
        subtitle = track?.artists?.joinToString(", ")?.takeIf { it.isNotBlank() },
        scrobbles = if (track == null) 0 else point.scrobbles,
        entity = TopHistoryEntity.TRACKS,
        track = track,
    )
}

@JvmName("toAlbumRows")
fun List<TopAlbumsPoint>.toRows(): List<TopHistoryRow> = map { point ->
    val album = point.album
    TopHistoryRow(
        periodLabel = point.range.description,
        title = album?.albumtitle ?: "n/a",
        subtitle = album?.artists?.joinToString(", ")?.takeIf { it.isNotBlank() },
        scrobbles = if (album == null) 0 else point.scrobbles,
        entity = TopHistoryEntity.ALBUMS,
        album = album,
    )
}

data class TopHistoryUiState(
    val entity: TopHistoryEntity = TopHistoryEntity.ARTISTS,
    val params: TopHistoryParams = TopHistoryParams(),
    val section: ViewerSection<List<TopHistoryRow>> = ViewerSection(loading = true),
    val refreshing: Boolean = false,
    val images: Map<Long, ImageResolution> = emptyMap(),
)

class TopHistoryViewModel internal constructor(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val repository: ViewerRepository,
    private val profileChanges: Flow<String> = emptyFlow(),
) : AndroidViewModel(application) {
    constructor(application: Application, savedStateHandle: SavedStateHandle) : this(
        application = application,
        savedStateHandle = savedStateHandle,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
        profileChanges = (application as MajoScrobblerApp).container.settingsRepository.activeProfileId,
    )

    private val entity: TopHistoryEntity = savedStateHandle
        .get<String>(TopHistoryRoutes.ENTITY_ARG)
        ?.let { name -> TopHistoryEntity.entries.firstOrNull { it.name == name } }
        ?: TopHistoryEntity.ARTISTS

    private val _uiState = MutableStateFlow(TopHistoryUiState(entity = entity))
    val uiState: StateFlow<TopHistoryUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0L
    private var profileEpoch = 0L

    init {
        load(forceRefresh = true)
        viewModelScope.launch {
            profileChanges.drop(1).distinctUntilChanged().collect {
                onProfileChanged()
            }
        }
    }

    fun selectRange(range: ChartPeriod) {
        if (_uiState.value.params.range == range) return
        updateParams { it.copy(range = range) }
    }

    fun selectStep(step: ReportStep) {
        if (_uiState.value.params.step == step) return
        updateParams { it.copy(step = step) }
    }

    fun selectMode(mode: ReportMode) {
        if (_uiState.value.params.mode == mode) return
        updateParams { it.copy(mode = mode) }
    }

    fun setSeparate(separate: Boolean) {
        if (_uiState.value.params.separate == separate) return
        updateParams { it.copy(separate = separate) }
    }

    fun refresh() {
        _uiState.update {
            it.copy(
                refreshing = true,
                section = it.section.copy(loading = true, error = null),
            )
        }
        load(forceRefresh = true)
    }

    private fun updateParams(transform: (TopHistoryParams) -> TopHistoryParams) {
        _uiState.update { state ->
            state.copy(
                params = transform(state.params),
                section = state.section.copy(loading = true, error = null),
                refreshing = false,
            )
        }
        load(forceRefresh = true)
    }

    private suspend fun onProfileChanged() {
        profileEpoch += 1
        _uiState.update {
            it.copy(
                section = ViewerSection(loading = true),
                refreshing = false,
                images = emptyMap(),
            )
        }
        repository.clearCache()
        load(forceRefresh = true)
    }

    private fun updateCachedRows(
        epoch: Long,
        entity: TopHistoryEntity,
        params: TopHistoryParams,
        rows: List<TopHistoryRow>,
        fetchedAt: Long,
    ) {
        val state = _uiState.value
        if (epoch != profileEpoch || state.entity != entity || state.params != params) return
        _uiState.update { current ->
            current.copy(
                section = current.section.withCached(rows, fetchedAt, loading = true),
            )
        }
    }

    private fun load(forceRefresh: Boolean) {
        val generation = ++loadGeneration
        loadJob?.cancel()
        val state = _uiState.value
        val entity = state.entity
        val params = state.params
        val epoch = profileEpoch
        val query = params.toQuery(entity)
        loadJob = viewModelScope.launch {
            try {
                val result = when (entity) {
                    TopHistoryEntity.ARTISTS -> repository.topArtists(
                        query = query,
                        forceRefresh = forceRefresh,
                        onCached = { cached ->
                            updateCachedRows(
                                epoch = epoch,
                                entity = entity,
                                params = params,
                                rows = cached.data.list.toRows(),
                                fetchedAt = cached.fetchedAt,
                            )
                        },
                    ).mapRows { response -> response.list.toRows() }

                    TopHistoryEntity.TRACKS -> repository.topTracks(
                        query = query,
                        forceRefresh = forceRefresh,
                        onCached = { cached ->
                            updateCachedRows(
                                epoch = epoch,
                                entity = entity,
                                params = params,
                                rows = cached.data.list.toRows(),
                                fetchedAt = cached.fetchedAt,
                            )
                        },
                    ).mapRows { response -> response.list.toRows() }

                    TopHistoryEntity.ALBUMS -> repository.topAlbums(
                        query = query,
                        forceRefresh = forceRefresh,
                        onCached = { cached ->
                            updateCachedRows(
                                epoch = epoch,
                                entity = entity,
                                params = params,
                                rows = cached.data.list.toRows(),
                                fetchedAt = cached.fetchedAt,
                            )
                        },
                    ).mapRows { response -> response.list.toRows() }
                }
                if (epoch != profileEpoch ||
                    _uiState.value.entity != entity ||
                    _uiState.value.params != params
                ) {
                    return@launch
                }
                _uiState.update { current ->
                    current.copy(
                        section = current.section.withResult(result),
                        refreshing = false,
                    )
                }
            } finally {
                if (generation == loadGeneration) {
                    _uiState.update { it.copy(refreshing = false) }
                }
            }
        }
    }
}

private fun <T> ViewerResult<T>.mapRows(
    transform: (T) -> List<TopHistoryRow>,
): ViewerResult<List<TopHistoryRow>> = when (this) {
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
