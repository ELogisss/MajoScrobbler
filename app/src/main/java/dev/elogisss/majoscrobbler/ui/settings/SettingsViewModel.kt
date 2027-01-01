package dev.elogisss.majoscrobbler.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.backup.ImportMode
import dev.elogisss.majoscrobbler.backup.ImportOutcome
import dev.elogisss.majoscrobbler.backup.PendingHistoryImportOutcome
import dev.elogisss.majoscrobbler.data.DEFAULT_SERVER_PROFILE_ID
import dev.elogisss.majoscrobbler.maloja.MalojaClient
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.metadata.MetadataProvider
import dev.elogisss.majoscrobbler.network.ServerOrigin
import dev.elogisss.majoscrobbler.rules.AppFilterConfig
import dev.elogisss.majoscrobbler.security.AdminLoginResult
import dev.elogisss.majoscrobbler.security.LoadedCustomHeaders
import dev.elogisss.majoscrobbler.settings.ArtistSeparators
import dev.elogisss.majoscrobbler.settings.with
import dev.elogisss.majoscrobbler.settings.DEFAULT_DISABLED_METADATA_SOURCES
import dev.elogisss.majoscrobbler.settings.METADATA_SOURCE_MALOJA
import dev.elogisss.majoscrobbler.settings.MetadataProviderNames
import dev.elogisss.majoscrobbler.settings.MetadataSourceNames
import dev.elogisss.majoscrobbler.settings.SettingsPreferences
import dev.elogisss.majoscrobbler.settings.sanitizeMetadataSources
import dev.elogisss.majoscrobbler.settings.parseMetadataSourceOrder
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ConnectionState {
    data object Idle : ConnectionState
    data object Testing : ConnectionState
    data object Ok : ConnectionState
    data object AuthFailed : ConnectionState
    data object ProxyAuthRequired : ConnectionState
    data class ServerError(val statusCode: Int) : ConnectionState
    data object NetworkError : ConnectionState
    data object InvalidUrl : ConnectionState
}

sealed interface AdminUiState {
    data object Idle : AdminUiState
    data object LoggingIn : AdminUiState
    data object Active : AdminUiState
    data object LoggedOut : AdminUiState
    data object AccessDenied : AdminUiState
    data object NetworkError : AdminUiState
    data object Invalid : AdminUiState
    data class ServerError(val statusCode: Int) : AdminUiState
}

data class HeaderDraft(
    val name: String = "",
    val value: String = "",
)

data class SettingsUiState(
    val serverUrl: String = "",
    val apiKeyInput: String = "",
    val hasSavedApiKey: Boolean = false,
    val headers: List<HeaderDraft> = emptyList(),
    val basicUserInput: String = "",
    val basicPasswordInput: String = "",
    val savedNotice: Boolean = false,
    val connectionState: ConnectionState = ConnectionState.Idle,
    val adminPasswordInput: String = "",
    val adminRememberPassword: Boolean = false,
    val hasSavedAdminPassword: Boolean = false,
    val adminState: AdminUiState = AdminUiState.Idle,
    val unreadableHeadersCount: Int = 0,
    val pendingServerChange: Boolean = false,
    val homePulsePeriod: String = "MONTH",
    val chartPeriod: String = "WEEK",
    val chartEntity: String = "ARTISTS",
    val externalImagesEnabled: Boolean = false,
    val metadataFallbackEnabled: Boolean = false,
    val metadataSourceOrder: List<String> = MetadataSourceNames,
    val metadataDisabledSources: Set<String> = DEFAULT_DISABLED_METADATA_SOURCES,
    val lastfmApiKeyInput: String = "",
    val hasSavedLastfmApiKey: Boolean = false,
    val lastfmKeySavedNotice: Boolean = false,
    val lastfmKeyError: Boolean = false,
    val spotifyClientIdInput: String = "",
    val spotifyClientSecretInput: String = "",
    val hasSavedSpotifyCredentials: Boolean = false,
    val spotifyCredentialsSavedNotice: Boolean = false,
    val spotifyCredentialsError: Boolean = false,
    val scrobbleFraction: Double = 0.5,
    val minTrackDurationSeconds: Int = 30,
    val ignoreRemotePlayback: Boolean = true,
    val artistSeparators: ArtistSeparators = ArtistSeparators(),
    val allowedApps: Set<String> = emptySet(),
    val blockedApps: Set<String> = emptySet(),
    val appsSavedNotice: Boolean = false,
    val cacheEntries: Int = 0,
    val cacheBytes: Long = 0L,
    val queueCount: Int = 0,
    val cacheClearedNotice: Boolean = false,
    val queueClearedNotice: Boolean = false,
    val profiles: List<ServerProfileItem> = emptyList(),
    val activeProfileId: String = DEFAULT_SERVER_PROFILE_ID,
    val showProfileDialog: Boolean = false,
    val editingProfileId: String? = null,
    val profileNameInput: String = "",
    val profileUrlInput: String = "",
    val profileDialogError: Boolean = false,
    val pendingDeleteProfileId: String? = null,
    val profileNotice: Boolean = false,
)

