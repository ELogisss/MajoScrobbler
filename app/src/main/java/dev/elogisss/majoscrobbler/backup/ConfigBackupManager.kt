package dev.elogisss.majoscrobbler.backup

import dev.elogisss.majoscrobbler.appearance.AppearanceRepository
import dev.elogisss.majoscrobbler.network.ServerOrigin
import dev.elogisss.majoscrobbler.rules.RulesRepository
import dev.elogisss.majoscrobbler.rules.ScrobbleRulesConfig
import dev.elogisss.majoscrobbler.security.AdminSessionManager
import dev.elogisss.majoscrobbler.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ImportOutcome {
    data class Success(val ruleCount: Int) : ImportOutcome
    data class Error(val message: String) : ImportOutcome
}

/** Exporta e importa la configuración completa de la app (sin exponer secretos por defecto). */
class ConfigBackupManager(
    private val settingsRepository: SettingsRepository,
    private val rulesRepository: RulesRepository,
    private val appearanceRepository: AppearanceRepository? = null,
    private val adminSessionManager: AdminSessionManager? = null,
) {
    suspend fun exportYaml(includeApiKey: Boolean): String {
        val rulesConfig = rulesRepository.config.value
        val (apiKey, headers) = withContext(Dispatchers.IO) {
            settingsRepository.loadApiKey() to settingsRepository.loadCustomHeaders()
        }
        return ConfigYaml.export(
            serverUrl = settingsRepository.currentServerUrl(),
            rules = rulesConfig.rules,
            apps = rulesConfig.apps,
            apiKey = apiKey,
            includeApiKey = includeApiKey,
            appearance = appearanceRepository?.current(),
            headers = headers,
        )
    }

    suspend fun importYaml(yamlText: String, mode: ImportMode): ImportOutcome {
        val imported = when (val parsed = ConfigYaml.parse(yamlText)) {
            is ConfigParseResult.Failure -> return ImportOutcome.Error(parsed.message)
            is ConfigParseResult.Success -> parsed.config
        }
        val rulesConfig = rulesRepository.config.value
        val (apiKey, headers) = withContext(Dispatchers.IO) {
            settingsRepository.loadApiKey() to settingsRepository.loadCustomHeaders()
        }
        val existing = ParsedConfig(
            serverUrl = settingsRepository.currentServerUrl(),
            apiKey = apiKey,
            rules = rulesConfig.rules,
            apps = rulesConfig.apps,
            appearance = appearanceRepository?.current(),
            headers = headers,
        )
        val merged = ConfigYaml.merge(existing, imported, mode)
        val effectiveServerUrl = merged.serverUrl?.takeIf { it.isNotBlank() }
            ?: existing.serverUrl.orEmpty()
        val originChanged = ServerOrigin.changed(
            existing.serverUrl.orEmpty(),
            effectiveServerUrl,
        )
        if (originChanged) {
            withContext(Dispatchers.IO) {
                settingsRepository.clearApiKey()
                settingsRepository.saveCustomHeaders(emptyList())
                settingsRepository.clearAdminPassword()
            }
            adminSessionManager?.logout()
        }
        rulesRepository.replace(ScrobbleRulesConfig(rules = merged.rules, apps = merged.apps))
        merged.serverUrl?.let { settingsRepository.setServerUrl(it) }
        val mergedApiKey = merged.apiKey
        if (!mergedApiKey.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                settingsRepository.saveApiKey(mergedApiKey)
            }
        }
        val mergedHeaders = merged.headers
        if (mergedHeaders != null) {
            withContext(Dispatchers.IO) {
                settingsRepository.saveCustomHeaders(mergedHeaders)
            }
        }
        if (appearanceRepository != null) {
            merged.appearance?.let { appearanceRepository.update(it) }
        }
        return ImportOutcome.Success(ruleCount = merged.rules.size)
    }
}
