package dev.elogisss.majoscrobbler.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrobbleRulesEngineTest {
    private fun candidate(
        artists: List<String> = listOf("Artista"),
        title: String = "Canción",
        album: String? = "Álbum",
        app: String = "com.example.music",
        albumArtists: List<String> = emptyList(),
        metadataKeys: Set<String> = emptySet(),
    ) = ScrobbleCandidate(artists, title, album, app, albumArtists, metadataKeys)

    @Test
    fun replacementCleansTitleAndArtists() {
        val engine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Replacement(
                        id = "r1",
                        pattern = """(?i)\s*\(Remastered\)""",
                        replacement = "",
                        fields = setOf(RuleField.TITLE, RuleField.ARTIST),
                    ),
                ),
            ),
        )

        val outcome = engine.apply(candidate(artists = listOf("Artista"), title = "Tema (Remastered)"))

        assertTrue(outcome is RuleOutcome.Replaced)
        val replaced = outcome as RuleOutcome.Replaced
        assertEquals("Tema", replaced.candidate.title)
        assertEquals(listOf("Artista"), replaced.candidate.artists)
        assertEquals(listOf("r1"), replaced.appliedRuleIds)
    }

    @Test
    fun blockRulePreventsScrobble() {
        val engine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(ScrobbleRule.Block(id = "b1", pattern = "Intro", field = RuleField.TITLE, exact = true)),
            ),
        )

        val outcome = engine.apply(candidate(title = "Intro"))

        assertTrue(outcome is RuleOutcome.Blocked)
    }

    @Test
    fun blockExactDoesNotMatchSubstring() {
        val engine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(ScrobbleRule.Block(id = "b1", pattern = "Intro", exact = true)),
            ),
        )

        val outcome = engine.apply(candidate(title = "Introducción"))
        assertTrue(outcome is RuleOutcome.Keep)
    }

    @Test
    fun regexRuleIsScopedToApps() {
        val engine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Block(
                        id = "b1",
                        pattern = "Radio",
                        apps = setOf("com.example.radio"),
                    ),
                ),
            ),
        )

        assertTrue(engine.apply(candidate(title = "Radio 1", app = "com.example.radio")) is RuleOutcome.Blocked)
        assertTrue(engine.apply(candidate(title = "Radio 1", app = "com.example.other")) is RuleOutcome.Keep)
    }

    @Test
    fun invalidRegexIsIgnoredInsteadOfCrashing() {
        val engine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(ScrobbleRule.Block(id = "bad", pattern = "(")),
            ),
        )

        val outcome = engine.apply(candidate(title = "("))
        assertTrue(outcome is RuleOutcome.Keep)
    }

    @Test
    fun appAllowAndBlockLists() {
        val blocked = ScrobbleRulesEngine(
            ScrobbleRulesConfig(apps = AppFilterConfig(blockedApps = setOf("bad.app"))),
        )
        assertTrue(blocked.apply(candidate(app = "bad.app")) is RuleOutcome.Blocked)
        assertTrue(blocked.apply(candidate(app = "good.app")) is RuleOutcome.Keep)

        val allowOnly = ScrobbleRulesEngine(
            ScrobbleRulesConfig(apps = AppFilterConfig(allowedApps = setOf("good.app"))),
        )
        assertTrue(allowOnly.apply(candidate(app = "good.app")) is RuleOutcome.Keep)
        assertTrue(allowOnly.apply(candidate(app = "other.app")) is RuleOutcome.Blocked)
    }

    @Test
    fun disabledRuleIsSkipped() {
        val engine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Block(id = "off", pattern = ".*", enabled = false),
                ),
            ),
        )

        assertTrue(engine.apply(candidate()) is RuleOutcome.Keep)
    }

    @Test
    fun blockUnlessMetadataKeyOnlyBlocksWhenKeyIsMissing() {
        val engine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Block(
                        id = "b1",
                        pattern = ".*",
                        field = RuleField.TITLE,
                        unlessMetadataKey = "app.SONG_SOURCE",
                    ),
                ),
            ),
        )

        assertTrue(engine.apply(candidate(title = "Video")) is RuleOutcome.Blocked)
        assertTrue(
            engine.apply(candidate(title = "Canción", metadataKeys = setOf("app.SONG_SOURCE"))) is RuleOutcome.Keep,
        )
    }

    @Test
    fun onlySongsKodaPresetDiscardsVideosAndKeepsSongs() {
        val engine = ScrobbleRulesEngine(ScrobbleRulesConfig(rules = listOf(RulePresets.onlySongsKoda)))

        assertTrue(engine.apply(candidate(app = "com.ivor.ivormusic")) is RuleOutcome.Blocked)
        assertTrue(
            engine.apply(
                candidate(
                    app = "com.ivor.ivormusic",
                    metadataKeys = setOf("com.ivor.ivormusic.SONG_SOURCE"),
                ),
            ) is RuleOutcome.Keep,
        )
        assertTrue(engine.apply(candidate(app = "com.example.music")) is RuleOutcome.Keep)
    }

    @Test
    fun filterForQueueUsesMetadataKeys() {
        val pending = dev.elogisss.majoscrobbler.data.PendingScrobble(
            artists = listOf("Canal"),
            title = "Video",
            time = 123L,
        )
        val config = ScrobbleRulesConfig(rules = listOf(RulePresets.onlySongsKoda))
        assertEquals(
            null,
            config.filterForQueue(pending, "com.ivor.ivormusic", metadataKeys = emptySet()),
        )
        assertEquals(
            pending,
            config.filterForQueue(
                pending,
                "com.ivor.ivormusic",
                metadataKeys = setOf("com.ivor.ivormusic.SONG_SOURCE"),
            ),
        )
    }

    @Test
    fun validateRegexReturnsMessageForInvalidPattern() {
        assertEquals(null, validateRegex("(?i)fpga"))
        assertTrue(validateRegex("(")!!.contains("inválida", ignoreCase = true))
        assertTrue(validateRegex("") != null)
    }

    @Test
    fun filterForQueueDropsBlockedAndCleansReplaced() {
        val pending = dev.elogisss.majoscrobbler.data.PendingScrobble(
            artists = listOf("Artista"),
            title = "Tema (Remastered)",
            album = "Álbum",
            time = 123L,
        )
        val cleaning = ScrobbleRulesConfig(rules = listOf(RulePresets.remastered))
        val cleaned = cleaning.filterForQueue(pending, "com.example.music")!!
        assertEquals("Tema", cleaned.title)
        assertEquals(123L, cleaned.time)

        val blocking = ScrobbleRulesConfig(rules = listOf(ScrobbleRule.Block(id = "b", pattern = "Tema")))
        assertEquals(null, blocking.filterForQueue(pending, "com.example.music"))
    }

    @Test
    fun caseSensitiveDefaultsToTrueAndCanBeDisabled() {
        val sensitive = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Replacement(
                        id = "r",
                        pattern = "remaster",
                        replacement = "X",
                        fields = setOf(RuleField.TITLE),
                    ),
                ),
            ),
        )
        assertTrue(sensitive.apply(candidate(title = "Remaster")) is RuleOutcome.Keep)

        val inlineFlag = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Replacement(
                        id = "r",
                        pattern = "(?i)remaster",
                        replacement = "X",
                        fields = setOf(RuleField.TITLE),
                    ),
                ),
            ),
        )
        val inlineOutcome = inlineFlag.apply(candidate(title = "Remaster")) as RuleOutcome.Replaced
        assertEquals("X", inlineOutcome.candidate.title)

        val insensitive = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Replacement(
                        id = "r",
                        pattern = "remaster",
                        replacement = "X",
                        fields = setOf(RuleField.TITLE),
                        caseSensitive = false,
                    ),
                ),
            ),
        )
        val outcome = insensitive.apply(candidate(title = "Remaster")) as RuleOutcome.Replaced
        assertEquals("X", outcome.candidate.title)
    }

    @Test
    fun replaceAllDefaultsToTrueAndReplaceFirstOnlyReplacesOne() {
        val allEngine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Replacement(
                        id = "r",
                        pattern = "a",
                        replacement = "b",
                        fields = setOf(RuleField.TITLE),
                    ),
                ),
            ),
        )
        val allOutcome = allEngine.apply(candidate(title = "a a a")) as RuleOutcome.Replaced
        assertEquals("b b b", allOutcome.candidate.title)

        val firstEngine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Replacement(
                        id = "r",
                        pattern = "a",
                        replacement = "b",
                        fields = setOf(RuleField.TITLE),
                        replaceAll = false,
                    ),
                ),
            ),
        )
        val firstOutcome = firstEngine.apply(candidate(title = "a a a")) as RuleOutcome.Replaced
        assertEquals("b a a", firstOutcome.candidate.title)
    }

    @Test
    fun continueOnMatchDefaultsToTrueAndCanStopFollowingRules() {
        val first = ScrobbleRule.Replacement(
            id = "r1",
            pattern = "A",
            replacement = "B",
            fields = setOf(RuleField.TITLE),
        )
        val second = ScrobbleRule.Replacement(
            id = "r2",
            pattern = "B",
            replacement = "C",
            fields = setOf(RuleField.TITLE),
        )
        val chained = ScrobbleRulesEngine(ScrobbleRulesConfig(rules = listOf(first, second)))
            .apply(candidate(title = "A")) as RuleOutcome.Replaced
        assertEquals("C", chained.candidate.title)
        assertEquals(listOf("r1", "r2"), chained.appliedRuleIds)

        val stopped = ScrobbleRulesEngine(
            ScrobbleRulesConfig(rules = listOf(first.copy(continueOnMatch = false), second)),
        ).apply(candidate(title = "A")) as RuleOutcome.Replaced
        assertEquals("B", stopped.candidate.title)
        assertEquals(listOf("r1"), stopped.appliedRuleIds)
    }

    @Test
    fun ruleThatMatchesWithoutChangingStillStopsWhenContinueIsDisabled() {
        val engine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Replacement(
                        id = "same",
                        pattern = "A",
                        replacement = "A",
                        fields = setOf(RuleField.TITLE),
                        continueOnMatch = false,
                    ),
                    ScrobbleRule.Replacement(
                        id = "next",
                        pattern = "A",
                        replacement = "B",
                        fields = setOf(RuleField.TITLE),
                    ),
                ),
            ),
        )

        val outcome = engine.apply(candidate(title = "A"))
        assertTrue(outcome is RuleOutcome.Keep)
        assertEquals("A", (outcome as RuleOutcome.Keep).candidate.title)
    }

    @Test
    fun independentReplacementPerFieldUsesItsOwnSearchAndReplacement() {
        val engine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Replacement(
                        id = "multi",
                        pattern = "",
                        replacement = "",
                        fields = emptySet(),
                        replacements = mapOf(
                            RuleField.TITLE to FieldReplacement("""\s*\[HD]""", ""),
                            RuleField.ARTIST to FieldReplacement("(?i)artist", "A"),
                            RuleField.ALBUM to FieldReplacement("Old", "New"),
                            RuleField.ALBUM_ARTIST to FieldReplacement("VA", "Various"),
                        ),
                    ),
                ),
            ),
        )

        val outcome = engine.apply(
            candidate(
                artists = listOf("Artist"),
                title = "Song [HD]",
                album = "Old Album",
                albumArtists = listOf("VA"),
            ),
        ) as RuleOutcome.Replaced

        assertEquals("Song", outcome.candidate.title)
        assertEquals(listOf("A"), outcome.candidate.artists)
        assertEquals("New Album", outcome.candidate.album)
        assertEquals(listOf("Various"), outcome.candidate.albumArtists)
        assertEquals(listOf("multi"), outcome.appliedRuleIds)
    }

    @Test
    fun extractUpdatesPresentGroupsAndKeepsPreviousValuesForMissingOnes() {
        val engine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Extract(
                        id = "yt",
                        pattern = """(?<artist>.+) - (?<track>.+)""",
                    ),
                ),
            ),
        )
        val outcome = engine.apply(
            candidate(
                artists = listOf("Antiguo"),
                title = "Canal - Canción",
                album = "Álbum previo",
                albumArtists = listOf("Artista álbum"),
            ),
        ) as RuleOutcome.Replaced

        assertEquals("Canción", outcome.candidate.title)
        assertEquals(listOf("Canal"), outcome.candidate.artists)
        assertEquals("Álbum previo", outcome.candidate.album)
        assertEquals(listOf("Artista álbum"), outcome.candidate.albumArtists)
        assertEquals(listOf("yt"), outcome.appliedRuleIds)
    }

    @Test
    fun extractCanUpdateAlbumAndAlbumArtistGroups() {
        val engine = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Extract(
                        id = "all",
                        pattern = """(?<album>.+) :: (?<track>.+) :: (?<artist>.+) :: (?<albumArtist>.+)""",
                        caseSensitive = false,
                    ),
                ),
            ),
        )
        val outcome = engine.apply(
            candidate(
                artists = listOf("Old"),
                title = "ALBUM :: Song :: BAND :: VA",
                album = null,
                albumArtists = emptyList(),
            ),
        ) as RuleOutcome.Replaced

        assertEquals("Song", outcome.candidate.title)
        assertEquals(listOf("BAND"), outcome.candidate.artists)
        assertEquals("ALBUM", outcome.candidate.album)
        assertEquals(listOf("VA"), outcome.candidate.albumArtists)
    }

    @Test
    fun extractRespectsCaseSensitivityContinueAndApps() {
        val pattern = """(?<artist>[A-Z]+) - (?<track>.+)"""
        val sensitive = ScrobbleRulesEngine(
            ScrobbleRulesConfig(rules = listOf(ScrobbleRule.Extract(id = "e", pattern = pattern))),
        )
        assertTrue(sensitive.apply(candidate(title = "artist - song")) is RuleOutcome.Keep)

        val insensitive = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Extract(id = "e", pattern = pattern, caseSensitive = false),
                ),
            ),
        )
        val insensitiveOutcome = insensitive.apply(candidate(title = "artist - song"))
        assertTrue(insensitiveOutcome is RuleOutcome.Replaced)
        assertEquals(listOf("artist"), (insensitiveOutcome as RuleOutcome.Replaced).candidate.artists)

        val scoped = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Extract(
                        id = "e",
                        pattern = pattern,
                        apps = setOf("com.example.youtube"),
                    ),
                ),
            ),
        )
        assertTrue(scoped.apply(candidate(title = "BAND - Song", app = "com.example.other")) is RuleOutcome.Keep)
        assertTrue(scoped.apply(candidate(title = "BAND - Song", app = "com.example.youtube")) is RuleOutcome.Replaced)

        val stopping = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Extract(
                        id = "e1",
                        pattern = """(?<artist>.+) - (?<track>.+)""",
                        continueOnMatch = false,
                    ),
                    ScrobbleRule.Replacement(
                        id = "r2",
                        pattern = "Song",
                        replacement = "Changed",
                        fields = setOf(RuleField.TITLE),
                    ),
                ),
            ),
        )
        val stopped = stopping.apply(candidate(title = "BAND - Song")) as RuleOutcome.Replaced
        assertEquals("Song", stopped.candidate.title)
        assertEquals(listOf("e1"), stopped.appliedRuleIds)
    }

    @Test
    fun blockChecksAlbumArtistWhenFieldIsAlbumArtistOrAllFields() {
        val albumArtistBlock = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(
                    ScrobbleRule.Block(
                        id = "b1",
                        pattern = "Various",
                        field = RuleField.ALBUM_ARTIST,
                    ),
                ),
            ),
        )
        assertTrue(
            albumArtistBlock.apply(candidate(albumArtists = listOf("Various Artists"))) is RuleOutcome.Blocked,
        )
        assertTrue(
            albumArtistBlock.apply(candidate(title = "Various", albumArtists = emptyList())) is RuleOutcome.Keep,
        )

        val allFieldsBlock = ScrobbleRulesEngine(
            ScrobbleRulesConfig(
                rules = listOf(ScrobbleRule.Block(id = "b2", pattern = "Various")),
            ),
        )
        assertTrue(allFieldsBlock.apply(candidate(albumArtists = listOf("Various"))) is RuleOutcome.Blocked)
    }

    @Test
    fun filterForQueuePreservesAndTransformsAlbumArtists() {
        val pending = dev.elogisss.majoscrobbler.data.PendingScrobble(
            artists = listOf("Artista"),
            title = "Tema (Remastered)",
            album = "Álbum",
            time = 123L,
            albumArtists = listOf("Artista del álbum"),
        )
        val cleaned = ScrobbleRulesConfig(rules = listOf(RulePresets.remastered))
            .filterForQueue(pending, "com.example.music")!!
        assertEquals("Tema", cleaned.title)
        assertEquals(listOf("Artista del álbum"), cleaned.albumArtists)

        val extracted = ScrobbleRulesConfig(
            rules = listOf(
                ScrobbleRule.Extract(
                    id = "e",
                    pattern = """(?<artist>.+) - (?<track>.+)""",
                ),
            ),
        ).filterForQueue(pending, "com.example.music")!!
        assertEquals(listOf("Artista"), extracted.artists)
        assertEquals("Tema (Remastered)", extracted.title)
        assertEquals(listOf("Artista del álbum"), extracted.albumArtists)
    }

    @Test
    fun presetsCleanSingleExplicitAndAlbumVersion() {
        val single = ScrobbleRulesEngine(ScrobbleRulesConfig(rules = listOf(RulePresets.singleEp)))
            .apply(candidate(title = "Tema - Single", album = "Álbum (EP)")) as RuleOutcome.Replaced
        assertEquals("Tema", single.candidate.title)
        assertEquals("Álbum", single.candidate.album)

        val explicit = ScrobbleRulesEngine(ScrobbleRulesConfig(rules = listOf(RulePresets.explicitClean)))
            .apply(candidate(title = "Tema (Explicit)", album = "Álbum - Clean")) as RuleOutcome.Replaced
        assertEquals("Tema", explicit.candidate.title)
        assertEquals("Álbum", explicit.candidate.album)

        val explicitUnchanged = ScrobbleRulesEngine(ScrobbleRulesConfig(rules = listOf(RulePresets.explicitClean)))
            .apply(candidate(title = "Clean Bandit", album = "Álbum"))
        assertTrue(explicitUnchanged is RuleOutcome.Keep)

        val albumVersion = ScrobbleRulesEngine(ScrobbleRulesConfig(rules = listOf(RulePresets.albumVersion)))
            .apply(candidate(title = "Tema (Album Version)")) as RuleOutcome.Replaced
        assertEquals("Tema", albumVersion.candidate.title)
    }

    @Test
    fun extractArtistTitlePresetSplitsYoutubeStyleTitle() {
        val outcome = ScrobbleRulesEngine(
            ScrobbleRulesConfig(rules = listOf(RulePresets.extractArtistTitle)),
        ).apply(candidate(artists = listOf("Desconocido"), title = "Canal - Canción")) as RuleOutcome.Replaced

        assertEquals("Canción", outcome.candidate.title)
        assertEquals(listOf("Canal"), outcome.candidate.artists)
        assertTrue(RulePresets.all.any { it.id == RulePresets.remastered.id })
        assertEquals(RulePresets.all.size, RulePresets.all.map { it.id }.toSet().size)
    }
}