internal fun requiresServerChangeConfirmation(
    currentUrl: String,
    newUrl: String,
    hasSavedApiKey: Boolean,
    hasHeaders: Boolean,
    hasSavedAdminPassword: Boolean,
): Boolean = ServerOrigin.changed(currentUrl, newUrl) &&
    (hasSavedApiKey || hasHeaders || hasSavedAdminPassword)

/** Aplica en un solo paso las preferencias en vivo y el tamaño de la cola pendiente. */
internal fun SettingsUiState.withPreferences(
    preferences: SettingsPreferences,
    queueCount: Int,
): SettingsUiState = copy(
    homePulsePeriod = preferences.homePulsePeriod,
    chartPeriod = preferences.chartPeriod,
    chartEntity = preferences.chartEntity,
    externalImagesEnabled = preferences.externalImagesEnabled,
    metadataFallbackEnabled = preferences.metadataFallbackEnabled,
    metadataSourceOrder = preferences.metadataSourceOrder,
    metadataDisabledSources = preferences.metadataDisabledSources,
    scrobbleFraction = preferences.scrobbleFraction,
    minTrackDurationSeconds = preferences.minTrackDurationSeconds,
    ignoreRemotePlayback = preferences.ignoreRemotePlayback,
    artistSeparators = preferences.artistSeparators,
    queueCount = queueCount,
)

/** Copia las listas de apps permitidas y bloqueadas del filtro de reglas. */
internal fun SettingsUiState.withApps(apps: AppFilterConfig): SettingsUiState = copy(
    allowedApps = apps.allowedApps,
    blockedApps = apps.blockedApps,
)

private enum class PendingSettingsAction { SAVE, TEST_CONNECTION, LOGIN_ADMIN }

private data class SettingsSnapshot(
    val serverUrl: String,
    val hasSavedApiKey: Boolean,
    val loadedHeaders: LoadedCustomHeaders,
    val hasSavedAdminPassword: Boolean,
    val hasSavedLastfmApiKey: Boolean,
    val spotifyClientId: String,
    val hasSavedSpotifySecret: Boolean,
)

internal fun List<HeaderDraft>.withBasicAuth(user: String, password: String): List<HeaderDraft> {
    if (user.isEmpty()) return this
    val encoded = Base64.getEncoder().encodeToString(
        "$user:$password".toByteArray(Charsets.UTF_8),
    )
    val basic = HeaderDraft(name = "Authorization", value = "Basic $encoded")
    val existingIndex = indexOfFirst {
        it.name.trim().equals("Authorization", ignoreCase = true)
    }
    return if (existingIndex >= 0) {
        mapIndexed { index, header ->
            if (index == existingIndex) basic else header
        }
    } else {
        this + basic
    }
}

