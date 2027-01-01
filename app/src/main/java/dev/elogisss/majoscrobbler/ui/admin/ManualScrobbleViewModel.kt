package dev.elogisss.majoscrobbler.ui.admin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.maloja.NewScrobbleResult
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.SearchTrack
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.ui.viewer.withResult
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Mensajes mostrados tras validar o enviar un scrobble manual. */
sealed interface ManualScrobbleMessage {
    data class Success(val desc: String?) : ManualScrobbleMessage
    data object AlreadyExists : ManualScrobbleMessage
    data object AuthFailed : ManualScrobbleMessage
    data object Conflict : ManualScrobbleMessage
    data object NetworkError : ManualScrobbleMessage
    data class ServerError(val statusCode: Int) : ManualScrobbleMessage
    data object NotConfigured : ManualScrobbleMessage
    data object Validation : ManualScrobbleMessage
}

/** Estado del formulario de scrobble manual y de la búsqueda rápida de canciones. */
data class ManualScrobbleUiState(
    val artists: List<String> = emptyList(),
    val artistInput: String = "",
    val title: String = "",
    val album: String = "",
    val albumArtists: List<String> = emptyList(),
    val albumArtistInput: String = "",
    val useCustomTime: Boolean = false,
    val customDateTime: String = "",
    val useTrackArtistsFallback: Boolean = true,
    val busy: Boolean = false,
    val message: ManualScrobbleMessage? = null,
    val lastDraft: ManualScrobbleDraft? = null,
    val searchQuery: String = "",
    val searchSection: ViewerSection<SearchResponse>? = null,
)

internal const val MANUAL_SEARCH_MAX = 5

internal suspend fun searchManualTracks(
    repository: ViewerRepository,
    query: String,
): ViewerResult<SearchResponse> = repository.search(query = query, max = MANUAL_SEARCH_MAX)

private fun formatCustomTime(dateTime: LocalDateTime): String =
    formatManualDateTime(dateTime)

private fun formatEpochTime(epochSeconds: Long): String = runCatching {
    formatManualDateTime(
        Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault()).toLocalDateTime(),
    )
}.getOrDefault("")

internal fun ManualScrobbleSubmitResult.toMessage(): ManualScrobbleMessage = when (this) {
    is ManualScrobbleSubmitResult.Success -> ManualScrobbleMessage.Success(desc.ifBlank { null })
    ManualScrobbleSubmitResult.AlreadyExists -> ManualScrobbleMessage.AlreadyExists
    ManualScrobbleSubmitResult.AuthFailed -> ManualScrobbleMessage.AuthFailed
    ManualScrobbleSubmitResult.Conflict -> ManualScrobbleMessage.Conflict
    ManualScrobbleSubmitResult.NetworkError -> ManualScrobbleMessage.NetworkError
    is ManualScrobbleSubmitResult.ServerError -> ManualScrobbleMessage.ServerError(code)
    ManualScrobbleSubmitResult.NotConfigured -> ManualScrobbleMessage.NotConfigured
}

private fun NewScrobbleResult.toSubmitResult(): ManualScrobbleSubmitResult = when (this) {
    is NewScrobbleResult.Success -> ManualScrobbleSubmitResult.Success(response.desc.orEmpty())
    is NewScrobbleResult.AlreadyExists -> ManualScrobbleSubmitResult.AlreadyExists
    is NewScrobbleResult.Conflict -> ManualScrobbleSubmitResult.Conflict
    is NewScrobbleResult.AuthFailed -> ManualScrobbleSubmitResult.AuthFailed
    is NewScrobbleResult.NetworkError -> ManualScrobbleSubmitResult.NetworkError
    is NewScrobbleResult.ServerError -> ManualScrobbleSubmitResult.ServerError(error.statusCode)
    is NewScrobbleResult.UnexpectedResponse -> if (error.statusCode == 401) {
        ManualScrobbleSubmitResult.AuthFailed
    } else {
        ManualScrobbleSubmitResult.ServerError(error.statusCode)
    }
}

/**
 * ViewModel del scrobble manual. Usa la API key del perfil activo mediante `MalojaClient`, sin
 * sesión de administrador ni contraseña.
 */
