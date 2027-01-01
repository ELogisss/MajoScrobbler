package dev.elogisss.majoscrobbler.ui.detail

import android.app.Application
import android.util.Base64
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
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.metadata.MetadataFallbackRepository
import dev.elogisss.majoscrobbler.security.AdminEntityService
import dev.elogisss.majoscrobbler.settings.ArtistSeparators
import dev.elogisss.majoscrobbler.settings.splitArtists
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
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerImageRepository
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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

sealed interface DetailImageState {
    data object Loading : DetailImageState
    data class Url(
        val url: String,
        val fromCache: Boolean = false,
        val cacheTag: Int = 0,
    ) : DetailImageState
    data object Placeholder : DetailImageState
    data object Error : DetailImageState
}

/** Tipo de entidad que se asocia o desasocia de un artista. */
enum class ArtistAssociationKind { ALBUM, TRACK }

/** Resultado de búsqueda para asociar/desasociar a un artista. */
data class AdminAssociationCandidate(
    val artists: List<String>,
    val title: String,
    val summary: String? = null,
)

data class AdminAssociationSearchState(
    val kind: ArtistAssociationKind? = null,
    val query: String = "",
    val loading: Boolean = false,
    val results: List<AdminAssociationCandidate> = emptyList(),
    val error: Boolean = false,
)

internal fun albumAssociationCandidates(response: SearchResponse): List<AdminAssociationCandidate> =
    response.albums.mapNotNull { result ->
        val album = result.album
        val title = album.albumtitle.trim()
        if (title.isEmpty()) return@mapNotNull null
        AdminAssociationCandidate(
            artists = album.artists,
            title = title,
            summary = album.displayArtist?.takeIf { it.isNotBlank() }
                ?: album.artists.joinToString(", ").takeIf { it.isNotBlank() },
        )
    }

internal fun trackAssociationCandidates(response: SearchResponse): List<AdminAssociationCandidate> =
    response.tracks.mapNotNull { result ->
        val track = result.track
        val title = track.title.trim()
        if (title.isEmpty()) return@mapNotNull null
        AdminAssociationCandidate(
            artists = track.artists,
            title = title,
            summary = track.artists.joinToString(", ").takeIf { it.isNotBlank() },
        )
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
    val relatedArtistImages: Map<String, ImageResolution> = emptyMap(),
    val relatedAlbumImage: ImageResolution? = null,
)

data class DetailUiState<T>(
    val section: ViewerSection<T> = ViewerSection(loading = true),
    val image: DetailImageState = DetailImageState.Loading,
    val adminAvailable: Boolean = false,
    val adminBusy: Boolean = false,
    val adminMessage: EntityAdminMessage? = null,
    val mergeSucceeded: Boolean = false,
    val adminAssocSearch: AdminAssociationSearchState = AdminAssociationSearchState(),
    val extras: DetailExtrasState = DetailExtrasState(),
)

