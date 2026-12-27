package dev.elogisss.majoscrobbler.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.metadata.MetadataFallbackRepository
import dev.elogisss.majoscrobbler.send.ScrobbleSender
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ChartQuery
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.PulseQuery
import dev.elogisss.majoscrobbler.viewer.ScrobblesQuery
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerImageRepository
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class HomeUiState(
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val pendingCountLoaded: Boolean = false,
    val showAuthWarning: Boolean = false,
    val showProxyAuthWarning: Boolean = false,
    val pulse: ViewerSection<PulseResponse> = ViewerSection(loading = true),
    val topArtists: ViewerSection<ChartsArtistsResponse> = ViewerSection(loading = true),
    val topTracks: ViewerSection<ChartsTracksResponse> = ViewerSection(loading = true),
    val topAlbums: ViewerSection<ChartsAlbumsResponse> = ViewerSection(loading = true),
    val recentScrobbles: ViewerSection<ScrobblesResponse> = ViewerSection(loading = true),
    val refreshing: Boolean = false,
    val pulsePeriod: HomePulsePeriod = HomePulsePeriod.MONTH,
    val topPeriod: ChartPeriod = ChartPeriod.WEEK,
    val topArtistImages: Map<Long, ImageResolution> = emptyMap(),
    val topTrackImages: Map<Long, ImageResolution> = emptyMap(),
    val topAlbumImages: Map<Long, ImageResolution> = emptyMap(),
    val recentImages: Map<Track, ImageResolution> = emptyMap(),
    val scrobbleCounts: Map<ChartPeriod, Int> = emptyMap(),
    val countsLoading: Boolean = false,
) {
    val queueCount: Int get() = pendingCount + failedCount
    val anyLoading: Boolean
        get() = pulse.loading ||
            topArtists.loading ||
            topTracks.loading ||
            topAlbums.loading ||
            recentScrobbles.loading
    val anyOffline: Boolean
        get() = pulse.offline ||
            topArtists.offline ||
            topTracks.offline ||
            topAlbums.offline ||
            recentScrobbles.offline
    val hasAnyData: Boolean
        get() = pulse.hasData ||
            topArtists.hasData ||
            topTracks.hasData ||
            topAlbums.hasData ||
            recentScrobbles.hasData
    val firstError: ViewerError?
        get() = pulse.error
            ?: topArtists.error
            ?: topTracks.error
            ?: topAlbums.error
            ?: recentScrobbles.error
    val hasCachedError: Boolean
        get() = hasAnyData && firstError != null && !anyOffline
}

