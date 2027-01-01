package dev.elogisss.majoscrobbler.detection

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.data.DEFAULT_SERVER_PROFILE_ID
import dev.elogisss.majoscrobbler.scrobble.ScrobbleThresholds
import dev.elogisss.majoscrobbler.settings.ArtistSeparators
import dev.elogisss.majoscrobbler.settings.splitArtists
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Calcula la posición actual extrapolando desde la última actualización de la MediaSession.
 * Solo avanza mientras el estado está reproduciendo; si la duración es conocida, la limita.
 */
internal fun extrapolatedPositionMs(
    rawPositionMs: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    lastPositionUpdateTimeMs: Long,
    nowElapsedRealtimeMs: Long,
    durationMs: Long,
): Long {
    if (lastPositionUpdateTimeMs <= 0L || rawPositionMs < 0L) {
        return rawPositionMs.coerceAtLeast(0L)
    }
    val positionMs = if (isPlaying) {
        val elapsedMs = (nowElapsedRealtimeMs - lastPositionUpdateTimeMs).coerceAtLeast(0L)
        rawPositionMs.toDouble() + elapsedMs.toDouble() * playbackSpeed
    } else {
        rawPositionMs.toDouble()
    }
    val wholeMs = positionMs.toLong().coerceAtLeast(0L)
    return if (durationMs > 0L) wholeMs.coerceAtMost(durationMs) else wholeMs
}

internal fun metadataTextList(
    value: String?,
    separators: ArtistSeparators = ArtistSeparators(),
): List<String> = splitArtists(value, separators)

/**
 * Detecta reproducción por callbacks de MediaSession (sin polling). Todos los eventos se
 * procesan en un único hilo para que [PlaybackScrobbleEngine] y los trackers sean seguros.
 * Mientras suena una pista se programa un único chequeo diferido al umbral para emitir sin
 * esperar al siguiente callback.
 */
class ScrobbleDetectionService : NotificationListenerService() {
    private val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private data class RegisteredController(
        val controller: MediaController,
        val callback: MediaController.Callback,
        val token: Long,
        val sessionId: String,
    )

    private val engineLock = Any()
    private var engine = PlaybackScrobbleEngine()
    private var engineThresholds: ScrobbleThresholds? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val controllerLock = Any()
    private val registered = mutableListOf<RegisteredController>()
    private var nextControllerToken = 1L
    private var nextSessionId = 1L
    private val lastSnapshots = mutableMapOf<MediaController, PlaybackSnapshot>()
    private val scheduledChecks = mutableMapOf<String, Runnable>()
    @Volatile
    private var artistSeparators = ArtistSeparators()
    private var artistSeparatorsJob: Job? = null

    private var sessionManager: MediaSessionManager? = null
    private var activeListener: MediaSessionManager.OnActiveSessionsChangedListener? = null

