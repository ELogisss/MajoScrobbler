package dev.elogisss.majoscrobbler.ui.rules

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.rules.RuleDraft
import dev.elogisss.majoscrobbler.rules.RuleOutcome
import dev.elogisss.majoscrobbler.rules.RulePreviewSample
import dev.elogisss.majoscrobbler.rules.RuleType
import dev.elogisss.majoscrobbler.rules.ScrobbleCandidate
import dev.elogisss.majoscrobbler.rules.ScrobbleRule
import dev.elogisss.majoscrobbler.rules.ScrobbleRulesConfig
import dev.elogisss.majoscrobbler.rules.ScrobbleRulesEngine
import dev.elogisss.majoscrobbler.rules.deleteRule
import dev.elogisss.majoscrobbler.rules.moveRule
import dev.elogisss.majoscrobbler.rules.toRule
import dev.elogisss.majoscrobbler.rules.togglePreset
import dev.elogisss.majoscrobbler.rules.upsertRule
import dev.elogisss.majoscrobbler.rules.validateRuleDraft
import dev.elogisss.majoscrobbler.rules.withRuleEnabled
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RuleEditorUiState(
    val editingId: String? = null,
    val draft: RuleDraft = RuleDraft(),
    val sample: RulePreviewSample = RulePreviewSample(),
    val saveError: String? = null,
)

data class RulesUiState(
    val config: ScrobbleRulesConfig = ScrobbleRulesConfig(),
    val editor: RuleEditorUiState? = null,
    val testArtist: String = "",
    val testTitle: String = "",
    val testAlbum: String = "",
    val testAlbumArtist: String = "",
    val testAppPackage: String = "",
    val testResult: String? = null,
    val savedNotice: Boolean = false,
)

class RulesViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as MajoScrobblerApp).container
    private val _uiState = MutableStateFlow(
        RulesUiState(config = container.rulesRepository.config.value),
    )
    val uiState: StateFlow<RulesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            container.rulesRepository.config.collect { config ->
                _uiState.update { it.copy(config = config, testResult = null) }
            }
        }
    }

    private fun text(resId: Int, vararg args: Any): String =
        getApplication<Application>().getString(resId, *args)

    private fun updateRules(transform: (List<ScrobbleRule>) -> List<ScrobbleRule>) {
        container.rulesRepository.update { config ->
            config.copy(rules = transform(config.rules))
        }
        _uiState.update {
            it.copy(
                config = container.rulesRepository.config.value,
                savedNotice = false,
                testResult = null,
            )
        }
    }

    fun openNewRule(type: RuleType = RuleType.REPLACEMENT) {
        _uiState.update {
            it.copy(
                editor = RuleEditorUiState(
                    editingId = null,
                    draft = RuleDraft(type = type),
                    sample = RulePreviewSample(),
                ),
                savedNotice = false,
            )
        }
    }

    fun openEditRule(rule: ScrobbleRule) {
        _uiState.update {
            it.copy(
                editor = RuleEditorUiState(
                    editingId = rule.id,
                    draft = RuleDraft.fromRule(rule),
                    sample = RulePreviewSample(),
                ),
                savedNotice = false,
            )
        }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editor = null) }
    }

    fun clearSavedNotice() {
        _uiState.update { it.copy(savedNotice = false) }
    }

    fun onDraftChange(draft: RuleDraft) {
        _uiState.update { state ->
            val editor = state.editor ?: return@update state
            state.copy(editor = editor.copy(draft = draft, saveError = null))
        }
    }

    fun onSampleChange(sample: RulePreviewSample) {
        _uiState.update { state ->
            val editor = state.editor ?: return@update state
            state.copy(editor = editor.copy(sample = sample))
        }
    }

    fun saveEditor() {
        val editor = _uiState.value.editor ?: return
        if (!validateRuleDraft(editor.draft).isValid) {
            _uiState.update { state ->
                state.copy(
                    editor = editor.copy(saveError = text(R.string.rules_save_error_fields)),
                )
            }
            return
        }
        val existingIds = container.rulesRepository.config.value.rules.map { it.id }.toSet()
        val id = editor.editingId ?: generateRuleId(existingIds)
        val rule = editor.draft.toRule(id)
        updateRules { rules -> rules.upsertRule(rule) }
        _uiState.update {
            it.copy(editor = null, savedNotice = true, testResult = null)
        }
    }

    private fun generateRuleId(existingIds: Set<String>): String {
        val base = "rule-${System.currentTimeMillis()}"
        var candidate = base
        var suffix = 1
        while (candidate in existingIds) {
            candidate = "$base-$suffix"
            suffix++
        }
        return candidate
    }

    fun toggleRuleEnabled(id: String, enabled: Boolean) {
        updateRules { rules -> rules.withRuleEnabled(id, enabled) }
    }

    fun moveRule(id: String, direction: Int) {
        updateRules { rules -> rules.moveRule(id, direction) }
    }

    fun deleteRule(id: String) {
        updateRules { rules -> rules.deleteRule(id) }
    }

    fun togglePreset(preset: ScrobbleRule) {
        updateRules { rules -> rules.togglePreset(preset) }
    }

    fun onTestArtistChange(value: String) = _uiState.update {
        it.copy(testArtist = value, testResult = null)
    }

    fun onTestTitleChange(value: String) = _uiState.update {
        it.copy(testTitle = value, testResult = null)
    }

    fun onTestAlbumChange(value: String) = _uiState.update {
        it.copy(testAlbum = value, testResult = null)
    }

    fun onTestAlbumArtistChange(value: String) = _uiState.update {
        it.copy(testAlbumArtist = value, testResult = null)
    }

    fun onTestAppChange(value: String) = _uiState.update {
        it.copy(testAppPackage = value, testResult = null)
    }

    fun runTest() {
        val state = _uiState.value
        val candidate = ScrobbleCandidate(
            artists = splitNames(state.testArtist),
            title = state.testTitle,
            album = state.testAlbum.ifBlank { null },
            appPackage = state.testAppPackage,
            albumArtists = splitNames(state.testAlbumArtist),
        )
        val result = when (val outcome = ScrobbleRulesEngine(state.config).apply(candidate)) {
            is RuleOutcome.Blocked -> text(R.string.rules_test_blocked, outcome.reason)
            is RuleOutcome.Keep -> formatCandidate(text(R.string.rules_test_unchanged), outcome.candidate)
            is RuleOutcome.Replaced -> formatCandidate(
                text(R.string.rules_test_replaced, outcome.appliedRuleIds.joinToString(", ")),
                outcome.candidate,
            )
        }
        _uiState.update { it.copy(testResult = result) }
    }

    private fun splitNames(value: String): List<String> =
        value.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    private fun formatCandidate(prefix: String, candidate: ScrobbleCandidate): String {
        val base = text(
            R.string.rules_test_candidate,
            prefix,
            candidate.artists.joinToString(", "),
            candidate.title,
            candidate.album ?: text(R.string.rules_test_no_album),
        )
        return if (candidate.albumArtists.isEmpty()) {
            base
        } else {
            base + " · " + text(
                R.string.rules_test_album_artist_value,
                candidate.albumArtists.joinToString(", "),
            )
        }
    }
}
