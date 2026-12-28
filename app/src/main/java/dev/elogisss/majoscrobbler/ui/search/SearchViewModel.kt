package dev.elogisss.majoscrobbler.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.ImageReference
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaImages
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerImageRepository
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import dev.elogisss.majoscrobbler.viewer.resolveAlbumCoverArt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

/** Estado de la búsqueda global: texto actual y sección con resultados, carga y error. */
data class SearchUiState(
    val query: String = "",
    val section: ViewerSection<SearchResponse>? = null,
    val images: Map<ImageReference, ImageResolution> = emptyMap(),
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
    private val resolveImage: suspend (ImageType, Long) -> ImageResolution = { _, _ ->
        ImageResolution.Placeholder
    },
    private val loadAlbumCover: suspend (List<String>, String) -> ImageResolution? = { _, _ -> null },
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application = application,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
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

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var imageJob: Job? = null
    private var epoch = 0L
    private val imageSemaphore = Semaphore(MAX_CONCURRENT_IMAGES)

    fun onQueryChange(query: String) {
        searchJob?.cancel()
        imageJob?.cancel()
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
        imageJob?.cancel()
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
                    scheduleImages(cached.data, requestEpoch)
                }
            },
        )
        if (requestEpoch != epoch) return
        _uiState.update { state ->
            val section = state.section ?: ViewerSection(loading = true)
            state.copy(section = section.withResult(result))
        }
        when (result) {
            is ViewerResult.Success -> scheduleImages(result.data, requestEpoch)
            is ViewerResult.Failure -> result.cachedData?.let { scheduleImages(it, requestEpoch) }
        }
    }

    private fun scheduleImages(data: SearchResponse, requestEpoch: Long) {
        if (requestEpoch != epoch) return
        val requests = buildList {
            data.artists.forEach { artist ->
                MalojaImages.parseImageReference(artist.image)?.let { ref ->
                    add(
                        SearchImageRequest(
                            ref = ref,
                            albumArtists = emptyList(),
                            albumTitle = "",
                            albumFirst = false,
                        ),
                    )
                }
            }
            data.tracks.forEach { result ->
                val track = result.track
                val album = track.album
                val ref = MalojaImages.parseImageReference(result.image)
                if (ref != null) {
                    add(
                        SearchImageRequest(
                            ref = ref,
                            albumArtists = album?.artists.orEmpty()
                                .ifEmpty { track.artists },
                            albumTitle = album?.albumtitle.orEmpty(),
                            albumFirst = true,
                        ),
                    )
                }
            }
            data.albums.forEach { result ->
                val album = result.album
                MalojaImages.parseImageReference(result.image)?.let { ref ->
                    add(
                        SearchImageRequest(
                            ref = ref,
                            albumArtists = album.artists,
                            albumTitle = album.albumtitle,
                            albumFirst = false,
                        ),
                    )
                }
            }
        }.distinctBy { it.ref }
        imageJob?.cancel()
        if (requests.isEmpty()) {
            _uiState.update { it.copy(images = emptyMap()) }
            return
        }
        imageJob = viewModelScope.launch {
            coroutineScope {
                requests.forEach { request ->
                    launch {
                        val resolution = imageSemaphore.withPermit {
                            resolveSearchImage(request)
                        }
                        if (requestEpoch != epoch) return@launch
                        _uiState.update { state ->
                            state.copy(images = state.images + (request.ref to resolution))
                        }
                    }
                }
            }
        }
    }

    private suspend fun resolveSearchImage(request: SearchImageRequest): ImageResolution {
        val hasAlbum = request.albumArtists.any { it.isNotBlank() } &&
            request.albumTitle.isNotBlank()
        val albumCover = if (hasAlbum) {
            withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                try {
                    loadAlbumCover(request.albumArtists, request.albumTitle)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        } else {
            null
        }
        if (request.albumFirst && albumCover is ImageResolution.Url) return albumCover
        val own = try {
            resolveImage(request.ref.type, request.ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ImageResolution.Error
        }
        if (own is ImageResolution.Url) return own
        if (!request.albumFirst && albumCover is ImageResolution.Url) return albumCover
        return own
    }

    private data class SearchImageRequest(
        val ref: ImageReference,
        val albumArtists: List<String>,
        val albumTitle: String,
        val albumFirst: Boolean,
    )

    private companion object {
        const val MAX_RESULTS = 5
        const val MAX_CONCURRENT_IMAGES = 3
    }
}
