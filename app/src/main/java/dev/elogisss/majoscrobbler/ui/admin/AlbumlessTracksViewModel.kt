package dev.elogisss.majoscrobbler.ui.admin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.ChartTrack
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ChartQuery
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

/** Estado de la herramienta de tracks sin álbum. */
data class AlbumlessTracksUiState(
    val section: ViewerSection<List<ChartTrack>> = ViewerSection(loading = true),
) {
    val count: Int get() = section.data?.size ?: 0
}

/** Lista los tracks sin álbum de los charts de todos los tiempos; no requiere admin. */
class AlbumlessTracksViewModel internal constructor(
    application: Application,
    private val repository: ViewerRepository,
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application = application,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
    )

    private val _uiState = MutableStateFlow(AlbumlessTracksUiState())
    val uiState: StateFlow<AlbumlessTracksUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0L

    init {
        load(forceRefresh = true)
    }

    fun refresh() {
        load(forceRefresh = true)
    }

    fun retry() {
        load(forceRefresh = true)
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
}
