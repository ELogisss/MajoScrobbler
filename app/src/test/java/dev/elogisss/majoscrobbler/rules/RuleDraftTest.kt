package dev.elogisss.majoscrobbler.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleDraftTest {
    @Test
    fun replacementDraftSkipsEmptyFieldsAndBuildsPerFieldReplacements() {
        val draft = RuleDraft(
            type = RuleType.REPLACEMENT,
            name = "  Limpiar  ",
            apps = setOf("com.example.music"),
            caseSensitive = false,
            continueOnMatch = false,
            replaceAll = false,
            fieldReplacements = mapOf(
                RuleField.TITLE to FieldReplacementDraft("""\s*\[HD]""", ""),
                RuleField.ARTIST to FieldReplacementDraft("", "no se usa"),
                RuleField.ALBUM_ARTIST to FieldReplacementDraft("VA", "Various Artists"),
            ),
        )
        assertTrue(validateRuleDraft(draft).isValid)

        val rule = draft.toRule("r") as ScrobbleRule.Replacement
        assertEquals("r", rule.id)
        assertEquals("Limpiar", rule.name)
        assertEquals(setOf("com.example.music"), rule.apps)
        assertEquals(setOf(RuleField.TITLE, RuleField.ALBUM_ARTIST), rule.replacements.keys)
        assertEquals(setOf(RuleField.TITLE, RuleField.ALBUM_ARTIST), rule.fields)
        assertEquals(FieldReplacement("""\s*\[HD]""", ""), rule.replacements[RuleField.TITLE])
        assertEquals(FieldReplacement("VA", "Various Artists"), rule.replacements[RuleField.ALBUM_ARTIST])
        assertFalse(rule.caseSensitive)
        assertFalse(rule.continueOnMatch)
        assertFalse(rule.replaceAll)
    }

    @Test
    fun replacementValidationReportsErrorOnTheInvalidFieldOnly() {
        val draft = RuleDraft(
            type = RuleType.REPLACEMENT,
            fieldReplacements = mapOf(
                RuleField.TITLE to FieldReplacementDraft("(valido)", "x"),
                RuleField.ALBUM to FieldReplacementDraft("([", "y"),
            ),
        )
        val validation = validateRuleDraft(draft)
        assertFalse(validation.isValid)
        assertEquals(setOf(RuleField.ALBUM), validation.fieldErrors.keys)
        assertTrue(validation.fieldErrors.getValue(RuleField.ALBUM).contains("inválida", ignoreCase = true))
        assertNull(validation.generalError)
    }

    @Test
    fun replacementRequiresAtLeastOneNonEmptySearchField() {
        val draft = RuleDraft(
            type = RuleType.REPLACEMENT,
            fieldReplacements = mapOf(
                RuleField.TITLE to FieldReplacementDraft("", "solo reemplazo"),
            ),
        )
        val validation = validateRuleDraft(draft)
        assertFalse(validation.isValid)
        assertEquals(RuleDraftProblem.NO_REPLACEMENT_FIELDS, validation.generalError)
        assertTrue(validation.fieldErrors.isEmpty())
    }

    @Test
    fun extractValidationRejectsEmptyAndInvalidRegexAndAcceptsNamedGroups() {
        assertNotNull(validateRuleDraft(RuleDraft(type = RuleType.EXTRACT)).extractError)
        val invalid = validateRuleDraft(
            RuleDraft(type = RuleType.EXTRACT, extractPattern = "(?<artist>["),
        )
        assertFalse(invalid.isValid)
        assertTrue(invalid.extractError!!.contains("inválida", ignoreCase = true))

        val valid = validateRuleDraft(
            RuleDraft(
                type = RuleType.EXTRACT,
                extractPattern = """(?<artist>.+) - (?<track>.+)""",
                caseSensitive = false,
            ),
        )
        assertTrue(valid.isValid)
        val rule = RuleDraft(
            type = RuleType.EXTRACT,
            extractPattern = """(?<artist>.+) - (?<track>.+)""",
            caseSensitive = false,
            continueOnMatch = false,
        ).toRule("e") as ScrobbleRule.Extract
        assertEquals("""(?<artist>.+) - (?<track>.+)""", rule.pattern)
        assertFalse(rule.caseSensitive)
        assertFalse(rule.continueOnMatch)
    }

    @Test
    fun blockValidationRejectsInvalidRegexAndBuildsExactFieldRule() {
        val invalid = validateRuleDraft(
            RuleDraft(type = RuleType.BLOCK, blockPattern = "("),
        )
        assertFalse(invalid.isValid)
        assertNotNull(invalid.blockError)

        val draft = RuleDraft(
            type = RuleType.BLOCK,
            blockPattern = "Intro",
            blockField = RuleField.TITLE,
            blockExact = true,
            blockUnlessMetadataKey = "  app.SONG_SOURCE  ",
            apps = setOf("com.example.radio"),
        )
        assertTrue(validateRuleDraft(draft).isValid)
        val rule = draft.toRule("b") as ScrobbleRule.Block
        assertEquals("Intro", rule.pattern)
        assertEquals(RuleField.TITLE, rule.field)
        assertTrue(rule.exact)
        assertEquals("app.SONG_SOURCE", rule.unlessMetadataKey)
        assertEquals(setOf("com.example.radio"), rule.apps)
    }

    @Test
    fun fromRuleReadsPerFieldLegacyAndExtractAndBlockRules() {
        val perField = ScrobbleRule.Replacement(
            id = "per-field",
            name = "Per field",
            replacements = mapOf(
                RuleField.TITLE to FieldReplacement("""\s*\[HD]""", ""),
                RuleField.ALBUM_ARTIST to FieldReplacement("VA", "Various"),
            ),
            apps = setOf("app.one"),
            enabled = false,
            caseSensitive = false,
            continueOnMatch = false,
            replaceAll = false,
        )
        val draft = RuleDraft.fromRule(perField)
        assertEquals(RuleType.REPLACEMENT, draft.type)
        assertEquals("Per field", draft.name)
        assertEquals("""\s*\[HD]""", draft.field(RuleField.TITLE).pattern)
        assertEquals("VA", draft.field(RuleField.ALBUM_ARTIST).pattern)
        assertEquals("", draft.field(RuleField.ARTIST).pattern)
        assertEquals(setOf("app.one"), draft.apps)
        assertFalse(draft.enabled)
        assertFalse(draft.caseSensitive)
        assertFalse(draft.continueOnMatch)
        assertFalse(draft.replaceAll)

        val legacy = ScrobbleRule.Replacement(
            id = "legacy",
            pattern = "Remastered",
            replacement = "",
            fields = setOf(RuleField.TITLE, RuleField.ALBUM),
        )
        val legacyDraft = RuleDraft.fromRule(legacy)
        assertEquals("Remastered", legacyDraft.field(RuleField.TITLE).pattern)
        assertEquals("Remastered", legacyDraft.field(RuleField.ALBUM).pattern)
        assertEquals("", legacyDraft.field(RuleField.ARTIST).pattern)

        val extractDraft = RuleDraft.fromRule(RulePresets.extractArtistTitle)
        assertEquals(RuleType.EXTRACT, extractDraft.type)
        assertEquals(RulePresets.extractArtistTitle.pattern, extractDraft.extractPattern)

        val blockDraft = RuleDraft.fromRule(
            ScrobbleRule.Block(
                id = "b",
                pattern = "Radio",
                field = RuleField.TITLE,
                exact = true,
                unlessMetadataKey = "app.SONG_SOURCE",
            ),
        )
        assertEquals(RuleType.BLOCK, blockDraft.type)
        assertEquals("Radio", blockDraft.blockPattern)
        assertEquals(RuleField.TITLE, blockDraft.blockField)
        assertTrue(blockDraft.blockExact)
        assertEquals("app.SONG_SOURCE", blockDraft.blockUnlessMetadataKey)
    }

    @Test
    fun previewRuleDraftTransformsSampleForReplacementExtractAndBlock() {
        val replacement = RuleDraft(
            type = RuleType.REPLACEMENT,
            fieldReplacements = mapOf(
                RuleField.TITLE to FieldReplacementDraft("""\s*\(Remastered\)""", ""),
                RuleField.ALBUM_ARTIST to FieldReplacementDraft("VA", "Various Artists"),
            ),
        )
        val sample = RulePreviewSample(
            artist = "Artista",
            title = "Tema (Remastered)",
            album = "Álbum",
            albumArtist = "VA",
        )
        val replaced = previewRuleDraft(replacement, sample) as RuleOutcome.Replaced
        assertEquals("Tema", replaced.candidate.title)
        assertEquals(listOf("Various Artists"), replaced.candidate.albumArtists)

        val extract = RuleDraft(
            type = RuleType.EXTRACT,
            extractPattern = """(?<artist>.+) - (?<track>.+)""",
        )
        val extracted = previewRuleDraft(
            extract,
            sample.copy(artist = "Viejo", title = "Canal - Canción"),
        ) as RuleOutcome.Replaced
        assertEquals(listOf("Canal"), extracted.candidate.artists)
        assertEquals("Canción", extracted.candidate.title)

        val block = RuleDraft(
            type = RuleType.BLOCK,
            blockPattern = "Remastered",
            blockField = RuleField.TITLE,
        )
        val blocked = previewRuleDraft(block, sample)
        assertTrue(blocked is RuleOutcome.Blocked)

        val keep = previewRuleDraft(
            replacement,
            sample.copy(title = "Tema limpio", albumArtist = "Artista del álbum"),
        )
        assertTrue(keep is RuleOutcome.Keep)
    }

    @Test
    fun previewReturnsNullWhileDraftHasInvalidRegex() {
        val invalid = RuleDraft(
            type = RuleType.BLOCK,
            blockPattern = "(",
        )
        assertNull(previewRuleDraft(invalid, RulePreviewSample()))
    }

    @Test
    fun previewRuleWithAppScopeUsesConfiguredAppSoItStillApplies() {
        val rule = ScrobbleRule.Replacement(
            id = "scoped",
            pattern = "A",
            replacement = "B",
            fields = setOf(RuleField.TITLE),
            apps = setOf("com.example.scoped"),
        )
        val outcome = previewRule(rule, RulePreviewSample(title = "A")) as RuleOutcome.Replaced
        assertEquals("B", outcome.candidate.title)
    }

    @Test
    fun previewSampleConvertsCommaSeparatedArtistsAndBlankAlbum() {
        val candidate = RulePreviewSample(
            artist = "Uno, Dos",
            title = "Tema",
            album = " ",
            albumArtist = "Álbum Artista",
        ).toCandidate("app")
        assertEquals(listOf("Uno", "Dos"), candidate.artists)
        assertNull(candidate.album)
        assertEquals(listOf("Álbum Artista"), candidate.albumArtists)
    }
}
