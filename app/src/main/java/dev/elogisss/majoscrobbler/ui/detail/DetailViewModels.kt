package dev.elogisss.majoscrobbler.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartAlbum
import dev.elogisss.majoscrobbler.maloja.ChartTrack
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.PerformanceResponse
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.metadata.MetadataFallbackRepository
import dev.elogisss.majoscrobbler.security.AdminEntityService
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.CachedValue
import dev.elogisss.majoscrobbler.viewer.ChartQuery
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.PerformanceQuery
import dev.elogisss.majoscrobbler.viewer.PulseQuery
import dev.elogisss.majoscrobbler.viewer.ScrobblesQuery
import dev.elogisss.majoscrobbler.viewer.ViewerImageRepository
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface DetailImageState {
    data object Loading : DetailImageState
    data class Url(val url: String, val fromCache: Boolean = false) : DetailImageState
    data object Placeholder : DetailImageState
    data object Error : DetailImageState
}

data class DetailExtrasState(
    val albums: ViewerSection<ChartsAlbumsResponse> = ViewerSection(loading = true),
    val topTracks: ViewerSection<ChartsTracksResponse> = ViewerSection(loading = true),
    val pulse: ViewerSection<PulseResponse> = ViewerSection(loading = true),
    val performance: ViewerSection<PerformanceResponse> = ViewerSection(loading = true),
    val lastScrobbles: ViewerSection<ScrobblesResponse> = ViewerSection(loading = true),
    val insightsPeriod: DetailInsightsPeriod = DetailInsightsPeriod.WEEK,
    val albumImages: Map<Long, ImageResolution> = emptyMap(),
    val topTrackImages: Map<Long, ImageResolution> = emptyMap(),
    val recentImages: Map<Track, ImageResolution> = emptyMap(),
)

data class DetailUiState<T>(
    val section: ViewerSection<T> = ViewerSection(loading = true),
    val image: DetailImageState = DetailImageState.Loading,
    val adminAvailable: Boolean = false,
    val adminBusy: Boolean = false,
    val adminMessage: EntityAdminMessage? = null,
    val mergeSucceeded: Boolean = false,
    val extras: DetailExtrasState = DetailExtrasState(),
)

/** Fuente de las secciones extra de una ficha, inyectable en tests. */
internal interface DetailExtrasRepository {
    suspend fun chartAlbums(
        query: ChartQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<ChartsAlbumsResponse>) -> Unit,
    ): ViewerResult<ChartsAlbumsResponse>

    suspend fun chartTracks(
        query: ChartQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<ChartsTracksResponse>) -> Unit,
    ): ViewerResult<ChartsTracksResponse>

    suspend fun pulse(
        query: PulseQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<PulseResponse>) -> Unit,
    ): ViewerResult<PulseResponse>

    suspend fun performance(
        query: PerformanceQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<PerformanceResponse>) -> Unit,
    ): ViewerResult<PerformanceResponse>

    suspend fun scrobbles(
        query: ScrobblesQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<ScrobblesResponse>) -> Unit,
    ): ViewerResult<ScrobblesResponse>

    suspend fun albumDetail(artists: List<String>, title: String): AlbumInfo?
    suspend fun trackDetail(artists: List<String>, title: String): TrackInfo?
}

private class ViewerDetailExtrasRepository(
    private val repository: ViewerRepository,
) : DetailExtrasRepository {
    override suspend fun chartAlbums(
        query: ChartQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<ChartsAlbumsResponse>) -> Unit,
    ): ViewerResult<ChartsAlbumsResponse> =
        repository.chartAlbums(query, forceRefresh, onCached)

    override suspend fun chartTracks(
        query: ChartQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<ChartsTracksResponse>) -> Unit,
    ): ViewerResult<ChartsTracksResponse> =
        repository.chartTracks(query, forceRefresh, onCached)

    override suspend fun pulse(
        query: PulseQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<PulseResponse>) -> Unit,
    ): ViewerResult<PulseResponse> = repository.pulse(query, forceRefresh, onCached)

    override suspend fun performance(
        query: PerformanceQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<PerformanceResponse>) -> Unit,
    ): ViewerResult<PerformanceResponse> =
        repository.performance(query, forceRefresh, onCached)

    override suspend fun scrobbles(
        query: ScrobblesQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<ScrobblesResponse>) -> Unit,
    ): ViewerResult<ScrobblesResponse> = repository.scrobbles(query, forceRefresh, onCached)

    override suspend fun albumDetail(artists: List<String>, title: String): AlbumInfo? {
        val result = repository.albumDetail(artists = artists, title = title)
        return when (result) {
            is ViewerResult.Success -> result.data
            is ViewerResult.Failure -> result.cachedData
        }
    }

    override suspend fun trackDetail(artists: List<String>, title: String): TrackInfo? {
        val result = repository.trackDetail(artists = artists, title = title)
        return when (result) {
            is ViewerResult.Success -> result.data
            is ViewerResult.Failure -> result.cachedData
        }
    }
}

/**
 * Carga en paralelo las secciones extra de una ficha y aísla sus errores por sección.
 *
 * Mantiene dos trabajos independientes: uno para álbumes/canciones/recientes y otro para
 * Pulse/Performance, de modo que cambiar el periodo solo cancela y recarga Insights. Las
 * generaciones impiden que respuestas antiguas pisen el estado tras un refresco o cambio de
 * periodo. Las imágenes de portada se resuelven después de cada lista y se reintentan por id.
 */
