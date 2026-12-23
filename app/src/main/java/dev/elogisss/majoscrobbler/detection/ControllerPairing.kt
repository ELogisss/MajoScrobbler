package dev.elogisss.majoscrobbler.detection

/** Registro actual de una sesión multimedia, identificado por [sessionKey]. */
internal data class RegisteredSession<C, K>(
    val controller: C,
    val sessionKey: K,
    val sessionId: String,
)

/** Relación entre un controlador entrante y el registro existente con su misma sesión. */
internal data class ControllerMatch<C, K>(
    val incoming: C,
    val existing: RegisteredSession<C, K>?,
)

/** Resultado puro de emparejar los controladores activos con los ya registrados. */
internal data class ControllerPairing<C, K>(
    val matches: List<ControllerMatch<C, K>>,
    val removed: List<RegisteredSession<C, K>>,
)

/**
 * Empareja [next] con [current] por [sessionKey] (el `sessionToken` de la MediaSession), sin
 * depender de la identidad del objeto MediaController ni del orden dentro de un paquete.
 */
internal fun <C, K> pairControllers(
    current: List<RegisteredSession<C, K>>,
    next: List<C>,
    sessionKey: (C) -> K,
): ControllerPairing<C, K> {
    val remaining = current.toMutableList()
    val matches = next.map { controller ->
        val key = sessionKey(controller)
        val existing = remaining.firstOrNull { it.sessionKey == key }
        if (existing != null) remaining.remove(existing)
        ControllerMatch(controller, existing)
    }
    return ControllerPairing(matches, remaining.toList())
}