    private val componentName: ComponentName by lazy {
        ComponentName(this, ScrobbleDetectionService::class.java)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        ScrobblerRuntime.connected.value = true
        ScrobbleStatusNotifier.start(applicationContext)
        val container = (application as MajoScrobblerApp).container
        artistSeparatorsJob?.cancel()
        artistSeparatorsJob = scope.launch {
            container.settingsRepository.artistSeparators.collect { separators ->
                artistSeparators = separators
            }
        }
        val manager = getSystemService(MediaSessionManager::class.java) ?: return
        sessionManager = manager
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            updateControllers(controllers.orEmpty())
        }
        activeListener = listener
        try {
            manager.addOnActiveSessionsChangedListener(listener, componentName)
            updateControllers(manager.getActiveSessions(componentName).orEmpty())
        } catch (_: SecurityException) {
            // Permiso de acceso a notificaciones revocado mientras el servicio vivía.
            clearControllers()
        }
    }

    override fun onListenerDisconnected() {
        ScrobblerRuntime.connected.value = false
        clearControllers()
        activeListener?.let { sessionManager?.removeOnActiveSessionsChangedListener(it) }
        activeListener = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        ScrobblerRuntime.connected.value = false
        clearControllers()
        scope.cancel()
        dispatcher.close()
        super.onDestroy()
    }

    private fun updateControllers(controllers: List<MediaController?>) {
        val next = controllers.filterNotNull()
        val current = synchronized(controllerLock) { registered.toList() }
        val currentById = current.associateBy { it.sessionId }
        val pairing = pairControllers(
            current = current.map { entry ->
                RegisteredSession(
                    controller = entry.controller,
                    sessionKey = entry.controller.sessionToken,
                    sessionId = entry.sessionId,
                )
            },
            next = next,
            sessionKey = { it.sessionToken },
        )

        val kept = mutableListOf<RegisteredController>()
        val registrations = mutableListOf<Pair<MediaController, String?>>()
        for (match in pairing.matches) {
            val existingSession = match.existing
            if (existingSession == null) {
                registrations += match.incoming to null
                continue
            }
            val entry = currentById.getValue(existingSession.sessionId)
            if (entry.controller === match.incoming) {
                kept += entry
            } else {
                // Mismo sessionToken con un MediaController nuevo: se re-registra el callback
                // reutilizando el tracker de la sesión que sigue viva.
                entry.controller.unregisterCallback(entry.callback)
                lastSnapshots.remove(entry.controller)
                cancelScheduledCheck(entry.sessionId)
                registrations += match.incoming to entry.sessionId
            }
        }

        val removedSessionIds = mutableSetOf<String>()
        for (session in pairing.removed) {
            val entry = currentById.getValue(session.sessionId)
            entry.controller.unregisterCallback(entry.callback)
            lastSnapshots.remove(entry.controller)
            cancelScheduledCheck(entry.sessionId)
            removedSessionIds += entry.sessionId
        }
        synchronized(controllerLock) {
            registered.clear()
            registered.addAll(kept)
        }
        closeTrackers(removedSessionIds)

        for ((controller, reusedSessionId) in registrations) {
            val alreadyRegistered = synchronized(controllerLock) {
                registered.any { it.controller === controller }
            }
            if (alreadyRegistered) continue
            val registration = synchronized(controllerLock) {
                val token = nextControllerToken++
                val sessionId = reusedSessionId ?: "session-${nextSessionId++}"
                val callback = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) = process(controller)
                    override fun onMetadataChanged(metadata: MediaMetadata?) = process(controller)
                    override fun onAudioInfoChanged(info: MediaController.PlaybackInfo) = process(controller)
                    override fun onSessionDestroyed() = process(controller, forceStopped = true)
                }
                controller.registerCallback(callback, mainHandler)
                RegisteredController(controller, callback, token, sessionId).also {
                    registered += it
                }
            }
            process(controller, registration = registration)
        }
    }

    private fun clearControllers() {
        cancelAllScheduledChecks()
        ScrobblerRuntime.nowPlaying.value = emptyMap()
        val sessionIds = (
            synchronized(controllerLock) { registered.map { it.sessionId } } +
                lastSnapshots.values.map { it.sessionId }
            ).toSet()
        lastSnapshots.clear()
        val entries = synchronized(controllerLock) {
            val copy = registered.toList()
            registered.clear()
            copy
        }
        for (entry in entries) {
            entry.controller.unregisterCallback(entry.callback)
        }
        closeTrackers(sessionIds)
    }

    private fun closeTrackers(sessionIds: Set<String>) {
        if (sessionIds.isEmpty()) return
        ScrobblerRuntime.nowPlaying.update { it - sessionIds }
        val now = System.currentTimeMillis()
        synchronized(engineLock) {
            sessionIds.forEach { sessionId ->
                engine.onSessionRemoved(sessionId, atEpochMillis = now)
            }
        }
    }

    private fun isRegistered(controller: MediaController, token: Long): Boolean =
        synchronized(controllerLock) {
            registered.any { it.controller === controller && it.token == token }
        }

    private fun currentRegistration(controller: MediaController): RegisteredController? =
        synchronized(controllerLock) {
            registered.firstOrNull { it.controller === controller }
        }

    private fun process(
        controller: MediaController,
        forceStopped: Boolean = false,
        registration: RegisteredController? = currentRegistration(controller),
    ) {
        if (registration == null) return
        val token = registration.token
        val sessionId = registration.sessionId
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        if (metadata == null || title == null) {
            if (!forceStopped) return
            val previous = lastSnapshots.remove(controller) ?: return
            cancelScheduledCheck(sessionId)
            val stoppedSnapshot = previous.copy(
                isPlaying = false,
                atEpochMillis = System.currentTimeMillis(),
                stopped = true,
                playbackSpeed = 0f,
                sessionId = sessionId,
            )
            submitSnapshot(controller, stoppedSnapshot, token, sessionId)
            return
        }
        val artists = metadataTextList(
            metadata.getString(MediaMetadata.METADATA_KEY_ARTIST),
            artistSeparators,
        )
        val albumArtists = metadataTextList(
            metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
            artistSeparators,
        )
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM)
        val durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)

        val state = controller.playbackState
        val isRemote = controller.playbackInfo?.playbackType ==
            MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE
        val stopped = forceStopped ||
            state == null ||
            state.state == PlaybackState.STATE_STOPPED ||
            state.state == PlaybackState.STATE_NONE
        val isPlayingState = !stopped && state?.state == PlaybackState.STATE_PLAYING
        val playbackSpeed = if (isPlayingState) state?.playbackSpeed ?: 0f else 0f
        val isPlaying = isPlayingState && playbackSpeed > 0f
        val positionMs = extrapolatedPositionMs(
            rawPositionMs = state?.position ?: 0L,
            isPlaying = isPlayingState,
            playbackSpeed = playbackSpeed,
            lastPositionUpdateTimeMs = state?.lastPositionUpdateTime ?: 0L,
            nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
            durationMs = durationMs,
        )

        val snapshot = PlaybackSnapshot(
            packageName = controller.packageName,
            mediaId = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty(),
            title = title,
            artists = artists,
            album = album,
            durationMs = durationMs,
            positionMs = positionMs,
            isPlaying = isPlaying,
            atEpochMillis = System.currentTimeMillis(),
            stopped = stopped,
            playbackSpeed = playbackSpeed,
            albumArtists = albumArtists,
            metadataKeys = metadata.keySet().toSet(),
            sessionId = sessionId,
            isRemote = isRemote,
        )
        if (stopped) {
            lastSnapshots.remove(controller)
        } else {
            lastSnapshots[controller] = snapshot
        }
        cancelScheduledCheck(sessionId)
        submitSnapshot(controller, snapshot, token, sessionId)
    }

    private fun submitSnapshot(
        controller: MediaController,
        snapshot: PlaybackSnapshot,
        token: Long,
        sessionId: String,
    ) {
        val container = (application as MajoScrobblerApp).container
        scope.launch {
            val rulesConfig = container.rulesRepository.config.value
            if (!rulesConfig.apps.allows(snapshot.packageName)) {
                ScrobblerRuntime.nowPlaying.update { it - sessionId }
                mainHandler.post { cancelScheduledCheck(sessionId) }
                return@launch
            }
            val thresholds = runCatching {
                container.settingsRepository.scrobbleThresholds()
            }.getOrDefault(ScrobbleThresholds())
            val ignoreRemote = runCatching {
                container.settingsRepository.loadIgnoreRemotePlayback()
            }.getOrDefault(true)
            val ignoredRemote = snapshot.isRemote && ignoreRemote && !snapshot.stopped
            val (currentEngine, completed) = synchronized(engineLock) {
                if (!isRegistered(controller, token)) return@launch
                val current = if (thresholds != engineThresholds) {
                    engineThresholds = thresholds
                    PlaybackScrobbleEngine(thresholds).also { engine = it }
                } else {
                    engine
                }
                current to current.onSnapshot(
                    snapshot = snapshot,
                    ignoreRemotePlayback = ignoreRemote,
                )
            }
            ScrobblerRuntime.nowPlaying.update { playing ->
                if (snapshot.isPlaying && !snapshot.stopped && !ignoredRemote) {
                    val label = listOf(snapshot.title, snapshot.artists.joinToString(", "))
                        .filter { it.isNotBlank() }
                        .joinToString(" — ")
                    playing + (sessionId to label)
                } else {
                    playing - sessionId
                }
            }
            if (completed != null) {
                val profileId = runCatching {
                    container.settingsRepository.currentProfile().id
                }.getOrDefault(DEFAULT_SERVER_PROFILE_ID)
                val filtered = rulesConfig.filterCompletedPlay(
                    completed = completed,
                    profileId = profileId,
                )
                if (filtered != null) {
                    container.pendingScrobbleDao.insert(filtered)
                    container.syncScheduler.enqueueSync()
                }
            }
            if (ignoredRemote) {
                mainHandler.post { cancelScheduledCheck(sessionId) }
                return@launch
            }
            val delayMs = if (!snapshot.stopped && snapshot.isPlaying) {
                synchronized(engineLock) {
                    currentEngine.msUntilThreshold(sessionId, System.currentTimeMillis())
                }
            } else {
                null
            }
            mainHandler.post {
                cancelScheduledCheck(sessionId)
                if (!isRegistered(controller, token)) return@post
                if (!snapshot.stopped && snapshot.isPlaying && delayMs != null) {
                    val runnable = Runnable { process(controller) }
                    scheduledChecks[sessionId] = runnable
                    mainHandler.postDelayed(runnable, delayMs.coerceAtLeast(0L))
                }
            }
        }
    }

    private fun cancelScheduledCheck(sessionId: String) {
        scheduledChecks.remove(sessionId)?.let { mainHandler.removeCallbacks(it) }
    }

    private fun cancelAllScheduledChecks() {
        for (runnable in scheduledChecks.values) {
            mainHandler.removeCallbacks(runnable)
        }
        scheduledChecks.clear()
    }
}
