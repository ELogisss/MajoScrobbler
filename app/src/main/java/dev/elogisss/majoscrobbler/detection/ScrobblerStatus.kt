package dev.elogisss.majoscrobbler.detection

import kotlinx.coroutines.flow.MutableStateFlow

/** Estado vivo del servicio de escucha; lo escribe [ScrobbleDetectionService]. */
object ScrobblerRuntime {
    val connected = MutableStateFlow(false)

    /** Pista sonando por sesión multimedia ("título — artista"). */
    val nowPlaying = MutableStateFlow<Map<String, String>>(emptyMap())
}

/** Motivo por el que no se están registrando o enviando scrobbles. */
enum class ScrobblerProblem { NO_ACCESS, DISCONNECTED, NO_SERVER }

fun scrobblerProblem(
    accessGranted: Boolean,
    connected: Boolean,
    serverConfigured: Boolean,
): ScrobblerProblem? = when {
    !accessGranted -> ScrobblerProblem.NO_ACCESS
    !connected -> ScrobblerProblem.DISCONNECTED
    !serverConfigured -> ScrobblerProblem.NO_SERVER
    else -> null
}
