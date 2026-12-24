package dev.elogisss.majoscrobbler.scrobble

import kotlin.math.roundToLong

/**
 * Umbrales configurables de la regla de scrobble.
 *
 * Una pista cuenta si dura más de [minimumTrackDurationMs] y se reprodujo al menos
 * [fraction] de su duración o [maxPlayTimeMs], lo que ocurra primero.
 */
data class ScrobbleThresholds(
    val minimumTrackDurationMs: Long = DEFAULT_MINIMUM_TRACK_DURATION_MS,
    val fraction: Double = DEFAULT_FRACTION,
    val maxPlayTimeMs: Long = DEFAULT_MAX_PLAY_TIME_MS,
    /** Diferencia de posición tolerada sin considerarla un seek. */
    val seekToleranceMs: Long = DEFAULT_SEEK_TOLERANCE_MS,
    /** Posición máxima considerada "inicio de pista" al detectar una repetición. */
    val repeatStartToleranceMs: Long = DEFAULT_REPEAT_START_TOLERANCE_MS,
) {
    init {
        require(minimumTrackDurationMs >= 0L) { "minimumTrackDurationMs must be >= 0" }
        require(fraction > 0.0 && fraction <= 1.0) { "fraction must be in (0, 1]" }
        require(maxPlayTimeMs > 0L) { "maxPlayTimeMs must be > 0" }
        require(seekToleranceMs >= 0L) { "seekToleranceMs must be >= 0" }
        require(repeatStartToleranceMs >= 0L) { "repeatStartToleranceMs must be >= 0" }
    }

    /** Tiempo reproducido necesario para que una pista de [durationMs] cuente. */
    fun requiredPlayTimeMs(durationMs: Long): Long =
        minOf((durationMs * fraction).roundToLong(), maxPlayTimeMs)

    /** La pista debe durar estrictamente más que el mínimo. */
    fun hasMinimumDuration(durationMs: Long): Boolean = durationMs > minimumTrackDurationMs

    companion object {
        const val DEFAULT_MINIMUM_TRACK_DURATION_MS = 30_000L
        const val DEFAULT_FRACTION = 0.5
        const val DEFAULT_MAX_PLAY_TIME_MS = 4 * 60 * 1000L
        const val DEFAULT_SEEK_TOLERANCE_MS = 1_500L
        const val DEFAULT_REPEAT_START_TOLERANCE_MS = 3_000L
    }
}

/** Metadatos de la pista que se está reproduciendo. `durationMs <= 0` significa duración desconocida. */
data class PlaybackTrack(
    val mediaId: String,
    val artists: List<String>,
    val title: String,
    val album: String? = null,
    val durationMs: Long,
    val albumArtists: List<String> = emptyList(),
    /** Paquete de la app que publicó la MediaSession de la pista. */
    val packageName: String = "",
    /** Claves de MediaMetadata capturadas para esta pista (incluye extras de la app). */
    val metadataKeys: Set<String> = emptySet(),
)

/** Reproducción que alcanzó el umbral y debe encolarse como scrobble. */
data class CompletedPlay(
    val track: PlaybackTrack,
    val playedMs: Long,
    /** Timestamp original del inicio de la reproducción (segundos Unix). */
    val startedAtEpochSeconds: Long,
)

/**
 * Máquina de estados pura de "cuándo cuenta un scrobble".
 *
 * Acumula tiempo realmente reproducido a partir de los cambios de posición. Los saltos
 * hacia delante (seek) no cuentan como reproducción; los seeks hacia atrás no borran lo
 * ya reproducido. Una vuelta al inicio de la misma pista se trata como repetición: se
 * cierra la sesión anterior y empieza una nueva con su propio timestamp.
 *
 * Todas las funciones son deterministas: el reloj se pasa como [atEpochMillis].
 */
