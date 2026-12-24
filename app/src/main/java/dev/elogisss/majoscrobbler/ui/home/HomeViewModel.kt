package dev.elogisss.majoscrobbler.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import dev.elogisss.majoscrobbler.maloja.ChartArtist
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.send.ScrobbleSender
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerImageRepository
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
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
    val recentScrobbles: ViewerSection<ScrobblesResponse> = ViewerSection(loading = true),
    val refreshing: Boolean = false,
    val pulsePeriod: HomePulsePeriod = HomePulsePeriod.MONTH,
    val topArtistImages: Map<Long, ImageResolution> = emptyMap(),
) {
    val queueCount: Int get() = pendingCount + failedCount
    val anyLoading: Boolean get() = pulse.loading || topArtists.loading || recentScrobbles.loading
    val anyOffline: Boolean get() = pulse.offline || topArtists.offline || recentScrobbles.offline
    val hasAnyData: Boolean get() = pulse.hasData || topArtists.hasData || recentScrobbles.hasData
    val firstError: ViewerError?
        get() = pulse.error ?: topArtists.error ?: recentScrobbles.error
    val hasCachedError: Boolean
        get() = hasAnyData && firstError != null && !anyOffline
}

class HomeViewModel internal constructor(
    application: Application,
    private val repository: ViewerRepository,
    pendingQueue: Flow<List<PendingScrobble>>,
    private val loadPulsePeriod: suspend () -> String,
    private val savePulsePeriod: suspend (String) -> Unit,
    private val loadArtistImage: suspend (ImageType, Long?) -> ImageResolution,
    private val profileChanges: Flow<String> = emptyFlow(),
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
        loadArtistImage = { type, id ->
            (application as MajoScrobblerApp).container.viewerImageRepository.resolve(type, id)
        },
        profileChanges = (application as MajoScrobblerApp).container.settingsRepository.activeProfileId,
    )

    private val content = MutableStateFlow(HomeUiState())
    private var refreshJob: Job? = null
    private var pulseJob: Job? = null
    private var artistImagesJob: Job? = null
    private var resolvedArtistIds: List<Long>? = null
    private var failedArtistIds: Set<Long> = emptySet()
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
            val saved = loadPulsePeriod()
            val period = HomePulsePeriod.fromName(saved)
            if (period != content.value.pulsePeriod) {
                content.update { it.copy(pulsePeriod = period) }
            }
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
        artistImagesJob?.cancel()
        resolvedArtistIds = null
        failedArtistIds = emptySet()
        val period = content.value.pulsePeriod
        content.value = HomeUiState(pulsePeriod = period)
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

    private var refreshGeneration = 0L

    fun refresh() {
        refreshJob?.cancel()
        pulseJob?.cancel()
        val epoch = profileEpoch
        val generation = ++refreshGeneration
        refreshJob = viewModelScope.launch {
            val period = content.value.pulsePeriod
            content.update { state ->
                state.copy(
                    refreshing = true,
                    pulse = state.pulse.copy(loading = true, error = null),
                    topArtists = state.topArtists.copy(loading = true, error = null),
                    recentScrobbles = state.recentScrobbles.copy(loading = true, error = null),
                )
            }
            try {
                coroutineScope {
                    launch { loadPulse(period, epoch) }
                    launch { loadTopArtists(epoch) }
                    launch { loadRecentScrobbles(epoch) }
                }
            } finally {
                if (epoch == profileEpoch && generation == refreshGeneration) {
                    content.update { it.copy(refreshing = false) }
                }
            }
        }
    }

    private suspend fun loadPulse(period: HomePulsePeriod, epoch: Long = profileEpoch) {
        val result = repository.pulse(
            inRange = period.apiRange,
            step = period.apiStep,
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
        val result = repository.homeTopArtists(
            forceRefresh = true,
            onCached = { cached ->
                if (epoch != profileEpoch) return@homeTopArtists
                content.update { state ->
                    state.copy(
                        topArtists = state.topArtists.withCached(
                            value = cached.data,
                            fetchedAt = cached.fetchedAt,
                            loading = true,
                        ),
                    )
                }
                resolveArtistImages(cached.data.list, epoch)
            },
        )
        if (epoch != profileEpoch) return
        content.update { state ->
            state.copy(topArtists = state.topArtists.withResult(result))
        }
        val artists = when (result) {
            is dev.elogisss.majoscrobbler.viewer.ViewerResult.Success -> result.data.list
            is dev.elogisss.majoscrobbler.viewer.ViewerResult.Failure -> result.cachedData?.list
        }
        if (artists != null) resolveArtistImages(artists, epoch)
    }

    private fun resolveArtistImages(
        artists: List<ChartArtist>,
        epoch: Long = profileEpoch,
    ) {
        if (epoch != profileEpoch) return
        val ids = artists.take(5).mapNotNull { it.artistId?.takeIf { id -> id > 0L } }
        if (ids.isEmpty()) {
            artistImagesJob?.cancel()
            resolvedArtistIds = emptyList()
            failedArtistIds = emptySet()
            content.update { it.copy(topArtistImages = emptyMap()) }
            return
        }
        if (ids == resolvedArtistIds && failedArtistIds.isEmpty()) return
        resolvedArtistIds = ids
        failedArtistIds = emptySet()
        val idSet = ids.toSet()
        content.update { state ->
            if (state.topArtistImages.keys.all { it in idSet }) {
                state
            } else {
                state.copy(topArtistImages = state.topArtistImages.filterKeys { it in idSet })
            }
        }
        val existing = content.value.topArtistImages
        artistImagesJob?.cancel()
        artistImagesJob = viewModelScope.launch {
            coroutineScope {
                ids.forEach { id ->
                    launch {
                        val cached = existing[id]?.takeIf { it !is ImageResolution.Error }
                        val image = cached ?: withTimeoutOrNull(
                            ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS,
                        ) {
                            loadArtistImage(ImageType.ARTIST, id)
                        } ?: ImageResolution.Error
                        if (epoch != profileEpoch) return@launch
                        if (image is ImageResolution.Error) {
                            failedArtistIds = failedArtistIds + id
                        } else {
                            failedArtistIds = failedArtistIds - id
                        }
                        // Cada imagen se publica en cuanto llega; una lenta no retiene al resto.
                        content.update { state ->
                            state.copy(topArtistImages = state.topArtistImages + (id to image))
                        }
                    }
                }
            }
        }
    }

    /** Reintenta una sola imagen fallida desde la UI (sin esperar al pull-to-refresh). */
    fun retryArtistImage(id: Long) {
        if (id <= 0L) return
        val epoch = profileEpoch
        failedArtistIds = failedArtistIds - id
        content.update { state ->
            state.copy(topArtistImages = state.topArtistImages - id)
        }
        viewModelScope.launch {
            val image = withTimeoutOrNull(ViewerImageRepository.DEFAULT_RESOLVE_TIMEOUT_MS) {
                loadArtistImage(ImageType.ARTIST, id)
            } ?: ImageResolution.Error
            if (epoch != profileEpoch) return@launch
            if (image is ImageResolution.Error) {
                failedArtistIds = failedArtistIds + id
            }
            content.update { state ->
                state.copy(topArtistImages = state.topArtistImages + (id to image))
            }
        }
    }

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
            },
        )
        if (epoch != profileEpoch) return
        content.update { state ->
            state.copy(recentScrobbles = state.recentScrobbles.withResult(result))
        }
    }
}