internal class DetailExtrasLoader(
    private val scope: CoroutineScope,
    private val repository: DetailExtrasRepository,
    private val imageRepository: ViewerImageRepository,
    private val isArtist: Boolean,
    private val supportsAlbums: Boolean,
    private val supportsTracks: Boolean,
    private val filter: () -> EntityFilter,
    private val read: () -> DetailExtrasState,
    private val write: ((DetailExtrasState) -> DetailExtrasState) -> Unit,
    private val metadataFallback: MetadataFallbackRepository? = null,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    private var extrasJob: Job? = null
    private var insightsJob: Job? = null
    private var albumImageJob: Job? = null
    private var trackImageJob: Job? = null
    private var recentImageJob: Job? = null
    private var extrasGeneration = 0L
    private var insightsGeneration = 0L
    private var albumIds: Set<Long> = emptySet()
    private var trackIds: Set<Long> = emptySet()
    private var recentTracks: Set<Track> = emptySet()

    private fun loadingExtras(state: DetailExtrasState): DetailExtrasState = state.copy(
        albums = if (supportsAlbums) {
            state.albums.copy(loading = true, error = null)
        } else {
            ViewerSection(loading = false)
        },
        topTracks = if (supportsTracks) {
            state.topTracks.copy(loading = true, error = null)
        } else {
            ViewerSection(loading = false)
        },
        pulse = state.pulse.copy(loading = true, error = null),
        performance = state.performance.copy(loading = true, error = null),
        lastScrobbles = state.lastScrobbles.copy(loading = true, error = null),
    )

    fun prepareRefresh() {
        extrasJob?.cancel()
        insightsJob?.cancel()
        albumImageJob?.cancel()
        trackImageJob?.cancel()
        recentImageJob?.cancel()
        extrasGeneration += 1
        insightsGeneration += 1
        write { loadingExtras(it) }
    }

    fun load(forceRefresh: Boolean) {
        extrasJob?.cancel()
        insightsJob?.cancel()
        albumImageJob?.cancel()
        trackImageJob?.cancel()
        recentImageJob?.cancel()
        val extrasGen = ++extrasGeneration
        val insightsGen = ++insightsGeneration
        val queries = detailExtrasQueries(
            isArtist = isArtist,
            filter = filter(),
            period = read().insightsPeriod,
            today = today(),
        )
        write { loadingExtras(it) }
        extrasJob = scope.launch {
            coroutineScope {
                queries.topAlbums?.let { query ->
                    launch { loadAlbums(query, forceRefresh, extrasGen) }
                }
                queries.topTracks?.let { query ->
                    launch { loadTopTracks(query, forceRefresh, extrasGen) }
                }
                launch { loadLastScrobbles(queries.lastScrobbles, forceRefresh, extrasGen) }
            }
        }
        launchInsights(queries, forceRefresh, insightsGen)
    }

    fun selectPeriod(period: DetailInsightsPeriod) {
        if (read().insightsPeriod == period) return
        insightsJob?.cancel()
        val gen = ++insightsGeneration
        write { state ->
            state.copy(
                insightsPeriod = period,
                pulse = state.pulse.copy(loading = true, error = null),
                performance = state.performance.copy(loading = true, error = null),
            )
        }
        val queries = detailExtrasQueries(
            isArtist = isArtist,
            filter = filter(),
            period = period,
            today = today(),
        )
        launchInsights(queries, forceRefresh = true, gen = gen)
    }

    fun retryAlbumImage(id: Long) {
        if (id <= 0L) return
        val gen = extrasGeneration
        write { state -> state.copy(albumImages = state.albumImages - id) }
        scope.launch {
            val image = withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                imageRepository.resolve(ImageType.ALBUM, id)
            } ?: ImageResolution.Error
            if (gen != extrasGeneration || id !in albumIds) return@launch
            write { state -> state.copy(albumImages = state.albumImages + (id to image)) }
        }
    }

    fun retryTrackImage(id: Long) {
        if (id <= 0L) return
        val gen = extrasGeneration
        write { state ->
            state.copy(topTrackImages = state.topTrackImages - id)
        }
        scope.launch {
            val image = withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                imageRepository.resolve(ImageType.TRACK, id)
            } ?: ImageResolution.Error
            if (gen != extrasGeneration || id !in trackIds) return@launch
            write { state -> state.copy(topTrackImages = state.topTrackImages + (id to image)) }
        }
    }

    private fun launchInsights(
        queries: DetailExtrasQueries,
        forceRefresh: Boolean,
        gen: Long,
    ) {
        insightsJob = scope.launch {
            coroutineScope {
                launch { loadPulse(queries.pulse, forceRefresh, gen) }
                launch { loadPerformance(queries.performance, forceRefresh, gen) }
            }
        }
    }

    private suspend fun loadAlbums(query: ChartQuery, forceRefresh: Boolean, gen: Long) {
        val result = repository.chartAlbums(
            query = query,
            forceRefresh = forceRefresh,
            onCached = { cached ->
                if (gen != extrasGeneration) return@chartAlbums
                write { state ->
                    state.copy(
                        albums = state.albums.withCached(
                            value = cached.data,
                            fetchedAt = cached.fetchedAt,
                            loading = true,
                        ),
                    )
                }
                resolveAlbumImages(cached.data.list, gen)
            },
        )
        if (gen != extrasGeneration) return
        write { state -> state.copy(albums = state.albums.withResult(result)) }
        val rows = when (result) {
            is ViewerResult.Success -> result.data.list
            is ViewerResult.Failure -> result.cachedData?.list ?: read().albums.data?.list
        }
        if (rows != null) resolveAlbumImages(rows, gen)
    }

    private suspend fun loadTopTracks(query: ChartQuery, forceRefresh: Boolean, gen: Long) {
        val result = repository.chartTracks(
            query = query,
            forceRefresh = forceRefresh,
            onCached = { cached ->
                if (gen != extrasGeneration) return@chartTracks
                write { state ->
                    state.copy(
                        topTracks = state.topTracks.withCached(
                            value = cached.data,
                            fetchedAt = cached.fetchedAt,
                            loading = true,
                        ),
                    )
                }
                resolveTrackImages(cached.data.list, gen)
            },
        )
        if (gen != extrasGeneration) return
        write { state -> state.copy(topTracks = state.topTracks.withResult(result)) }
        val rows = when (result) {
            is ViewerResult.Success -> result.data.list
            is ViewerResult.Failure -> result.cachedData?.list ?: read().topTracks.data?.list
        }
        if (rows != null) resolveTrackImages(rows, gen)
    }

    private suspend fun loadPulse(query: PulseQuery, forceRefresh: Boolean, gen: Long) {
        val result = repository.pulse(
            query = query,
            forceRefresh = forceRefresh,
            onCached = { cached ->
                if (gen != insightsGeneration) return@pulse
                write { state ->
                    state.copy(
                        pulse = state.pulse.withCached(
                            value = cached.data,
                            fetchedAt = cached.fetchedAt,
                            loading = true,
                        ),
                    )
                }
            },
        )
        if (gen != insightsGeneration) return
        write { state -> state.copy(pulse = state.pulse.withResult(result)) }
    }

    private suspend fun loadPerformance(query: PerformanceQuery, forceRefresh: Boolean, gen: Long) {
        val result = repository.performance(
            query = query,
            forceRefresh = forceRefresh,
            onCached = { cached ->
                if (gen != insightsGeneration) return@performance
                write { state ->
                    state.copy(
                        performance = state.performance.withCached(
                            value = cached.data,
                            fetchedAt = cached.fetchedAt,
                            loading = true,
                        ),
                    )
                }
            },
        )
        if (gen != insightsGeneration) return
        write { state -> state.copy(performance = state.performance.withResult(result)) }
    }

    private suspend fun loadLastScrobbles(query: ScrobblesQuery, forceRefresh: Boolean, gen: Long) {
        val result = repository.scrobbles(
            query = query,
            forceRefresh = forceRefresh,
            onCached = { cached ->
                if (gen != extrasGeneration) return@scrobbles
                write { state ->
                    state.copy(
                        lastScrobbles = state.lastScrobbles.withCached(
                            value = cached.data,
                            fetchedAt = cached.fetchedAt,
                            loading = true,
                        ),
                    )
                }
                resolveRecentScrobbleImages(cached.data.list, gen)
            },
        )
        if (gen != extrasGeneration) return
        write { state -> state.copy(lastScrobbles = state.lastScrobbles.withResult(result)) }
        val rows = when (result) {
            is ViewerResult.Success -> result.data.list
            is ViewerResult.Failure -> result.cachedData?.list ?: read().lastScrobbles.data?.list
        }
        if (rows != null) resolveRecentScrobbleImages(rows, gen)
    }

    private fun resolveRecentScrobbleImages(rows: List<Scrobble>, gen: Long) {
        if (gen != extrasGeneration) return
        val tracks = rows.take(16)
            .map { it.track }
            .filter { it.title.isNotBlank() && it.artists.isNotEmpty() }
            .distinct()
        recentTracks = tracks.toSet()
        recentImageJob?.cancel()
        write { state ->
            state.copy(recentImages = state.recentImages.filterKeys { it in recentTracks })
        }
        if (tracks.isEmpty()) return
        val existing = read().recentImages
        val pending = tracks.filter { existing[it] !is ImageResolution.Url }
        if (pending.isEmpty()) return
        recentImageJob = scope.launch {
            coroutineScope {
                pending.forEach { track ->
                    launch {
                        val image = withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                            resolveRecentTrackImage(track)
                        } ?: ImageResolution.Error
                        if (gen != extrasGeneration) return@launch
                        write { state ->
                            if (track !in recentTracks) {
                                state
                            } else {
                                state.copy(recentImages = state.recentImages + (track to image))
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun resolveRecentTrackImage(track: Track): ImageResolution {
        val album = track.album?.takeIf {
            it.albumtitle.isNotBlank() && it.artists.isNotEmpty()
        }
        val albumId = album?.let { repository.albumDetail(it.artists, it.albumtitle)?.id }
            ?.takeIf { it > 0L }
        if (albumId != null) {
            val image = imageRepository.resolve(ImageType.ALBUM, albumId)
            if (image is ImageResolution.Url) return image
        }
        if (album != null) {
            metadataFallback?.resolveAlbumImage(album.artists, album.albumtitle)?.let { return it }
        }
        val trackId = repository.trackDetail(track.artists, track.title)?.id?.takeIf { it > 0L }
        if (trackId != null) return imageRepository.resolve(ImageType.TRACK, trackId)
        return ImageResolution.Placeholder
    }

    private fun resolveAlbumImages(rows: List<ChartAlbum>, gen: Long) {
        if (gen != extrasGeneration) return
        val ids = rows.take(10)
            .mapNotNull { it.albumId?.takeIf { id -> id > 0L } }
            .distinct()
        val idSet = ids.toSet()
        val fallbacks = rows.take(10)
            .mapNotNull { row ->
                val id = row.albumId?.takeIf { it in idSet } ?: return@mapNotNull null
                val title = row.album.albumtitle.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                if (row.album.artists.isEmpty()) null else id to (row.album.artists to title)
            }
            .toMap()
        albumIds = idSet
        albumImageJob?.cancel()
        write { state ->
            state.copy(albumImages = state.albumImages.filterKeys { it in albumIds })
        }
        if (ids.isEmpty()) return
        val existing = read().albumImages
        val pending = ids.filter { existing[it] !is ImageResolution.Url }
        if (pending.isEmpty()) return
        albumImageJob = scope.launch {
            coroutineScope {
                pending.forEach { id ->
                    launch {
                        var image = withTimeoutOrNull(
                            ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS,
                        ) {
                            imageRepository.resolve(ImageType.ALBUM, id)
                        } ?: ImageResolution.Error
                        if (image !is ImageResolution.Url) {
                            val album = fallbacks[id]
                            if (album != null) {
                                metadataFallback?.resolveAlbumImage(album.first, album.second)?.let {
                                    image = it
                                }
                            }
                        }
                        if (gen != extrasGeneration) return@launch
                        write { state ->
                            if (id !in albumIds) {
                                state
                            } else {
                                state.copy(albumImages = state.albumImages + (id to image))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun resolveTrackImages(rows: List<ChartTrack>, gen: Long) {
        if (gen != extrasGeneration) return
        val ids = rows.take(10)
            .mapNotNull { it.trackId?.takeIf { id -> id > 0L } }
            .distinct()
        val idSet = ids.toSet()
        val fallbacks = rows.take(10)
            .mapNotNull { row ->
                val id = row.trackId?.takeIf { it in idSet } ?: return@mapNotNull null
                val album = row.track.album?.takeIf { it.albumtitle.isNotBlank() }
                    ?: return@mapNotNull null
                val artists = album.artists.ifEmpty { row.track.artists }
                if (artists.isEmpty()) null else id to (artists to album.albumtitle)
            }
            .toMap()
        trackIds = idSet
        trackImageJob?.cancel()
        write { state ->
            state.copy(topTrackImages = state.topTrackImages.filterKeys { it in trackIds })
        }
        if (ids.isEmpty()) return
        val existing = read().topTrackImages
        val pending = ids.filter { existing[it] !is ImageResolution.Url }
        if (pending.isEmpty()) return
        trackImageJob = scope.launch {
            coroutineScope {
                pending.forEach { id ->
                    launch {
                        var image = withTimeoutOrNull(
                            ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS,
                        ) {
                            imageRepository.resolve(ImageType.TRACK, id)
                        } ?: ImageResolution.Error
                        if (image !is ImageResolution.Url) {
                            val album = fallbacks[id]
                            if (album != null) {
                                val albumId = repository.albumDetail(album.first, album.second)
                                    ?.id?.takeIf { it > 0L }
                                if (albumId != null) {
                                    val cover = withTimeoutOrNull(
                                        ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS,
                                    ) {
                                        imageRepository.resolve(ImageType.ALBUM, albumId)
                                    }
                                    if (cover is ImageResolution.Url) image = cover
                                }
                                if (image !is ImageResolution.Url) {
                                    metadataFallback
                                        ?.resolveAlbumImage(album.first, album.second)
                                        ?.let { image = it }
                                }
                            }
                        }
                        if (gen != extrasGeneration) return@launch
                        write { state ->
                            if (id !in trackIds) {
                                state
                            } else {
                                state.copy(topTrackImages = state.topTrackImages + (id to image))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun ImageResolution.toImageState(): DetailImageState = when (this) {
    is ImageResolution.Url -> DetailImageState.Url(url, fromCache = fromCache)
    ImageResolution.Placeholder -> DetailImageState.Placeholder
    ImageResolution.Error -> DetailImageState.Error
}

private fun AdminEntityService.available(): Boolean = isAvailable()

class ArtistDetailViewModel internal constructor(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val repository: ViewerRepository,
    private val imageRepository: ViewerImageRepository,
    private val entityAdmin: AdminEntityService,
    extrasRepository: DetailExtrasRepository = ViewerDetailExtrasRepository(repository),
    private val metadataFallback: MetadataFallbackRepository? = null,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val cacheInvalidator: suspend () -> Unit = {
        (application as MajoScrobblerApp).container.viewerCache.invalidateData()
    },
) : AndroidViewModel(application) {
    constructor(application: Application, savedStateHandle: SavedStateHandle) : this(
        application = application,
        savedStateHandle = savedStateHandle,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
        imageRepository = (application as MajoScrobblerApp).container.viewerImageRepository,
        entityAdmin = (application as MajoScrobblerApp).container.adminEntityService,
        metadataFallback = (application as MajoScrobblerApp).container.metadataFallbackRepository,
    )

    private var artist: String = savedStateHandle.get<String>("artist").orEmpty()

    private val _uiState = MutableStateFlow(DetailUiState<ArtistInfo>())
    val uiState: StateFlow<DetailUiState<ArtistInfo>> = _uiState.asStateFlow()

    private val extrasLoader = DetailExtrasLoader(
        scope = viewModelScope,
        repository = extrasRepository,
        imageRepository = imageRepository,
        isArtist = true,
        supportsAlbums = true,
        supportsTracks = true,
        filter = { EntityFilter.Artist(artist) },
        read = { _uiState.value.extras },
        write = { transform -> _uiState.update { it.copy(extras = transform(it.extras)) } },
        metadataFallback = metadataFallback,
        today = today,
    )

    private var imageJob: Job? = null
    private var currentImageId: Long? = null

    init {
        refreshAdminAvailability()
        refresh()
    }

    fun refreshAdminAvailability() {
        _uiState.update { it.copy(adminAvailable = entityAdmin.available()) }
    }

    fun clearAdminMessage() {
        _uiState.update { it.copy(adminMessage = null) }
    }

    fun refresh() {
        currentImageId = null
        load(forceRefresh = true)
    }

    fun selectInsightsPeriod(period: DetailInsightsPeriod) {
        extrasLoader.selectPeriod(period)
    }

    fun retryAlbumImage(id: Long) {
        extrasLoader.retryAlbumImage(id)
    }

    fun retryTrackImage(id: Long) {
        extrasLoader.retryTrackImage(id)
    }

    fun retryImage() {
        val id = currentImageId
        currentImageId = null
        resolveImage(id)
    }

    fun renameEntity(newName: String) {
        val name = newName.trim()
        val id = _uiState.value.section.data?.id
        if (name.isEmpty() || id == null || id <= 0L) {
            _uiState.update { it.copy(adminMessage = EntityAdminMessage.InvalidTarget) }
            return
        }
        if (_uiState.value.adminBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(adminBusy = true, adminMessage = null) }
            val outcome = entityAdmin.editArtist(id, name).toEntityAdminOutcome()
            if (outcome is EntityAdminOutcome.Success) {
                cacheInvalidator()
                artist = name
                currentImageId = null
                load(forceRefresh = true)
            }
            _uiState.update {
                it.copy(
                    adminBusy = false,
                    adminMessage = outcome.toMessage(EntityAdminMessage.Renamed),
                    adminAvailable = entityAdmin.available(),
                )
            }
        }
    }

    fun mergeEntity(targetName: String) {
        val name = targetName.trim()
        val sourceId = _uiState.value.section.data?.id
        if (name.isEmpty() || sourceId == null || sourceId <= 0L) {
            _uiState.update { it.copy(adminMessage = EntityAdminMessage.InvalidTarget) }
            return
        }
        if (_uiState.value.adminBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(adminBusy = true, adminMessage = null) }
            val target = repository.artistDetail(artist = name, forceRefresh = true)
            val targetId = (target as? ViewerResult.Success)?.data?.id
            if (targetId == null || targetId <= 0L) {
                _uiState.update {
                    it.copy(adminBusy = false, adminMessage = EntityAdminMessage.InvalidTarget)
                }
                return@launch
            }
            if (targetId == sourceId) {
                _uiState.update {
                    it.copy(adminBusy = false, adminMessage = EntityAdminMessage.SameTarget)
                }
                return@launch
            }
            val outcome = entityAdmin
                .mergeArtists(targetId = targetId, sourceIds = listOf(sourceId))
                .toEntityAdminOutcome()
            if (outcome is EntityAdminOutcome.Success) {
                cacheInvalidator()
            }
            _uiState.update {
                it.copy(
                    adminBusy = false,
                    adminMessage = outcome.toMessage(EntityAdminMessage.Merged),
                    adminAvailable = entityAdmin.available(),
                    mergeSucceeded = outcome is EntityAdminOutcome.Success,
                )
            }
        }
    }

    private fun load(forceRefresh: Boolean) {
        extrasLoader.prepareRefresh()
        viewModelScope.launch {
            _uiState.update { it.copy(section = it.section.copy(loading = true, error = null)) }
            val result = repository.artistDetail(
                artist = artist,
                forceRefresh = forceRefresh,
                onCached = { cached ->
                    _uiState.update {
                        it.copy(
                            section = it.section.withCached(cached.data, cached.fetchedAt, loading = true),
                        )
                    }
                    resolveImage(cached.data.id)
                },
            )
            _uiState.update { it.copy(section = it.section.withResult(result)) }
            val data = when (result) {
                is ViewerResult.Success -> result.data
                is ViewerResult.Failure -> result.cachedData ?: _uiState.value.section.data
            }
            if (data != null) {
                resolveImage(data.id)
                extrasLoader.load(forceRefresh = forceRefresh)
            }
        }
    }

    private fun resolveImage(id: Long?) {
        if (id == currentImageId) return
        currentImageId = id
        imageJob?.cancel()
        if (id == null || id <= 0L) {
            _uiState.update { it.copy(image = DetailImageState.Placeholder) }
            return
        }
        _uiState.update { state ->
            state.copy(
                image = if (state.image is DetailImageState.Url) state.image else DetailImageState.Loading,
            )
        }
        imageJob = viewModelScope.launch {
            val resolution = imageRepository.resolve(ImageType.ARTIST, id)
            _uiState.update { it.copy(image = resolution.toImageState()) }
        }
    }
}

class TrackDetailViewModel internal constructor(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val repository: ViewerRepository,
    private val imageRepository: ViewerImageRepository,
    private val entityAdmin: AdminEntityService,
    extrasRepository: DetailExtrasRepository = ViewerDetailExtrasRepository(repository),
    private val metadataFallback: MetadataFallbackRepository? = null,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val cacheInvalidator: suspend () -> Unit = {
        (application as MajoScrobblerApp).container.viewerCache.invalidateData()
    },
) : AndroidViewModel(application) {
    constructor(application: Application, savedStateHandle: SavedStateHandle) : this(
        application = application,
        savedStateHandle = savedStateHandle,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
        imageRepository = (application as MajoScrobblerApp).container.viewerImageRepository,
        entityAdmin = (application as MajoScrobblerApp).container.adminEntityService,
        metadataFallback = (application as MajoScrobblerApp).container.metadataFallbackRepository,
    )

    private var artists: List<String> =
        DetailRoutes.parseArtists(savedStateHandle.get<String>("artists").orEmpty())
    private var title: String = savedStateHandle.get<String>("title").orEmpty()

    private val _uiState = MutableStateFlow(
        DetailUiState<TrackInfo>(
            extras = DetailExtrasState(
                albums = ViewerSection(loading = false),
                topTracks = ViewerSection(loading = false),
            ),
        ),
    )
    val uiState: StateFlow<DetailUiState<TrackInfo>> = _uiState.asStateFlow()

    private val extrasLoader = DetailExtrasLoader(
        scope = viewModelScope,
        repository = extrasRepository,
        imageRepository = imageRepository,
        isArtist = false,
        supportsAlbums = false,
        supportsTracks = false,
        filter = { EntityFilter.Track(artists = artists, title = title) },
        read = { _uiState.value.extras },
        write = { transform -> _uiState.update { it.copy(extras = transform(it.extras)) } },
        metadataFallback = metadataFallback,
        today = today,
    )

    private var imageJob: Job? = null
    private var currentImageId: Long? = null

    init {
        refreshAdminAvailability()
        refresh()
    }

    fun refreshAdminAvailability() {
        _uiState.update { it.copy(adminAvailable = entityAdmin.available()) }
    }

    fun clearAdminMessage() {
        _uiState.update { it.copy(adminMessage = null) }
    }

    fun refresh() {
        currentImageId = null
        load(forceRefresh = true)
    }

    fun selectInsightsPeriod(period: DetailInsightsPeriod) {
        extrasLoader.selectPeriod(period)
    }

    fun retryImage() {
        val id = currentImageId
        currentImageId = null
        resolveImage(id, forceMetadataRefresh = true)
    }

    fun renameEntity(newTitle: String) {
        val updated = newTitle.trim()
        val id = _uiState.value.section.data?.id
        if (updated.isEmpty() || id == null || id <= 0L) {
            _uiState.update { it.copy(adminMessage = EntityAdminMessage.InvalidTarget) }
            return
        }
        if (_uiState.value.adminBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(adminBusy = true, adminMessage = null) }
            val outcome = entityAdmin.editTrack(id, updated).toEntityAdminOutcome()
            if (outcome is EntityAdminOutcome.Success) {
                cacheInvalidator()
                title = updated
                currentImageId = null
                load(forceRefresh = true)
            }
            _uiState.update {
                it.copy(
                    adminBusy = false,
                    adminMessage = outcome.toMessage(EntityAdminMessage.Renamed),
                    adminAvailable = entityAdmin.available(),
                )
            }
        }
    }

    fun mergeEntity(targetArtists: List<String>, targetTitle: String) {
        val cleanArtists = targetArtists.map { it.trim() }.filter { it.isNotEmpty() }
        val cleanTitle = targetTitle.trim()
        val sourceId = _uiState.value.section.data?.id
        if (cleanArtists.isEmpty() || cleanTitle.isEmpty() || sourceId == null || sourceId <= 0L) {
            _uiState.update { it.copy(adminMessage = EntityAdminMessage.InvalidTarget) }
            return
        }
        if (_uiState.value.adminBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(adminBusy = true, adminMessage = null) }
            val target = repository.trackDetail(
                artists = cleanArtists,
                title = cleanTitle,
                forceRefresh = true,
            )
            val targetId = (target as? ViewerResult.Success)?.data?.id
            if (targetId == null || targetId <= 0L) {
                _uiState.update {
                    it.copy(adminBusy = false, adminMessage = EntityAdminMessage.InvalidTarget)
                }
                return@launch
            }
            if (targetId == sourceId) {
                _uiState.update {
                    it.copy(adminBusy = false, adminMessage = EntityAdminMessage.SameTarget)
                }
                return@launch
            }
            val outcome = entityAdmin
                .mergeTracks(targetId = targetId, sourceIds = listOf(sourceId))
                .toEntityAdminOutcome()
            if (outcome is EntityAdminOutcome.Success) {
                cacheInvalidator()
            }
            _uiState.update {
                it.copy(
                    adminBusy = false,
                    adminMessage = outcome.toMessage(EntityAdminMessage.Merged),
                    adminAvailable = entityAdmin.available(),
                    mergeSucceeded = outcome is EntityAdminOutcome.Success,
                )
            }
        }
    }

    private fun load(forceRefresh: Boolean) {
        extrasLoader.prepareRefresh()
        viewModelScope.launch {
            _uiState.update { it.copy(section = it.section.copy(loading = true, error = null)) }
            val result = repository.trackDetail(
                artists = artists,
                title = title,
                forceRefresh = forceRefresh,
                onCached = { cached ->
                    _uiState.update {
                        it.copy(
                            section = it.section.withCached(cached.data, cached.fetchedAt, loading = true),
                        )
                    }
                    resolveImage(cached.data.id, forceMetadataRefresh = forceRefresh)
                },
            )
            _uiState.update { it.copy(section = it.section.withResult(result)) }
            val data = when (result) {
                is ViewerResult.Success -> result.data
                is ViewerResult.Failure -> result.cachedData ?: _uiState.value.section.data
            }
            if (data != null) {
                resolveImage(data.id, forceMetadataRefresh = forceRefresh)
                extrasLoader.load(forceRefresh = forceRefresh)
            }
        }
    }

    private fun resolveImage(id: Long?, forceMetadataRefresh: Boolean = false) {
        if (id == currentImageId) return
        currentImageId = id
        imageJob?.cancel()
        _uiState.update { state ->
            state.copy(
                image = if (state.image is DetailImageState.Url) state.image else DetailImageState.Loading,
            )
        }
        imageJob = viewModelScope.launch {
            var resolution = if (id != null && id > 0L) {
                imageRepository.resolve(ImageType.TRACK, id)
            } else {
                ImageResolution.Placeholder
            }
            if (resolution !is ImageResolution.Url) {
                // Maloja suele no tener imagen propia del track: usa la portada de su álbum.
                val track = _uiState.value.section.data?.track
                val rawAlbum = track?.album?.takeIf { it.albumtitle.isNotBlank() }
                val fallbackArtists = rawAlbum?.artists?.ifEmpty { track.artists }.orEmpty()
                val album = rawAlbum?.takeIf { fallbackArtists.isNotEmpty() }
                val albumResolution = album?.let { resolved ->
                    val albumId = when (
                        val result = repository.albumDetail(fallbackArtists, resolved.albumtitle)
                    ) {
                        is ViewerResult.Success -> result.data.id
                        is ViewerResult.Failure -> result.cachedData?.id
                    }?.takeIf { it > 0L }
                    albumId?.let { imageRepository.resolve(ImageType.ALBUM, it) }
                }
                if (albumResolution is ImageResolution.Url) {
                    resolution = albumResolution
                } else if (album != null) {
                    metadataFallback?.resolveAlbumImage(
                        fallbackArtists,
                        album.albumtitle,
                        forceRefresh = forceMetadataRefresh,
                    )?.let { resolution = it }
                }
            }
            _uiState.update { it.copy(image = resolution.toImageState()) }
        }
    }
}

class AlbumDetailViewModel internal constructor(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val repository: ViewerRepository,
    private val imageRepository: ViewerImageRepository,
    private val entityAdmin: AdminEntityService,
    extrasRepository: DetailExtrasRepository = ViewerDetailExtrasRepository(repository),
    private val metadataFallback: MetadataFallbackRepository? = null,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val cacheInvalidator: suspend () -> Unit = {
        (application as MajoScrobblerApp).container.viewerCache.invalidateData()
    },
) : AndroidViewModel(application) {
    constructor(application: Application, savedStateHandle: SavedStateHandle) : this(
        application = application,
        savedStateHandle = savedStateHandle,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
        imageRepository = (application as MajoScrobblerApp).container.viewerImageRepository,
        entityAdmin = (application as MajoScrobblerApp).container.adminEntityService,
        metadataFallback = (application as MajoScrobblerApp).container.metadataFallbackRepository,
    )

    private var albumArtists: List<String> =
        DetailRoutes.parseArtists(savedStateHandle.get<String>("albumArtists").orEmpty())
    private var albumTitle: String = savedStateHandle.get<String>("albumTitle").orEmpty()

    private val _uiState = MutableStateFlow(
        DetailUiState<AlbumInfo>(
            extras = DetailExtrasState(
                albums = ViewerSection(loading = false),
                topTracks = ViewerSection(loading = true),
            ),
        ),
    )
    val uiState: StateFlow<DetailUiState<AlbumInfo>> = _uiState.asStateFlow()

    private val extrasLoader = DetailExtrasLoader(
        scope = viewModelScope,
        repository = extrasRepository,
        imageRepository = imageRepository,
        isArtist = false,
        supportsAlbums = false,
        supportsTracks = true,
        filter = { EntityFilter.Album(artists = albumArtists, title = albumTitle) },
        read = { _uiState.value.extras },
        write = { transform -> _uiState.update { it.copy(extras = transform(it.extras)) } },
        metadataFallback = metadataFallback,
        today = today,
    )

    private var imageJob: Job? = null
    private var currentImageId: Long? = null

    init {
        refreshAdminAvailability()
        refresh()
    }

    fun refreshAdminAvailability() {
        _uiState.update { it.copy(adminAvailable = entityAdmin.available()) }
    }

    fun clearAdminMessage() {
        _uiState.update { it.copy(adminMessage = null) }
    }

    fun refresh() {
        currentImageId = null
        load(forceRefresh = true)
    }

    fun selectInsightsPeriod(period: DetailInsightsPeriod) {
        extrasLoader.selectPeriod(period)
    }

    fun retryTrackImage(id: Long) {
        extrasLoader.retryTrackImage(id)
    }

    fun retryImage() {
        val id = currentImageId
        currentImageId = null
        resolveImage(id, forceMetadataRefresh = true)
    }

    fun renameEntity(newTitle: String) {
        val updated = newTitle.trim()
        val id = _uiState.value.section.data?.id
        if (updated.isEmpty() || id == null || id <= 0L) {
            _uiState.update { it.copy(adminMessage = EntityAdminMessage.InvalidTarget) }
            return
        }
        if (_uiState.value.adminBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(adminBusy = true, adminMessage = null) }
            val outcome = entityAdmin.editAlbum(id, updated).toEntityAdminOutcome()
            if (outcome is EntityAdminOutcome.Success) {
                cacheInvalidator()
                albumTitle = updated
                currentImageId = null
                load(forceRefresh = true)
            }
            _uiState.update {
                it.copy(
                    adminBusy = false,
                    adminMessage = outcome.toMessage(EntityAdminMessage.Renamed),
                    adminAvailable = entityAdmin.available(),
                )
            }
        }
    }

    fun mergeEntity(targetArtists: List<String>, targetAlbumTitle: String) {
        val cleanArtists = targetArtists.map { it.trim() }.filter { it.isNotEmpty() }
        val cleanTitle = targetAlbumTitle.trim()
        val sourceId = _uiState.value.section.data?.id
        if (cleanArtists.isEmpty() || cleanTitle.isEmpty() || sourceId == null || sourceId <= 0L) {
            _uiState.update { it.copy(adminMessage = EntityAdminMessage.InvalidTarget) }
            return
        }
        if (_uiState.value.adminBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(adminBusy = true, adminMessage = null) }
            val target = repository.albumDetail(
                artists = cleanArtists,
                title = cleanTitle,
                forceRefresh = true,
            )
            val targetId = (target as? ViewerResult.Success)?.data?.id
            if (targetId == null || targetId <= 0L) {
                _uiState.update {
                    it.copy(adminBusy = false, adminMessage = EntityAdminMessage.InvalidTarget)
                }
                return@launch
            }
            if (targetId == sourceId) {
                _uiState.update {
                    it.copy(adminBusy = false, adminMessage = EntityAdminMessage.SameTarget)
                }
                return@launch
            }
            val outcome = entityAdmin
                .mergeAlbums(targetId = targetId, sourceIds = listOf(sourceId))
                .toEntityAdminOutcome()
            if (outcome is EntityAdminOutcome.Success) {
                cacheInvalidator()
            }
            _uiState.update {
                it.copy(
                    adminBusy = false,
                    adminMessage = outcome.toMessage(EntityAdminMessage.Merged),
                    adminAvailable = entityAdmin.available(),
                    mergeSucceeded = outcome is EntityAdminOutcome.Success,
                )
            }
        }
    }

    private fun load(forceRefresh: Boolean) {
        extrasLoader.prepareRefresh()
        viewModelScope.launch {
            _uiState.update { it.copy(section = it.section.copy(loading = true, error = null)) }
            val result = repository.albumDetail(
                artists = albumArtists,
                title = albumTitle,
                forceRefresh = forceRefresh,
                onCached = { cached ->
                    _uiState.update {
                        it.copy(
                            section = it.section.withCached(cached.data, cached.fetchedAt, loading = true),
                        )
                    }
                    resolveImage(cached.data.id, forceMetadataRefresh = forceRefresh)
                },
            )
            _uiState.update { it.copy(section = it.section.withResult(result)) }
            val data = when (result) {
                is ViewerResult.Success -> result.data
                is ViewerResult.Failure -> result.cachedData ?: _uiState.value.section.data
            }
            if (data != null) {
                resolveImage(data.id, forceMetadataRefresh = forceRefresh)
                extrasLoader.load(forceRefresh = forceRefresh)
            }
        }
    }

    private fun resolveImage(id: Long?, forceMetadataRefresh: Boolean = false) {
        if (id == currentImageId) return
        currentImageId = id
        imageJob?.cancel()
        _uiState.update { state ->
            state.copy(
                image = if (state.image is DetailImageState.Url) state.image else DetailImageState.Loading,
            )
        }
        imageJob = viewModelScope.launch {
            var resolution = if (id != null && id > 0L) {
                imageRepository.resolve(ImageType.ALBUM, id)
            } else {
                ImageResolution.Placeholder
            }
            if (resolution !is ImageResolution.Url) {
                metadataFallback?.resolveAlbumImage(
                    albumArtists,
                    albumTitle,
                    forceRefresh = forceMetadataRefresh,
                )?.let { resolution = it }
            }
            _uiState.update { it.copy(image = resolution.toImageState()) }
        }
    }
}
