package dev.elogisss.majoscrobbler.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado de la búsqueda global: texto actual y sección con resultados, carga y error. */
data class SearchUiState(
    val query: String = "",
    val section: ViewerSection<SearchResponse>? = null,
) {
    val results: SearchResponse? get() = section?.data
    val loading: Boolean get() = section?.loading == true
    val error: ViewerError? get() = section?.error
}

/**
 * Búsqueda global con debounce de un segundo y protección contra respuestas obsoletas.
 *
 * Cada cambio de consulta cancela el trabajo anterior e incrementa la generación; solo la
 * respuesta de la generación vigente se aplica al estado.
 */
class SearchViewModel internal constructor(
    application: Application,
    private val repository: ViewerRepository,
    private val debounceMs: Long = 1000L,
    private val minChars: Int = 1,
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application = application,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
    )

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var epoch = 0L

    fun onQueryChange(query: String) {
        searchJob?.cancel()
        val trimmed = query.trim()
        val requestEpoch = ++epoch
        if (trimmed.length < minChars) {
            searchJob = null
            _uiState.value = SearchUiState(query = query, section = null)
            return
        }
        _uiState.value = SearchUiState(
            query = query,
            section = ViewerSection(loading = true),
        )
        searchJob = viewModelScope.launch {
            delay(debounceMs)
            load(query = trimmed, requestEpoch = requestEpoch, forceRefresh = false)
        }
    }

    fun retry() {
        searchJob?.cancel()
        val query = _uiState.value.query.trim()
        if (query.length < minChars) return
        val requestEpoch = ++epoch
        _uiState.update { state ->
            state.copy(section = ViewerSection(loading = true, data = state.section?.data))
        }
        searchJob = viewModelScope.launch {
            load(query = query, requestEpoch = requestEpoch, forceRefresh = true)
        }
    }

    private suspend fun load(query: String, requestEpoch: Long, forceRefresh: Boolean) {
        val result = repository.search(
            query = query,
            max = MAX_RESULTS,
            forceRefresh = forceRefresh,
            onCached = { cached ->
                if (requestEpoch == epoch) {
                    _uiState.update { state ->
                        val section = state.section ?: ViewerSection()
                        state.copy(
                            section = section.withCached(
                                value = cached.data,
                                fetchedAt = cached.fetchedAt,
                                loading = true,
                            ),
                        )
                    }
                }
            },
        )
        if (requestEpoch != epoch) return
        _uiState.update { state ->
            val section = state.section ?: ViewerSection(loading = true)
            state.copy(section = section.withResult(result))
        }
    }

    private companion object {
        const val MAX_RESULTS = 5
    }
}
