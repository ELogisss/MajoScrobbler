package dev.elogisss.majoscrobbler.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.security.AdminEntityService
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withCached
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface DetailImageState {
    data object Loading : DetailImageState
    data class Url(val url: String) : DetailImageState
    data object Placeholder : DetailImageState
    data object Error : DetailImageState
}

data class DetailUiState<T>(
    val section: ViewerSection<T> = ViewerSection(loading = true),
    val image: DetailImageState = DetailImageState.Loading,
    val adminAvailable: Boolean = false,
    val adminBusy: Boolean = false,
    val adminMessage: EntityAdminMessage? = null,
    val mergeSucceeded: Boolean = false,
)

private fun ImageResolution.toImageState(): DetailImageState = when (this) {
    is ImageResolution.Url -> DetailImageState.Url(url)
    ImageResolution.Placeholder -> DetailImageState.Placeholder
    ImageResolution.Error -> DetailImageState.Error
}

private fun AdminEntityService.available(): Boolean = isAvailable()

class ArtistDetailViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {
    private val container = (application as MajoScrobblerApp).container
    private val repository = container.viewerRepository
    private val imageRepository = container.viewerImageRepository
    private val entityAdmin = container.adminEntityService
    private var artist: String = savedStateHandle.get<String>("artist").orEmpty()

    private val _uiState = MutableStateFlow(DetailUiState<ArtistInfo>())
    val uiState: StateFlow<DetailUiState<ArtistInfo>> = _uiState.asStateFlow()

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
                container.viewerCache.invalidateData()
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
                container.viewerCache.invalidateData()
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
            if (data != null) resolveImage(data.id)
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

class TrackDetailViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {
    private val container = (application as MajoScrobblerApp).container
    private val repository = container.viewerRepository
    private val imageRepository = container.viewerImageRepository
    private val entityAdmin = container.adminEntityService
    private var artists: List<String> =
        DetailRoutes.parseArtists(savedStateHandle.get<String>("artists").orEmpty())
    private var title: String = savedStateHandle.get<String>("title").orEmpty()

    private val _uiState = MutableStateFlow(DetailUiState<TrackInfo>())
    val uiState: StateFlow<DetailUiState<TrackInfo>> = _uiState.asStateFlow()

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

    fun retryImage() {
        val id = currentImageId
        currentImageId = null
        resolveImage(id)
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
                container.viewerCache.invalidateData()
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
                container.viewerCache.invalidateData()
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
                    resolveImage(cached.data.id)
                },
            )
            _uiState.update { it.copy(section = it.section.withResult(result)) }
            val data = when (result) {
                is ViewerResult.Success -> result.data
                is ViewerResult.Failure -> result.cachedData ?: _uiState.value.section.data
            }
            if (data != null) resolveImage(data.id)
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
            val resolution = imageRepository.resolve(ImageType.TRACK, id)
            _uiState.update { it.copy(image = resolution.toImageState()) }
        }
    }
}

class AlbumDetailViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {
    private val container = (application as MajoScrobblerApp).container
    private val repository = container.viewerRepository
    private val imageRepository = container.viewerImageRepository
    private val entityAdmin = container.adminEntityService
    private var albumArtists: List<String> =
        DetailRoutes.parseArtists(savedStateHandle.get<String>("albumArtists").orEmpty())
    private var albumTitle: String = savedStateHandle.get<String>("albumTitle").orEmpty()

    private val _uiState = MutableStateFlow(DetailUiState<AlbumInfo>())
    val uiState: StateFlow<DetailUiState<AlbumInfo>> = _uiState.asStateFlow()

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

    fun retryImage() {
        val id = currentImageId
        currentImageId = null
        resolveImage(id)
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
                container.viewerCache.invalidateData()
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
                container.viewerCache.invalidateData()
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
                    resolveImage(cached.data.id)
                },
            )
            _uiState.update { it.copy(section = it.section.withResult(result)) }
            val data = when (result) {
                is ViewerResult.Success -> result.data
                is ViewerResult.Failure -> result.cachedData ?: _uiState.value.section.data
            }
            if (data != null) resolveImage(data.id)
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
            val resolution = imageRepository.resolve(ImageType.ALBUM, id)
            _uiState.update { it.copy(image = resolution.toImageState()) }
        }
    }
}