internal fun MalojaResult<*>.toConnectionState(): ConnectionState = when (this) {
    is MalojaResult.Success -> ConnectionState.Ok
    is MalojaResult.NetworkError -> ConnectionState.NetworkError
    is MalojaResult.ApiError -> when (error.statusCode) {
        401 -> ConnectionState.ProxyAuthRequired
        403 -> ConnectionState.AuthFailed
        else -> ConnectionState.ServerError(error.statusCode)
    }
}

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as MajoScrobblerApp).container

    // Las apps ya están cargadas en memoria (StateFlow): sembrarlas evita una emisión al entrar.
    private val _uiState = MutableStateFlow(
        SettingsUiState().withApps(container.rulesRepository.config.value.apps),
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()
    private var pendingAction: PendingSettingsAction? = null
    private val persister = SettingsPersister(
        container.settingsRepository,
        container.adminSessionManager,
    ) {
        container.syncScheduler.enqueueSync()
    }

    init {
        // Una sola suscripción combinada (DataStore + cola) para no encadenar recomposiciones.
        viewModelScope.launch {
            combine(
                container.settingsRepository.uiPreferences,
                container.pendingScrobbleDao.observeQueue(),
            ) { preferences, queue ->
                preferences to queue.size
            }.collect { (preferences, queueCount) ->
                _uiState.update { it.withPreferences(preferences, queueCount) }
            }
        }
        viewModelScope.launch { refreshFromRepository() }
        viewModelScope.launch { refreshApps() }
        viewModelScope.launch {
            combine(
                container.settingsRepository.profiles,
                container.settingsRepository.activeProfileId,
            ) { profiles, activeId ->
                profiles.toUiItems(activeId) to activeId
            }.collect { (items, activeId) ->
                _uiState.update {
                    it.copy(
                        profiles = items,
                        activeProfileId = activeId,
                    )
                }
            }
        }
    }

    fun setHomePulsePeriod(period: String) {
        viewModelScope.launch { container.settingsRepository.setHomePulsePeriod(period) }
    }

    fun setChartPeriod(period: String) {
        viewModelScope.launch { container.settingsRepository.setChartPeriod(period) }
    }

    fun setChartEntity(entity: String) {
        viewModelScope.launch { container.settingsRepository.setChartEntity(entity) }
    }

    fun setExternalImagesEnabled(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setExternalImagesEnabled(enabled) }
    }

    fun setMetadataFallbackEnabled(enabled: Boolean) {
        _uiState.update { it.copy(metadataFallbackEnabled = enabled) }
        viewModelScope.launch {
            container.settingsRepository.setMetadataFallbackEnabled(enabled)
        }
    }

    fun setMetadataSourceEnabled(provider: MetadataProvider, enabled: Boolean) {
        setMetadataSourceEnabled(provider.storageName, enabled)
    }

    fun setMetadataSourceEnabled(storage: String, enabled: Boolean) {
        if (storage !in MetadataSourceNames) return
        val updated = if (enabled) {
            _uiState.value.metadataDisabledSources - storage
        } else {
            _uiState.value.metadataDisabledSources + storage
        }
        _uiState.update { it.copy(metadataDisabledSources = updated) }
        viewModelScope.launch {
            container.settingsRepository.setMetadataDisabledSources(updated)
        }
    }

    /** Mueve una fuente en el orden (-1 = más arriba, +1 = más abajo). */
    fun moveMetadataSource(provider: MetadataProvider, offset: Int) {
        moveMetadataSource(provider.storageName, offset)
    }

    fun moveMetadataSource(storage: String, offset: Int) {
        val current = _uiState.value.metadataSourceOrder.toMutableList()
        val from = current.indexOf(storage)
        val to = from + offset
        if (from < 0 || to !in current.indices) return
        val item = current.removeAt(from)
        current.add(to, item)
        val normalized = parseMetadataSourceOrder(current.joinToString(","), null)
        _uiState.update { it.copy(metadataSourceOrder = normalized) }
        viewModelScope.launch {
            container.settingsRepository.setMetadataSourceOrder(normalized)
        }
    }

    fun onLastfmApiKeyChange(value: String) {
        _uiState.update {
            it.copy(
                lastfmApiKeyInput = value,
                lastfmKeySavedNotice = false,
                lastfmKeyError = false,
            )
        }
    }

    fun saveLastfmApiKey() {
        val key = _uiState.value.lastfmApiKeyInput.trim()
        if (key.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { container.settingsRepository.saveLastfmApiKey(key) }
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        lastfmApiKeyInput = "",
                        hasSavedLastfmApiKey = true,
                        lastfmKeySavedNotice = true,
                        lastfmKeyError = false,
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(lastfmKeySavedNotice = false, lastfmKeyError = true)
                }
            }
        }
    }

    fun clearLastfmApiKey() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { container.settingsRepository.clearLastfmApiKey() }
            _uiState.update {
                it.copy(
                    lastfmApiKeyInput = "",
                    hasSavedLastfmApiKey = false,
                    lastfmKeySavedNotice = false,
                    lastfmKeyError = false,
                )
            }
        }
    }

    fun onSpotifyClientIdChange(value: String) {
        _uiState.update {
            it.copy(
                spotifyClientIdInput = value,
                spotifyCredentialsSavedNotice = false,
                spotifyCredentialsError = false,
            )
        }
    }

    fun onSpotifyClientSecretChange(value: String) {
        _uiState.update {
            it.copy(
                spotifyClientSecretInput = value,
                spotifyCredentialsSavedNotice = false,
                spotifyCredentialsError = false,
            )
        }
    }

    fun saveSpotifyCredentials() {
        val state = _uiState.value
        val clientId = state.spotifyClientIdInput.trim()
        val clientSecret = state.spotifyClientSecretInput.trim()
        val hasUsableSecret = clientSecret.isNotEmpty() || state.hasSavedSpotifyCredentials
        if (clientId.isEmpty() || !hasUsableSecret) {
            _uiState.update {
                it.copy(spotifyCredentialsSavedNotice = false, spotifyCredentialsError = true)
            }
            return
        }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    container.settingsRepository.setMetadataSpotifyClientId(clientId)
                    if (clientSecret.isNotEmpty()) {
                        container.settingsRepository.saveSpotifyClientSecret(clientSecret)
                    }
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        spotifyClientIdInput = clientId,
                        spotifyClientSecretInput = "",
                        hasSavedSpotifyCredentials = true,
                        spotifyCredentialsSavedNotice = true,
                        spotifyCredentialsError = false,
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        spotifyCredentialsSavedNotice = false,
                        spotifyCredentialsError = true,
                    )
                }
            }
        }
    }

    fun clearSpotifyCredentials() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.settingsRepository.setMetadataSpotifyClientId("")
                container.settingsRepository.clearSpotifyClientSecret()
            }
            _uiState.update {
                it.copy(
                    spotifyClientIdInput = "",
                    spotifyClientSecretInput = "",
                    hasSavedSpotifyCredentials = false,
                    spotifyCredentialsSavedNotice = false,
                    spotifyCredentialsError = false,
                )
            }
        }
    }

    fun setScrobbleFraction(fraction: Double) {
        viewModelScope.launch { container.settingsRepository.setScrobbleFraction(fraction) }
    }

    fun setMinTrackDurationSeconds(seconds: Int) {
        viewModelScope.launch { container.settingsRepository.setMinTrackDurationSeconds(seconds) }
    }

    fun setIgnoreRemotePlayback(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setIgnoreRemotePlayback(enabled) }
    }

    fun setArtistSeparator(separator: dev.elogisss.majoscrobbler.settings.ArtistSeparator, enabled: Boolean) {
        _uiState.update {
            it.copy(artistSeparators = it.artistSeparators.with(separator, enabled))
        }
        viewModelScope.launch {
            container.settingsRepository.setArtistSeparator(separator, enabled)
        }
    }

    fun onAllowedAppsChange(value: Set<String>) {
        _uiState.update { it.copy(allowedApps = value, appsSavedNotice = false) }
    }

    fun onBlockedAppsChange(value: Set<String>) {
        _uiState.update { it.copy(blockedApps = value, appsSavedNotice = false) }
    }

    fun saveApps() {
        val state = _uiState.value
        container.rulesRepository.update { config ->
            config.copy(
                apps = AppFilterConfig(
                    allowedApps = state.allowedApps,
                    blockedApps = state.blockedApps,
                ),
            )
        }
        _uiState.update { it.copy(appsSavedNotice = true) }
    }

    fun refreshApps() {
        val apps = container.rulesRepository.config.value.apps
        _uiState.update { it.withApps(apps) }
    }

    fun refreshDataStats() {
        viewModelScope.launch {
            val entries = runCatching { container.cachedResponseDao.count() }.getOrDefault(0)
            val bytes = runCatching { container.cachedResponseDao.totalSizeBytes() }.getOrDefault(0L)
            _uiState.update { it.copy(cacheEntries = entries, cacheBytes = bytes) }
        }
    }

    fun clearViewerCache() {
        viewModelScope.launch {
            container.viewerCache.clear()
            val entries = runCatching { container.cachedResponseDao.count() }.getOrDefault(0)
            val bytes = runCatching { container.cachedResponseDao.totalSizeBytes() }.getOrDefault(0L)
            _uiState.update {
                it.copy(
                    cacheEntries = entries,
                    cacheBytes = bytes,
                    cacheClearedNotice = true,
                )
            }
        }
    }

    fun clearPendingQueue() {
        viewModelScope.launch {
            val queue = runCatching { container.pendingScrobbleDao.observeQueue().first() }
                .getOrDefault(emptyList())
            queue.forEach { item ->
                container.pendingScrobbleDao.deleteById(item.id)
            }
            _uiState.update { it.copy(queueClearedNotice = true) }
        }
    }

    fun onServerUrlChange(value: String) {
        pendingAction = null
        _uiState.update {
            it.copy(serverUrl = value, savedNotice = false, pendingServerChange = false)
        }
    }

    fun openAddProfileDialog() {
        _uiState.update {
            it.copy(
                showProfileDialog = true,
                editingProfileId = null,
                profileNameInput = "",
                profileUrlInput = "",
                profileDialogError = false,
            )
        }
    }

    fun openRenameProfileDialog(id: String) {
        val profile = _uiState.value.profiles.firstOrNull { it.id == id } ?: return
        _uiState.update {
            it.copy(
                showProfileDialog = true,
                editingProfileId = id,
                profileNameInput = profile.name,
                profileUrlInput = profile.url,
                profileDialogError = false,
            )
        }
    }

    fun onProfileNameChange(value: String) {
        _uiState.update { it.copy(profileNameInput = value, profileDialogError = false) }
    }

    fun onProfileUrlChange(value: String) {
        _uiState.update { it.copy(profileUrlInput = value, profileDialogError = false) }
    }

    fun dismissProfileDialog() {
        _uiState.update {
            it.copy(
                showProfileDialog = false,
                editingProfileId = null,
                profileDialogError = false,
            )
        }
    }

    fun saveProfileDialog() {
        val state = _uiState.value
        val editingId = state.editingProfileId
        val nameValid = state.profileNameInput.trim().isNotEmpty()
        val urlValid = editingId != null || isValidServerUrl(state.profileUrlInput)
        if (!nameValid || !urlValid) {
            _uiState.update { it.copy(profileDialogError = true) }
            return
        }
        viewModelScope.launch {
            if (editingId != null) {
                container.settingsRepository.updateProfileName(editingId, state.profileNameInput)
            } else {
                container.settingsRepository.addProfile(
                    name = state.profileNameInput,
                    url = state.profileUrlInput,
                )
            }
            _uiState.update {
                it.copy(
                    showProfileDialog = false,
                    editingProfileId = null,
                    profileDialogError = false,
                )
            }
        }
    }

    fun selectProfile(id: String) {
        val state = _uiState.value
        if (id == state.activeProfileId) return
        val target = state.profiles.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            container.adminSessionManager.clearSession()
            container.settingsRepository.setActiveProfile(id)
            _uiState.update {
                it.copy(
                    serverUrl = target.url,
                    apiKeyInput = "",
                    hasSavedApiKey = false,
                    headers = emptyList(),
                    basicUserInput = "",
                    basicPasswordInput = "",
                    adminPasswordInput = "",
                    adminRememberPassword = false,
                    hasSavedAdminPassword = false,
                    connectionState = ConnectionState.Idle,
                    adminState = AdminUiState.Idle,
                    profileNotice = true,
                )
            }
            refreshFromRepository()
        }
    }

    fun requestDeleteProfile(id: String) {
        if (!canDeleteProfile(_uiState.value.profiles)) return
        _uiState.update { it.copy(pendingDeleteProfileId = id) }
    }

    fun dismissDeleteProfile() {
        _uiState.update { it.copy(pendingDeleteProfileId = null) }
    }

    fun confirmDeleteProfile() {
        val id = _uiState.value.pendingDeleteProfileId ?: return
        viewModelScope.launch {
            if (id == _uiState.value.activeProfileId) {
                container.adminSessionManager.clearSession()
            }
            container.settingsRepository.deleteProfile(id)
            _uiState.update {
                it.copy(
                    pendingDeleteProfileId = null,
                    apiKeyInput = "",
                    basicUserInput = "",
                    basicPasswordInput = "",
                    adminPasswordInput = "",
                    adminRememberPassword = false,
                    connectionState = ConnectionState.Idle,
                    adminState = AdminUiState.Idle,
                )
            }
            refreshFromRepository()
        }
    }

    fun onApiKeyChange(value: String) {
        _uiState.update { it.copy(apiKeyInput = value, savedNotice = false) }
    }

    fun onHeaderNameChange(index: Int, value: String) {
        updateHeader(index) { copy(name = value) }
    }

    fun onHeaderValueChange(index: Int, value: String) {
        updateHeader(index) { copy(value = value) }
    }

    fun addHeader() {
        _uiState.update {
            it.copy(headers = it.headers + HeaderDraft(), savedNotice = false)
        }
    }

    fun removeHeader(index: Int) {
        _uiState.update { state ->
            if (index !in state.headers.indices) {
                state
            } else {
                state.copy(
                    headers = state.headers.filterIndexed { i, _ -> i != index },
                    savedNotice = false,
                )
            }
        }
    }

    fun onBasicUserChange(value: String) {
        _uiState.update { it.copy(basicUserInput = value, savedNotice = false) }
    }

    fun onBasicPasswordChange(value: String) {
        _uiState.update { it.copy(basicPasswordInput = value, savedNotice = false) }
    }

    fun onAdminPasswordChange(value: String) {
        _uiState.update { it.copy(adminPasswordInput = value, adminState = AdminUiState.Idle) }
    }

    fun onAdminRememberChange(value: Boolean) {
        _uiState.update { it.copy(adminRememberPassword = value) }
    }

    fun loginAdmin() = executeLogin(confirmedServerChange = false)

    private fun executeLogin(confirmedServerChange: Boolean) {
        viewModelScope.launch {
            val state = _uiState.value
            if (!isValidServerUrl(state.serverUrl)) {
                _uiState.update { it.copy(adminState = AdminUiState.Invalid) }
                return@launch
            }
            val password = state.adminPasswordInput
            if (password.isEmpty()) return@launch
            val remember = state.adminRememberPassword
            if (!persist(confirmedServerChange)) {
                promptServerChange(PendingSettingsAction.LOGIN_ADMIN)
                return@launch
            }
            _uiState.update { it.copy(adminState = AdminUiState.LoggingIn) }
            val nextState = when (val result = container.adminSessionManager.login(password, remember)) {
                AdminLoginResult.Success -> {
                    _uiState.update {
                        it.copy(
                            adminPasswordInput = "",
                            adminRememberPassword = remember,
                            hasSavedAdminPassword = remember,
                        )
                    }
                    AdminUiState.Active
                }
                AdminLoginResult.NotConfigured -> AdminUiState.Invalid
                AdminLoginResult.AccessDenied -> AdminUiState.AccessDenied
                is AdminLoginResult.ServerError -> AdminUiState.ServerError(result.statusCode)
                AdminLoginResult.NetworkError -> AdminUiState.NetworkError
                AdminLoginResult.InvalidResponse -> AdminUiState.Invalid
            }
            _uiState.update { it.copy(adminState = nextState) }
        }
    }

    fun logoutAdmin() {
        viewModelScope.launch {
            container.adminSessionManager.logout()
            _uiState.update {
                it.copy(
                    adminPasswordInput = "",
                    adminRememberPassword = false,
                    hasSavedAdminPassword = false,
                    adminState = AdminUiState.LoggedOut,
                )
            }
        }
    }

    /** Añade/actualiza `Authorization: Basic ...` en la misma lista de cabeceras. */
    fun addBasicAuthHeader() {
        val state = _uiState.value
        if (state.basicUserInput.isEmpty()) return
        _uiState.update { current ->
            if (current.basicUserInput.isEmpty()) {
                current
            } else {
                current.copy(
                    headers = current.headers.withBasicAuth(
                        current.basicUserInput,
                        current.basicPasswordInput,
                    ),
                    basicUserInput = "",
                    basicPasswordInput = "",
                    savedNotice = false,
                )
            }
        }
    }

    fun save() = executeSave(confirmedServerChange = false)

    private fun executeSave(confirmedServerChange: Boolean) {
        viewModelScope.launch {
            if (!isValidServerUrl(_uiState.value.serverUrl)) return@launch
            if (!persist(confirmedServerChange)) {
                promptServerChange(PendingSettingsAction.SAVE)
                return@launch
            }
            _uiState.update { it.copy(savedNotice = true) }
        }
    }

    fun testConnection() = executeTestConnection(confirmedServerChange = false)

    private fun executeTestConnection(confirmedServerChange: Boolean) {
        viewModelScope.launch {
            if (!isValidServerUrl(_uiState.value.serverUrl)) {
                _uiState.update { it.copy(connectionState = ConnectionState.InvalidUrl) }
                return@launch
            }
            if (!persist(confirmedServerChange)) {
                promptServerChange(PendingSettingsAction.TEST_CONNECTION)
                return@launch
            }
            performTestConnection()
        }
    }

    fun confirmServerChange() {
        val action = pendingAction ?: return
        pendingAction = null
        _uiState.update { it.copy(pendingServerChange = false) }
        when (action) {
            PendingSettingsAction.SAVE -> executeSave(confirmedServerChange = true)
            PendingSettingsAction.TEST_CONNECTION -> executeTestConnection(confirmedServerChange = true)
            PendingSettingsAction.LOGIN_ADMIN -> executeLogin(confirmedServerChange = true)
        }
    }

    fun dismissServerChange() {
        pendingAction = null
        _uiState.update { it.copy(pendingServerChange = false) }
    }

    private fun promptServerChange(action: PendingSettingsAction) {
        pendingAction = action
        _uiState.update { it.copy(pendingServerChange = true) }
    }

    private suspend fun performTestConnection() {
        val url = _uiState.value.serverUrl.trim()
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            _uiState.update { it.copy(connectionState = ConnectionState.InvalidUrl) }
            return
        }
        _uiState.update { it.copy(connectionState = ConnectionState.Testing) }
        val apiKey = withContext(Dispatchers.IO) {
            container.settingsRepository.loadApiKey()
        }
        val client = runCatching {
            MalojaClient(
                baseUrl = url,
                apiKey = apiKey,
                okHttpClient = container.sharedHttpClient,
            )
        }.getOrNull()
        if (client == null) {
            _uiState.update { it.copy(connectionState = ConnectionState.InvalidUrl) }
            return
        }
        val connectionState = client.test().toConnectionState()
        _uiState.update { it.copy(connectionState = connectionState) }
    }

    suspend fun exportYaml(includeApiKey: Boolean): String =
        container.backupManager.exportYaml(includeApiKey)

    suspend fun importYaml(yamlText: String, mode: ImportMode): ImportOutcome {
        val outcome = container.backupManager.importYaml(yamlText, mode)
        if (outcome is ImportOutcome.Success) {
            refreshFromRepository()
            refreshApps()
            container.syncScheduler.enqueueSync()
        }
        return outcome
    }

    suspend fun exportPendingJsonl(): String = container.exportPendingQueue()

    suspend fun importPendingJsonl(text: String): PendingHistoryImportOutcome =
        container.importPendingQueue(text)

    private suspend fun refreshFromRepository() {
        val snapshot = withContext(Dispatchers.IO) {
            SettingsSnapshot(
                serverUrl = container.settingsRepository.serverUrl.first(),
                hasSavedApiKey = container.settingsRepository.loadApiKey() != null,
                loadedHeaders = container.settingsRepository.loadCustomHeadersResult(),
                hasSavedAdminPassword = container.settingsRepository.loadAdminPassword() != null,
                hasSavedLastfmApiKey = container.settingsRepository.loadLastfmApiKey() != null,
                spotifyClientId = container.settingsRepository.currentMetadataSpotifyClientId(),
                hasSavedSpotifySecret = container.settingsRepository.loadSpotifyClientSecret() != null,
            )
        }
        val savedAdminPassword = snapshot.hasSavedAdminPassword
        _uiState.update {
            it.copy(
                serverUrl = snapshot.serverUrl,
                hasSavedApiKey = snapshot.hasSavedApiKey,
                headers = snapshot.loadedHeaders.headers.map { header ->
                    HeaderDraft(name = header.name, value = header.value)
                },
                unreadableHeadersCount = snapshot.loadedHeaders.unreadableCount,
                hasSavedAdminPassword = savedAdminPassword,
                hasSavedLastfmApiKey = snapshot.hasSavedLastfmApiKey,
                spotifyClientIdInput = snapshot.spotifyClientId,
                hasSavedSpotifyCredentials = snapshot.spotifyClientId.isNotBlank() &&
                    snapshot.hasSavedSpotifySecret,
                adminRememberPassword = savedAdminPassword,
                adminState = if (container.adminSessionManager.hasActiveSession()) {
                    AdminUiState.Active
                } else {
                    it.adminState
                },
            )
        }
    }

    private fun updateHeader(index: Int, transform: HeaderDraft.() -> HeaderDraft) {
        _uiState.update { state ->
            if (index !in state.headers.indices) {
                state
            } else {
                state.copy(
                    headers = state.headers.mapIndexed { i, header ->
                        if (i == index) header.transform() else header
                    },
                    savedNotice = false,
                )
            }
        }
    }

    /** Devuelve `false` si hace falta confirmar el cambio de servidor antes de guardar. */
    private suspend fun persist(originChangeConfirmed: Boolean = false): Boolean {
        val state = _uiState.value
        val result = persister.persist(
            draft = SettingsDraft(
                serverUrl = state.serverUrl,
                apiKeyInput = state.apiKeyInput,
                headers = state.headers,
                basicUserInput = state.basicUserInput,
                basicPasswordInput = state.basicPasswordInput,
            ),
            originChangeConfirmed = originChangeConfirmed,
        )
        if (result is SettingsPersistResult.ConfirmationRequired) return false
        result as SettingsPersistResult.Persisted
        _uiState.update {
            it.copy(
                serverUrl = normalizeServerUrl(it.serverUrl),
                headers = result.headers,
                apiKeyInput = result.apiKeyInput,
                hasSavedApiKey = result.hasSavedApiKey,
                basicUserInput = if (result.usedBasicInput) "" else it.basicUserInput,
                basicPasswordInput = if (result.usedBasicInput) "" else it.basicPasswordInput,
                hasSavedAdminPassword = if (result.originChanged) false else it.hasSavedAdminPassword,
                adminRememberPassword = if (result.originChanged) false else it.adminRememberPassword,
                adminState = if (result.originChanged) AdminUiState.Idle else it.adminState,
                unreadableHeadersCount = 0,
                savedNotice = if (result.originChanged) false else it.savedNotice,
            )
        }
        return true
    }
}