class ManualScrobbleViewModel internal constructor(
    application: Application,
    private val search: suspend (String) -> ViewerResult<SearchResponse>,
    private val submit: suspend (ManualScrobbleDraft) -> ManualScrobbleSubmitResult,
    private val now: () -> LocalDateTime = { LocalDateTime.now() },
    private val debounceMs: Long = 1000L,
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application = application,
        search = { query ->
            searchManualTracks(
                repository = (application as MajoScrobblerApp).container.viewerRepository,
                query = query,
            )
        },
        submit = { draft ->
            val container = (application as MajoScrobblerApp).container
            val client = container.malojaClientOrNull()
            if (client == null) {
                ManualScrobbleSubmitResult.NotConfigured
            } else {
                val nowEpoch = System.currentTimeMillis() / 1000L
                client.newScrobble(
                    artists = draft.artists,
                    title = draft.title,
                    time = draft.time ?: nowEpoch,
                    album = draft.album,
                    albumArtists = draft.albumArtists,
                ).toSubmitResult()
            }
        },
    )

    private val _uiState = MutableStateFlow(
        ManualScrobbleUiState(customDateTime = formatCustomTime(now())),
    )
    val uiState: StateFlow<ManualScrobbleUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var searchEpoch = 0L

    fun onArtistInputChange(value: String) {
        _uiState.update { it.copy(artistInput = value) }
    }

    fun addArtist() {
        _uiState.update { state ->
            val updated = addChip(state.artists, state.artistInput)
            if (updated == state.artists) state else state.copy(artists = updated, artistInput = "")
        }
    }

    fun removeArtistAt(index: Int) {
        _uiState.update { it.copy(artists = removeChipAt(it.artists, index)) }
    }

    fun removeLastArtist() {
        _uiState.update { it.copy(artists = removeLastChip(it.artists)) }
    }

    fun onTitleChange(value: String) {
        _uiState.update { it.copy(title = value) }
    }

    fun onAlbumChange(value: String) {
        _uiState.update { it.copy(album = value) }
    }

    fun onAlbumArtistInputChange(value: String) {
        _uiState.update { it.copy(albumArtistInput = value) }
    }

    fun addAlbumArtist() {
        _uiState.update { state ->
            val updated = addChip(state.albumArtists, state.albumArtistInput)
            if (updated == state.albumArtists) {
                state
            } else {
                state.copy(albumArtists = updated, albumArtistInput = "")
            }
        }
    }

    fun removeAlbumArtistAt(index: Int) {
        _uiState.update { it.copy(albumArtists = removeChipAt(it.albumArtists, index)) }
    }

    fun removeLastAlbumArtist() {
        _uiState.update { it.copy(albumArtists = removeLastChip(it.albumArtists)) }
    }

    fun setUseCustomTime(value: Boolean) {
        _uiState.update { it.copy(useCustomTime = value) }
    }

    fun onCustomDateTimeChange(value: String) {
        _uiState.update { it.copy(customDateTime = value) }
    }

    fun setCustomDate(date: LocalDate) {
        _uiState.update { state ->
            val current = parseManualDateTime(state.customDateTime)
            val time = current?.toLocalTime() ?: LocalTime.now()
            state.copy(customDateTime = formatCustomTime(LocalDateTime.of(date, time)))
        }
    }

    fun setCustomTime(time: LocalTime) {
        _uiState.update { state ->
            val current = parseManualDateTime(state.customDateTime)
            val date = current?.toLocalDate() ?: LocalDate.now()
            state.copy(customDateTime = formatCustomTime(LocalDateTime.of(date, time)))
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun setUseTrackArtistsFallback(value: Boolean) {
        _uiState.update { it.copy(useTrackArtistsFallback = value) }
    }

    fun scrobble() {
        val state = _uiState.value
        if (state.busy) return
        val draft = buildManualDraft(
            artists = state.artists,
            newArtistInput = state.artistInput,
            title = state.title,
            album = state.album,
            albumArtists = state.albumArtists,
            newAlbumArtistInput = state.albumArtistInput,
            useCustomTime = state.useCustomTime,
            dateTimeLocal = state.customDateTime,
            useTrackArtistsAsAlbumArtists = state.useTrackArtistsFallback,
            zone = ZoneId.systemDefault(),
        )
        if (draft == null) {
            _uiState.update { it.copy(message = ManualScrobbleMessage.Validation) }
            return
        }
        submitDraft(draft)
    }

    fun repeatLast() {
        val draft = _uiState.value.lastDraft ?: return
        _uiState.update { state ->
            state.copy(
                artists = draft.artists,
                artistInput = "",
                title = draft.title,
                album = draft.album.orEmpty(),
                albumArtists = draft.albumArtists.orEmpty(),
                albumArtistInput = "",
                useCustomTime = draft.time != null,
                customDateTime = draft.time?.let(::formatEpochTime)
                    ?.takeIf { it.isNotEmpty() }
                    ?: state.customDateTime,
                useTrackArtistsFallback = draft.albumArtists == null,
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        searchJob?.cancel()
        val trimmed = query.trim()
        val epoch = ++searchEpoch
        if (trimmed.isEmpty()) {
            searchJob = null
            _uiState.update { it.copy(searchQuery = query, searchSection = null) }
            return
        }
        _uiState.update {
            it.copy(
                searchQuery = query,
                searchSection = ViewerSection(loading = true),
            )
        }
        searchJob = viewModelScope.launch {
            delay(debounceMs)
            if (epoch != searchEpoch) return@launch
            val result = try {
                search(trimmed)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ViewerResult.Failure(
                    error = dev.elogisss.majoscrobbler.viewer.ViewerError.Network,
                )
            }
            if (epoch != searchEpoch) return@launch
            _uiState.update { state ->
                val section = state.searchSection ?: ViewerSection(loading = true)
                state.copy(searchSection = section.withResult(result))
            }
        }
    }

    fun scrobbleSearchTrack(track: SearchTrack) {
        if (_uiState.value.busy) return
        submitDraft(
            ManualScrobbleDraft(
                artists = track.track.artists,
                title = track.track.title,
                album = null,
                albumArtists = null,
                time = null,
            ),
        )
    }

    private fun submitDraft(draft: ManualScrobbleDraft) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val result = try {
                submit(draft)
            } catch (e: CancellationException) {
                _uiState.update { it.copy(busy = false) }
                throw e
            } catch (_: Exception) {
                ManualScrobbleSubmitResult.NetworkError
            }
            _uiState.update {
                it.copy(
                    busy = false,
                    lastDraft = draft,
                    message = result.toMessage(),
                )
            }
        }
    }
}