@OptIn(coil.annotation.ExperimentalCoilApi::class)
private suspend fun invalidateArtistImageCaches(app: Application, id: Long) {
    val container = (app as MajoScrobblerApp).container
    container.viewerImageRepository.invalidate(ImageType.ARTIST, id)
    runCatching {
        val loader = coil.Coil.imageLoader(app)
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
    }
}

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
    suspend fun artistDetail(artist: String): ArtistInfo?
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

    override suspend fun artistDetail(artist: String): ArtistInfo? {
        val result = repository.artistDetail(artist = artist)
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
    private var relatedArtistImageJob: Job? = null
    private var relatedAlbumImageJob: Job? = null
    private var extrasGeneration = 0L
    private var insightsGeneration = 0L
    private var albumIds: Set<Long> = emptySet()
    private var trackIds: Set<Long> = emptySet()
    private var trackRows: Map<Long, ChartTrack> = emptyMap()
    private var recentTracks: Set<Track> = emptySet()
    private var relatedArtistNames: Set<String> = emptySet()
    private var relatedAlbumKey: Pair<List<String>, String>? = null
    private var relatedImageGeneration = 0L
    private val relatedImageSemaphore = Semaphore(MAX_CONCURRENT_RELATED_IMAGES)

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
        relatedArtistImageJob?.cancel()
        relatedAlbumImageJob?.cancel()
        extrasGeneration += 1
        insightsGeneration += 1
        relatedImageGeneration += 1
        write { loadingExtras(it) }
    }

    fun load(forceRefresh: Boolean) {
        extrasJob?.cancel()
        insightsJob?.cancel()
        albumImageJob?.cancel()
        trackImageJob?.cancel()
        recentImageJob?.cancel()
        relatedArtistImageJob?.cancel()
        relatedAlbumImageJob?.cancel()
        val extrasGen = ++extrasGeneration
        val insightsGen = ++insightsGeneration
        relatedImageGeneration += 1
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
            val row = trackRows[id]
            val image = withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                row?.let { resolveTrackCover(it.track, trackId = id, forceRefresh = true) }
                    ?: imageRepository.resolve(ImageType.TRACK, id)
            } ?: ImageResolution.Error
            if (gen != extrasGeneration || id !in trackIds) return@launch
            write { state -> state.copy(topTrackImages = state.topTrackImages + (id to image)) }
        }
    }

    /**
     * Resuelve portadas de artistas relacionados (artistas de una canción/álbum o asociados)
     * con concurrencia limitada; los reintentos reemplazan solo la imagen fallida.
     */
    fun loadRelatedArtistImages(names: List<String>) {
        val clean = names.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        relatedArtistNames = clean.toSet()
        relatedArtistImageJob?.cancel()
        val gen = relatedImageGeneration
        write { state ->
            state.copy(
                relatedArtistImages = state.relatedArtistImages.filterKeys {
                    it in relatedArtistNames
                },
            )
        }
        if (clean.isEmpty()) return
        val existing = read().relatedArtistImages
        val pending = clean.filter { existing[it] !is ImageResolution.Url }
        if (pending.isEmpty()) return
        relatedArtistImageJob = scope.launch {
            coroutineScope {
                pending.forEach { name ->
                    launch {
                        val image = withTimeoutOrNull(
                            ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS,
                        ) {
                            relatedImageSemaphore.withPermit {
                                resolveArtistCover(name)
                            }
                        } ?: ImageResolution.Error
                        if (gen != relatedImageGeneration || name !in relatedArtistNames) {
                            return@launch
                        }
                        write { state ->
                            state.copy(relatedArtistImages = state.relatedArtistImages + (name to image))
                        }
                    }
                }
            }
        }
    }

    fun retryRelatedArtistImage(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val gen = relatedImageGeneration
        write { state -> state.copy(relatedArtistImages = state.relatedArtistImages - clean) }
        scope.launch {
            val image = withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                relatedImageSemaphore.withPermit { resolveArtistCover(clean) }
            } ?: ImageResolution.Error
            if (gen != relatedImageGeneration || clean !in relatedArtistNames) return@launch
            write { state ->
                state.copy(relatedArtistImages = state.relatedArtistImages + (clean to image))
            }
        }
    }

    fun loadRelatedAlbumImage(artists: List<String>, title: String) {
        val cleanArtists = artists.map { it.trim() }.filter { it.isNotEmpty() }
        val cleanTitle = title.trim()
        if (cleanArtists.isEmpty() || cleanTitle.isEmpty()) {
            relatedAlbumKey = null
            relatedAlbumImageJob?.cancel()
            write { state -> state.copy(relatedAlbumImage = null) }
            return
        }
        val key = cleanArtists to cleanTitle
        val previousKey = relatedAlbumKey
        val existing = read().relatedAlbumImage
        relatedAlbumKey = key
        relatedAlbumImageJob?.cancel()
        val gen = relatedImageGeneration
        if (previousKey == key && existing is ImageResolution.Url) return
        write { state -> state.copy(relatedAlbumImage = null) }
        relatedAlbumImageJob = scope.launch {
            val image = withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                resolveAlbumCover(cleanArtists, cleanTitle)
            } ?: ImageResolution.Error
            if (gen != relatedImageGeneration || relatedAlbumKey != key) return@launch
            write { state -> state.copy(relatedAlbumImage = image) }
        }
    }

    fun retryRelatedAlbumImage() {
        val key = relatedAlbumKey ?: return
        val gen = relatedImageGeneration
        relatedAlbumImageJob?.cancel()
        write { state -> state.copy(relatedAlbumImage = null) }
        relatedAlbumImageJob = scope.launch {
            val image = withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                resolveAlbumCover(key.first, key.second, forceMetadataRefresh = true)
            } ?: ImageResolution.Error
            if (gen != relatedImageGeneration || relatedAlbumKey != key) return@launch
            write { state -> state.copy(relatedAlbumImage = image) }
        }
    }

    suspend fun resolveTrackHeaderImage(
        track: Track,
        trackId: Long?,
        forceMetadataRefresh: Boolean = false,
    ): ImageResolution = resolveTrackCover(
        track = track,
        trackId = trackId,
        forceRefresh = forceMetadataRefresh,
    )

    suspend fun resolveAlbumCoverForDetail(
        artists: List<String>,
        title: String,
        forceMetadataRefresh: Boolean = false,
    ): ImageResolution = resolveAlbumCover(artists, title, forceMetadataRefresh)

    private suspend fun resolveArtistCover(name: String): ImageResolution {
        val id = repository.artistDetail(name)?.id?.takeIf { it > 0L }
            ?: return ImageResolution.Placeholder
        return imageRepository.resolve(ImageType.ARTIST, id)
    }

    private suspend fun resolveAlbumCover(
        artists: List<String>,
        title: String,
        forceMetadataRefresh: Boolean = false,
    ): ImageResolution {
        val cleanArtists = artists.map { it.trim() }.filter { it.isNotEmpty() }
        val cleanTitle = title.trim()
        if (cleanArtists.isEmpty() || cleanTitle.isEmpty()) return ImageResolution.Placeholder
        var resolution: ImageResolution = ImageResolution.Placeholder
        val albumId = repository.albumDetail(cleanArtists, cleanTitle)?.id?.takeIf { it > 0L }
        if (albumId != null) {
            resolution = imageRepository.resolve(ImageType.ALBUM, albumId)
            if (resolution is ImageResolution.Url) return resolution
        }
        metadataFallback
            ?.resolveAlbumImage(cleanArtists, cleanTitle, forceRefresh = forceMetadataRefresh)
            ?.let { return it }
        return resolution
    }

    private suspend fun resolveTrackCover(
        track: Track,
        trackId: Long? = null,
        forceRefresh: Boolean = false,
    ): ImageResolution {
        val album = track.album?.takeIf { it.albumtitle.isNotBlank() }
        val albumArtists = album?.artists?.filter { it.isNotBlank() }.orEmpty()
            .ifEmpty { track.artists.filter { it.isNotBlank() } }
        var best: ImageResolution = ImageResolution.Placeholder
        if (album != null && albumArtists.isNotEmpty()) {
            val cover = resolveAlbumCover(albumArtists, album.albumtitle, forceRefresh)
            if (cover is ImageResolution.Url) return cover
            if (cover is ImageResolution.Error) best = cover
        }
        val id = trackId?.takeIf { it > 0L }
            ?: repository.trackDetail(track.artists, track.title)?.id?.takeIf { it > 0L }
        if (id != null) {
            val own = imageRepository.resolve(ImageType.TRACK, id)
            if (own is ImageResolution.Url) return own
            if (own is ImageResolution.Error) best = own
        }
        return best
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
        val normalize: (ChartsAlbumsResponse) -> ChartsAlbumsResponse = { response ->
            if (isArtist) {
                response.copy(list = distinctArtistAlbums(response.list))
            } else {
                response
            }
        }
        val result = repository.chartAlbums(
            query = query,
            forceRefresh = forceRefresh,
            onCached = { cached ->
                if (gen != extrasGeneration) return@chartAlbums
                val cachedValue = normalize(cached.data)
                write { state ->
                    state.copy(
                        albums = state.albums.withCached(
                            value = cachedValue,
                            fetchedAt = cached.fetchedAt,
                            loading = true,
                        ),
                    )
                }
                resolveAlbumImages(cachedValue.list, gen)
            },
        )
        if (gen != extrasGeneration) return
        val normalizedResult = when (result) {
            is ViewerResult.Success -> result.copy(data = normalize(result.data))
            is ViewerResult.Failure -> result.copy(
                cachedData = result.cachedData?.let(normalize),
            )
        }
        write { state -> state.copy(albums = state.albums.withResult(normalizedResult)) }
        val rows = when (normalizedResult) {
            is ViewerResult.Success -> normalizedResult.data.list
            is ViewerResult.Failure -> normalizedResult.cachedData?.list ?: read().albums.data?.list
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
                            relatedImageSemaphore.withPermit {
                                resolveRecentTrackImage(track)
                            }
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

    private suspend fun resolveRecentTrackImage(track: Track): ImageResolution =
        resolveTrackCover(track)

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
        val rowsById = rows.take(10)
            .mapNotNull { row ->
                val id = row.trackId?.takeIf { it in idSet } ?: return@mapNotNull null
                id to row
            }
            .toMap()
        trackRows = rowsById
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
                        val row = rowsById[id]
                        val image = withTimeoutOrNull(
                            ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS,
                        ) {
                            relatedImageSemaphore.withPermit {
                                if (row != null) {
                                    resolveTrackCover(row.track, trackId = id)
                                } else {
                                    imageRepository.resolve(ImageType.TRACK, id)
                                }
                            }
                        } ?: ImageResolution.Error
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

    private companion object {
        const val MAX_CONCURRENT_RELATED_IMAGES = 3
    }
}

private fun ImageResolution.toImageState(cacheTag: Int = 0): DetailImageState = when (this) {
    is ImageResolution.Url -> DetailImageState.Url(url, fromCache = fromCache, cacheTag = cacheTag)
    ImageResolution.Placeholder -> DetailImageState.Placeholder
    ImageResolution.Error -> DetailImageState.Error
}

private fun AdminEntityService.available(): Boolean = isAvailable()

internal fun TrackInfo.normalizedArtistSeparators(separators: ArtistSeparators): TrackInfo = copy(
    track = track.copy(
        artists = splitArtists(track.artists, separators),
        album = track.album?.let { album ->
            album.copy(artists = splitArtists(album.artists, separators))
        },
    ),
)

internal fun AlbumInfo.normalizedArtistSeparators(separators: ArtistSeparators): AlbumInfo = copy(
    album = album.copy(
        artists = splitArtists(album.artists, separators),
    ),
)

internal fun ArtistInfo.normalizedArtistSeparators(separators: ArtistSeparators): ArtistInfo = copy(
    associated = splitArtists(associated, separators),
)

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
    private val invalidateArtistImage: suspend (Long) -> Unit = {},
    private val artistSeparators: suspend () -> ArtistSeparators = { ArtistSeparators() },
) : AndroidViewModel(application) {
    constructor(app: Application, savedStateHandle: SavedStateHandle) : this(
        application = app,
        savedStateHandle = savedStateHandle,
        repository = (app as MajoScrobblerApp).container.viewerRepository,
        imageRepository = (app as MajoScrobblerApp).container.viewerImageRepository,
        entityAdmin = (app as MajoScrobblerApp).container.adminEntityService,
        metadataFallback = (app as MajoScrobblerApp).container.metadataFallbackRepository,
        invalidateArtistImage = { id -> invalidateArtistImageCaches(app, id) },
        artistSeparators = { (app as MajoScrobblerApp).container.settingsRepository.currentArtistSeparators() },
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
    private var imageCacheTag: Int = 0
    private var associationSearchJob: Job? = null
    private var associationSearchEpoch = 0L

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

    fun retryRelatedArtistImage(name: String) {
        extrasLoader.retryRelatedArtistImage(name)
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

    fun onAssociationQueryChange(kind: ArtistAssociationKind, query: String) {
        associationSearchJob?.cancel()
        val epoch = ++associationSearchEpoch
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(adminAssocSearch = AdminAssociationSearchState(kind = kind, query = query))
            }
            return
        }
        _uiState.update {
            it.copy(
                adminAssocSearch = AdminAssociationSearchState(
                    kind = kind,
                    query = query,
                    loading = true,
                ),
            )
        }
        associationSearchJob = viewModelScope.launch {
            delay(ASSOCIATION_SEARCH_DEBOUNCE_MS)
            if (epoch != associationSearchEpoch) return@launch
            val result = try {
                repository.search(query = trimmed, max = ASSOCIATION_SEARCH_MAX)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ViewerResult.Failure(ViewerError.Network)
            }
            if (epoch != associationSearchEpoch) return@launch
            val cached = when (result) {
                is ViewerResult.Success -> result.data
                is ViewerResult.Failure -> result.cachedData
            }
            val candidates = when (kind) {
                ArtistAssociationKind.ALBUM -> cached?.let(::albumAssociationCandidates).orEmpty()
                ArtistAssociationKind.TRACK -> cached?.let(::trackAssociationCandidates).orEmpty()
            }
            _uiState.update {
                it.copy(
                    adminAssocSearch = AdminAssociationSearchState(
                        kind = kind,
                        query = query,
                        loading = false,
                        results = candidates,
                        error = result is ViewerResult.Failure && candidates.isEmpty(),
                    ),
                )
            }
        }
    }

    fun clearAssociationSearch() {
        associationSearchJob?.cancel()
        associationSearchEpoch += 1
        _uiState.update { it.copy(adminAssocSearch = AdminAssociationSearchState()) }
    }

    fun associateAlbum(candidate: AdminAssociationCandidate, remove: Boolean) {
        val sourceId = _uiState.value.section.data?.id
        if (sourceId == null || sourceId <= 0L || candidate.title.isBlank() ||
            _uiState.value.adminBusy
        ) {
            if (sourceId == null || sourceId <= 0L) {
                _uiState.update { it.copy(adminMessage = EntityAdminMessage.InvalidTarget) }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(adminBusy = true, adminMessage = null) }
            val targetId = try {
                when (
                    val result = repository.albumDetail(
                        artists = candidate.artists,
                        title = candidate.title,
                        forceRefresh = true,
                    )
                ) {
                    is ViewerResult.Success -> result.data.id
                    is ViewerResult.Failure -> result.cachedData?.id
                }
            } catch (_: Exception) {
                null
            }?.takeIf { it > 0L }
            if (targetId == null) {
                _uiState.update {
                    it.copy(adminBusy = false, adminMessage = EntityAdminMessage.InvalidTarget)
                }
                return@launch
            }
            val outcome = entityAdmin
                .associateAlbumsToArtist(sourceId, listOf(targetId), remove)
                .toEntityAdminOutcome()
            val successMessage = if (remove) {
                EntityAdminMessage.AlbumDissociated
            } else {
                EntityAdminMessage.AlbumAssociated
            }
            if (outcome is EntityAdminOutcome.Success) {
                cacheInvalidator()
            }
            _uiState.update {
                it.copy(
                    adminBusy = false,
                    adminMessage = outcome.toMessage(successMessage),
                    adminAvailable = entityAdmin.available(),
                    adminAssocSearch = if (outcome is EntityAdminOutcome.Success) {
                        AdminAssociationSearchState()
                    } else {
                        it.adminAssocSearch
                    },
                )
            }
            if (outcome is EntityAdminOutcome.Success) {
                currentImageId = null
                load(forceRefresh = true)
            }
        }
    }

    fun associateTrack(candidate: AdminAssociationCandidate, remove: Boolean) {
        val sourceId = _uiState.value.section.data?.id
        if (sourceId == null || sourceId <= 0L || candidate.title.isBlank() ||
            _uiState.value.adminBusy
        ) {
            if (sourceId == null || sourceId <= 0L) {
                _uiState.update { it.copy(adminMessage = EntityAdminMessage.InvalidTarget) }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(adminBusy = true, adminMessage = null) }
            val targetId = try {
                when (
                    val result = repository.trackDetail(
                        artists = candidate.artists,
                        title = candidate.title,
                        forceRefresh = true,
                    )
                ) {
                    is ViewerResult.Success -> result.data.id
                    is ViewerResult.Failure -> result.cachedData?.id
                }
            } catch (_: Exception) {
                null
            }?.takeIf { it > 0L }
            if (targetId == null) {
                _uiState.update {
                    it.copy(adminBusy = false, adminMessage = EntityAdminMessage.InvalidTarget)
                }
                return@launch
            }
            val outcome = entityAdmin
                .associateTracksToArtist(sourceId, listOf(targetId), remove)
                .toEntityAdminOutcome()
            val successMessage = if (remove) {
                EntityAdminMessage.TrackDissociated
            } else {
                EntityAdminMessage.TrackAssociated
            }
            if (outcome is EntityAdminOutcome.Success) {
                cacheInvalidator()
            }
            _uiState.update {
                it.copy(
                    adminBusy = false,
                    adminMessage = outcome.toMessage(successMessage),
                    adminAvailable = entityAdmin.available(),
                    adminAssocSearch = if (outcome is EntityAdminOutcome.Success) {
                        AdminAssociationSearchState()
                    } else {
                        it.adminAssocSearch
                    },
                )
            }
            if (outcome is EntityAdminOutcome.Success) {
                currentImageId = null
                load(forceRefresh = true)
            }
        }
    }

    fun uploadArtistImage(bytes: ByteArray, mimeType: String?) {
        val data = _uiState.value.section.data
        val id = data?.id
        val name = data?.artist?.trim().orEmpty()
        if (id == null || id <= 0L || name.isEmpty()) {
            _uiState.update { it.copy(adminMessage = EntityAdminMessage.InvalidTarget) }
            return
        }
        if (_uiState.value.adminBusy) return
        if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) {
            _uiState.update { it.copy(adminMessage = EntityAdminMessage.ImageInvalid) }
            return
        }
        val normalizedMime = mimeType
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.startsWith("image/") && it.length > "image/".length }
            ?: "image/jpeg"
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val b64 = "data:$normalizedMime;base64,$encoded"
        viewModelScope.launch {
            _uiState.update { it.copy(adminBusy = true, adminMessage = null) }
            val outcome = entityAdmin.addArtistImage(name, b64).toEntityAdminOutcome()
            if (outcome is EntityAdminOutcome.Success) {
                cacheInvalidator()
                runCatching { invalidateArtistImage(id) }
                imageCacheTag += 1
                currentImageId = null
            }
            _uiState.update {
                it.copy(
                    adminBusy = false,
                    adminMessage = outcome.toMessage(EntityAdminMessage.ImageUploaded),
                    adminAvailable = entityAdmin.available(),
                )
            }
            if (outcome is EntityAdminOutcome.Success) {
                resolveImage(id)
            }
        }
    }

    private fun load(forceRefresh: Boolean) {
        extrasLoader.prepareRefresh()
        viewModelScope.launch {
            _uiState.update { it.copy(section = it.section.copy(loading = true, error = null)) }
            val separators = runCatching { artistSeparators() }.getOrDefault(ArtistSeparators())
            val result = repository.artistDetail(
                artist = artist,
                forceRefresh = forceRefresh,
                onCached = { cached ->
                    val normalized = cached.data.normalizedArtistSeparators(separators)
                    _uiState.update {
                        it.copy(
                            section = it.section.withCached(normalized, cached.fetchedAt, loading = true),
                        )
                    }
                    resolveImage(normalized.id)
                },
            )
            val normalizedResult = when (result) {
                is ViewerResult.Success -> result.copy(
                    data = result.data.normalizedArtistSeparators(separators),
                )
                is ViewerResult.Failure -> result.copy(
                    cachedData = result.cachedData?.normalizedArtistSeparators(separators),
                )
            }
            _uiState.update { it.copy(section = it.section.withResult(normalizedResult)) }
            val data = when (normalizedResult) {
                is ViewerResult.Success -> normalizedResult.data
                is ViewerResult.Failure -> normalizedResult.cachedData ?: _uiState.value.section.data
            }
            if (data != null) {
                resolveImage(data.id)
                extrasLoader.load(forceRefresh = forceRefresh)
                extrasLoader.loadRelatedArtistImages(data.associated)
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
            _uiState.update { it.copy(image = resolution.toImageState(imageCacheTag)) }
        }
    }

    private companion object {
        const val ASSOCIATION_SEARCH_DEBOUNCE_MS = 350L
        const val ASSOCIATION_SEARCH_MAX = 5
        const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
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
    private val artistSeparators: suspend () -> ArtistSeparators = { ArtistSeparators() },
) : AndroidViewModel(application) {
    constructor(application: Application, savedStateHandle: SavedStateHandle) : this(
        application = application,
        savedStateHandle = savedStateHandle,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
        imageRepository = (application as MajoScrobblerApp).container.viewerImageRepository,
        entityAdmin = (application as MajoScrobblerApp).container.adminEntityService,
        metadataFallback = (application as MajoScrobblerApp).container.metadataFallbackRepository,
        artistSeparators = { (application as MajoScrobblerApp).container.settingsRepository.currentArtistSeparators() },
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

    fun retryRelatedArtistImage(name: String) {
        extrasLoader.retryRelatedArtistImage(name)
    }

    fun retryRelatedAlbumImage() {
        extrasLoader.retryRelatedAlbumImage()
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
            val separators = runCatching { artistSeparators() }.getOrDefault(ArtistSeparators())
            val result = repository.trackDetail(
                artists = artists,
                title = title,
                forceRefresh = forceRefresh,
                onCached = { cached ->
                    val normalized = cached.data.normalizedArtistSeparators(separators)
                    _uiState.update {
                        it.copy(
                            section = it.section.withCached(normalized, cached.fetchedAt, loading = true),
                        )
                    }
                    resolveImage(normalized.id, forceMetadataRefresh = forceRefresh)
                },
            )
            val normalizedResult = when (result) {
                is ViewerResult.Success -> result.copy(
                    data = result.data.normalizedArtistSeparators(separators),
                )
                is ViewerResult.Failure -> result.copy(
                    cachedData = result.cachedData?.normalizedArtistSeparators(separators),
                )
            }
            _uiState.update { it.copy(section = it.section.withResult(normalizedResult)) }
            val data = when (normalizedResult) {
                is ViewerResult.Success -> normalizedResult.data
                is ViewerResult.Failure -> normalizedResult.cachedData ?: _uiState.value.section.data
            }
            if (data != null) {
                resolveImage(data.id, forceMetadataRefresh = forceRefresh)
                extrasLoader.load(forceRefresh = forceRefresh)
                extrasLoader.loadRelatedArtistImages(data.track.artists)
                data.track.album?.takeIf { it.albumtitle.isNotBlank() }?.let { album ->
                    extrasLoader.loadRelatedAlbumImage(
                        artists = album.artists.ifEmpty { data.track.artists },
                        title = album.albumtitle,
                    )
                }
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
            val track = _uiState.value.section.data?.track
            val resolution = if (track != null) {
                extrasLoader.resolveTrackHeaderImage(
                    track = track,
                    trackId = id,
                    forceMetadataRefresh = forceMetadataRefresh,
                )
            } else if (id != null && id > 0L) {
                imageRepository.resolve(ImageType.TRACK, id)
            } else {
                ImageResolution.Placeholder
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
    private val artistSeparators: suspend () -> ArtistSeparators = { ArtistSeparators() },
) : AndroidViewModel(application) {
    constructor(application: Application, savedStateHandle: SavedStateHandle) : this(
        application = application,
        savedStateHandle = savedStateHandle,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
        imageRepository = (application as MajoScrobblerApp).container.viewerImageRepository,
        entityAdmin = (application as MajoScrobblerApp).container.adminEntityService,
        metadataFallback = (application as MajoScrobblerApp).container.metadataFallbackRepository,
        artistSeparators = { (application as MajoScrobblerApp).container.settingsRepository.currentArtistSeparators() },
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

    fun retryRelatedArtistImage(name: String) {
        extrasLoader.retryRelatedArtistImage(name)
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
            val separators = runCatching { artistSeparators() }.getOrDefault(ArtistSeparators())
            val result = repository.albumDetail(
                artists = albumArtists,
                title = albumTitle,
                forceRefresh = forceRefresh,
                onCached = { cached ->
                    val normalized = cached.data.normalizedArtistSeparators(separators)
                    _uiState.update {
                        it.copy(
                            section = it.section.withCached(normalized, cached.fetchedAt, loading = true),
                        )
                    }
                    resolveImage(normalized.id, forceMetadataRefresh = forceRefresh)
                },
            )
            val normalizedResult = when (result) {
                is ViewerResult.Success -> result.copy(
                    data = result.data.normalizedArtistSeparators(separators),
                )
                is ViewerResult.Failure -> result.copy(
                    cachedData = result.cachedData?.normalizedArtistSeparators(separators),
                )
            }
            _uiState.update { it.copy(section = it.section.withResult(normalizedResult)) }
            val data = when (normalizedResult) {
                is ViewerResult.Success -> normalizedResult.data
                is ViewerResult.Failure -> normalizedResult.cachedData ?: _uiState.value.section.data
            }
            if (data != null) {
                resolveImage(data.id, forceMetadataRefresh = forceRefresh)
                extrasLoader.load(forceRefresh = forceRefresh)
                extrasLoader.loadRelatedArtistImages(data.album.artists)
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
                val fallback = extrasLoader.resolveAlbumCoverForDetail(
                    artists = albumArtists,
                    title = albumTitle,
                    forceMetadataRefresh = forceMetadataRefresh,
                )
                if (fallback is ImageResolution.Url || resolution !is ImageResolution.Error) {
                    resolution = fallback
                }
            }
            _uiState.update { it.copy(image = resolution.toImageState()) }
        }
    }
}
