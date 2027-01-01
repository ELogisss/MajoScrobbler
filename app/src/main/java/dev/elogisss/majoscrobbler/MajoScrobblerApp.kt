package dev.elogisss.majoscrobbler

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import dev.elogisss.majoscrobbler.appearance.AppearanceRepository
import dev.elogisss.majoscrobbler.backup.ConfigBackupManager
import dev.elogisss.majoscrobbler.backup.PendingHistoryImportOutcome
import dev.elogisss.majoscrobbler.backup.PendingHistoryManager
import dev.elogisss.majoscrobbler.data.CachedResponseDao
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.data.PendingScrobbleDao
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaClient
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.metadata.MetadataFallbackConfig
import dev.elogisss.majoscrobbler.metadata.MetadataProvider
import dev.elogisss.majoscrobbler.metadata.RemoteMetadataFallbackRepository
import dev.elogisss.majoscrobbler.network.ExternalImageHttpClient
import dev.elogisss.majoscrobbler.network.ServerHttpClient
import dev.elogisss.majoscrobbler.network.ServerImageCallFactory
import dev.elogisss.majoscrobbler.rules.RulesRepository
import dev.elogisss.majoscrobbler.security.AdminGatewayProvider
import dev.elogisss.majoscrobbler.security.AdminScrobbleService
import dev.elogisss.majoscrobbler.security.AdminSessionManager
import dev.elogisss.majoscrobbler.security.AndroidKeystoreKeyProvider
import dev.elogisss.majoscrobbler.security.ApiKeyCipher
import dev.elogisss.majoscrobbler.security.ApiKeyStore
import dev.elogisss.majoscrobbler.send.MalojaScrobbleTransport
import dev.elogisss.majoscrobbler.send.ProfileMalojaClientProvider
import dev.elogisss.majoscrobbler.send.ScrobbleSender
import dev.elogisss.majoscrobbler.settings.SettingsRepository
import dev.elogisss.majoscrobbler.sync.SyncScheduler
import dev.elogisss.majoscrobbler.sync.WorkManagerSyncScheduler
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerFilterRequests
import dev.elogisss.majoscrobbler.viewer.ViewerGatewayProvider
import dev.elogisss.majoscrobbler.viewer.ViewerImageRepository
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

class MajoScrobblerApp : Application(), ImageLoaderFactory {
    val container: AppContainer by lazy { AppContainer(this) }

    /**
     * Coil usa el caché de memoria/disco por URL final. El router elige cliente según el host:
     * mismo origen -> compartido con cabeceras del proxy; host externo -> cliente limpio sin
     * cabeceras/cookies/credenciales y solo https. `SvgDecoder` permite los placeholders SVG de
     * Maloja. Sin redirecciones automáticas para que el servidor nunca salga de su host.
     */
    override fun newImageLoader(): ImageLoader {
        val serverImageClient = container.sharedHttpClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
        val callFactory = ServerImageCallFactory(
            baseUrlProvider = { container.settingsRepository.currentServerUrlSnapshot() },
            serverClient = serverImageClient,
            externalClient = container.externalImageHttpClient,
        )
        return ImageLoader.Builder(this)
            .callFactory(callFactory)
            .components {
                add(SvgDecoder.Factory())
            }
            .build()
    }
}

