package dev.elogisss.majoscrobbler.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.elogisss.majoscrobbler.data.DEFAULT_SERVER_PROFILE_ID
import dev.elogisss.majoscrobbler.network.CustomHeader
import dev.elogisss.majoscrobbler.network.ServerOrigin
import dev.elogisss.majoscrobbler.scrobble.ScrobbleThresholds
import dev.elogisss.majoscrobbler.security.ApiKeyStore
import dev.elogisss.majoscrobbler.security.LoadedCustomHeaders
import java.util.UUID
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

const val DEFAULT_SCROBBLE_FRACTION: Double = 0.5
const val DEFAULT_MIN_TRACK_DURATION_SECONDS: Int = 30
const val DEFAULT_HOME_PULSE_PERIOD: String = "MONTH"
const val DEFAULT_HOME_TOP_PERIOD: String = "WEEK"
const val DEFAULT_CHART_PERIOD: String = "WEEK"
const val DEFAULT_CHART_ENTITY: String = "ARTISTS"
const val DEFAULT_METADATA_PROVIDER: String = "MUSICBRAINZ"
const val DEFAULT_IGNORE_REMOTE_PLAYBACK: Boolean = true

val ChartPeriodNames: List<String> = listOf("TODAY", "WEEK", "MONTH", "YEAR", "ALL")
val ChartEntityNames: List<String> = listOf("ARTISTS", "ALBUMS", "TRACKS")
val MetadataProviderNames: List<String> = listOf(
    "SPOTIFY",
    "MUSICBRAINZ",
    "LASTFM",
    "DEEZER",
)

/** Fuentes que necesitan credenciales y empiezan desactivadas en una instalación nueva. */
val DEFAULT_DISABLED_METADATA_SOURCES: Set<String> = setOf("LASTFM", "SPOTIFY")

const val METADATA_SOURCE_MALOJA: String = "MALOJA"

/** Todas las fuentes ordenables: Maloja como fuente propia más los proveedores externos. */
val MetadataSourceNames: List<String> = listOf(METADATA_SOURCE_MALOJA) + MetadataProviderNames

/** Limita la fracción mínima reproducida al rango válido del tracker. */
fun sanitizeScrobbleFraction(value: Double): Double =
    if (value.isFinite()) value.coerceIn(0.05, 1.0) else DEFAULT_SCROBBLE_FRACTION

/** Limita la duración mínima de pista (en segundos) a un rango razonable. */
fun sanitizeMinTrackDurationSeconds(value: Int): Int = value.coerceIn(0, 3600)

fun sanitizeChartPeriod(value: String?): String =
    value?.takeIf { it in ChartPeriodNames } ?: DEFAULT_CHART_PERIOD

fun sanitizeChartEntity(value: String?): String =
    value?.takeIf { it in ChartEntityNames } ?: DEFAULT_CHART_ENTITY

fun sanitizeMetadataProvider(value: String?): String =
    value?.takeIf { it in MetadataProviderNames } ?: DEFAULT_METADATA_PROVIDER

/** Ordena/valida la lista de fuentes activas; una lista vacía significa «ninguna fuente». */
fun sanitizeMetadataSources(sources: List<String>): List<String> =
    sources.mapNotNull { value ->
        MetadataProviderNames.firstOrNull { it.equals(value.trim(), ignoreCase = true) }
    }.distinct()

/**
 * Orden completo de todas las fuentes, incluida Maloja. Las claves antiguas guardaban solo las
 * activas (externas): se conserva su orden y Maloja queda delante por defecto para no alterar el
 * comportamiento anterior; el resto se añade al final para no perder posiciones.
 */
