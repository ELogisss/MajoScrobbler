package dev.elogisss.majoscrobbler.rules

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.backup.ConfigParseResult
import dev.elogisss.majoscrobbler.backup.ConfigYaml
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * YAML realista generado por ConfigYaml.export de la versión anterior (esquema version: 1 con
 * pattern/replacement/fields y reglas block). Debe seguir cargándose sin perder reglas ni apps.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RulesRepositoryLegacyYamlTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private val prefs by lazy {
        context.getSharedPreferences("majoscrobbler_rules", Context.MODE_PRIVATE)
    }

    private val legacyYaml = """
        version: 1
        settings:
          server_url: https://maloja.example
        apps:
          allowed:
          - com.example.music
          blocked:
          - bad.app
        rules:
        - type: replacement
          id: clean-remaster
          pattern: '(?i)\s*\(Remastered\)'
          replacement: ''
          fields:
          - album
          - title
          apps:
          - com.example.music
          enabled: true
        - type: block
          id: no-radio
          pattern: Radio
          field: title
          exact: false
          apps: []
          enabled: true
        appearance:
          color: own
          theme: dark
          shapes: bold
          density: compact
          motion: standard
          nav_bar: legacy
          tab_labels: always
          hide_nav_on_scroll: false
          ambient_background: normal
          ambient_speed: normal
        headers:
        - name: Authorization
    """.trimIndent()

    @Before
    fun setUp() {
        prefs.edit().clear().commit()
    }

    @After
    fun tearDown() {
        prefs.edit().clear().commit()
    }

    @Test
    fun configYamlParsesCurrentVersionFixtureWithoutLosingRules() {
        val parsed = ConfigYaml.parse(legacyYaml)
        assertTrue(parsed is ConfigParseResult.Success)
        val config = (parsed as ConfigParseResult.Success).config
        assertEquals(1, config.version)
        assertEquals("https://maloja.example", config.serverUrl)
        assertEquals(2, config.rules.size)

        val replacement = config.rules[0] as ScrobbleRule.Replacement
        assertEquals("clean-remaster", replacement.id)
        assertEquals("""(?i)\s*\(Remastered\)""", replacement.pattern)
        assertEquals("", replacement.replacement)
        assertEquals(setOf(RuleField.TITLE, RuleField.ALBUM), replacement.fields)
        assertEquals(setOf("com.example.music"), replacement.apps)
        assertTrue(replacement.enabled)
        assertTrue(replacement.caseSensitive)
        assertTrue(replacement.continueOnMatch)
        assertTrue(replacement.replaceAll)

        val block = config.rules[1] as ScrobbleRule.Block
        assertEquals("no-radio", block.id)
        assertEquals("Radio", block.pattern)
        assertEquals(RuleField.TITLE, block.field)
        assertTrue(!block.exact)

        assertEquals(setOf("com.example.music"), config.apps.allowedApps)
        assertEquals(setOf("bad.app"), config.apps.blockedApps)
    }

    @Test
    fun rulesRepositoryLoadsLegacyYamlInsteadOfResettingToEmptyConfig() {
        prefs.edit().putString("config_yaml", legacyYaml).commit()

        val repository = RulesRepository(context)
        val config = repository.config.value

        assertEquals(2, config.rules.size)
        assertEquals(listOf("clean-remaster", "no-radio"), config.rules.map { it.id })
        assertEquals(setOf("com.example.music"), config.apps.allowedApps)
        assertEquals(setOf("bad.app"), config.apps.blockedApps)
        val replacement = config.rules[0] as ScrobbleRule.Replacement
        assertEquals(setOf(RuleField.TITLE, RuleField.ALBUM), replacement.fields)
    }

    @Test
    fun rulesRepositoryPersistsAndReloadsNewRuleTypesAndOptions() {
        prefs.edit().putString("config_yaml", legacyYaml).commit()
        val repository = RulesRepository(context)
        val newRule = ScrobbleRule.Replacement(
            id = "per-field",
            name = "Limpiar por campo",
            pattern = "",
            replacement = "",
            fields = emptySet(),
            replacements = mapOf(
                RuleField.TITLE to FieldReplacement("""\s*\[HD]""", ""),
                RuleField.ALBUM_ARTIST to FieldReplacement("VA", "Various Artists"),
            ),
            caseSensitive = false,
            continueOnMatch = false,
            replaceAll = false,
        )

        repository.update { it.copy(rules = it.rules + newRule + RulePresets.extractArtistTitle) }

        val reloaded = RulesRepository(context).config.value
        assertEquals(4, reloaded.rules.size)
        assertEquals(newRule, reloaded.rules[2])
        assertEquals(RulePresets.extractArtistTitle, reloaded.rules[3])
    }
}
