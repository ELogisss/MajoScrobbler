package dev.elogisss.majoscrobbler.ui.insights

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.ui.components.appLocaleFor
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.PerformanceQuery
import dev.elogisss.majoscrobbler.viewer.PulseQuery
import dev.elogisss.majoscrobbler.viewer.ReportMode
import dev.elogisss.majoscrobbler.viewer.ReportStep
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

/** Estado de la pantalla de Insights (Pulse o Performance). */
data class InsightsUiState(
    val kind: InsightsKind = InsightsKind.PULSE,
    val filter: EntityFilter? = null,
    val params: InsightsParams = InsightsParams(step = ReportStep.YEARLY),
    val section: ViewerSection<List<InsightsRow>> = ViewerSection(loading = true),
    val refreshing: Boolean = false,
)

class InsightsViewModel internal constructor(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val kind: InsightsKind,
    private val repository: ViewerRepository,
    private val profileChanges: Flow<String> = emptyFlow(),
) : AndroidViewModel(application) {
    private val appLocale = appLocaleFor(application.resources.configuration)
    private val initialFilter: EntityFilter? = InsightsRoutes.parseFilter(
        entityType = savedStateHandle.get<String>(InsightsRoutes.ENTITY_TYPE_ARG),
        artists = savedStateHandle.get<String>(InsightsRoutes.ARTISTS_ARG),
        title = savedStateHandle.get<String>(InsightsRoutes.TITLE_ARG),
    )

    private val initialStep: ReportStep = InsightsRoutes.parseStep(
        savedStateHandle.get<String>(InsightsRoutes.STEP_ARG),
    ) ?: defaultStep(kind)

    private val initialRange: ChartPeriod = InsightsRoutes.parseRange(
        savedStateHandle.get<String>(InsightsRoutes.RANGE_ARG),
    ) ?: ChartPeriod.ALL

    private val initialMode: ReportMode = InsightsRoutes.parseMode(
        savedStateHandle.get<String>(InsightsRoutes.MODE_ARG),
    ) ?: ReportMode.STANDARD

    private val initialAssociated: Boolean = InsightsRoutes.parseFlag(
        savedStateHandle.get<String>(InsightsRoutes.ASSOCIATED_ARG),
    )

    private val initialSeparate: Boolean = InsightsRoutes.parseFlag(
        savedStateHandle.get<String>(InsightsRoutes.SEPARATE_ARG),
    )

    private val guardNoEntity: Boolean = kind == InsightsKind.PERFORMANCE && initialFilter == null

    private val _uiState = MutableStateFlow(
        InsightsUiState(
            kind = kind,
            filter = initialFilter,
            params = InsightsParams(
                range = initialRange,
                step = initialStep,
                mode = initialMode,
                associated = initialAssociated,
                separate = initialSeparate,
            ),
            section = if (guardNoEntity) {
                ViewerSection(data = emptyList(), loading = false)
            } else {
                ViewerSection(loading = true)
            },
        ),
    )
    val uiState: StateFlow<InsightsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0L
    private var profileEpoch = 0L

    init {
        if (!guardNoEntity) load(forceRefresh = true)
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

    fun setAssociated(associated: Boolean) {
        if (_uiState.value.params.associated == associated) return
        updateParams { it.copy(associated = associated) }
    }

    fun setSeparate(separate: Boolean) {
        if (_uiState.value.params.separate == separate) return
        updateParams { it.copy(separate = separate) }
    }

    fun refresh() {
        val state = _uiState.value
        if (isGuarded(state)) return
        _uiState.update {
            it.copy(
                refreshing = true,
                section = it.section.copy(loading = true, error = null),
            )
        }
        load(forceRefresh = true)
    }

    private fun updateParams(transform: (InsightsParams) -> InsightsParams) {
        _uiState.update { state ->
            val guarded = isGuarded(state)
            state.copy(
                params = transform(state.params),
                section = if (guarded) {
                    ViewerSection(data = emptyList(), loading = false)
                } else {
                    state.section.copy(loading = true, error = null)
                },
                refreshing = false,
            )
        }
        if (!isGuarded(_uiState.value)) load(forceRefresh = true)
    }

    private suspend fun onProfileChanged() {
        profileEpoch += 1
        _uiState.update { state ->
            state.copy(
                section = if (isGuarded(state)) {
                    ViewerSection(data = emptyList(), loading = false)
                } else {
                    ViewerSection(loading = true)
                },
                refreshing = false,
            )
        }
        repository.clearCache()
        if (!isGuarded(_uiState.value)) load(forceRefresh = true)
    }

    private fun load(forceRefresh: Boolean) {
        val state = _uiState.value
        if (isGuarded(state)) {
            ++loadGeneration
            loadJob?.cancel()
            _uiState.update {
                it.copy(
                    section = ViewerSection(data = emptyList(), loading = false),
                    refreshing = false,
                )
            }
            return
        }
        val generation = ++loadGeneration
        loadJob?.cancel()
        val kind = state.kind
        val filter = state.filter
        val params = state.params
        val epoch = profileEpoch
        loadJob = viewModelScope.launch {
            try {
                val result = when (kind) {
                    InsightsKind.PULSE -> repository.pulse(
                        query = pulseQuery(filter, params, kind),
                        forceRefresh = forceRefresh,
                        onCached = { cached ->
                            updateCached(
                                epoch = epoch,
                                kind = kind,
                                filter = filter,
                                params = params,
                                rows = pulseRows(cached.data.list, appLocale),
                                fetchedAt = cached.fetchedAt,
                            )
                        },
                    ).mapRows { response -> pulseRows(response.list, appLocale) }

                    InsightsKind.PERFORMANCE -> repository.performance(
                        query = performanceQuery(filter, params, kind),
                        forceRefresh = forceRefresh,
                        onCached = { cached ->
                            updateCached(
                                epoch = epoch,
                                kind = kind,
                                filter = filter,
                                params = params,
                                rows = performanceRows(cached.data.list, appLocale),
                                fetchedAt = cached.fetchedAt,
                            )
                        },
                    ).mapRows { response -> performanceRows(response.list, appLocale) }
                }
                if (epoch != profileEpoch ||
                    _uiState.value.kind != kind ||
                    _uiState.value.filter != filter ||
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

    private fun pulseQuery(
        filter: EntityFilter?,
        params: InsightsParams,
        kind: InsightsKind,
    ): PulseQuery = PulseQuery(
        inRange = params.range.apiRange,
        step = params.step.apiStep,
        stepN = params.step.apiStepN,
        trail = params.mode.trail,
        cumulative = params.mode.cumulative,
        filter = filter,
        associated = params.associated.takeIf { filter is EntityFilter.Artist },
        separate = params.separate.takeIf {
            kind == InsightsKind.PERFORMANCE && filter is EntityFilter.Artist
        },
    )

    private fun performanceQuery(
        filter: EntityFilter?,
        params: InsightsParams,
        kind: InsightsKind,
    ): PerformanceQuery = PerformanceQuery(
        inRange = params.range.apiRange,
        step = params.step.apiStep,
        stepN = params.step.apiStepN,
        trail = params.mode.trail,
        cumulative = params.mode.cumulative,
        filter = filter,
        associated = params.associated.takeIf { filter is EntityFilter.Artist },
        separate = params.separate.takeIf {
            kind == InsightsKind.PERFORMANCE && filter is EntityFilter.Artist
        },
    )

    private fun updateCached(
        epoch: Long,
        kind: InsightsKind,
        filter: EntityFilter?,
        params: InsightsParams,
        rows: List<InsightsRow>,
        fetchedAt: Long,
    ) {
        val state = _uiState.value
        if (epoch != profileEpoch ||
            state.kind != kind ||
            state.filter != filter ||
            state.params != params
        ) {
            return
        }
        _uiState.update { current ->
            current.copy(section = current.section.withCached(rows, fetchedAt, loading = true))
        }
    }

    private fun isGuarded(state: InsightsUiState): Boolean =
        state.kind == InsightsKind.PERFORMANCE && state.filter == null

    companion object {
        private fun defaultStep(kind: InsightsKind): ReportStep = when (kind) {
            InsightsKind.PULSE -> ReportStep.YEARLY
            InsightsKind.PERFORMANCE -> ReportStep.WEEKLY
        }

        fun factory(kind: InsightsKind): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    ?: error("InsightsViewModel requiere Application")
                val app = application as Application
                val container = (app as MajoScrobblerApp).container
                InsightsViewModel(
                    application = app,
                    savedStateHandle = createSavedStateHandle(),
                    kind = kind,
                    repository = container.viewerRepository,
                    profileChanges = container.settingsRepository.activeProfileId,
                )
            }
        }
    }
}

private fun <T> ViewerResult<T>.mapRows(
    transform: (T) -> List<InsightsRow>,
): ViewerResult<List<InsightsRow>> = when (this) {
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
