package dev.elogisss.majoscrobbler.ui.settings

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Normaliza la URL del servidor quitando espacios exteriores. */
internal fun normalizeServerUrl(raw: String): String = raw.trim()

/**
 * Valida la URL del servidor: esquema `http` o `https`, host no vacío, sin espacios internos,
 * query ni fragmento (MalojaClient tampoco los admite).
 */
internal fun isValidServerUrl(raw: String): Boolean {
    val trimmed = normalizeServerUrl(raw)
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
    val schemeEnd = trimmed.indexOf("://")
    if (schemeEnd <= 0) return false
    val scheme = trimmed.substring(0, schemeEnd).lowercase()
    if (scheme != "http" && scheme != "https") return false
    val rest = trimmed.substring(schemeEnd + 3)
    val authority = rest.substringBefore('/').substringBefore('?').substringBefore('#')
    if (authority.isBlank() || authority.startsWith(":")) return false
    val url = trimmed.toHttpUrlOrNull() ?: return false
    return url.host.isNotBlank() && url.query == null && url.fragment == null
}