class HomeViewModel internal constructor(
    application: Application,
    private val repository: ViewerRepository,
    pendingQueue: Flow<List<PendingScrobble>>,
    private val loadPulsePeriod: suspend () -> String,
    private val savePulsePeriod: suspend (String) -> Unit,
    private val loadTopPeriod: suspend () -> String = { DEFAULT_TOP_PERIOD },
    private val saveTopPeriod: suspend (String) -> Unit = {},
    private val loadArtistImage: suspend (ImageType, Long?) -> ImageResolution,
    private val profileChanges: Flow<String> = emptyFlow(),
    private val loadAlbumImage: suspend (List<String>, String) -> ImageResolution? = { _, _ -> null },
    private val loadRecentImage: suspend (Track) -> ImageResolution = {
        ImageResolution.Placeholder
    },
    private val metadataFallback: MetadataFallbackRepository? = null,
    private val today: () -> LocalDate = { LocalDate.now() },
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application = application,
        repository = (application as MajoScrobblerApp).container.viewerRepository,
        pendingQueue = (application as MajoScrobblerApp).container.pendingScrobbleDao.observeQueue(),
        loadPulsePeriod = {
            (application as MajoScrobblerApp).container.settingsRepository.homePulsePeriod.first()
        },
        savePulsePeriod = {
            (application as MajoScrobblerApp).container.settingsRepository.setHomePulsePeriod(it)
        },
        loadTopPeriod = {
            (application as MajoScrobblerApp).container.settingsRepository.homeTopPeriod.first()
        },
        saveTopPeriod = {
            (application as MajoScrobblerApp).container.settingsRepository.setHomeTopPeriod(it)
        },
        loadArtistImage = { type, id ->
            (application as MajoScrobblerApp).container.viewerImageRepository.resolve(type, id)
        },
        profileChanges = (application as MajoScrobblerApp).container.settingsRepository.activeProfileId,
        loadAlbumImage = { artists, title ->
            val container = (application as MajoScrobblerApp).container
            val albumId = when (val result = container.viewerRepository.albumDetail(artists, title)) {
                is ViewerResult.Success -> result.data.id
                is ViewerResult.Failure -> result.cachedData?.id
            }?.takeIf { it > 0L }
            albumId?.let { container.viewerImageRepository.resolve(ImageType.ALBUM, it) }
        },
        loadRecentImage = { track ->
            val container = (application as MajoScrobblerApp).container
            val album = track.album?.takeIf {
                it.albumtitle.isNotBlank() && it.artists.isNotEmpty()
            }
            val albumId = album?.let {
                when (val result = container.viewerRepository.albumDetail(it.artists, it.albumtitle)) {
                    is ViewerResult.Success -> result.data.id
                    is ViewerResult.Failure -> result.cachedData?.id
                }
            }?.takeIf { it > 0L }
            val albumImage = albumId?.let {
                container.viewerImageRepository.resolve(ImageType.ALBUM, it)
            }
            if (albumImage is ImageResolution.Url) {
                albumImage
            } else {
                val trackId = when (
                    val result = container.viewerRepository.trackDetail(
                        track.artists,
                        track.title,
                    )
                ) {
                    is ViewerResult.Success -> result.data.id
                    is ViewerResult.Failure -> result.cachedData?.id
                }?.takeIf { it > 0L }
                trackId?.let { container.viewerImageRepository.resolve(ImageType.TRACK, it) }
                    ?: albumImage
                    ?: ImageResolution.Placeholder
            }
        },
        metadataFallback = (application as MajoScrobblerApp).container.metadataFallbackRepository,
    )

    private val content = MutableStateFlow(HomeUiState())
    private var refreshJob: Job? = null
    private var pulseJob: Job? = null
    private var topJob: Job? = null
    private var recentImageJob: Job? = null
    private var recentTracks: Set<Track> = emptySet()
    private val imageJobs = mutableMapOf<ImageType, Job?>()
    private val resolvedImageIds = mutableMapOf<ImageType, List<Long>>()
    private val failedImageIds = mutableMapOf<ImageType, Set<Long>>()
    private val albumFallbacksByType = mutableMapOf<ImageType, Map<Long, Pair<List<String>, String>>>()
    private var profileEpoch = 0L

    val uiState: StateFlow<HomeUiState> = combine(
        pendingQueue,
        content,
    ) { queue, viewer ->
        viewer.copy(
            pendingCount = queue.count { it.status == ScrobbleStatus.PENDING },
            failedCount = queue.count { it.status == ScrobbleStatus.FAILED },
            pendingCountLoaded = true,
            showAuthWarning = queue.any {
                it.status == ScrobbleStatus.PENDING && it.lastError == ScrobbleSender.REASON_AUTH
            },
            showProxyAuthWarning = queue.any {
                it.status == ScrobbleStatus.PENDING && it.lastError == ScrobbleSender.REASON_PROXY_AUTH
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    init {
        viewModelScope.launch {
            val savedPulse = loadPulsePeriod()
            val period = HomePulsePeriod.fromName(savedPulse)
            val savedTop = loadTopPeriod()
            val topPeriod = ChartPeriod.entries.firstOrNull { it.name == savedTop }
                ?: ChartPeriod.WEEK
            content.update { it.copy(pulsePeriod = period, topPeriod = topPeriod) }
            refresh()
        }
        viewModelScope.launch {
            profileChanges.drop(1).distinctUntilChanged().collect {
                onProfileChanged()
            }
        }
    }

    private suspend fun onProfileChanged() {
        profileEpoch += 1
        refreshJob?.cancel()
        pulseJob?.cancel()
        topJob?.cancel()
        recentImageJob?.cancel()
        recentTracks = emptySet()
        imageJobs.values.toList().forEach { it?.cancel() }
        imageJobs.clear()
        resolvedImageIds.clear()
        failedImageIds.clear()
        albumFallbacksByType.clear()
        val period = content.value.pulsePeriod
        val topPeriod = content.value.topPeriod
        content.value = HomeUiState(pulsePeriod = period, topPeriod = topPeriod)
        repository.clearCache()
        refresh()
    }

    fun selectPulsePeriod(period: HomePulsePeriod) {
        if (content.value.pulsePeriod == period) return
        content.update {
            it.copy(pulsePeriod = period, pulse = ViewerSection(loading = true))
        }
        viewModelScope.launch { savePulsePeriod(period.name) }
        pulseJob?.cancel()
        pulseJob = viewModelScope.launch {
            content.update { state ->
                if (state.pulsePeriod != period) return@update state
                state.copy(pulse = state.pulse.copy(loading = true, error = null))
            }
            loadPulse(period)
        }
    }

    fun selectTopPeriod(period: ChartPeriod) {
        if (content.value.topPeriod == period) return
        content.update { state ->
            state.copy(
                topPeriod = period,
                topArtists = state.topArtists.copy(loading = true, error = null),
                topTracks = state.topTracks.copy(loading = true, error = null),
                topAlbums = state.topAlbums.copy(loading = true, error = null),
            )
        }
        viewModelScope.launch { saveTopPeriod(period.name) }
        topJob?.cancel()
        val epoch = profileEpoch
        topJob = viewModelScope.launch {
            coroutineScope {
                launch { loadTopArtists(epoch) }
                launch { loadTopTracks(epoch) }
                launch { loadTopAlbums(epoch) }
            }
        }
    }

    private var refreshGeneration = 0L

    fun refresh() {
        refreshJob?.cancel()
        pulseJob?.cancel()
        topJob?.cancel()
        val epoch = profileEpoch
        val generation = ++refreshGeneration
        refreshJob = viewModelScope.launch {
            val period = content.value.pulsePeriod
            content.update { state ->
                state.copy(
                    refreshing = true,
                    pulse = state.pulse.copy(loading = true, error = null),
                    topArtists = state.topArtists.copy(loading = true, error = null),
                    topTracks = state.topTracks.copy(loading = true, error = null),
                    topAlbums = state.topAlbums.copy(loading = true, error = null),
                    recentScrobbles = state.recentScrobbles.copy(loading = true, error = null),
                    countsLoading = true,
                )
            }
            try {
                coroutineScope {
                    launch { loadPulse(period, epoch) }
                    launch { loadTopArtists(epoch) }
                    launch { loadTopTracks(epoch) }
                    launch { loadTopAlbums(epoch) }
                    launch { loadRecentScrobbles(epoch) }
                    launch { loadScrobbleCounts(epoch, generation) }
                }
            } finally {
                if (epoch == profileEpoch && generation == refreshGeneration) {
                    content.update { it.copy(refreshing = false) }
                }
            }
        }
    }

    private suspend fun loadPulse(period: HomePulsePeriod, epoch: Long = profileEpoch) {
        val now = today()
        val result = repository.pulse(
            query = PulseQuery(
                from = period.since(now),
                step = period.apiStep,
                trail = 1,
            ),
            forceRefresh = true,
            onCached = { cached ->
                content.update { state ->
                    if (epoch != profileEpoch || state.pulsePeriod != period) return@update state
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
        content.update { state ->
            if (epoch != profileEpoch || state.pulsePeriod != period) return@update state
            state.copy(pulse = state.pulse.withResult(result))
        }
    }

    private suspend fun loadTopArtists(epoch: Long = profileEpoch) {
        val period = content.value.topPeriod
        val result = repository.chartArtists(
            query = ChartQuery(inRange = period.apiRange),
            forceRefresh = true,
            onCached = { cached ->
                if (epoch != profileEpoch || content.value.topPeriod != period) {
                    return@chartArtists
                }
                content.update { state ->
                    if (state.topPeriod != period) return@update state
                    state.copy(
                        topArtists = state.topArtists.withCached(
                            value = cached.data,
                            fetchedAt = cached.fetchedAt,
                            loading = true,
                        ),
                    )
                }
                resolveImages(
                    ImageType.ARTIST,
                    cached.data.list.take(5).mapNotNull { it.artistId?.takeIf { id -> id > 0L } },
                    epoch,
                )
            },
        )
        if (epoch != profileEpoch || content.value.topPeriod != period) return
        content.update { state ->
            if (state.topPeriod != period) return@update state
            state.copy(topArtists = state.topArtists.withResult(result))
        }
        val artists = when (result) {
            is ViewerResult.Success -> result.data.list
            is ViewerResult.Failure -> result.cachedData?.list
        }
        if (artists != null) {
            resolveImages(
                ImageType.ARTIST,
                artists.take(5).mapNotNull { it.artistId?.takeIf { id -> id > 0L } },
                epoch,
            )
        }
    }

    private suspend fun loadTopTracks(epoch: Long = profileEpoch) {
        val period = content.value.topPeriod
        val result = repository.chartTracks(
            query = ChartQuery(inRange = period.apiRange),
            forceRefresh = true,
            onCached = { cached ->
                if (epoch != profileEpoch || content.value.topPeriod != period) {
                    return@chartTracks
                }
                content.update { state ->
                    if (state.topPeriod != period) return@update state
                    state.copy(
                        topTracks = state.topTracks.withCached(
                            value = cached.data,
                            fetchedAt = cached.fetchedAt,
                            loading = true,
                        ),
                    )
                }
                resolveImages(
                    ImageType.TRACK,
                    cached.data.list.take(5).mapNotNull { it.trackId?.takeIf { id -> id > 0L } },
                    epoch,
                    albumFallbacks(cached.data.list),
                )
            },
        )
        if (epoch != profileEpoch || content.value.topPeriod != period) return
        content.update { state ->
            if (state.topPeriod != period) return@update state
            state.copy(topTracks = state.topTracks.withResult(result))
        }
        val tracks = when (result) {
            is ViewerResult.Success -> result.data.list
            is ViewerResult.Failure -> result.cachedData?.list
        }
        if (tracks != null) {
            resolveImages(
                ImageType.TRACK,
                tracks.take(5).mapNotNull { it.trackId?.takeIf { id -> id > 0L } },
                epoch,
                albumFallbacks(tracks),
            )
        }
    }

    /** Álbum de cada track del top para usar su portada si Maloja no tiene imagen del track. */
    private fun albumFallbacks(
        tracks: List<dev.elogisss.majoscrobbler.maloja.ChartTrack>,
    ): Map<Long, Pair<List<String>, String>> = tracks
        .mapNotNull { chartTrack ->
            val id = chartTrack.trackId?.takeIf { it > 0L } ?: return@mapNotNull null
            val album = chartTrack.track.album?.takeIf { it.albumtitle.isNotBlank() }
                ?: return@mapNotNull null
            val artists = album.artists.ifEmpty { chartTrack.track.artists }
            if (artists.isEmpty()) null else id to (artists to album.albumtitle)
        }
        .toMap()

    private suspend fun loadTopAlbums(epoch: Long = profileEpoch) {
        val period = content.value.topPeriod
        val result = repository.chartAlbums(
            query = ChartQuery(inRange = period.apiRange),
            forceRefresh = true,
            onCached = { cached ->
                if (epoch != profileEpoch || content.value.topPeriod != period) {
                    return@chartAlbums
                }
                content.update { state ->
                    if (state.topPeriod != period) return@update state
                    state.copy(
                        topAlbums = state.topAlbums.withCached(
                            value = cached.data,
                            fetchedAt = cached.fetchedAt,
                            loading = true,
                        ),
                    )
                }
                resolveImages(
                    ImageType.ALBUM,
                    cached.data.list.take(5).mapNotNull { it.albumId?.takeIf { id -> id > 0L } },
                    epoch,
                    albumFallbacksFromAlbums(cached.data.list),
                )
            },
        )
        if (epoch != profileEpoch || content.value.topPeriod != period) return
        content.update { state ->
            if (state.topPeriod != period) return@update state
            state.copy(topAlbums = state.topAlbums.withResult(result))
        }
        val albums = when (result) {
            is ViewerResult.Success -> result.data.list
            is ViewerResult.Failure -> result.cachedData?.list
        }
        if (albums != null) {
            resolveImages(
                ImageType.ALBUM,
                albums.take(5).mapNotNull { it.albumId?.takeIf { id -> id > 0L } },
                epoch,
                albumFallbacksFromAlbums(albums),
            )
        }
    }

    private fun albumFallbacksFromAlbums(
        albums: List<dev.elogisss.majoscrobbler.maloja.ChartAlbum>,
    ): Map<Long, Pair<List<String>, String>> = albums
        .mapNotNull { chartAlbum ->
            val id = chartAlbum.albumId?.takeIf { it > 0L } ?: return@mapNotNull null
            val title = chartAlbum.album.albumtitle.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val artists = chartAlbum.album.artists
            if (artists.isEmpty()) null else id to (artists to title)
        }
        .toMap()

    private fun imagesFor(type: ImageType): Map<Long, ImageResolution> = when (type) {
        ImageType.ARTIST -> content.value.topArtistImages
        ImageType.TRACK -> content.value.topTrackImages
        ImageType.ALBUM -> content.value.topAlbumImages
    }

    private fun updateImages(
        type: ImageType,
        transform: (Map<Long, ImageResolution>) -> Map<Long, ImageResolution>,
    ) {
        content.update { state ->
            when (type) {
                ImageType.ARTIST -> state.copy(topArtistImages = transform(state.topArtistImages))
                ImageType.TRACK -> state.copy(topTrackImages = transform(state.topTrackImages))
                ImageType.ALBUM -> state.copy(topAlbumImages = transform(state.topAlbumImages))
            }
        }
    }

    private fun resolveImages(
        type: ImageType,
        ids: List<Long>,
        epoch: Long = profileEpoch,
        albumFallbacks: Map<Long, Pair<List<String>, String>> = emptyMap(),
    ) {
        if (epoch != profileEpoch) return
        if (ids.isEmpty()) {
            imageJobs[type]?.cancel()
            imageJobs[type] = null
            resolvedImageIds[type] = emptyList()
            failedImageIds[type] = emptySet()
            updateImages(type) { emptyMap() }
            return
        }
        albumFallbacksByType[type] = albumFallbacks
        val existing = imagesFor(type)
        val allResolvedUrls = ids.all { existing[it] is ImageResolution.Url }
        if (ids == resolvedImageIds[type] && failedImageIds[type].orEmpty().isEmpty() &&
            allResolvedUrls
        ) {
            return
        }
        resolvedImageIds[type] = ids
        failedImageIds[type] = emptySet()
        val idSet = ids.toSet()
        updateImages(type) { current ->
            if (current.keys.all { it in idSet }) current else current.filterKeys { it in idSet }
        }
        imageJobs[type]?.cancel()
        imageJobs[type] = viewModelScope.launch {
            coroutineScope {
                ids.forEach { id ->
                    launch {
                        val cached = existing[id]?.takeIf { it !is ImageResolution.Error }
                        var image = cached ?: withTimeoutOrNull(
                            ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS,
                        ) {
                            loadArtistImage(type, id)
                        } ?: ImageResolution.Error
                        if (image !is ImageResolution.Url) {
                            val album = albumFallbacks[id]
                            if (album != null) {
                                val (artists, title) = album
                                val fallback = withTimeoutOrNull(
                                    ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS,
                                ) {
                                    loadAlbumImage(artists, title)
                                }
                                if (fallback is ImageResolution.Url) {
                                    image = fallback
                                } else {
                                    metadataFallback
                                        ?.resolveAlbumImage(artists, title)
                                        ?.let { image = it }
                                }
                            }
                        }
                        if (epoch != profileEpoch) return@launch
                        if (image is ImageResolution.Error) {
                            failedImageIds[type] = failedImageIds[type].orEmpty() + id
                        } else {
                            failedImageIds[type] = failedImageIds[type].orEmpty() - id
                        }
                        // Cada imagen se publica en cuanto llega; una lenta no retiene al resto.
                        updateImages(type) { it + (id to image) }
                    }
                }
            }
        }
    }

    private fun retryImage(type: ImageType, id: Long) {
        if (id <= 0L) return
        val epoch = profileEpoch
        failedImageIds[type] = failedImageIds[type].orEmpty() - id
        updateImages(type) { it - id }
        viewModelScope.launch {
            var image = withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                loadArtistImage(type, id)
            } ?: ImageResolution.Error
            if (image !is ImageResolution.Url) {
                val album = albumFallbacksByType[type]?.get(id)
                if (album != null) {
                    val (artists, title) = album
                    val fallback = withTimeoutOrNull(
                        ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS,
                    ) {
                        loadAlbumImage(artists, title)
                    }
                    if (fallback is ImageResolution.Url) {
                        image = fallback
                    } else {
                        metadataFallback?.resolveAlbumImage(artists, title, forceRefresh = true)
                            ?.let { image = it }
                    }
                }
            }
            if (epoch != profileEpoch) return@launch
            if (image is ImageResolution.Error) {
                failedImageIds[type] = failedImageIds[type].orEmpty() + id
            }
            updateImages(type) { it + (id to image) }
        }
    }

    /** Reintenta una sola imagen fallida desde la UI (sin esperar al pull-to-refresh). */
    fun retryArtistImage(id: Long) = retryImage(ImageType.ARTIST, id)

    fun retryTrackImage(id: Long) = retryImage(ImageType.TRACK, id)

    fun retryAlbumImage(id: Long) = retryImage(ImageType.ALBUM, id)

    private suspend fun loadRecentScrobbles(epoch: Long = profileEpoch) {
        val result = repository.homeScrobbles(
            forceRefresh = true,
            onCached = { cached ->
                if (epoch != profileEpoch) return@homeScrobbles
                content.update { state ->
                    state.copy(
                        recentScrobbles = state.recentScrobbles.withCached(
                            value = cached.data,
                            fetchedAt = cached.fetchedAt,
                            loading = true,
                        ),
                    )
                }
                resolveRecentImages(cached.data.list, epoch)
            },
        )
        if (epoch != profileEpoch) return
        content.update { state ->
            state.copy(recentScrobbles = state.recentScrobbles.withResult(result))
        }
        val rows = when (result) {
            is ViewerResult.Success -> result.data.list
            is ViewerResult.Failure -> result.cachedData?.list
        }
        if (rows != null) resolveRecentImages(rows, epoch)
    }

    private fun resolveRecentImages(rows: List<Scrobble>, epoch: Long = profileEpoch) {
        if (epoch != profileEpoch) return
        val tracks = rows.take(ViewerRepository.HOME_SCROBBLES_LIMIT)
            .map { it.track }
            .filter { it.title.isNotBlank() && it.artists.isNotEmpty() }
            .distinct()
        recentTracks = tracks.toSet()
        recentImageJob?.cancel()
        content.update { state ->
            state.copy(recentImages = state.recentImages.filterKeys { it in recentTracks })
        }
        if (tracks.isEmpty()) return
        val existing = content.value.recentImages
        val pending = tracks.filter { existing[it] !is ImageResolution.Url }
        if (pending.isEmpty()) return
        recentImageJob = viewModelScope.launch {
            coroutineScope {
                pending.forEach { track ->
                    launch {
                        var image = withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                            loadRecentImage(track)
                        } ?: ImageResolution.Error
                        if (image !is ImageResolution.Url) {
                            val album = track.album?.takeIf { it.albumtitle.isNotBlank() }
                            if (album != null) {
                                metadataFallback?.resolveAlbumImage(
                                    album.artists.ifEmpty { track.artists },
                                    album.albumtitle,
                                )?.let { image = it }
                            }
                        }
                        if (epoch != profileEpoch) return@launch
                        content.update { state ->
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

    private suspend fun loadScrobbleCounts(
        epoch: Long = profileEpoch,
        generation: Long = refreshGeneration,
    ) {
        if (epoch != profileEpoch) return
        try {
            coroutineScope {
                ChartPeriod.entries.forEach { period ->
                    launch {
                        val result = repository.numScrobbles(
                            query = ScrobblesQuery(inRange = period.apiRange),
                            forceRefresh = true,
                            onCached = { cached ->
                                if (epoch != profileEpoch || generation != refreshGeneration) {
                                    return@numScrobbles
                                }
                                content.update { state ->
                                    state.copy(
                                        scrobbleCounts = state.scrobbleCounts +
                                            (period to cached.data.amount),
                                    )
                                }
                            },
                        )
                        if (epoch != profileEpoch || generation != refreshGeneration) {
                            return@launch
                        }
                        if (result is ViewerResult.Success) {
                            content.update { state ->
                                state.copy(
                                    scrobbleCounts = state.scrobbleCounts +
                                        (period to result.data.amount),
                                )
                            }
                        }
                    }
                }
            }
        } finally {
            if (epoch == profileEpoch && generation == refreshGeneration) {
                content.update { it.copy(countsLoading = false) }
            }
        }
    }

    private companion object {
        const val DEFAULT_TOP_PERIOD = "WEEK"
    }
}
