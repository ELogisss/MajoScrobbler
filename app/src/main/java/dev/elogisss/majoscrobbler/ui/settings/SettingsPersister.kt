package dev.elogisss.majoscrobbler.ui.settings

import dev.elogisss.majoscrobbler.network.CustomHeader
import dev.elogisss.majoscrobbler.network.ServerOrigin
import dev.elogisss.majoscrobbler.security.AdminSessionManager
import dev.elogisss.majoscrobbler.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class SettingsDraft(
    val serverUrl: String,
    val apiKeyInput: String,
    val headers: List<HeaderDraft>,
    val basicUserInput: String,
    val basicPasswordInput: String,
)

internal sealed interface SettingsPersistResult {
    data object ConfirmationRequired : SettingsPersistResult
    data class Persisted(
        val headers: List<HeaderDraft>,
        val apiKeyInput: String,
        val hasSavedApiKey: Boolean,
        val usedBasicInput: Boolean,
        val originChanged: Boolean,
    ) : SettingsPersistResult
}

private data class StoredCredentials(
    val hasSavedApiKey: Boolean,
    val headers: List<CustomHeader>,
    val hasSavedAdminPassword: Boolean,
)

/**
 * Persiste ajustes de servidor sin mezclar secretos entre orígenes.
 *
 * Si cambia el origen, borra solo lo guardado del servidor anterior y conserva lo que el usuario
 * escribió en la pantalla (API key, cabeceras nuevas/EDITADAS y Basic auth).
 */
internal class SettingsPersister(
    private val settingsRepository: SettingsRepository,
    private val adminSessionManager: AdminSessionManager,
    private val onCredentialsSaved: suspend () -> Unit = {},
) {
    suspend fun persist(
        draft: SettingsDraft,
        originChangeConfirmed: Boolean = false,
    ): SettingsPersistResult {
        val previousUrl = settingsRepository.currentServerUrl().trim()
        val targetUrl = draft.serverUrl.trim()
        val urlChanged = previousUrl != targetUrl
        val originChanged = ServerOrigin.changed(previousUrl, targetUrl)
        val stored = withContext(Dispatchers.IO) {
            StoredCredentials(
                hasSavedApiKey = settingsRepository.loadApiKey() != null,
                headers = settingsRepository.loadCustomHeaders(),
                hasSavedAdminPassword = settingsRepository.loadAdminPassword() != null,
            )
        }
        val hasSavedApiKey = stored.hasSavedApiKey
        val savedHeaders = stored.headers
        val hasAdminCredentials = stored.hasSavedAdminPassword ||
            adminSessionManager.hasActiveSession()
        if (requiresServerChangeConfirmation(
                currentUrl = previousUrl,
                newUrl = targetUrl,
                hasSavedApiKey = hasSavedApiKey,
                hasHeaders = savedHeaders.isNotEmpty(),
                hasSavedAdminPassword = hasAdminCredentials,
            ) && !originChangeConfirmed
        ) {
            return SettingsPersistResult.ConfirmationRequired
        }

        val typedApiKey = draft.apiKeyInput.trim()
        val typedHeaders = draft.headers.toList()
        val typedBasicUser = draft.basicUserInput
        val typedBasicPassword = draft.basicPasswordInput

        if (originChanged) {
            withContext(Dispatchers.IO) {
                settingsRepository.clearApiKey()
                settingsRepository.saveCustomHeaders(emptyList())
                settingsRepository.clearAdminPassword()
            }
            adminSessionManager.logout()
        }
        settingsRepository.setServerUrl(draft.serverUrl)

        val oldHeaderKeys = savedHeaders.map { it.name.trim().lowercase() to it.value }.toSet()
        val keptHeaders = if (originChanged) {
            typedHeaders.filter { header ->
                (header.name.trim().lowercase() to header.value) !in oldHeaderKeys
            }
        } else {
            typedHeaders
        }

        var apiKeySaved = withContext(Dispatchers.IO) {
            settingsRepository.loadApiKey() != null
        }
        val apiKeyInputAfter = if (typedApiKey.isNotEmpty()) {
            withContext(Dispatchers.IO) { settingsRepository.saveApiKey(typedApiKey) }
            apiKeySaved = true
            ""
        } else {
            draft.apiKeyInput
        }

        val mergedHeaders = if (typedBasicUser.isNotEmpty()) {
            keptHeaders.withBasicAuth(typedBasicUser, typedBasicPassword)
        } else {
            keptHeaders
        }
        val normalizedHeaders = mergedHeaders
            .map { HeaderDraft(name = it.name.trim(), value = it.value) }
            .filter { it.name.isNotEmpty() }
        withContext(Dispatchers.IO) {
            settingsRepository.saveCustomHeaders(
                normalizedHeaders.map { CustomHeader(name = it.name, value = it.value) },
            )
        }
        if (urlChanged || typedApiKey.isNotEmpty()) {
            onCredentialsSaved()
        }

        return SettingsPersistResult.Persisted(
            headers = normalizedHeaders,
            apiKeyInput = apiKeyInputAfter,
            hasSavedApiKey = apiKeySaved,
            usedBasicInput = typedBasicUser.isNotEmpty(),
            originChanged = originChanged,
        )
    }
}
