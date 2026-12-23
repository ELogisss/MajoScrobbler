package dev.elogisss.majoscrobbler.rules

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RulesRepositoryEditingTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private val prefs by lazy {
        context.getSharedPreferences("majoscrobbler_rules", Context.MODE_PRIVATE)
    }

    @Before
    fun setUp() {
        prefs.edit().clear().commit()
    }

    @After
    fun tearDown() {
        prefs.edit().clear().commit()
    }

    @Test
    fun addEditReorderToggleDeleteAndPresetsPersistInRepository() {
        val repository = RulesRepository(context)
        val first = ScrobbleRule.Replacement(
            id = "first",
            name = "Primera",
            replacements = mapOf(RuleField.TITLE to FieldReplacement("Old", "New")),
            fields = setOf(RuleField.TITLE),
        )
        val second = ScrobbleRule.Extract(
            id = "second",
            name = "Extraer",
            pattern = """(?<artist>.+) - (?<track>.+)""",
        )

        repository.update { it.copy(rules = it.rules.upsertRule(first)) }
        repository.update { it.copy(rules = it.rules.upsertRule(second)) }
        assertEquals(listOf("first", "second"), repository.config.value.rules.map { it.id })

        repository.update { it.copy(rules = it.rules.moveRule("second", -1)) }
        assertEquals(listOf("second", "first"), repository.config.value.rules.map { it.id })

        val editedFirst = first.copy(
            name = "Primera editada",
            replacements = mapOf(RuleField.TITLE to FieldReplacement("Old", "Edited")),
        )
        repository.update { it.copy(rules = it.rules.upsertRule(editedFirst)) }
        assertEquals(listOf("second", "first"), repository.config.value.rules.map { it.id })

        repository.update { it.copy(rules = it.rules.withRuleEnabled("first", false)) }
        assertFalse(repository.config.value.rules.first { it.id == "first" }.enabled)
        assertTrue(repository.config.value.rules.first { it.id == "second" }.enabled)

        repository.update { it.copy(rules = it.rules.togglePreset(RulePresets.remastered)) }
        assertTrue(repository.config.value.rules.hasActivePreset(RulePresets.remastered.id))

        repository.update { it.copy(rules = it.rules.deleteRule("second")) }
        assertEquals(
            listOf("first", RulePresets.remastered.id),
            repository.config.value.rules.map { it.id },
        )

        val reloaded = RulesRepository(context).config.value.rules
        assertEquals(listOf("first", RulePresets.remastered.id), reloaded.map { it.id })
        val persisted = reloaded.first() as ScrobbleRule.Replacement
        assertEquals("Primera editada", persisted.name)
        assertEquals("Edited", persisted.replacements.getValue(RuleField.TITLE).replacement)
        assertFalse(persisted.enabled)

        repository.update { it.copy(rules = it.rules.togglePreset(RulePresets.remastered)) }
        assertEquals(listOf("first"), RulesRepository(context).config.value.rules.map { it.id })
    }

    @Test
    fun onlySongsKodaPresetPersistsUnlessMetadataKey() {
        val repository = RulesRepository(context)
        repository.update { it.copy(rules = it.rules.togglePreset(RulePresets.onlySongsKoda)) }

        val reloaded = RulesRepository(context).config.value.rules.single() as ScrobbleRule.Block
        assertEquals(RulePresets.onlySongsKoda, reloaded)
        assertEquals("com.ivor.ivormusic.SONG_SOURCE", reloaded.unlessMetadataKey)
        assertEquals(setOf("com.ivor.ivormusic"), reloaded.apps)
    }
}