/** Inyección manual de dependencias para toda la app. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: MajoScrobblerDatabase = MajoScrobblerDatabase.getInstance(appContext)
    val pendingScrobbleDao: PendingScrobbleDao = database.pendingScrobbleDao()
    val cachedResponseDao: CachedResponseDao = database.cachedResponseDao()

    val viewerCache = ViewerCache(cachedResponseDao)
    private val apiKeyCipher = ApiKeyCipher(AndroidKeystoreKeyProvider(appContext))
    private val apiKeyStore = ApiKeyStore(appContext, apiKeyCipher)
    val settingsRepository = SettingsRepository(
        context = appContext,
        apiKeyStore = apiKeyStore,
        onProfileDeleted = { profileId ->
            pendingScrobbleDao.markPendingFailedForProfile(
                profileId = profileId,
                reason = dev.elogisss.majoscrobbler.data.PROFILE_DELETED_REASON,
            )
        },
        onServerUrlChanged = {
            viewerCache.clear()
        },
    )

    private val settingsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    init {
        settingsScope.launch {
            runCatching { settingsRepository.loadServerUrlSnapshot() }
        }
    }

    val appearanceRepository = AppearanceRepository(appContext)
    val rulesRepository = RulesRepository(appContext)

    /** Cliente HTTP único con las cabeceras del servidor solo hacia su esquema/host/puerto. */
    val sharedHttpClient: OkHttpClient = ServerHttpClient.create(
        baseUrlProvider = { settingsRepository.awaitServerUrlSnapshot() },
        headersProvider = { settingsRepository.loadCustomHeaders() },
    )

    /** Cliente limpio (sin cabeceras, cookies ni credenciales) para hosts externos. */
    val externalImageHttpClient: OkHttpClient = ExternalImageHttpClient.create()

    private val imageDebugLogger: (Int, String) -> Unit = if (
        (appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    ) {
        { code, host -> Log.d("MajoImages", "image code=$code host=$host") }
    } else {
        { _, _ -> }
    }

    val adminSessionManager = AdminSessionManager(
        loadPassword = { settingsRepository.loadAdminPassword() },
        savePassword = { settingsRepository.saveAdminPassword(it) },
        clearPassword = { settingsRepository.clearAdminPassword() },
        login = { password ->
            val url = settingsRepository.currentServerUrl()
            if (url.isBlank()) {
                MalojaResult.ApiError(MalojaApiError(statusCode = 0, desc = "Server URL not configured"))
            } else {
                runCatching {
                    MalojaClient(
                        baseUrl = url,
                        apiKey = settingsRepository.loadApiKey(),
                        okHttpClient = sharedHttpClient,
                    )
                }.fold(
                    onSuccess = { client -> client.authenticateAdmin(password) },
                    onFailure = {
                        MalojaResult.ApiError(MalojaApiError(statusCode = 0, desc = "Invalid server URL"))
                    },
                )
            }
        },
        isInsecureHttp = {
            settingsRepository.currentServerUrl().trim().startsWith("http://", ignoreCase = true)
        },
    )

    val backupManager = ConfigBackupManager(
        settingsRepository = settingsRepository,
        rulesRepository = rulesRepository,
        appearanceRepository = appearanceRepository,
        adminSessionManager = adminSessionManager,
    )
    val pendingHistoryManager = PendingHistoryManager(
        dao = pendingScrobbleDao,
        activeProfileId = { settingsRepository.currentProfile().id },
    )

    suspend fun exportPendingQueue(): String = pendingHistoryManager.export()

    suspend fun importPendingQueue(text: String): PendingHistoryImportOutcome {
        val outcome = pendingHistoryManager.import(text)
        if (outcome is PendingHistoryImportOutcome.Success) {
            syncScheduler.enqueueSync()
        }
        return outcome
    }
    private val adminGatewayProvider = AdminGatewayProvider(
        baseUrlProvider = { settingsRepository.currentServerUrl() },
        okHttpClient = sharedHttpClient,
    )
    val adminScrobbleService = AdminScrobbleService(
        sessionManager = adminSessionManager,
        gatewayProvider = { adminGatewayProvider.currentGateway() },
    )
    val adminEntityService = dev.elogisss.majoscrobbler.security.AdminEntityService(
        sessionManager = adminSessionManager,
        gatewayProvider = { adminGatewayProvider.currentGateway() },
    )

    private val viewerGatewayProvider = ViewerGatewayProvider(
        settingsRepository = settingsRepository,
        okHttpClient = sharedHttpClient,
        externalImageClient = externalImageHttpClient,
        imageLogger = imageDebugLogger,
    )
    val viewerRepository = ViewerRepository(
        cache = viewerCache,
        gatewayProvider = { viewerGatewayProvider.currentGateway() },
    )
    val viewerFilterRequests = ViewerFilterRequests()
    val viewerImageRepository = ViewerImageRepository(
        cache = viewerCache,
        gatewayProvider = { viewerGatewayProvider.currentGateway() },
        baseUrlProvider = { settingsRepository.currentServerUrl().trim().trimEnd('/') },
        externalImagesEnabledProvider = { settingsRepository.loadExternalImagesEnabled() },
        malojaEnabledProvider = { settingsRepository.currentMetadataMalojaEnabled() },
    )
    val metadataFallbackRepository = RemoteMetadataFallbackRepository(
        // Cliente limpio sin cabeceras del servidor, cookies ni redirecciones.
        client = externalImageHttpClient,
        configProvider = {
            val (enabled, sources) = settingsRepository.currentMetadataFallbackSelection()
            MetadataFallbackConfig(
                enabled = enabled,
                sources = sources.map(MetadataProvider::fromStorage),
                lastfmApiKey = withContext(Dispatchers.IO) {
                    settingsRepository.loadLastfmApiKey()
                }.orEmpty(),
                spotifyClientId = settingsRepository.currentMetadataSpotifyClientId(),
                spotifyClientSecret = withContext(Dispatchers.IO) {
                    settingsRepository.loadSpotifyClientSecret()
                }.orEmpty(),
                malojaEnabled = settingsRepository.currentMetadataMalojaEnabled(),
                malojaFirst = settingsRepository.currentMetadataMalojaFirst(),
            )
        },
    )

    /** En la app de prueba la cola no se envía, para no duplicar scrobbles con la normal. */
    val syncScheduler: SyncScheduler = if (isTestBuild(appContext.packageName)) {
        object : SyncScheduler {
            override fun enqueueSync() = Unit
        }
    } else {
        WorkManagerSyncScheduler(appContext)
    }

    private val profileMalojaClientProvider = ProfileMalojaClientProvider(settingsRepository)
    val scrobbleSender = ScrobbleSender(
        dao = pendingScrobbleDao,
        transport = MalojaScrobbleTransport { profileId ->
            profileMalojaClientProvider.clientFor(profileId)
        },
    )

    suspend fun malojaClientOrNull(): MalojaClient? = malojaClientOrNull(profileId = null)

    suspend fun malojaClientOrNull(profileId: String?): MalojaClient? {
        val url = if (profileId != null) {
            settingsRepository.profileById(profileId)?.url.orEmpty()
        } else {
            settingsRepository.currentServerUrl()
        }
        if (url.isBlank()) return null
        val apiKey = withContext(Dispatchers.IO) {
            if (profileId != null) {
                settingsRepository.loadApiKey(profileId)
            } else {
                settingsRepository.loadApiKey()
            }?.takeIf { it.isNotBlank() }
        }
        return runCatching {
            MalojaClient(
                baseUrl = url,
                apiKey = apiKey,
                okHttpClient = sharedHttpClient,
            )
        }.getOrNull()
    }
}