fun parseMetadataSourceOrder(rawOrder: String?, legacyProvider: String?): List<String> {
    val parsed = rawOrder
        ?.takeIf { it.isNotBlank() }
        ?.split(',')
        ?.mapNotNull { value ->
            MetadataSourceNames.firstOrNull { it.equals(value.trim(), ignoreCase = true) }
        }
        ?.distinct()
        ?.takeIf { it.isNotEmpty() }
        ?: legacyProvider
            ?.takeIf { it in MetadataProviderNames }
            ?.let { listOf(it) }
            .orEmpty()
    val withMaloja = if (METADATA_SOURCE_MALOJA in parsed) {
        parsed
    } else {
        listOf(METADATA_SOURCE_MALOJA) + parsed
    }
    return (withMaloja + MetadataSourceNames).distinct()
}

/** Fuentes que quedan desactivadas; si no hay clave nueva se deduce de la lista antigua. */
fun parseMetadataDisabledSources(
    rawDisabled: String?,
    oldEnabledList: String?,
    legacyProvider: String?,
): Set<String> {
    if (rawDisabled != null) {
        return if (rawDisabled.isBlank()) {
            emptySet()
        } else {
            rawDisabled.split(',')
                .map { it.trim() }
                .filter { it in MetadataSourceNames }
                .toSet()
        }
    }
    if (oldEnabledList == null) return emptySet()
    val enabled = if (oldEnabledList.isBlank()) {
        emptySet()
    } else {
        sanitizeMetadataSources(oldEnabledList.split(',')).toSet()
    }
    return MetadataProviderNames.filterNot { it in enabled }.toSet()
}

/** Preferencias de Ajustes que se muestran y actualizan en vivo en una sola emisión. */
data class SettingsPreferences(
    val homePulsePeriod: String = DEFAULT_HOME_PULSE_PERIOD,
    val homeTopPeriod: String = DEFAULT_HOME_TOP_PERIOD,
    val chartPeriod: String = DEFAULT_CHART_PERIOD,
    val chartEntity: String = DEFAULT_CHART_ENTITY,
    val externalImagesEnabled: Boolean = false,
    val metadataFallbackEnabled: Boolean = false,
    val metadataSourceOrder: List<String> = MetadataSourceNames,
    val metadataDisabledSources: Set<String> = DEFAULT_DISABLED_METADATA_SOURCES,
    val scrobbleFraction: Double = DEFAULT_SCROBBLE_FRACTION,
    val minTrackDurationSeconds: Int = DEFAULT_MIN_TRACK_DURATION_SECONDS,
    val ignoreRemotePlayback: Boolean = DEFAULT_IGNORE_REMOTE_PLAYBACK,
    val artistSeparators: ArtistSeparators = ArtistSeparators(),
)

