package dev.elogisss.majoscrobbler.rules

import android.content.Context
import dev.elogisss.majoscrobbler.backup.ConfigParseResult
import dev.elogisss.majoscrobbler.backup.ConfigYaml
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Persiste reglas y listas de apps en SharedPreferences y las expone como StateFlow. */
class RulesRepository(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _config = MutableStateFlow(load())
    val config: StateFlow<ScrobbleRulesConfig> = _config.asStateFlow()

    @Synchronized
    fun update(transform: (ScrobbleRulesConfig) -> ScrobbleRulesConfig) {
        val next = transform(_config.value)
        _config.value = next
        val yaml = ConfigYaml.export(serverUrl = "", rules = next.rules, apps = next.apps)
        prefs.edit().putString(KEY_CONFIG, yaml).apply()
    }

    fun replace(config: ScrobbleRulesConfig) = update { config }

    private fun load(): ScrobbleRulesConfig {
        val yaml = prefs.getString(KEY_CONFIG, null) ?: return ScrobbleRulesConfig()
        return when (val result = ConfigYaml.parse(yaml)) {
            is ConfigParseResult.Success -> ScrobbleRulesConfig(
                rules = result.config.rules,
                apps = result.config.apps,
            )

            is ConfigParseResult.Failure -> ScrobbleRulesConfig()
        }
    }

    private companion object {
        const val PREFS_NAME = "majoscrobbler_rules"
        const val KEY_CONFIG = "config_yaml"
    }
}