class ScrobbleTracker(
    private val thresholds: ScrobbleThresholds = ScrobbleThresholds(),
) {
    private data class Session(
        var track: PlaybackTrack,
        val startedAtEpochMillis: Long,
        var playedMs: Long,
        var lastPositionMs: Long,
        var lastObservedAtMs: Long,
        var scrobbled: Boolean,
        var lastIsPlaying: Boolean,
        var lastPlaybackSpeed: Float,
    )

    private var session: Session? = null
    private var awaitingLocalResync: Boolean = false

    val isActive: Boolean get() = session != null
    val playedMs: Long get() = session?.playedMs ?: 0L

    /**
     * Observa la pista actual (cambio de pista, repetición o refresco de metadatos).
     * Devuelve el scrobble de la pista anterior si al cerrarla ya había alcanzado el umbral.
     */
    fun onTrackObserved(
        track: PlaybackTrack,
        positionMs: Long,
        isPlaying: Boolean,
        atEpochMillis: Long,
        playbackSpeed: Float = if (isPlaying) 1f else 0f,
    ): CompletedPlay? {
        val current = session
        if (current == null) {
            awaitingLocalResync = false
            startSession(track, positionMs, isPlaying, playbackSpeed, atEpochMillis)
            return null
        }
        if (!sameTrack(current.track, track)) {
            awaitingLocalResync = false
            val completed = finishCurrent(atEpochMillis)
            startSession(track, positionMs, isPlaying, playbackSpeed, atEpochMillis)
            return completed
        }
        current.track = track
        if (awaitingLocalResync) {
            // Tras ignorar reproducción remota (PC/Cast) no se acredita el salto de posición:
            // se toma la nueva posición local como línea base sin sumar el tiempo remoto.
            awaitingLocalResync = false
            current.lastPositionMs = positionMs
            current.lastObservedAtMs = atEpochMillis
            current.lastIsPlaying = isPlaying
            current.lastPlaybackSpeed = playbackSpeed
            return maybeEmit(current)
        }
        if (isRepeatRestart(current, positionMs)) {
            val completed = finishCurrent(atEpochMillis)
            startSession(track, positionMs, isPlaying, playbackSpeed, atEpochMillis)
            return completed
        }
        return onProgress(positionMs, isPlaying, atEpochMillis, playbackSpeed)
    }

    /**
     * Actualiza la posición de reproducción. Devuelve el scrobble cuando se cruza el
     * umbral (una sola vez por sesión) o cuando un reinicio de pista cierra la sesión
     * anterior ya cualificada.
     */
    fun onProgress(
        positionMs: Long,
        isPlaying: Boolean,
        atEpochMillis: Long,
        playbackSpeed: Float = if (isPlaying) 1f else 0f,
    ): CompletedPlay? {
        val current = session ?: return null
        if (!isPlaying || playbackSpeed <= 0f) {
            creditClock(current, atEpochMillis)
            current.lastPositionMs = positionMs
            current.lastObservedAtMs = atEpochMillis
            current.lastIsPlaying = isPlaying
            current.lastPlaybackSpeed = playbackSpeed
            return maybeEmit(current)
        }
        if (isRepeatRestart(current, positionMs)) {
            val completed = finishCurrent(atEpochMillis)
            startSession(current.track, positionMs, isPlaying, playbackSpeed, atEpochMillis)
            return completed
        }

        val elapsedMs = (atEpochMillis - current.lastObservedAtMs).coerceAtLeast(0L)
        val expectedMs = (elapsedMs * current.lastPlaybackSpeed).roundToLong()
        val deltaMs = positionMs - current.lastPositionMs
        val countedMs = when {
            // Seek hacia delante: solo cuenta el tiempo real transcurrido a la velocidad actual.
            deltaMs > expectedMs + thresholds.seekToleranceMs -> expectedMs
            // La posición retrocede mucho de golpe: seek hacia atrás, no suma ni borra.
            deltaMs < -thresholds.seekToleranceMs -> 0L
            // Posición estancada o redondeada mientras suena: cuenta el reloj real.
            deltaMs <= 0L -> expectedMs
            // Avance normal: si el reproductor informa de menos, completa con el reloj.
            else -> maxOf(deltaMs, expectedMs)
        }
        val accumulatedMs = current.playedMs + countedMs
        current.playedMs = if (current.track.durationMs > 0L) {
            accumulatedMs.coerceAtMost(current.track.durationMs)
        } else {
            // Duración desconocida: acumula pero no cualifica hasta que llegue la duración real.
            accumulatedMs
        }
        current.lastPositionMs = positionMs
        current.lastObservedAtMs = atEpochMillis
        current.lastIsPlaying = isPlaying
        current.lastPlaybackSpeed = playbackSpeed
        return maybeEmit(current)
    }

    /** Cierra la sesión actual (p. ej. al parar la reproducción). */
    fun onStopped(atEpochMillis: Long? = null): CompletedPlay? {
        awaitingLocalResync = false
        return finishCurrent(atEpochMillis)
    }

    /**
     * La sesión pasó a reproducirse en otro dispositivo (PC, Cast) y se ignora: acredita solo
     * el tiempo local hasta ahora, pausa la acumulación y espera a que vuelva a ser local para
     * resincronizar la posición sin contar el tiempo remoto.
     */
    fun onIgnoredRemote(atEpochMillis: Long): CompletedPlay? {
        val current = session ?: return null
        creditClock(current, atEpochMillis)
        current.lastObservedAtMs = atEpochMillis
        current.lastIsPlaying = false
        current.lastPlaybackSpeed = 0f
        awaitingLocalResync = true
        return maybeEmit(current)
    }

    /**
     * Tiempo que falta para alcanzar el umbral si la sesión sigue reproduciendo sin eventos.
     * Devuelve `null` si no hay sesión pendiente o la pista no puede cualificar.
     */
    fun msUntilThreshold(atEpochMillis: Long): Long? {
        val current = session ?: return null
        if (current.scrobbled) return null
        if (!thresholds.hasMinimumDuration(current.track.durationMs)) return null
        val requiredMs = thresholds.requiredPlayTimeMs(current.track.durationMs)
        var effectiveMs = current.playedMs
        if (current.lastIsPlaying && current.lastPlaybackSpeed > 0f) {
            val elapsedMs = (atEpochMillis - current.lastObservedAtMs).coerceAtLeast(0L)
            val remainingDuration = if (current.track.durationMs > 0L) {
                (current.track.durationMs - current.playedMs).coerceAtLeast(0L)
            } else {
                Long.MAX_VALUE
            }
            val expectedMs = (elapsedMs * current.lastPlaybackSpeed).roundToLong()
            effectiveMs += minOf(expectedMs, remainingDuration)
        }
        if (effectiveMs >= requiredMs) return 0L
        return requiredMs - effectiveMs
    }

    /** Olvida la sesión actual sin emitir nada. */
    fun reset() {
        session = null
        awaitingLocalResync = false
    }

    private fun startSession(
        track: PlaybackTrack,
        positionMs: Long,
        isPlaying: Boolean,
        playbackSpeed: Float,
        atEpochMillis: Long,
    ) {
        awaitingLocalResync = false
        session = Session(
            track = track,
            startedAtEpochMillis = atEpochMillis,
            playedMs = 0L,
            lastPositionMs = positionMs,
            lastObservedAtMs = atEpochMillis,
            scrobbled = false,
            lastIsPlaying = isPlaying,
            lastPlaybackSpeed = playbackSpeed,
        )
    }

    private fun finishCurrent(atEpochMillis: Long? = null): CompletedPlay? {
        val current = session ?: return null
        if (atEpochMillis != null) creditClock(current, atEpochMillis)
        val completed = maybeEmit(current)
        session = null
        awaitingLocalResync = false
        return completed
    }

    /**
     * Acredita el tiempo de reloj transcurrido desde la última observación si el último estado
     * era reproduciendo con velocidad > 0, limitado a la duración restante de la pista.
     */
    private fun creditClock(current: Session, atEpochMillis: Long) {
        if (!current.lastIsPlaying || current.lastPlaybackSpeed <= 0f) return
        val elapsedMs = (atEpochMillis - current.lastObservedAtMs).coerceAtLeast(0L)
        if (elapsedMs <= 0L) return
        val remainingDurationMs = if (current.track.durationMs > 0L) {
            (current.track.durationMs - current.playedMs).coerceAtLeast(0L)
        } else {
            Long.MAX_VALUE
        }
        val creditedMs = (elapsedMs * current.lastPlaybackSpeed).roundToLong()
        current.playedMs += minOf(creditedMs, remainingDurationMs)
        current.lastObservedAtMs = atEpochMillis
    }

    private fun maybeEmit(current: Session): CompletedPlay? {
        if (current.scrobbled) return null
        if (!thresholds.hasMinimumDuration(current.track.durationMs)) return null
        val requiredMs = thresholds.requiredPlayTimeMs(current.track.durationMs)
        if (current.playedMs < requiredMs) return null
        current.scrobbled = true
        return CompletedPlay(
            track = current.track,
            playedMs = current.playedMs,
            startedAtEpochSeconds = current.startedAtEpochMillis / 1000L,
        )
    }

    private fun sameTrack(a: PlaybackTrack, b: PlaybackTrack): Boolean =
        a.mediaId == b.mediaId && a.title == b.title && a.artists == b.artists

    private fun isRepeatRestart(current: Session, positionMs: Long): Boolean {
        val movedBackMs = current.lastPositionMs - positionMs
        return movedBackMs > thresholds.seekToleranceMs &&
            positionMs <= thresholds.repeatStartToleranceMs
    }
}
