package dev.elogisss.majoscrobbler.detection

import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.rules.ScrobbleRulesConfig
import dev.elogisss.majoscrobbler.rules.filterForQueue
import dev.elogisss.majoscrobbler.scrobble.CompletedPlay
import dev.elogisss.majoscrobbler.scrobble.PlaybackTrack
import dev.elogisss.majoscrobbler.scrobble.ScrobbleThresholds
import dev.elogisss.majoscrobbler.scrobble.ScrobbleTracker
import dev.elogisss.majoscrobbler.settings.DEFAULT_SERVER_PROFILE_ID

/** Instantánea de reproducción tomada de una MediaSession. */
data class PlaybackSnapshot(
    val packageName: String,
    val mediaId: String,
    val title: String,
    val artists: List<String>,
    val album: String?,
    val durationMs: Long,
    val positionMs: Long,
    val isPlaying: Boolean,
    val atEpochMillis: Long,
    /** La sesión se detuvo o desapareció: se cierra la reproducción actual. */
    val stopped: Boolean = false,
    val playbackSpeed: Float = if (isPlaying) 1f else 0f,
    val albumArtists: List<String> = emptyList(),
    /** Claves presentes en la MediaMetadata de la sesión (incluye extras de la app). */
    val metadataKeys: Set<String> = emptySet(),
    /**
     * Identificador de la sesión multimedia concreta. Varias sesiones de la misma app (por
     * ejemplo, música y vídeo de Koda) deben llevar trackers independientes.
     */
    val sessionId: String = packageName,
    /** `true` si la sesión se reproduce en otro dispositivo (Spotify Connect, Cast...). */
    val isRemote: Boolean = false,
)

/**
 * Puente entre las sesiones multimedia (Android) y [ScrobbleTracker]. Mantiene un tracker
 * por paquete, ignora metadatos incompletos y convierte el resultado en [PendingScrobble].
 */
class PlaybackScrobbleEngine(
    private val thresholds: ScrobbleThresholds = ScrobbleThresholds(),
) {
    private val trackers = mutableMapOf<String, ScrobbleTracker>()

    fun onSnapshot(
        snapshot: PlaybackSnapshot,
        ignoreRemotePlayback: Boolean = true,
    ): CompletedPlay? {
        if (snapshot.isRemote && ignoreRemotePlayback && !snapshot.stopped) {
            // No cuenta ni publica "reproduciendo ahora" de otro dispositivo; si había una
            // reproducción local en la misma sesión, congela su tiempo sin sumar el remoto.
            return trackers[snapshot.sessionId]?.onIgnoredRemote(snapshot.atEpochMillis)
        }
        val title = snapshot.title.trim()
        val artists = snapshot.artists.map { it.trim() }.filter { it.isNotEmpty() }
        if (title.isEmpty() || artists.isEmpty()) return null
        val albumArtists = snapshot.albumArtists.map { it.trim() }.filter { it.isNotEmpty() }

        val tracker = trackers.getOrPut(snapshot.sessionId) { ScrobbleTracker(thresholds) }
        val track = PlaybackTrack(
            mediaId = snapshot.mediaId.ifBlank { "$title|${artists.joinToString(",")}" },
            artists = artists,
            title = title,
            album = snapshot.album?.trim()?.takeIf { it.isNotEmpty() },
            durationMs = snapshot.durationMs,
            albumArtists = albumArtists,
            packageName = snapshot.packageName,
            metadataKeys = snapshot.metadataKeys,
        )
        if (snapshot.stopped) return tracker.onStopped(snapshot.atEpochMillis)
        return tracker.onTrackObserved(
            track = track,
            positionMs = snapshot.positionMs,
            isPlaying = snapshot.isPlaying,
            atEpochMillis = snapshot.atEpochMillis,
            playbackSpeed = snapshot.playbackSpeed,
        )
    }

    /** Milisegundos que faltan para el umbral de una sesión activa, o `null` si no aplica. */
    fun msUntilThreshold(sessionId: String, atEpochMillis: Long): Long? =
        trackers[sessionId]?.msUntilThreshold(atEpochMillis)

    /**
     * Retira una sesión multimedia: cierra su tracker acreditando el tiempo hasta
     * [atEpochMillis] (por defecto, sin acreditar reloj) y lo elimina para que un re-registro
     * empiece desde cero.
     */
    fun onSessionRemoved(
        sessionId: String,
        atEpochMillis: Long? = null,
    ): CompletedPlay? =
        trackers.remove(sessionId)?.onStopped(atEpochMillis)
}

/** Convierte una reproducción completada en la fila que se guarda en la cola. */
fun CompletedPlay.toPendingScrobble(
    profileId: String = DEFAULT_SERVER_PROFILE_ID,
): PendingScrobble = PendingScrobble(
    artists = track.artists,
    title = track.title,
    album = track.album,
    durationSeconds = (playedMs / 1000L).coerceAtLeast(0L),
    lengthSeconds = if (track.durationMs > 0L) track.durationMs / 1000L else null,
    time = startedAtEpochSeconds,
    albumArtists = track.albumArtists,
    profileId = profileId,
)

/**
 * Aplica las reglas a una pista completada usando el paquete y las claves de MediaMetadata
 * capturados cuando se reprodujo esa pista, no los del snapshot que la cerró.
 */
fun ScrobbleRulesConfig.filterCompletedPlay(
    completed: CompletedPlay,
    profileId: String = DEFAULT_SERVER_PROFILE_ID,
): PendingScrobble? = filterForQueue(
    pending = completed.toPendingScrobble(profileId = profileId),
    appPackage = completed.track.packageName,
    metadataKeys = completed.track.metadataKeys,
)
