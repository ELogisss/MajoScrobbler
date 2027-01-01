package dev.elogisss.majoscrobbler.backup

import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientRotationDirection
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.CustomContrast
import dev.elogisss.majoscrobbler.appearance.CustomPaletteStyle
import dev.elogisss.majoscrobbler.appearance.FestiveMode
import dev.elogisss.majoscrobbler.appearance.HapticStrength
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import dev.elogisss.majoscrobbler.appearance.NavBarStyle
import dev.elogisss.majoscrobbler.appearance.NavBarTone
import dev.elogisss.majoscrobbler.appearance.ShapeIntensity
import dev.elogisss.majoscrobbler.appearance.SnowflakeStyle
import dev.elogisss.majoscrobbler.appearance.TabLabelMode
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.network.CustomHeader
import dev.elogisss.majoscrobbler.rules.AppFilterConfig
import dev.elogisss.majoscrobbler.rules.FieldReplacement
import dev.elogisss.majoscrobbler.rules.RuleField
import dev.elogisss.majoscrobbler.rules.ScrobbleRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigYamlTest {
    private val rules = listOf(
        ScrobbleRule.Replacement(
            id = "clean-remaster",
            pattern = """(?i)\s*\(Remastered\)""",
            replacement = "",
            fields = setOf(RuleField.TITLE, RuleField.ALBUM),
            apps = setOf("com.example.music"),
        ),
        ScrobbleRule.Block(
            id = "no-radio",
            pattern = "Radio",
            field = RuleField.TITLE,
            exact = false,
            apps = emptySet(),
            enabled = true,
        ),
    )
    private val apps = AppFilterConfig(
        allowedApps = setOf("com.example.music"),
        blockedApps = setOf("bad.app"),
    )

    @Test
    fun exportAndParseRoundTrip() {
        val yaml = ConfigYaml.export(
            serverUrl = "https://maloja.example",
            rules = rules,
            apps = apps,
        )

        val parsed = ConfigYaml.parse(yaml)
        assertTrue(parsed is ConfigParseResult.Success)
        val config = (parsed as ConfigParseResult.Success).config
        assertEquals(1, config.version)
        assertEquals("https://maloja.example", config.serverUrl)
        assertEquals(rules, config.rules)
        assertEquals(apps, config.apps)
        assertNull(config.apiKey)
    }

    @Test
    fun apiKeyIsExcludedByDefaultAndIncludedOnlyExplicitly() {
        val withoutKey = ConfigYaml.export(
            serverUrl = "https://maloja.example",
            rules = rules,
            apps = apps,
            apiKey = "secret-key",
            includeApiKey = false,
        )
        assertTrue(!withoutKey.contains("secret-key"))
        val parsedWithout = (ConfigYaml.parse(withoutKey) as ConfigParseResult.Success).config
        assertNull(parsedWithout.apiKey)

        val withKey = ConfigYaml.export(
            serverUrl = "https://maloja.example",
            rules = rules,
            apps = apps,
            apiKey = "secret-key",
            includeApiKey = true,
        )
        assertTrue(withKey.contains("secret-key"))
        val parsedWith = (ConfigYaml.parse(withKey) as ConfigParseResult.Success).config
        assertEquals("secret-key", parsedWith.apiKey)
    }

    @Test
    fun invalidRegexIsRejectedWithClearMessage() {
        val yaml = """
            version: 1
            rules:
              - type: block
                id: bad
                pattern: "("
        """.trimIndent()

        val result = ConfigYaml.parse(yaml)
        assertTrue(result is ConfigParseResult.Failure)
        assertTrue((result as ConfigParseResult.Failure).message.contains("inválida", ignoreCase = true))
    }

    @Test
    fun unsupportedVersionIsRejected() {
        val result = ConfigYaml.parse("version: 2\nrules: []\n")
        assertTrue(result is ConfigParseResult.Failure)
        assertTrue((result as ConfigParseResult.Failure).message.contains("Versión", ignoreCase = true))
    }

    @Test
    fun malformedYamlIsRejected() {
        val result = ConfigYaml.parse("version: [\n")
        assertTrue(result is ConfigParseResult.Failure)
    }

    @Test
    fun mergeCombinesRulesAndAppsAndKeepsExistingKey() {
        val existing = ParsedConfig(
            serverUrl = "https://old.example",
            apiKey = "old-key",
            rules = listOf(rules[0]),
            apps = AppFilterConfig(allowedApps = setOf("a.app")),
        )
        val imported = ParsedConfig(
            serverUrl = "https://old.example/otra-ruta",
            rules = listOf(rules[1], (rules[0] as ScrobbleRule.Replacement).copy(enabled = false)),
            apps = AppFilterConfig(blockedApps = setOf("bad.app")),
        )

        val merged = ConfigYaml.merge(existing, imported, ImportMode.MERGE)

        assertEquals("https://old.example/otra-ruta", merged.serverUrl)
        assertEquals("old-key", merged.apiKey)
        assertEquals(2, merged.rules.size)
        val remaster = merged.rules.first { it.id == "clean-remaster" } as ScrobbleRule.Replacement
        assertTrue(!remaster.enabled)
        assertEquals(setOf("a.app"), merged.apps.allowedApps)
        assertEquals(setOf("bad.app"), merged.apps.blockedApps)
    }

    @Test
    fun appearanceRoundTripPreservesAllOptions() {
        val appearance = AppearanceOptions(
            colorMode = ColorMode.CUSTOM,
            customColorArgb = 0xFF6750A4.toInt(),
            customPaletteStyle = CustomPaletteStyle.EXPRESSIVE,
            customContrast = CustomContrast.HIGH,
            savedCustomColorArgb = 0xFF2E7D32.toInt(),
            savedCustomPaletteStyle = CustomPaletteStyle.RAINBOW,
            savedCustomContrast = CustomContrast.LOW,
            selectedPaletteSeed = 0xFF1C6A64.toInt(),
            randomPreview = true,
            themeMode = ThemeMode.DARK,
            shapeIntensity = ShapeIntensity.BOLD,
            densityScale = 0.85f,
            textScale = 1.25f,
            motionStyle = MotionStyle.STANDARD,
            springIntensity = 0.35f,
            navBarStyle = NavBarStyle.LEGACY,
            navBarTone = NavBarTone.SECONDARY,
            tabLabelMode = TabLabelMode.ALWAYS,
            hideNavOnScroll = false,
            ambientBackground = AmbientBackground.NORMAL,
            ambientSpeed = AmbientSpeed.NORMAL,
            festiveMode = FestiveMode.ON,
            ambientFigureCount = 9,
            snowflakeMultiplier = 1.7f,
            ambientScale = 1.4f,
            ambientOpacity = 0.08f,
            ambientRotationSpeed = 1.6f,
            ambientRotationDirection = AmbientRotationDirection.COUNTERCLOCKWISE,
            ambientSway = 0.7f,
            snowflakeDropSpeed = 1.8f,
            snowflakeStyle = SnowflakeStyle.CLASSIC,
            hapticStrength = HapticStrength.NORMAL,
            ambientFps = 90,
        )
        val yaml = ConfigYaml.export(
            serverUrl = "https://maloja.example",
            rules = rules,
            apps = apps,
            appearance = appearance,
        )

        assertTrue(yaml.contains("appearance:"))
        assertTrue(yaml.contains("custom_color: '#6750A4'"))
        assertTrue(yaml.contains("custom_palette_style: expressive"))
        assertTrue(yaml.contains("custom_contrast: high"))
        assertTrue(yaml.contains("saved_custom_color: '#2E7D32'"))
        assertTrue(yaml.contains("saved_custom_palette_style: rainbow"))
        assertTrue(yaml.contains("saved_custom_contrast: low"))
        assertTrue(yaml.contains("selected_palette: '#1C6A64'"))
        assertTrue(yaml.contains("random_preview: true"))
        assertTrue(!yaml.contains("custom_style:"))
        assertTrue(!yaml.contains("custom_use_system_colors:"))
        assertTrue(yaml.contains("density_scale: 0.85"))
        assertTrue(yaml.contains("text_scale: 1.25"))
        assertTrue(yaml.contains("spring_intensity: 0.35"))
        assertTrue(yaml.contains("nav_bar: legacy"))
        assertTrue(yaml.contains("nav_tone: secondary"))
        assertTrue(yaml.contains("tab_labels: always"))
        assertTrue(yaml.contains("hide_nav_on_scroll: false"))
        assertTrue(yaml.contains("ambient_background: normal"))
        assertTrue(yaml.contains("ambient_speed: normal"))
        assertTrue(yaml.contains("festive_mode: 'on'"))
        assertTrue(yaml.contains("ambient_figures: 9"))
        assertTrue(yaml.contains("snowflake_multiplier: 1.7"))
        assertTrue(yaml.contains("ambient_scale: 1.4"))
        assertTrue(yaml.contains("ambient_opacity: 0.08"))
        assertTrue(yaml.contains("ambient_rotation_speed: 1.6"))
        assertTrue(yaml.contains("ambient_rotation_direction: counterclockwise"))
        assertTrue(yaml.contains("ambient_sway: 0.7"))
        assertTrue(yaml.contains("snowflake_drop_speed: 1.8"))
        assertTrue(yaml.contains("snowflake_style: classic"))
        assertTrue(yaml.contains("haptics: normal"))
        assertTrue(yaml.contains("ambient_fps: 90"))
        val parsed = ConfigYaml.parse(yaml)
        assertTrue(parsed is ConfigParseResult.Success)
        val config = (parsed as ConfigParseResult.Success).config
        assertEquals(1, config.version)
        assertEquals(appearance, config.appearance)
    }

    @Test
    fun partialAppearanceImportKeepsExistingCustomThemeOptions() {
        val existing = AppearanceOptions(
            colorMode = ColorMode.CUSTOM,
            customColorArgb = 0xFF1E6FD9.toInt(),
            customPaletteStyle = CustomPaletteStyle.RAINBOW,
            customContrast = CustomContrast.LOW,
        )
        val parsed = ConfigYaml.parse(
            "version: 1\nappearance:\n  custom_contrast: high\nrules: []\n",
        )
        assertTrue(parsed is ConfigParseResult.Success)
        val imported = (parsed as ConfigParseResult.Success).config
        val expected = existing.copy(
            customContrast = CustomContrast.HIGH,
            savedCustomContrast = CustomContrast.HIGH,
        )
        assertEquals(
            expected,
            ConfigYaml.merge(
                ParsedConfig(appearance = existing),
                imported,
                ImportMode.REPLACE,
            ).appearance,
        )
    }

    @Test
    fun legacyCustomColorOnlyKeepsExistingCustomThemeFields() {
        val existing = AppearanceOptions(
            colorMode = ColorMode.CUSTOM,
            customColorArgb = 0xFF1E6FD9.toInt(),
            customPaletteStyle = CustomPaletteStyle.EXPRESSIVE,
            customContrast = CustomContrast.HIGH,
        )
        val parsed = ConfigYaml.parse(
            "version: 1\nappearance:\n  custom_color: '#B3266E'\nrules: []\n",
        )
        assertTrue(parsed is ConfigParseResult.Success)
        val imported = (parsed as ConfigParseResult.Success).config
        val expected = existing.copy(
            customColorArgb = 0xFFB3266E.toInt(),
            savedCustomColorArgb = 0xFFB3266E.toInt(),
        )
        assertEquals(
            expected,
            ConfigYaml.merge(
                ParsedConfig(appearance = existing),
                imported,
                ImportMode.MERGE,
            ).appearance,
        )
    }

    @Test
    fun invalidCustomThemeValuesAreRejected() {
        val badPalette = ConfigYaml.parse(
            "version: 1\nappearance:\n  custom_palette_style: neon\n",
        )
        assertTrue(badPalette is ConfigParseResult.Failure)
        assertTrue((badPalette as ConfigParseResult.Failure).message.contains("Estilo de paleta"))

        val badContrast = ConfigYaml.parse(
            "version: 1\nappearance:\n  custom_contrast: extreme\n",
        )
        assertTrue(badContrast is ConfigParseResult.Failure)
        assertTrue((badContrast as ConfigParseResult.Failure).message.contains("Contraste de tema"))

        val badBool = ConfigYaml.parse(
            "version: 1\nappearance:\n  custom_use_system_colors: maybe\n",
        )
        assertTrue(badBool is ConfigParseResult.Failure)
        assertTrue(
            (badBool as ConfigParseResult.Failure).message.contains("custom_use_system_colors"),
        )

        listOf("#GGGGGG", "#-FFFFF", "#12", "#123456789").forEach { badColor ->
            val result = ConfigYaml.parse(
                "version: 1\nappearance:\n  custom_color: '$badColor'\n",
            )
            assertTrue("$badColor should be rejected", result is ConfigParseResult.Failure)
            assertTrue(
                (result as ConfigParseResult.Failure).message.contains("Color personalizado"),
            )
        }
    }

    @Test
    fun legacyYamlWithoutCustomThemeUsesDefaults() {
        val parsed = ConfigYaml.parse("version: 1\nappearance: {}\nrules: []\n")
        assertTrue(parsed is ConfigParseResult.Success)
        val config = (parsed as ConfigParseResult.Success).config
        assertEquals(CustomPaletteStyle.TONAL_SPOT, config.appearance?.customPaletteStyle)
        assertEquals(CustomContrast.MEDIUM, config.appearance?.customContrast)
        assertEquals(ColorMode.DYNAMIC, config.appearance?.colorMode)
    }

    @Test
    fun legacyYamlSystemColorsAndColorStyleImportAsDynamicWithoutError() {
        val yaml = """
            version: 1
            appearance:
              color: custom
              custom_color: '#6750A4'
              custom_palette_style: expressive
              custom_contrast: high
              custom_style: pastel
              custom_use_system_colors: true
            rules: []
        """.trimIndent()
        val parsed = ConfigYaml.parse(yaml)
        assertTrue(parsed is ConfigParseResult.Success)
        val appearance = (parsed as ConfigParseResult.Success).config.appearance!!
        assertEquals(ColorMode.DYNAMIC, appearance.colorMode)
    }

    @Test
    fun legacyYamlColorStyleIsAcceptedAndIgnored() {
        val yaml = """
            version: 1
            appearance:
              color: custom
              custom_style: matte
            rules: []
        """.trimIndent()
        val parsed = ConfigYaml.parse(yaml)
        assertTrue(parsed is ConfigParseResult.Success)
        val appearance = (parsed as ConfigParseResult.Success).config.appearance!!
        assertEquals(ColorMode.CUSTOM, appearance.colorMode)
    }

    @Test
    fun invalidAmbientFpsOrHapticsAreRejected() {
        val badFps = ConfigYaml.parse(
            "version: 1\nappearance:\n  ambient_fps: 1\n",
        )
        assertTrue(badFps is ConfigParseResult.Failure)
        assertTrue((badFps as ConfigParseResult.Failure).message.contains("FPS"))

        val badHaptics = ConfigYaml.parse(
            "version: 1\nappearance:\n  haptics: superfuerte\n",
        )
        assertTrue(badHaptics is ConfigParseResult.Failure)
        assertTrue((badHaptics as ConfigParseResult.Failure).message.contains("Vibración"))
    }

    @Test
    fun legacyYamlWithoutAppearanceImportsRulesAndSettings() {
        val legacy = """
            version: 1
            settings:
              server_url: https://legacy.example
            apps:
              allowed:
                - com.example.music
              blocked: []
            rules:
              - type: block
                id: no-radio
                pattern: Radio
                field: title
                exact: false
                apps: []
                enabled: true
        """.trimIndent()

        val parsed = ConfigYaml.parse(legacy)
        assertTrue(parsed is ConfigParseResult.Success)
        val config = (parsed as ConfigParseResult.Success).config
        assertEquals(1, config.version)
        assertEquals("https://legacy.example", config.serverUrl)
        assertEquals(listOf(rules[1]), config.rules)
        assertEquals(setOf("com.example.music"), config.apps.allowedApps)
        assertNull(config.appearance)
    }

    @Test
    fun legacyImportKeepsExistingAppearance() {
        val appearance = AppearanceOptions(themeMode = ThemeMode.LIGHT)
        val existing = ParsedConfig(appearance = appearance)
        val legacy = ParsedConfig(serverUrl = "https://legacy.example")

        assertEquals(
            appearance,
            ConfigYaml.merge(existing, legacy, ImportMode.REPLACE).appearance,
        )
        assertEquals(
            appearance,
            ConfigYaml.merge(existing, legacy, ImportMode.MERGE).appearance,
        )
    }

    @Test
    fun partialAppearanceImportKeepsExistingValuesForAbsentKeys() {
        val existing = AppearanceOptions(
            colorMode = ColorMode.OWN,
            themeMode = ThemeMode.DARK,
            shapeIntensity = ShapeIntensity.BOLD,
            densityScale = 0.85f,
            motionStyle = MotionStyle.STANDARD,
        )
        val yaml = """
            version: 1
            appearance:
              theme: light
            rules: []
        """.trimIndent()

        val parsed = ConfigYaml.parse(yaml)
        assertTrue(parsed is ConfigParseResult.Success)
        val imported = (parsed as ConfigParseResult.Success).config
        val expected = existing.copy(themeMode = ThemeMode.LIGHT)

        assertEquals(
            expected,
            ConfigYaml.merge(
                ParsedConfig(appearance = existing),
                imported,
                ImportMode.REPLACE,
            ).appearance,
        )
        assertEquals(
            expected,
            ConfigYaml.merge(
                ParsedConfig(appearance = existing),
                imported,
                ImportMode.MERGE,
            ).appearance,
        )
    }

    @Test
    fun emptyAppearanceBlockKeepsAllExistingValues() {
        val existing = AppearanceOptions(
            colorMode = ColorMode.OWN,
            themeMode = ThemeMode.DARK,
            shapeIntensity = ShapeIntensity.SUBTLE,
            densityScale = 1.1f,
            motionStyle = MotionStyle.STANDARD,
        )
        val parsed = ConfigYaml.parse("version: 1\nappearance: {}\nrules: []\n")
        assertTrue(parsed is ConfigParseResult.Success)

        val merged = ConfigYaml.merge(
            ParsedConfig(appearance = existing),
            (parsed as ConfigParseResult.Success).config,
            ImportMode.REPLACE,
        )

        assertEquals(existing, merged.appearance)
    }

    @Test
    fun headersExportHidesValuesUnlessSecretsAreIncluded() {
        val headers = listOf(
            CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
            CustomHeader("X-Token", "token-secreto"),
        )

        val withoutSecrets = ConfigYaml.export(
            serverUrl = "https://maloja.example",
            rules = rules,
            apps = apps,
            includeApiKey = false,
            headers = headers,
        )
        assertTrue(withoutSecrets.contains("headers:"))
        assertTrue(withoutSecrets.contains("Authorization"))
        assertTrue(withoutSecrets.contains("X-Token"))
        assertTrue(!withoutSecrets.contains("Basic dXNlcjpwYXNz"))
        assertTrue(!withoutSecrets.contains("token-secreto"))
        val parsedWithout = (ConfigYaml.parse(withoutSecrets) as ConfigParseResult.Success).config
        assertEquals(listOf("Authorization", "X-Token"), parsedWithout.headers?.map { it.name })
        assertTrue(parsedWithout.headers.orEmpty().all { it.value.isEmpty() })

        val withSecrets = ConfigYaml.export(
            serverUrl = "https://maloja.example",
            rules = rules,
            apps = apps,
            includeApiKey = true,
            headers = headers,
        )
        assertTrue(withSecrets.contains("Basic dXNlcjpwYXNz"))
        assertTrue(withSecrets.contains("token-secreto"))
        val parsedWith = (ConfigYaml.parse(withSecrets) as ConfigParseResult.Success).config
        assertEquals(headers, parsedWith.headers)
    }

    @Test
    fun legacyYamlWithoutHeadersKeepsCurrentHeadersOnImport() {
        val existingHeaders = listOf(
            CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
            CustomHeader("X-Token", "token-secreto"),
        )
        val legacy = """
            version: 1
            settings:
              server_url: https://legacy.example
            apps:
              allowed: []
              blocked: []
            rules: []
        """.trimIndent()

        val parsed = ConfigYaml.parse(legacy)
        assertTrue(parsed is ConfigParseResult.Success)
        val imported = (parsed as ConfigParseResult.Success).config
        assertNull(imported.headers)

        val existing = ParsedConfig(
            serverUrl = "https://legacy.example",
            headers = existingHeaders,
        )
        assertEquals(
            existingHeaders,
            ConfigYaml.merge(existing, imported, ImportMode.REPLACE).headers,
        )
        assertEquals(
            existingHeaders,
            ConfigYaml.merge(existing, imported, ImportMode.MERGE).headers,
        )
    }

    @Test
    fun secretlessImportPreservesExistingHeaderValues() {
        val existingHeaders = listOf(
            CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
            CustomHeader("X-Old", "viejo"),
        )
        val yaml = """
            version: 1
            headers:
              - name: Authorization
              - name: X-Nuevo
            rules: []
        """.trimIndent()
        val imported = (ConfigYaml.parse(yaml) as ConfigParseResult.Success).config

        val replaced = ConfigYaml.merge(
            ParsedConfig(headers = existingHeaders),
            imported,
            ImportMode.REPLACE,
        )
        assertEquals(
            listOf(CustomHeader("Authorization", "Basic dXNlcjpwYXNz"), CustomHeader("X-Nuevo", "")),
            replaced.headers,
        )

        val merged = ConfigYaml.merge(
            ParsedConfig(headers = existingHeaders),
            imported,
            ImportMode.MERGE,
        )
        assertEquals(
            listOf(
                CustomHeader("X-Old", "viejo"),
                CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
                CustomHeader("X-Nuevo", ""),
            ),
            merged.headers,
        )
    }

    @Test
    fun replaceForAnotherOriginUsesImportedRulesAndAppsWithoutOldKey() {
        val existing = ParsedConfig(
            serverUrl = "https://old.example",
            apiKey = "old-key",
            rules = listOf(rules[0]),
            apps = AppFilterConfig(allowedApps = setOf("a.app")),
        )
        val imported = ParsedConfig(
            serverUrl = "https://new.example",
            rules = listOf(rules[1]),
            apps = AppFilterConfig(blockedApps = setOf("bad.app")),
        )

        val replaced = ConfigYaml.merge(existing, imported, ImportMode.REPLACE)

        assertEquals("https://new.example", replaced.serverUrl)
        assertNull(replaced.apiKey)
        assertEquals(listOf(rules[1]), replaced.rules)
        assertEquals(AppFilterConfig(blockedApps = setOf("bad.app")), replaced.apps)
    }

    @Test
    fun mergeWithDifferentServerOriginDoesNotInheritSecrets() {
        val existing = ParsedConfig(
            serverUrl = "https://old.example",
            apiKey = "old-key",
            headers = listOf(
                CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
                CustomHeader("X-Old", "viejo"),
            ),
        )
        val imported = ParsedConfig(
            serverUrl = "https://new.example",
            apiKey = null,
            headers = listOf(
                CustomHeader("Authorization", ""),
                CustomHeader("X-Nuevo", "nuevo"),
            ),
        )

        for (mode in ImportMode.entries) {
            val merged = ConfigYaml.merge(existing, imported, mode)
            assertEquals("modo $mode", "https://new.example", merged.serverUrl)
            assertNull("apiKey no debe heredarse en $mode", merged.apiKey)
            assertEquals(
                "cabeceras solo del YAML en $mode",
                listOf(CustomHeader("Authorization", ""), CustomHeader("X-Nuevo", "nuevo")),
                merged.headers,
            )
        }
    }

    @Test
    fun mergeWithDifferentOriginAndLegacyYamlClearsHeaders() {
        val existing = ParsedConfig(
            serverUrl = "https://old.example",
            apiKey = "old-key",
            headers = listOf(CustomHeader("X-Old", "viejo")),
        )
        val imported = ParsedConfig(serverUrl = "https://new.example", headers = null)

        for (mode in ImportMode.entries) {
            val merged = ConfigYaml.merge(existing, imported, mode)
            assertNull("apiKey no debe heredarse en $mode", merged.apiKey)
            assertEquals("cabeceras vacías en $mode", emptyList<CustomHeader>(), merged.headers)
        }
    }

    @Test
    fun newRuleOptionsNamesFieldReplacementsAndExtractRoundTrip() {
        val newRules = listOf(
            ScrobbleRule.Replacement(
                id = "per-field",
                name = "Limpiar por campo",
                pattern = "",
                replacement = "",
                fields = emptySet(),
                replacements = mapOf(
                    RuleField.TITLE to FieldReplacement("""\s*\[HD]""", ""),
                    RuleField.ALBUM_ARTIST to FieldReplacement("VA", "Various Artists"),
                ),
                apps = setOf("com.example.music"),
                enabled = true,
                caseSensitive = false,
                continueOnMatch = false,
                replaceAll = false,
            ),
            ScrobbleRule.Extract(
                id = "yt",
                name = "YouTube Artista - Título",
                pattern = """(?<artist>.+) - (?<track>.+)""",
                apps = setOf("com.google.android.youtube"),
                enabled = true,
                caseSensitive = false,
                continueOnMatch = false,
            ),
            ScrobbleRule.Block(
                id = "block-album-artist",
                name = "Bloquear varios artistas",
                pattern = "Various",
                field = RuleField.ALBUM_ARTIST,
                exact = false,
                apps = emptySet(),
                enabled = true,
                caseSensitive = false,
            ),
        )

        val yaml = ConfigYaml.export(
            serverUrl = "https://maloja.example",
            rules = newRules,
            apps = apps,
        )

        assertTrue(yaml.contains("name: Limpiar por campo"))
        assertTrue(yaml.contains("case_sensitive: false"))
        assertTrue(yaml.contains("continue_on_match: false"))
        assertTrue(yaml.contains("replace_all: false"))
        assertTrue(yaml.contains("replacements:"))
        assertTrue(yaml.contains("type: extract"))

        val parsed = ConfigYaml.parse(yaml)
        assertTrue(parsed is ConfigParseResult.Success)
        val config = (parsed as ConfigParseResult.Success).config
        assertEquals(newRules, config.rules)
    }

    @Test
    fun blockUnlessMetadataKeyRoundTripsAndOldYamlKeepsNull() {
        val rule = ScrobbleRule.Block(
            id = "solo-canciones",
            name = "Solo canciones (Koda)",
            pattern = ".*",
            field = RuleField.TITLE,
            apps = setOf("com.ivor.ivormusic"),
            unlessMetadataKey = "com.ivor.ivormusic.SONG_SOURCE",
        )
        val yaml = ConfigYaml.export(
            serverUrl = "https://maloja.example",
            rules = listOf(rule),
            apps = AppFilterConfig(),
        )
        assertTrue(yaml.contains("unless_metadata_key: com.ivor.ivormusic.SONG_SOURCE"))
        val parsed = ConfigYaml.parse(yaml) as ConfigParseResult.Success
        assertEquals(listOf(rule), parsed.config.rules)

        val oldYaml = """
            version: 1
            rules:
              - type: block
                id: old
                pattern: Radio
                field: title
                exact: false
                apps: []
                enabled: true
                case_sensitive: true
                continue_on_match: true
        """.trimIndent()
        val old = ConfigYaml.parse(oldYaml) as ConfigParseResult.Success
        assertNull((old.config.rules.single() as ScrobbleRule.Block).unlessMetadataKey)
    }

    @Test
    fun newReplacementCanOmitLegacyTopLevelPattern() {
        val yaml = """
            version: 1
            rules:
              - type: replacement
                id: per-field-only
                name: Solo por campo
                replacements:
                  title:
                    pattern: '\s*\[HD]'
                    replacement: ''
                  albumArtist:
                    pattern: VA
                    replacement: Various Artists
                apps: []
                enabled: true
                case_sensitive: false
                continue_on_match: false
                replace_all: false
        """.trimIndent()

        val parsed = ConfigYaml.parse(yaml)
        assertTrue(parsed is ConfigParseResult.Success)
        val rule = (parsed as ConfigParseResult.Success).config.rules.single() as ScrobbleRule.Replacement
        assertEquals("", rule.pattern)
        assertEquals("", rule.replacement)
        assertEquals(
            mapOf(
                RuleField.TITLE to FieldReplacement("""\s*\[HD]""", ""),
                RuleField.ALBUM_ARTIST to FieldReplacement("VA", "Various Artists"),
            ),
            rule.effectiveReplacements(),
        )
        assertTrue(!rule.caseSensitive)
        assertTrue(!rule.continueOnMatch)
        assertTrue(!rule.replaceAll)
    }

    @Test
    fun mergeKeepsNewRuleTypesAndOptions() {
        val extract = ScrobbleRule.Extract(
            id = "yt",
            name = "YouTube",
            pattern = """(?<artist>.+) - (?<track>.+)""",
            caseSensitive = false,
        )
        val replacement = ScrobbleRule.Replacement(
            id = "multi",
            pattern = "",
            replacement = "",
            fields = emptySet(),
            replacements = mapOf(
                RuleField.TITLE to FieldReplacement("Old", "New"),
            ),
            name = "Multi",
            replaceAll = false,
            continueOnMatch = false,
        )
        val merged = ConfigYaml.merge(
            ParsedConfig(rules = listOf(replacement)),
            ParsedConfig(rules = listOf(extract, replacement)),
            ImportMode.MERGE,
        )

        assertEquals(listOf(replacement, extract), merged.rules)
    }

    @Test
    fun mergeWithSameServerOriginInheritsSecrets() {
        val existing = ParsedConfig(
            serverUrl = "https://old.example",
            apiKey = "old-key",
            headers = listOf(
                CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
                CustomHeader("X-Old", "viejo"),
            ),
        )
        val imported = ParsedConfig(
            serverUrl = "https://old.example:443/otra-ruta",
            apiKey = null,
            headers = listOf(
                CustomHeader("Authorization", ""),
                CustomHeader("X-Nuevo", "nuevo"),
            ),
        )

        val replaced = ConfigYaml.merge(existing, imported, ImportMode.REPLACE)
        assertEquals("old-key", replaced.apiKey)
        assertEquals(
            listOf(CustomHeader("Authorization", "Basic dXNlcjpwYXNz"), CustomHeader("X-Nuevo", "nuevo")),
            replaced.headers,
        )

        val merged = ConfigYaml.merge(existing, imported, ImportMode.MERGE)
        assertEquals("old-key", merged.apiKey)
        assertEquals(
            listOf(
                CustomHeader("X-Old", "viejo"),
                CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
                CustomHeader("X-Nuevo", "nuevo"),
            ),
            merged.headers,
        )
    }

    @Test
    fun mergeWithDifferentSchemeOrPortDoesNotInheritSecrets() {
        val existing = ParsedConfig(
            serverUrl = "https://old.example",
            apiKey = "old-key",
            headers = listOf(CustomHeader("X-Old", "viejo")),
        )
        for (otherUrl in listOf("http://old.example", "https://old.example:8443")) {
            val imported = ParsedConfig(serverUrl = otherUrl)
            val merged = ConfigYaml.merge(existing, imported, ImportMode.MERGE)
            assertNull(otherUrl, merged.apiKey)
            assertEquals(otherUrl, emptyList<CustomHeader>(), merged.headers)
        }
    }

    @Test
    fun mergeWithValidImportedUrlAndBlankOrInvalidExistingDoesNotInheritSecrets() {
        for (existingUrl in listOf("", "no-es-url")) {
            val existing = ParsedConfig(
                serverUrl = existingUrl,
                apiKey = "old-key",
                headers = listOf(
                    CustomHeader("Authorization", "Basic dXNlcjpwYXNz"),
                    CustomHeader("X-Old", "viejo"),
                ),
            )
            val imported = ParsedConfig(
                serverUrl = "https://new.example",
                apiKey = null,
                headers = listOf(CustomHeader("Authorization", "")),
            )

            for (mode in ImportMode.entries) {
                val merged = ConfigYaml.merge(existing, imported, mode)
                assertNull("origen $existingUrl modo $mode apiKey", merged.apiKey)
                assertEquals(
                    "origen $existingUrl modo $mode cabeceras",
                    listOf(CustomHeader("Authorization", "")),
                    merged.headers,
                )
            }
        }
    }

    @Test
    fun legacyAppearanceWithoutNewFieldsKeepsExistingNavigationAndAmbient() {
        val existing = AppearanceOptions(
            themeMode = ThemeMode.DARK,
            navBarStyle = NavBarStyle.LEGACY,
            tabLabelMode = TabLabelMode.NEVER,
            hideNavOnScroll = false,
            ambientBackground = AmbientBackground.OFF,
            ambientSpeed = AmbientSpeed.NORMAL,
            festiveMode = FestiveMode.ON,
        )
        val legacy = """
            version: 1
            appearance:
              theme: light
            rules: []
        """.trimIndent()

        val parsed = ConfigYaml.parse(legacy)
        assertTrue(parsed is ConfigParseResult.Success)
        val imported = (parsed as ConfigParseResult.Success).config
        val expected = existing.copy(themeMode = ThemeMode.LIGHT)
        for (mode in ImportMode.entries) {
            assertEquals(
                "modo $mode",
                expected,
                ConfigYaml.merge(ParsedConfig(appearance = existing), imported, mode).appearance,
            )
        }
    }

    @Test
    fun newAppearanceFieldsDefaultWhenAbsentInFullImport() {
        val yaml = """
            version: 1
            appearance:
              color: own
              theme: light
              shapes: subtle
              density: default
              motion: standard
            rules: []
        """.trimIndent()
        val parsed = (ConfigYaml.parse(yaml) as ConfigParseResult.Success).config
        val appearance = parsed.appearance!!
        assertEquals(NavBarStyle.CAPSULE, appearance.navBarStyle)
        assertEquals(TabLabelMode.AUTO, appearance.tabLabelMode)
        assertTrue(appearance.hideNavOnScroll)
        assertEquals(AmbientBackground.SUBTLE, appearance.ambientBackground)
        assertEquals(AmbientSpeed.SLOW, appearance.ambientSpeed)
        assertEquals(FestiveMode.AUTO, appearance.festiveMode)
        assertEquals(1f, appearance.densityScale, 0.0001f)
        assertEquals(1f, appearance.textScale, 0.0001f)
    }

    @Test
    fun festiveModeParsesLegacyBooleanAndStringValues() {
        fun parseFestive(value: String): ConfigParseResult = ConfigYaml.parse(
            """
                version: 1
                appearance:
                  festive_mode: $value
                rules: []
            """.trimIndent(),
        )

        val legacyTrue = parseFestive("true") as ConfigParseResult.Success
        assertEquals(FestiveMode.ON, legacyTrue.config.appearance!!.festiveMode)
        val legacyFalse = parseFestive("false") as ConfigParseResult.Success
        assertEquals(FestiveMode.AUTO, legacyFalse.config.appearance!!.festiveMode)
        val off = parseFestive("'off'") as ConfigParseResult.Success
        assertEquals(FestiveMode.OFF, off.config.appearance!!.festiveMode)
        val quotedOn = parseFestive("'on'") as ConfigParseResult.Success
        assertEquals(FestiveMode.ON, quotedOn.config.appearance!!.festiveMode)
        assertTrue(parseFestive("siempre") is ConfigParseResult.Failure)
    }

    @Test
    fun invalidAmbientNumbersAreRejected() {
        fun parseField(line: String): ConfigParseResult = ConfigYaml.parse(
            """
                version: 1
                appearance:
                  $line
                rules: []
            """.trimIndent(),
        )
        for (line in listOf(
            "ambient_figures: 0",
            "ambient_figures: 11",
            "spring_intensity: 1.5",
            "spring_intensity: -0.1",
            "snowflake_multiplier: -1",
            "snowflake_multiplier: 5",
            "ambient_scale: 5",
            "ambient_opacity: .nan",
            "ambient_opacity: .inf",
            "ambient_rotation_speed: -1",
            "ambient_sway: 5",
            "snowflake_drop_speed: 0",
            "ambient_scale: alto",
        )) {
            assertTrue("esperaba fallo para $line", parseField(line) is ConfigParseResult.Failure)
        }
    }
}
