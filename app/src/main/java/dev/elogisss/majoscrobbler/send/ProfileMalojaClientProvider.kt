package dev.elogisss.majoscrobbler.send

import dev.elogisss.majoscrobbler.maloja.MalojaClient
import dev.elogisss.majoscrobbler.network.ServerHttpClient
import dev.elogisss.majoscrobbler.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Crea un cliente Maloja para el perfil al que pertenece cada scrobble, con su URL, API key y
 * cabeceras propias (no las del perfil activo). Devuelve `null` si el perfil ya no existe.
 */
class ProfileMalojaClientProvider(
    private val settingsRepository: SettingsRepository,
) {
    suspend fun clientFor(profileId: String?): MalojaClient? {
        val profile = if (profileId != null) {
            settingsRepository.profileById(profileId)
        } else {
            settingsRepository.currentProfile()
        } ?: return null
        val url = profile.url.trim()
        if (url.isBlank()) return null
        val (apiKey, headers) = withContext(Dispatchers.IO) {
            settingsRepository.loadApiKey(profile.id)?.takeIf { it.isNotBlank() } to
                settingsRepository.loadCustomHeaders(profile.id)
        }
        val scopedHttpClient = ServerHttpClient.create(
            baseUrlProvider = { url },
            headersProvider = { headers },
        )
        return runCatching {
            MalojaClient(
                baseUrl = url,
                apiKey = apiKey,
                okHttpClient = scopedHttpClient,
            )
        }.getOrNull()
    }
}
