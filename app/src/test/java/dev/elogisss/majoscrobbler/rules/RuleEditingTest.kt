package dev.elogisss.majoscrobbler.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEditingTest {
    private fun replacement(id: String, enabled: Boolean = true) = ScrobbleRule.Replacement(
        id = id,
        name = id,
        pattern = "a",
        replacement = "b",
        fields = setOf(RuleField.TITLE),
        enabled = enabled,
    )

    private fun block(id: String) = ScrobbleRule.Block(
        id = id,
        name = id,
        pattern = "Radio",
    )

    @Test
    fun moveRuleMovesUpAndDownAndClampsAtEnds() {
        val rules = listOf(replacement("a"), block("b"), replacement("c"))

        assertEquals(listOf("b", "a", "c"), rules.moveRule("b", -1).map { it.id })
        assertEquals(listOf("a", "c", "b"), rules.moveRule("b", 1).map { it.id })
        assertEquals(listOf("a", "b", "c"), rules.moveRule("a", -1).map { it.id })
        assertEquals(listOf("a", "b", "c"), rules.moveRule("c", 1).map { it.id })
        assertEquals(listOf("a", "b", "c"), rules.moveRule("missing", 1).map { it.id })
    }

    @Test
    fun moveRulePreservesRuleContents() {
        val a = replacement("a")
        val b = block("b")
        val moved = listOf(a, b).moveRule("b", -1)
        assertEquals(listOf(b, a), moved)
    }

    @Test
    fun upsertRuleAppendsNewAndReplacesInPlaceWhenEditing() {
        val a = replacement("a")
        val b = block("b")
        val initial = listOf(a, b)

        val added = initial.upsertRule(replacement("c"))
        assertEquals(listOf("a", "b", "c"), added.map { it.id })

        val edited = added.upsertRule(
            ScrobbleRule.Replacement(
                id = "a",
                name = "Editada",
                pattern = "x",
                replacement = "y",
                fields = setOf(RuleField.TITLE),
            ),
        )
        assertEquals(listOf("a", "b", "c"), edited.map { it.id })
        val updated = edited.first() as ScrobbleRule.Replacement
        assertEquals("Editada", updated.name)
        assertEquals("x", updated.pattern)
    }

    @Test
    fun deleteRuleRemovesOnlyMatchingRule() {
        val rules = listOf(replacement("a"), block("b"), replacement("c"))
        assertEquals(listOf("a", "c"), rules.deleteRule("b").map { it.id })
        assertEquals(listOf("a", "b", "c"), rules.deleteRule("missing").map { it.id })
    }

    @Test
    fun withRuleEnabledTogglesOnlyTargetAndWorksForAllTypes() {
        val extract = ScrobbleRule.Extract(id = "e", pattern = "(?<track>.+)")
        val rules = listOf(replacement("r"), block("b"), extract)

        val disabled = rules.withRuleEnabled("b", false)
        assertTrue((disabled[0] as ScrobbleRule.Replacement).enabled)
        assertFalse((disabled[1] as ScrobbleRule.Block).enabled)
        assertTrue((disabled[2] as ScrobbleRule.Extract).enabled)

        val reEnabled = disabled.withRuleEnabled("b", true)
        assertTrue((reEnabled[1] as ScrobbleRule.Block).enabled)
        assertEquals(listOf("r", "b", "e"), reEnabled.map { it.id })
    }

    @Test
    fun togglePresetAddsRemovesAndReactivatesDisabledPreset() {
        val preset = RulePresets.remastered

        val added = emptyList<ScrobbleRule>().togglePreset(preset)
        assertEquals(listOf(preset), added)
        assertTrue(added.hasActivePreset(preset.id))

        val removed = added.togglePreset(preset)
        assertTrue(removed.isEmpty())
        assertFalse(removed.hasActivePreset(preset.id))

        val disabled = listOf(preset.copy(enabled = false))
        assertFalse(disabled.hasActivePreset(preset.id))
        val reactivated = disabled.togglePreset(preset)
        assertEquals(1, reactivated.size)
        assertTrue(reactivated.hasActivePreset(preset.id))
        assertTrue(reactivated.first().enabled)
    }

    @Test
    fun togglePresetDoesNotTouchOtherRules() {
        val other = replacement("other")
        val rules = listOf(other)
        val next = rules.togglePreset(RulePresets.explicitClean)
        assertEquals(listOf("other", RulePresets.explicitClean.id), next.map { it.id })
        assertEquals(listOf("other"), next.togglePreset(RulePresets.explicitClean).map { it.id })
    }
}