/** Ajustes de servidor, scrobbling, pantallas y secretos cifrados (DataStore + Keystore). */
class SettingsRepository(
    context: Context,
    private val apiKeyStore: ApiKeyStore,
    private val onServerUrlChanged: suspend () -> Unit = {},
    private val onProfileDeleted: suspend (String) -> Unit = {},
) {
    private val appContext = context.applicationContext

    @Volatile
    private var cachedServerUrl: String = ""

    @Volatile
    private var cachedActiveProfileId: String = DEFAULT_SERVER_PROFILE_ID

    private val snapshotReady = CountDownLatch(1)

    @Volatile
    private var cachedCustomHeaders: LoadedCustomHeaders? = null

    @Volatile
    private var cachedHeadersProfileId: String? = null

    private val profilesState: Flow<ServerProfilesState> =
        appContext.settingsDataStore.data.map { prefs ->
            parseServerProfiles(
                rawProfiles = prefs[KEY_SERVER_PROFILES],
                legacyUrl = prefs[KEY_SERVER_URL] ?: "",
                savedActiveId = prefs[KEY_ACTIVE_SERVER_PROFILE],
            )
        }

    val profiles: Flow<List<ServerProfile>> = profilesState.map { it.profiles }

    val activeProfileId: Flow<String> = profilesState.map { it.activeProfileId }

    val serverUrl: Flow<String> = profilesState.map { state ->
        state.profiles.firstOrNull { it.id == state.activeProfileId }?.url
            ?: state.profiles.firstOrNull()?.url
            ?: ""
    }

    val onboardingCompleted: Flow<Boolean> = appContext.settingsDataStore.data.map { prefs ->
        prefs[KEY_ONBOARDING_COMPLETED] ?: false
    }

    val homePulsePeriod: Flow<String> = appContext.settingsDataStore.data.map { prefs ->
        prefs[KEY_HOME_PULSE_PERIOD] ?: DEFAULT_HOME_PULSE_PERIOD
    }

    /** Periodo por defecto del Top de Inicio (TODAY/WEEK/MONTH/YEAR/ALL). */
    val homeTopPeriod: Flow<String> = appContext.settingsDataStore.data.map { prefs ->
        sanitizeChartPeriod(prefs[KEY_HOME_TOP_PERIOD])
    }

    /** Fracción mínima reproducida (0..1) para que una pista cuente como scrobble. */
    val scrobbleFraction: Flow<Double> = appContext.settingsDataStore.data.map { prefs ->
        sanitizeScrobbleFraction(
            prefs[KEY_SCROBBLE_FRACTION] ?: DEFAULT_SCROBBLE_FRACTION,
        )
    }

    /** Duración mínima de pista en segundos para que cuente como scrobble. */
    val minTrackDurationSeconds: Flow<Int> = appContext.settingsDataStore.data.map { prefs ->
        sanitizeMinTrackDurationSeconds(
            prefs[KEY_MIN_TRACK_DURATION_SECONDS] ?: DEFAULT_MIN_TRACK_DURATION_SECONDS,
        )
    }

    /** Periodo por defecto de Charts (WEEK/MONTH/YEAR/ALL). */
    val chartPeriod: Flow<String> = appContext.settingsDataStore.data.map { prefs ->
        sanitizeChartPeriod(prefs[KEY_CHART_PERIOD])
    }

    /** Entidad por defecto de Charts (ARTISTS/ALBUMS/TRACKS). */
    val chartEntity: Flow<String> = appContext.settingsDataStore.data.map { prefs ->
        sanitizeChartEntity(prefs[KEY_CHART_ENTITY])
    }

    /** Permite descargar imágenes redirigidas a hosts externos con un cliente limpio y solo https. */
    val externalImagesEnabled: Flow<Boolean> = appContext.settingsDataStore.data.map { prefs ->
        prefs[KEY_EXTERNAL_IMAGES] ?: false
    }

    /** Usa fuentes alternativas (MusicBrainz/Cover Art Archive o Last.fm) si Maloja no da portada. */
    val metadataFallbackEnabled: Flow<Boolean> = appContext.settingsDataStore.data.map { prefs ->
        prefs[KEY_METADATA_FALLBACK_ENABLED] ?: false
    }

    /** Orden completo de fuentes (incluidas las desactivadas) y conjunto de desactivadas. */
    val metadataSourceOrder: Flow<List<String>> = appContext.settingsDataStore.data.map { prefs ->
        parseMetadataSourceOrder(
            rawOrder = prefs[KEY_METADATA_SOURCE_ORDER] ?: prefs[KEY_METADATA_SOURCES],
            legacyProvider = prefs[KEY_METADATA_PROVIDER],
        )
    }

    val metadataDisabledSources: Flow<Set<String>> = appContext.settingsDataStore.data.map { prefs ->
        val rawDisabled = prefs[KEY_METADATA_DISABLED_SOURCES]
        val oldEnabledList = prefs[KEY_METADATA_SOURCES]
        val legacyProvider = prefs[KEY_METADATA_PROVIDER]
        if (rawDisabled == null && oldEnabledList == null && legacyProvider == null) {
            DEFAULT_DISABLED_METADATA_SOURCES
        } else {
            parseMetadataDisabledSources(
                rawDisabled = rawDisabled,
                oldEnabledList = oldEnabledList,
                legacyProvider = legacyProvider,
            )
        }
    }

    /** Client ID de Spotify para el flujo Client Credentials (el secreto va cifrado aparte). */
    val metadataSpotifyClientId: Flow<String> = appContext.settingsDataStore.data.map { prefs ->
        prefs[KEY_METADATA_SPOTIFY_CLIENT_ID].orEmpty()
    }

    /** Notificación fija con el estado del scrobbler. */
    val statusNotificationEnabled: Flow<Boolean> = appContext.settingsDataStore.data.map { prefs ->
        prefs[KEY_STATUS_NOTIFICATION] ?: false
    }

    suspend fun setStatusNotificationEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { prefs -> prefs[KEY_STATUS_NOTIFICATION] = enabled }
    }

    /** Ignora reproducción remota (Spotify Connect, Cast): no cuenta ni envía nada. */
    val ignoreRemotePlayback: Flow<Boolean> = appContext.settingsDataStore.data.map { prefs ->
        prefs[KEY_IGNORE_REMOTE_PLAYBACK] ?: DEFAULT_IGNORE_REMOTE_PLAYBACK
    }

    /** Separadores usados al dividir artistas múltiples en la captura. */
    val artistSeparators: Flow<ArtistSeparators> = appContext.settingsDataStore.data.map { prefs ->
        prefs.readArtistSeparators()
    }

    /**
     * Todas las preferencias que muestra Ajustes en una sola suscripción a DataStore y una sola
     * emisión por cambio, para evitar varias recomposiciones encadenadas al entrar en la pantalla.
     */
    val uiPreferences: Flow<SettingsPreferences> = appContext.settingsDataStore.data.map { prefs ->
        SettingsPreferences(
            homePulsePeriod = prefs[KEY_HOME_PULSE_PERIOD] ?: DEFAULT_HOME_PULSE_PERIOD,
            homeTopPeriod = sanitizeChartPeriod(prefs[KEY_HOME_TOP_PERIOD]),
            chartPeriod = sanitizeChartPeriod(prefs[KEY_CHART_PERIOD]),
            chartEntity = sanitizeChartEntity(prefs[KEY_CHART_ENTITY]),
            externalImagesEnabled = prefs[KEY_EXTERNAL_IMAGES] ?: false,
            metadataFallbackEnabled = prefs[KEY_METADATA_FALLBACK_ENABLED] ?: false,
            metadataSourceOrder = parseMetadataSourceOrder(
                rawOrder = prefs[KEY_METADATA_SOURCE_ORDER] ?: prefs[KEY_METADATA_SOURCES],
                legacyProvider = prefs[KEY_METADATA_PROVIDER],
            ),
            metadataDisabledSources = if (
                prefs[KEY_METADATA_DISABLED_SOURCES] == null &&
                prefs[KEY_METADATA_SOURCES] == null &&
                prefs[KEY_METADATA_PROVIDER] == null
            ) {
                DEFAULT_DISABLED_METADATA_SOURCES
            } else {
                parseMetadataDisabledSources(
                    rawDisabled = prefs[KEY_METADATA_DISABLED_SOURCES],
                    oldEnabledList = prefs[KEY_METADATA_SOURCES],
                    legacyProvider = prefs[KEY_METADATA_PROVIDER],
                )
            },
            scrobbleFraction = sanitizeScrobbleFraction(
                prefs[KEY_SCROBBLE_FRACTION] ?: DEFAULT_SCROBBLE_FRACTION,
            ),
            minTrackDurationSeconds = sanitizeMinTrackDurationSeconds(
                prefs[KEY_MIN_TRACK_DURATION_SECONDS] ?: DEFAULT_MIN_TRACK_DURATION_SECONDS,
            ),
            ignoreRemotePlayback = prefs[KEY_IGNORE_REMOTE_PLAYBACK]
                ?: DEFAULT_IGNORE_REMOTE_PLAYBACK,
            artistSeparators = prefs.readArtistSeparators(),
        )
    }

    suspend fun loadIgnoreRemotePlayback(): Boolean = ignoreRemotePlayback.first()

    suspend fun currentArtistSeparators(): ArtistSeparators = artistSeparators.first()

    suspend fun setArtistSeparator(separator: ArtistSeparator, enabled: Boolean) {
        val key = when (separator) {
            ArtistSeparator.COMMA -> KEY_ARTIST_SEPARATOR_COMMA
            ArtistSeparator.AMPERSAND -> KEY_ARTIST_SEPARATOR_AMPERSAND
            ArtistSeparator.FEAT -> KEY_ARTIST_SEPARATOR_FEAT
            ArtistSeparator.CROSS -> KEY_ARTIST_SEPARATOR_CROSS
        }
        appContext.settingsDataStore.edit { prefs ->
            prefs[key] = enabled
        }
    }

    suspend fun loadExternalImagesEnabled(): Boolean =
        externalImagesEnabled.first()

    suspend fun setExternalImagesEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_EXTERNAL_IMAGES] = enabled
        }
    }

    suspend fun setMetadataFallbackEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_METADATA_FALLBACK_ENABLED] = enabled
        }
    }

    suspend fun setMetadataSourceOrder(sources: List<String>) {
        val normalized = parseMetadataSourceOrder(sources.joinToString(","), null).joinToString(",")
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_METADATA_SOURCE_ORDER] = normalized
        }
    }

    suspend fun setMetadataDisabledSources(disabled: Set<String>) {
        val normalized = disabled
            .filter { it in MetadataSourceNames }
            .distinct()
            .joinToString(",")
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_METADATA_DISABLED_SOURCES] = normalized
        }
    }

    suspend fun currentMetadataFallbackSelection(): Pair<Boolean, List<String>> {
        val enabled = metadataFallbackEnabled.first()
        val order = metadataSourceOrder.first()
        val disabled = metadataDisabledSources.first()
        return enabled to order.filterNot { it in disabled || it == METADATA_SOURCE_MALOJA }
    }

    suspend fun currentMetadataMalojaEnabled(): Boolean {
        val order = metadataSourceOrder.first()
        val disabled = metadataDisabledSources.first()
        return METADATA_SOURCE_MALOJA in order && METADATA_SOURCE_MALOJA !in disabled
    }

    /** Si Maloja está activa y comparte prioridad antes que cualquier fuente externa activa. */
    suspend fun currentMetadataMalojaFirst(): Boolean {
        val order = metadataSourceOrder.first()
        val disabled = metadataDisabledSources.first()
        val enabledOrder = order.filterNot { it in disabled }
        val malojaIndex = enabledOrder.indexOf(METADATA_SOURCE_MALOJA)
        if (malojaIndex < 0) return false
        val firstExternal = enabledOrder.indexOfFirst { it in MetadataProviderNames }
        return firstExternal < 0 || malojaIndex < firstExternal
    }

    suspend fun currentMetadataSpotifyClientId(): String = metadataSpotifyClientId.first()

    suspend fun setMetadataSpotifyClientId(value: String) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_METADATA_SPOTIFY_CLIENT_ID] = value.trim()
        }
    }

    fun loadLastfmApiKey(): String? = apiKeyStore.loadLastfmApiKey()

    fun saveLastfmApiKey(apiKey: String) = apiKeyStore.saveLastfmApiKey(apiKey.trim())

    fun clearLastfmApiKey() = apiKeyStore.clearLastfmApiKey()

    fun loadSpotifyClientSecret(): String? = apiKeyStore.loadSpotifyClientSecret()

    fun saveSpotifyClientSecret(secret: String) =
        apiKeyStore.saveSpotifyClientSecret(secret.trim())

    fun clearSpotifyClientSecret() = apiKeyStore.clearSpotifyClientSecret()

    suspend fun setHomePulsePeriod(period: String) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_HOME_PULSE_PERIOD] = period
        }
    }

    suspend fun setHomeTopPeriod(value: String) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_HOME_TOP_PERIOD] = sanitizeChartPeriod(value)
        }
    }

    suspend fun currentHomeTopPeriod(): String = homeTopPeriod.first()

    suspend fun setScrobbleFraction(value: Double) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_SCROBBLE_FRACTION] = sanitizeScrobbleFraction(value)
        }
    }

    suspend fun setMinTrackDurationSeconds(value: Int) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_MIN_TRACK_DURATION_SECONDS] = sanitizeMinTrackDurationSeconds(value)
        }
    }

    suspend fun setIgnoreRemotePlayback(enabled: Boolean) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_IGNORE_REMOTE_PLAYBACK] = enabled
        }
    }

    suspend fun setChartPeriod(value: String) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_CHART_PERIOD] = sanitizeChartPeriod(value)
        }
    }

    suspend fun setChartEntity(value: String) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_CHART_ENTITY] = sanitizeChartEntity(value)
        }
    }

    suspend fun currentChartPeriod(): String = chartPeriod.first()

    suspend fun currentChartEntity(): String = chartEntity.first()

    /** Umbrales efectivos para construir `ScrobbleTracker`/`PlaybackScrobbleEngine`. */
    suspend fun scrobbleThresholds(): ScrobbleThresholds = ScrobbleThresholds(
        minimumTrackDurationMs = minTrackDurationSeconds.first() * 1000L,
        fraction = scrobbleFraction.first(),
    )

    suspend fun currentProfiles(): List<ServerProfile> = profilesState.first().profiles

    suspend fun profileById(id: String): ServerProfile? =
        profilesState.first().profiles.firstOrNull { it.id == id }

    suspend fun currentProfile(): ServerProfile {
        val state = profilesState.first()
        return state.profiles.firstOrNull { it.id == state.activeProfileId }
            ?: state.profiles.first()
    }

    suspend fun addProfile(name: String, url: String): ServerProfile {
        val state = profilesState.first()
        val profile = ServerProfile(
            id = "p-${UUID.randomUUID()}",
            name = name.trim().ifBlank { url.trim().ifBlank { "Servidor" } },
            url = url.trim(),
        )
        persistProfilesState(state.copy(profiles = state.profiles + profile))
        return profile
    }

    suspend fun updateProfileName(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val state = profilesState.first()
        val updated = state.profiles.map { profile ->
            if (profile.id == id) profile.copy(name = trimmed) else profile
        }
        persistProfilesState(state.copy(profiles = updated))
    }

    /**
     * Activa un perfil. Devuelve `true` si cambió el origen respecto al perfil anterior.
     * Purga la caché (callback) cuando cambia la URL activa y resetea las cabeceras cacheadas.
     */
    suspend fun setActiveProfile(id: String): Boolean {
        val state = profilesState.first()
        val target = state.profiles.firstOrNull { it.id == id } ?: return false
        if (state.activeProfileId == id) return false
        val previousUrl = state.profiles.firstOrNull { it.id == state.activeProfileId }?.url.orEmpty()
        val newState = state.copy(activeProfileId = id)
        persistProfilesState(newState)
        updateActiveSnapshots(id, target.url)
        if (previousUrl.trim() != target.url.trim()) {
            onServerUrlChanged()
        }
        return ServerOrigin.changed(previousUrl, target.url)
    }

    suspend fun deleteProfile(id: String): Boolean {
        val state = profilesState.first()
        if (state.profiles.size <= 1) return false
        val removed = state.profiles.firstOrNull { it.id == id } ?: return false
        val remaining = state.profiles.filterNot { it.id == id }
        val activeChanged = state.activeProfileId == id
        val newActiveId = if (activeChanged) remaining.first().id else state.activeProfileId
        val previousUrl = state.profiles.firstOrNull { it.id == state.activeProfileId }?.url.orEmpty()
        val newUrl = remaining.first { it.id == newActiveId }.url
        persistProfilesState(
            state.copy(profiles = remaining, activeProfileId = newActiveId),
        )
        apiKeyStore.clearProfileSecrets(removed.id)
        runCatching { onProfileDeleted(removed.id) }
        if (activeChanged) {
            updateActiveSnapshots(newActiveId, newUrl)
            if (previousUrl.trim() != newUrl.trim()) {
                onServerUrlChanged()
            }
        }
        return true
    }

    private fun updateActiveSnapshots(profileId: String, url: String) {
        cachedActiveProfileId = profileId
        cachedServerUrl = url
        cachedCustomHeaders = null
        cachedHeadersProfileId = null
        snapshotReady.countDown()
    }

    private suspend fun persistProfilesState(state: ServerProfilesState) {
        val active = state.profiles.firstOrNull { it.id == state.activeProfileId }
            ?: state.profiles.first()
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_SERVER_PROFILES] = encodeServerProfiles(state.profiles)
            prefs[KEY_ACTIVE_SERVER_PROFILE] = active.id
            prefs[KEY_SERVER_URL] = active.url
        }
    }

    suspend fun setServerUrl(url: String) {
        val normalized = url.trim()
        val state = profilesState.first()
        val active = state.profiles.firstOrNull { it.id == state.activeProfileId }
            ?: state.profiles.first()
        val previous = active.url.trim()
        val updated = state.profiles.map { profile ->
            if (profile.id == active.id) profile.copy(url = normalized) else profile
        }
        persistProfilesState(state.copy(profiles = updated))
        updateActiveSnapshots(active.id, normalized)
        if (normalized != previous) {
            onServerUrlChanged()
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun currentServerUrl(): String {
        val state = profilesState.first()
        val active = state.profiles.firstOrNull { it.id == state.activeProfileId }
            ?: state.profiles.first()
        cachedActiveProfileId = active.id
        cachedServerUrl = active.url
        snapshotReady.countDown()
        return active.url
    }

    /** Carga la URL guardada para el snapshot del interceptor; seguro desde IO. */
    suspend fun loadServerUrlSnapshot(): String = try {
        currentServerUrl()
    } finally {
        snapshotReady.countDown()
    }

    /**
     * Espera la carga asíncrona inicial del snapshot. Solo debe llamarse desde un hilo de red
     * (el interceptor HTTP), nunca desde el hilo principal.
     */
    fun awaitServerUrlSnapshot(): String {
        try {
            snapshotReady.await()
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        return cachedServerUrl
    }

    /** Última URL conocida; puede estar vacía hasta que termine [loadServerUrlSnapshot]. */
    fun currentServerUrlSnapshot(): String = cachedServerUrl

    fun loadApiKey(): String? = apiKeyStore.loadApiKey(cachedActiveProfileId)

    fun loadApiKey(profileId: String): String? = apiKeyStore.loadApiKey(profileId)

    fun saveApiKey(apiKey: String) =
        apiKeyStore.saveApiKey(apiKey.trim(), cachedActiveProfileId)

    fun clearApiKey() = apiKeyStore.clear(cachedActiveProfileId)

    fun loadAdminPassword(): String? = apiKeyStore.loadAdminPassword(cachedActiveProfileId)

    fun saveAdminPassword(password: String) =
        apiKeyStore.saveAdminPassword(password, cachedActiveProfileId)

    fun clearAdminPassword() = apiKeyStore.clearAdminPassword(cachedActiveProfileId)

    fun loadCustomHeaders(): List<CustomHeader> = loadCustomHeadersResult().headers

    fun loadCustomHeaders(profileId: String): List<CustomHeader> =
        apiKeyStore.loadCustomHeaders(profileId).headers

    /** Cabeceras guardadas más el número de valores que no se pudieron descifrar. */
    fun loadCustomHeadersResult(): LoadedCustomHeaders {
        val profileId = cachedActiveProfileId
        cachedCustomHeaders?.let { cached ->
            if (cachedHeadersProfileId == profileId) return cached
        }
        return synchronized(this) {
            cachedCustomHeaders?.takeIf { cachedHeadersProfileId == profileId }
                ?: apiKeyStore.loadCustomHeaders(profileId).also { loaded ->
                    cachedCustomHeaders = loaded
                    cachedHeadersProfileId = profileId
                }
        }
    }

    fun saveCustomHeaders(headers: List<CustomHeader>) {
        val snapshot = headers.toList()
        val profileId = cachedActiveProfileId
        synchronized(this) {
            apiKeyStore.saveCustomHeaders(snapshot, profileId)
            cachedCustomHeaders = LoadedCustomHeaders(snapshot, unreadableCount = 0)
            cachedHeadersProfileId = profileId
        }
    }

    private fun Preferences.readArtistSeparators(): ArtistSeparators = ArtistSeparators(
        comma = this[KEY_ARTIST_SEPARATOR_COMMA] ?: true,
        ampersand = this[KEY_ARTIST_SEPARATOR_AMPERSAND] ?: true,
        feat = this[KEY_ARTIST_SEPARATOR_FEAT] ?: true,
        cross = this[KEY_ARTIST_SEPARATOR_CROSS] ?: true,
    )

    private companion object {
        val KEY_SERVER_URL = stringPreferencesKey("server_url")
        val KEY_SERVER_PROFILES = stringPreferencesKey("server_profiles")
        val KEY_ACTIVE_SERVER_PROFILE = stringPreferencesKey("active_server_profile")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_HOME_PULSE_PERIOD = stringPreferencesKey("home_pulse_period")
        val KEY_HOME_TOP_PERIOD = stringPreferencesKey("home_top_period")
        val KEY_SCROBBLE_FRACTION = doublePreferencesKey("scrobble_fraction")
        val KEY_MIN_TRACK_DURATION_SECONDS = intPreferencesKey("min_track_duration_seconds")
        val KEY_CHART_PERIOD = stringPreferencesKey("chart_period")
        val KEY_CHART_ENTITY = stringPreferencesKey("chart_entity")
        val KEY_EXTERNAL_IMAGES = booleanPreferencesKey("external_images")
        val KEY_METADATA_FALLBACK_ENABLED = booleanPreferencesKey("metadata_fallback_enabled")
        val KEY_METADATA_PROVIDER = stringPreferencesKey("metadata_provider")
        val KEY_METADATA_SOURCES = stringPreferencesKey("metadata_sources")
        val KEY_METADATA_SOURCE_ORDER = stringPreferencesKey("metadata_source_order")
        val KEY_METADATA_DISABLED_SOURCES = stringPreferencesKey("metadata_disabled_sources")
        val KEY_METADATA_SPOTIFY_CLIENT_ID = stringPreferencesKey("metadata_spotify_client_id")
        val KEY_STATUS_NOTIFICATION = booleanPreferencesKey("status_notification")
        val KEY_IGNORE_REMOTE_PLAYBACK = booleanPreferencesKey("ignore_remote_playback")
        val KEY_ARTIST_SEPARATOR_COMMA = booleanPreferencesKey("artist_separator_comma")
        val KEY_ARTIST_SEPARATOR_AMPERSAND = booleanPreferencesKey("artist_separator_ampersand")
        val KEY_ARTIST_SEPARATOR_FEAT = booleanPreferencesKey("artist_separator_feat")
        val KEY_ARTIST_SEPARATOR_CROSS = booleanPreferencesKey("artist_separator_cross")
    }
}

/** Separador configurable individualmente en Ajustes. */
enum class ArtistSeparator {
    COMMA,
    AMPERSAND,
    FEAT,
    CROSS,
}
