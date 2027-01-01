package dev.elogisss.majoscrobbler.backup

import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientRotationDirection
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.CustomContrast
import dev.elogisss.majoscrobbler.appearance.CustomPaletteStyle
import dev.elogisss.majoscrobbler.appearance.DensityLevel
import dev.elogisss.majoscrobbler.appearance.FestiveMode
import dev.elogisss.majoscrobbler.appearance.HapticStrength
import dev.elogisss.majoscrobbler.appearance.MAX_AMBIENT_FPS
import dev.elogisss.majoscrobbler.appearance.MAX_DENSITY_SCALE
import dev.elogisss.majoscrobbler.appearance.MAX_TEXT_SCALE
import dev.elogisss.majoscrobbler.appearance.MIN_AMBIENT_FPS
import dev.elogisss.majoscrobbler.appearance.MIN_DENSITY_SCALE
import dev.elogisss.majoscrobbler.appearance.MIN_SPRING_INTENSITY
import dev.elogisss.majoscrobbler.appearance.MIN_TEXT_SCALE
import dev.elogisss.majoscrobbler.appearance.MAX_SPRING_INTENSITY
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import dev.elogisss.majoscrobbler.appearance.NavBarStyle
import dev.elogisss.majoscrobbler.appearance.NavBarTone
import dev.elogisss.majoscrobbler.appearance.ShapeIntensity
import dev.elogisss.majoscrobbler.appearance.sanitizeCustomColorArgb
import dev.elogisss.majoscrobbler.appearance.SnowflakeStyle
import dev.elogisss.majoscrobbler.appearance.TabLabelMode
import dev.elogisss.majoscrobbler.appearance.TextSize
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.network.CustomHeader
import dev.elogisss.majoscrobbler.network.ServerOrigin
import dev.elogisss.majoscrobbler.network.isSafeHeaderValue
import dev.elogisss.majoscrobbler.network.isValidHeaderName
import dev.elogisss.majoscrobbler.rules.AppFilterConfig
import dev.elogisss.majoscrobbler.rules.FieldReplacement
import dev.elogisss.majoscrobbler.rules.RuleField
import dev.elogisss.majoscrobbler.rules.ScrobbleRule
import dev.elogisss.majoscrobbler.rules.validateRegex
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor

/** Opciones presentes en un bloque `appearance:`; los `null` conservan el valor actual. */
data class AppearanceOverrides(
    val colorMode: ColorMode? = null,
    val customColorArgb: Int? = null,
    val customPaletteStyle: CustomPaletteStyle? = null,
    val customContrast: CustomContrast? = null,
    val savedCustomColorArgb: Int? = null,
    val savedCustomPaletteStyle: CustomPaletteStyle? = null,
    val savedCustomContrast: CustomContrast? = null,
    val selectedPaletteSeed: Int? = null,
    val selectedPaletteSpecified: Boolean = false,
    val randomPreview: Boolean? = null,
    val themeMode: ThemeMode? = null,
    val shapeIntensity: ShapeIntensity? = null,
    val densityScale: Float? = null,
    val textScale: Float? = null,
    val motionStyle: MotionStyle? = null,
    val springIntensity: Float? = null,
    val navBarStyle: NavBarStyle? = null,
    val navBarTone: NavBarTone? = null,
    val tabLabelMode: TabLabelMode? = null,
    val hideNavOnScroll: Boolean? = null,
    val ambientBackground: AmbientBackground? = null,
    val ambientSpeed: AmbientSpeed? = null,
    val festiveMode: FestiveMode? = null,
    val ambientFigureCount: Int? = null,
    val snowflakeMultiplier: Float? = null,
    val ambientScale: Float? = null,
    val ambientOpacity: Float? = null,
    val ambientRotationSpeed: Float? = null,
    val ambientRotationDirection: AmbientRotationDirection? = null,
    val ambientSway: Float? = null,
    val snowflakeDropSpeed: Float? = null,
    val snowflakeStyle: SnowflakeStyle? = null,
    val hapticStrength: HapticStrength? = null,
    val ambientFps: Int? = null,
) {
    fun applyTo(base: AppearanceOptions): AppearanceOptions {
        val activeColor = customColorArgb ?: base.customColorArgb
        val activeStyle = customPaletteStyle ?: base.customPaletteStyle
        val activeContrast = customContrast ?: base.customContrast
        return AppearanceOptions(
            colorMode = colorMode ?: base.colorMode,
            customColorArgb = activeColor,
            customPaletteStyle = activeStyle,
            customContrast = activeContrast,
            savedCustomColorArgb = savedCustomColorArgb
                ?: customColorArgb
                ?: base.savedCustomColorArgb,
            savedCustomPaletteStyle = savedCustomPaletteStyle
                ?: customPaletteStyle
                ?: base.savedCustomPaletteStyle,
            savedCustomContrast = savedCustomContrast
                ?: customContrast
                ?: base.savedCustomContrast,
            selectedPaletteSeed = if (selectedPaletteSpecified) {
                selectedPaletteSeed
            } else {
                base.selectedPaletteSeed
            },
            randomPreview = randomPreview ?: base.randomPreview,
            themeMode = themeMode ?: base.themeMode,
        shapeIntensity = shapeIntensity ?: base.shapeIntensity,
        densityScale = densityScale ?: base.densityScale,
        textScale = textScale ?: base.textScale,
        motionStyle = motionStyle ?: base.motionStyle,
        springIntensity = springIntensity ?: base.springIntensity,
        navBarStyle = navBarStyle ?: base.navBarStyle,
        navBarTone = navBarTone ?: base.navBarTone,
        tabLabelMode = tabLabelMode ?: base.tabLabelMode,
        hideNavOnScroll = hideNavOnScroll ?: base.hideNavOnScroll,
        ambientBackground = ambientBackground ?: base.ambientBackground,
        ambientSpeed = ambientSpeed ?: base.ambientSpeed,
        festiveMode = festiveMode ?: base.festiveMode,
        ambientFigureCount = ambientFigureCount ?: base.ambientFigureCount,
        snowflakeMultiplier = snowflakeMultiplier ?: base.snowflakeMultiplier,
        ambientScale = ambientScale ?: base.ambientScale,
        ambientOpacity = ambientOpacity ?: base.ambientOpacity,
        ambientRotationSpeed = ambientRotationSpeed ?: base.ambientRotationSpeed,
        ambientRotationDirection = ambientRotationDirection ?: base.ambientRotationDirection,
        ambientSway = ambientSway ?: base.ambientSway,
        snowflakeDropSpeed = snowflakeDropSpeed ?: base.snowflakeDropSpeed,
        snowflakeStyle = snowflakeStyle ?: base.snowflakeStyle,
        hapticStrength = hapticStrength ?: base.hapticStrength,
            ambientFps = ambientFps ?: base.ambientFps,
        )
    }
}

/** Contenido de un YAML de respaldo/importación (esquema `version: 1`). */
data class ParsedConfig(
    val version: Int = CURRENT_VERSION,
    val serverUrl: String? = null,
    val apiKey: String? = null,
    val rules: List<ScrobbleRule> = emptyList(),
    val apps: AppFilterConfig = AppFilterConfig(),
    val appearance: AppearanceOptions? = null,
    val appearanceOverrides: AppearanceOverrides? = null,
    /** `null` si el YAML no traía bloque `headers:` (se conservan las actuales al importar). */
    val headers: List<CustomHeader>? = null,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

sealed interface ConfigParseResult {
    data class Success(val config: ParsedConfig) : ConfigParseResult
    data class Failure(val message: String) : ConfigParseResult
}

enum class ImportMode { REPLACE, MERGE }

/** Exporta e importa ajustes, reglas y listas de apps en YAML versionado. */
object ConfigYaml {
    private val loader = Yaml(SafeConstructor(LoaderOptions()))
    private val dumper = Yaml(
        DumperOptions().apply {
            defaultFlowStyle = DumperOptions.FlowStyle.BLOCK
            isPrettyFlow = true
        },
    )

    fun export(
        serverUrl: String,
        rules: List<ScrobbleRule>,
        apps: AppFilterConfig,
        apiKey: String? = null,
        includeApiKey: Boolean = false,
        appearance: AppearanceOptions? = null,
        headers: List<CustomHeader> = emptyList(),
    ): String {
        val root = linkedMapOf<String, Any?>(
            "version" to ParsedConfig.CURRENT_VERSION,
            "settings" to linkedMapOf<String, Any?>(
                "server_url" to serverUrl,
            ).apply {
                if (includeApiKey && !apiKey.isNullOrBlank()) put("api_key", apiKey)
            },
            "apps" to linkedMapOf<String, Any?>(
                "allowed" to apps.allowedApps.sorted(),
                "blocked" to apps.blockedApps.sorted(),
            ),
            "rules" to rules.map(::ruleToMap),
        )
        if (headers.isNotEmpty()) {
            root["headers"] = headers.map { header ->
                linkedMapOf<String, Any?>(
                    "name" to header.name,
                ).apply {
                    if (includeApiKey) put("value", header.value)
                }
            }
        }
        if (appearance != null) {
            root["appearance"] = linkedMapOf<String, Any?>(
                "color" to appearance.colorMode.yamlName,
                "custom_color" to formatColorHex(appearance.customColorArgb),
                "custom_palette_style" to appearance.customPaletteStyle.yamlName,
                "custom_contrast" to appearance.customContrast.yamlName,
                "saved_custom_color" to formatColorHex(appearance.savedCustomColorArgb),
                "saved_custom_palette_style" to appearance.savedCustomPaletteStyle.yamlName,
                "saved_custom_contrast" to appearance.savedCustomContrast.yamlName,
                "selected_palette" to appearance.selectedPaletteSeed?.let(::formatColorHex),
                "random_preview" to appearance.randomPreview,
                "theme" to appearance.themeMode.yamlName,
                "shapes" to appearance.shapeIntensity.yamlName,
                "density_scale" to appearance.densityScale,
                "text_scale" to appearance.textScale,
                "motion" to appearance.motionStyle.yamlName,
                "spring_intensity" to appearance.springIntensity,
                "nav_bar" to appearance.navBarStyle.yamlName,
                "nav_tone" to appearance.navBarTone.yamlName,
                "tab_labels" to appearance.tabLabelMode.yamlName,
                "hide_nav_on_scroll" to appearance.hideNavOnScroll,
                "ambient_background" to appearance.ambientBackground.yamlName,
                "ambient_speed" to appearance.ambientSpeed.yamlName,
                "festive_mode" to appearance.festiveMode.yamlName,
                "ambient_figures" to appearance.ambientFigureCount,
                "snowflake_multiplier" to appearance.snowflakeMultiplier,
                "ambient_scale" to appearance.ambientScale,
                "ambient_opacity" to appearance.ambientOpacity,
                "ambient_rotation_speed" to appearance.ambientRotationSpeed,
                "ambient_rotation_direction" to appearance.ambientRotationDirection.yamlName,
                "ambient_sway" to appearance.ambientSway,
                "snowflake_drop_speed" to appearance.snowflakeDropSpeed,
                "snowflake_style" to appearance.snowflakeStyle.yamlName,
                "haptics" to appearance.hapticStrength.yamlName,
                "ambient_fps" to appearance.ambientFps,
            )
        }
        return dumper.dump(root)
    }

    fun parse(yamlText: String): ConfigParseResult {
        val raw = try {
            loader.load<Any?>(yamlText)
        } catch (e: Exception) {
            return ConfigParseResult.Failure("YAML inválido: ${e.message ?: "no se pudo leer"}")
        }
        val root = raw.asStringMap()
            ?: return ConfigParseResult.Failure("El YAML debe ser un mapa en la raíz")

        val version = (root["version"] as? Number)?.toInt()
            ?: return ConfigParseResult.Failure("Falta la versión del YAML")
        if (version != ParsedConfig.CURRENT_VERSION) {
            return ConfigParseResult.Failure(
                "Versión de YAML no soportada: $version (se esperaba ${ParsedConfig.CURRENT_VERSION})",
            )
        }

        val settings = root["settings"].asStringMap() ?: emptyMap()
        val serverUrl = settings["server_url"].asStringOrNull()
        val apiKey = settings["api_key"].asStringOrNull()

        val appsMap = root["apps"].asStringMap() ?: emptyMap()
        val apps = AppFilterConfig(
            allowedApps = appsMap["allowed"].asStringList().toSet(),
            blockedApps = appsMap["blocked"].asStringList().toSet(),
        )

        val rulesRaw = root["rules"]
        val rules = mutableListOf<ScrobbleRule>()
        if (rulesRaw != null) {
            val list = rulesRaw as? List<*>
                ?: return ConfigParseResult.Failure("`rules` debe ser una lista")
            for ((index, item) in list.withIndex()) {
                when (val parsed = parseRule(item, index)) {
                    is RuleParse.Ok -> rules += parsed.rule
                    is RuleParse.Error -> return ConfigParseResult.Failure(parsed.message)
                }
            }
        }

        val appearanceParse = when (val parsed = parseAppearance(root["appearance"])) {
            is AppearanceParse.Error -> return ConfigParseResult.Failure(parsed.message)
            is AppearanceParse.Ok -> parsed
        }
        val headersParse = when (val parsed = parseHeaders(root["headers"])) {
            is HeadersParse.Error -> return ConfigParseResult.Failure(parsed.message)
            is HeadersParse.Ok -> parsed
        }

        return ConfigParseResult.Success(
            ParsedConfig(
                version = version,
                serverUrl = serverUrl,
                apiKey = apiKey,
                rules = rules,
                apps = apps,
                appearance = appearanceParse.options,
                appearanceOverrides = appearanceParse.overrides,
                headers = headersParse.headers,
            ),
        )
    }

    fun merge(existing: ParsedConfig, imported: ParsedConfig, mode: ImportMode): ParsedConfig {
        val appearance = resolveAppearance(existing, imported)
        val originChanged = ServerOrigin.changed(
            existing.serverUrl.orEmpty(),
            imported.serverUrl.orEmpty(),
        )
        val headers = if (originChanged) {
            imported.headers ?: emptyList()
        } else {
            mergeHeaders(existing.headers, imported.headers, mode)
        }
        val apiKey = if (originChanged) imported.apiKey else imported.apiKey ?: existing.apiKey
        if (mode == ImportMode.REPLACE) {
            return imported.copy(
                apiKey = apiKey,
                appearance = appearance,
                appearanceOverrides = null,
                headers = headers,
            )
        }
        val existingById = existing.rules.associateBy { it.id }
        val importedById = imported.rules.associateBy { it.id }
        val mergedRules = existing.rules.map { rule -> importedById[rule.id] ?: rule } +
            imported.rules.filter { it.id !in existingById }
        return existing.copy(
            serverUrl = imported.serverUrl?.takeIf { it.isNotBlank() } ?: existing.serverUrl,
            apiKey = apiKey,
            rules = mergedRules,
            apps = AppFilterConfig(
                allowedApps = existing.apps.allowedApps + imported.apps.allowedApps,
                blockedApps = existing.apps.blockedApps + imported.apps.blockedApps,
            ),
            appearance = appearance,
            appearanceOverrides = null,
            headers = headers,
        )
    }

    private fun mergeHeaders(
        existing: List<CustomHeader>?,
        imported: List<CustomHeader>?,
        mode: ImportMode,
    ): List<CustomHeader>? {
        if (imported == null) return existing
        val existingByName = existing.orEmpty().associateBy { it.name.lowercase() }
        val resolved = imported.map { header ->
            if (header.value.isEmpty()) {
                header.copy(value = existingByName[header.name.lowercase()]?.value ?: "")
            } else {
                header
            }
        }
        if (mode == ImportMode.REPLACE) return resolved
        val importedNames = resolved.map { it.name.lowercase() }.toSet()
        return existing.orEmpty().filter { it.name.lowercase() !in importedNames } + resolved
    }

    private fun resolveAppearance(
        existing: ParsedConfig,
        imported: ParsedConfig,
    ): AppearanceOptions? {
        if (imported.appearance == null) return existing.appearance
        val overrides = imported.appearanceOverrides
        return if (overrides != null) {
            overrides.applyTo(existing.appearance ?: AppearanceOptions())
        } else {
            imported.appearance
        }
    }

    private sealed interface AppearanceParse {
        data class Ok(
            val options: AppearanceOptions?,
            val overrides: AppearanceOverrides?,
        ) : AppearanceParse
        data class Error(val message: String) : AppearanceParse
    }

    private fun parseAppearance(raw: Any?): AppearanceParse {
        if (raw == null) return AppearanceParse.Ok(null, null)
        val map = raw.asStringMap()
            ?: return AppearanceParse.Error("`appearance` debe ser un mapa")

        val colorRaw = map["color"].asStringOrNull()
        val customColorRaw = map["custom_color"].asStringOrNull()
        val customColorArgb = when {
            customColorRaw == null -> null
            else -> parseColorHex(customColorRaw)
                ?: return AppearanceParse.Error("Color personalizado inválido: `$customColorRaw`")
        }
        val customPaletteStyleRaw = map["custom_palette_style"].asStringOrNull()
        val customContrastRaw = map["custom_contrast"].asStringOrNull()
        val savedCustomColorRaw = map["saved_custom_color"].asStringOrNull()
        val savedCustomColorArgb = when {
            savedCustomColorRaw == null -> null
            else -> parseColorHex(savedCustomColorRaw)
                ?: return AppearanceParse.Error(
                    "Color personalizado guardado inválido: `$savedCustomColorRaw`",
                )
        }
        val savedCustomPaletteStyleRaw = map["saved_custom_palette_style"].asStringOrNull()
        val savedCustomContrastRaw = map["saved_custom_contrast"].asStringOrNull()
        val selectedPaletteSpecified = map.containsKey("selected_palette")
        val selectedPaletteRaw = map["selected_palette"].asStringOrNull()
        val selectedPaletteSeed = when {
            !selectedPaletteSpecified -> null
            selectedPaletteRaw == null -> null
            else -> parseColorHex(selectedPaletteRaw)
                ?: return AppearanceParse.Error("Paleta seleccionada inválida: `$selectedPaletteRaw`")
        }
        val randomPreviewRaw = when (val rawPreview = map["random_preview"]) {
            null -> null
            is Boolean -> rawPreview
            else -> return AppearanceParse.Error("`random_preview` debe ser booleano")
        }
        val customUseSystemColorsRaw = when (val rawUse = map["custom_use_system_colors"]) {
            null -> null
            is Boolean -> rawUse
            else -> return AppearanceParse.Error("`custom_use_system_colors` debe ser booleano")
        }
        val themeRaw = map["theme"].asStringOrNull()
        val shapesRaw = map["shapes"].asStringOrNull()
        val legacyDensityRaw = map["density"].asStringOrNull()
        val legacyTextSizeRaw = map["text_size"].asStringOrNull()
        val motionRaw = map["motion"].asStringOrNull()
        val navBarRaw = map["nav_bar"].asStringOrNull()
        val navToneRaw = map["nav_tone"].asStringOrNull()
        val tabLabelsRaw = map["tab_labels"].asStringOrNull()
        val hideNavOnScrollRaw = map["hide_nav_on_scroll"] as? Boolean
        val ambientRaw = map["ambient_background"].asStringOrNull()
        val ambientSpeedRaw = map["ambient_speed"].asStringOrNull()
        val festiveModeRaw = when (val rawFestive = map["festive_mode"]) {
            null -> null
            is Boolean -> if (rawFestive) FestiveMode.ON else FestiveMode.AUTO
            is String -> FestiveMode.fromYaml(rawFestive)
                ?: return AppearanceParse.Error("Modo festivo desconocido: `$rawFestive`")
            else -> return AppearanceParse.Error("`festive_mode` debe ser auto, on, off o booleano")
        }
        var numericError: String? = null
        fun parseFloatInRange(key: String, range: ClosedFloatingPointRange<Float>, label: String): Float? {
            val rawValue = map[key] ?: return null
            val number = rawValue as? Number
            if (number == null) {
                numericError = "$label debe ser numérico"
                return null
            }
            val value = number.toFloat()
            if (!value.isFinite() || value !in range) {
                numericError = "$label fuera de rango (${range.start}..${range.endInclusive})"
                return null
            }
            return value
        }
        fun parseIntInRange(key: String, range: IntRange, label: String): Int? {
            val rawValue = map[key] ?: return null
            val number = rawValue as? Number
            if (number == null) {
                numericError = "$label debe ser entero"
                return null
            }
            val value = number.toDouble()
            if (!value.isFinite() || value % 1.0 != 0.0 || value < range.first || value > range.last) {
                numericError = "$label fuera de rango (${range.first}..${range.last})"
                return null
            }
            return value.toInt()
        }
        val ambientFigureCountRaw = parseIntInRange("ambient_figures", 1..10, "Cantidad de figuras")
        val densityScaleRaw = parseFloatInRange(
            "density_scale",
            MIN_DENSITY_SCALE..MAX_DENSITY_SCALE,
            "Densidad de la interfaz",
        )
        val textScaleRaw = parseFloatInRange(
            "text_scale",
            MIN_TEXT_SCALE..MAX_TEXT_SCALE,
            "Tamaño del texto",
        )
        val snowflakeMultiplierRaw = parseFloatInRange("snowflake_multiplier", 0.1f..2f, "Multiplicador de copos")
        val springIntensityRaw = parseFloatInRange(
            "spring_intensity",
            MIN_SPRING_INTENSITY..MAX_SPRING_INTENSITY,
            "Intensidad del spring",
        )
        val ambientScaleRaw = parseFloatInRange("ambient_scale", 0.5f..2f, "Tamaño del fondo")
        val ambientOpacityRaw = parseFloatInRange("ambient_opacity", 0.02f..0.10f, "Opacidad del fondo")
        val ambientRotationSpeedRaw = parseFloatInRange("ambient_rotation_speed", 0f..2f, "Velocidad de giro")
        val ambientRotationDirectionRaw = map["ambient_rotation_direction"].asStringOrNull()
        val ambientSwayRaw = parseFloatInRange("ambient_sway", 0f..2f, "Balanceo")
        val snowflakeDropSpeedRaw = parseFloatInRange("snowflake_drop_speed", 0.5f..2f, "Velocidad de caída")
        val snowflakeStyleRaw = map["snowflake_style"].asStringOrNull()
        val hapticStrengthRaw = map["haptics"].asStringOrNull()
        val ambientFpsRaw = parseIntInRange("ambient_fps", MIN_AMBIENT_FPS..MAX_AMBIENT_FPS, "FPS del fondo")
        if (numericError != null) return AppearanceParse.Error(numericError!!)

        val rawColor = colorRaw?.let {
            ColorMode.fromYaml(it)
                ?: return AppearanceParse.Error("Color de apariencia desconocido: `$it`")
        }
        val color = if (customUseSystemColorsRaw == true && rawColor == ColorMode.CUSTOM) {
            ColorMode.DYNAMIC
        } else {
            rawColor
        }
        val customPaletteStyle = customPaletteStyleRaw?.let {
            CustomPaletteStyle.fromYaml(it)
                ?: return AppearanceParse.Error("Estilo de paleta desconocido: `$it`")
        }
        val customContrast = customContrastRaw?.let {
            CustomContrast.fromYaml(it)
                ?: return AppearanceParse.Error("Contraste de tema desconocido: `$it`")
        }
        val savedCustomPaletteStyle = savedCustomPaletteStyleRaw?.let {
            CustomPaletteStyle.fromYaml(it)
                ?: return AppearanceParse.Error("Estilo de paleta guardado desconocido: `$it`")
        }
        val savedCustomContrast = savedCustomContrastRaw?.let {
            CustomContrast.fromYaml(it)
                ?: return AppearanceParse.Error("Contraste guardado desconocido: `$it`")
        }
        // `custom_style` era del modelo antiguo: se acepta el campo y se ignora.
        val theme = themeRaw?.let {
            ThemeMode.fromYaml(it)
                ?: return AppearanceParse.Error("Tema de apariencia desconocido: `$it`")
        }
        val shapes = shapesRaw?.let {
            ShapeIntensity.fromYaml(it)
                ?: return AppearanceParse.Error("Intensidad de formas desconocida: `$it`")
        }
        val densityScale = densityScaleRaw ?: legacyDensityRaw?.let {
            DensityLevel.fromYaml(it)?.scale
                ?: return AppearanceParse.Error("Densidad de apariencia desconocida: `$it`")
        }
        val textScale = textScaleRaw ?: legacyTextSizeRaw?.let {
            TextSize.fromYaml(it)?.scale
                ?: return AppearanceParse.Error("Tamaño de texto desconocido: `$it`")
        }
        val motion = motionRaw?.let {
            MotionStyle.fromYaml(it)
                ?: return AppearanceParse.Error("Estilo de movimiento desconocido: `$it`")
        }
        val springIntensity = springIntensityRaw ?: when (motion) {
            MotionStyle.STANDARD -> MIN_SPRING_INTENSITY
            MotionStyle.EXPRESSIVE -> MAX_SPRING_INTENSITY
            null -> null
        }
        val navBarStyle = navBarRaw?.let {
            NavBarStyle.fromYaml(it)
                ?: return AppearanceParse.Error("Estilo de barra desconocido: `$it`")
        }
        val navBarTone = navToneRaw?.let {
            NavBarTone.fromYaml(it)
                ?: return AppearanceParse.Error("Tono de barra desconocido: `$it`")
        }
        val tabLabelMode = tabLabelsRaw?.let {
            TabLabelMode.fromYaml(it)
                ?: return AppearanceParse.Error("Modo de nombres de pestañas desconocido: `$it`")
        }
        val ambientBackground = ambientRaw?.let {
            AmbientBackground.fromYaml(it)
                ?: return AppearanceParse.Error("Fondo ambiental desconocido: `$it`")
        }
        val ambientSpeed = ambientSpeedRaw?.let {
            AmbientSpeed.fromYaml(it)
                ?: return AppearanceParse.Error("Velocidad de fondo desconocida: `$it`")
        }

        val ambientRotationDirection = ambientRotationDirectionRaw?.let {
            AmbientRotationDirection.fromYaml(it)
                ?: return AppearanceParse.Error("Sentido de giro desconocido: `$it`")
        }
        val snowflakeStyle = snowflakeStyleRaw?.let {
            SnowflakeStyle.fromYaml(it)
                ?: return AppearanceParse.Error("Estilo de copo desconocido: `$it`")
        }
        val hapticStrength = hapticStrengthRaw?.let {
            HapticStrength.fromYaml(it)
                ?: return AppearanceParse.Error("Vibración desconocida: `$it`")
        }

        val overrides = AppearanceOverrides(
            colorMode = color,
            customColorArgb = customColorArgb,
            customPaletteStyle = customPaletteStyle,
            customContrast = customContrast,
            savedCustomColorArgb = savedCustomColorArgb,
            savedCustomPaletteStyle = savedCustomPaletteStyle,
            savedCustomContrast = savedCustomContrast,
            selectedPaletteSeed = selectedPaletteSeed,
            selectedPaletteSpecified = selectedPaletteSpecified,
            randomPreview = randomPreviewRaw,
            themeMode = theme,
            shapeIntensity = shapes,
            densityScale = densityScale,
            textScale = textScale,
            motionStyle = motion,
            springIntensity = springIntensity,
            navBarStyle = navBarStyle,
            navBarTone = navBarTone,
            tabLabelMode = tabLabelMode,
            hideNavOnScroll = hideNavOnScrollRaw,
            ambientBackground = ambientBackground,
            ambientSpeed = ambientSpeed,
            festiveMode = festiveModeRaw,
            ambientFigureCount = ambientFigureCountRaw,
            snowflakeMultiplier = snowflakeMultiplierRaw,
            ambientScale = ambientScaleRaw,
            ambientOpacity = ambientOpacityRaw,
            ambientRotationSpeed = ambientRotationSpeedRaw,
            ambientRotationDirection = ambientRotationDirection,
            ambientSway = ambientSwayRaw,
            snowflakeDropSpeed = snowflakeDropSpeedRaw,
            snowflakeStyle = snowflakeStyle,
            hapticStrength = hapticStrength,
            ambientFps = ambientFpsRaw,
        )
        val defaults = AppearanceOptions()
        return AppearanceParse.Ok(
            options = overrides.applyTo(defaults),
            overrides = overrides,
        )
    }

    private fun formatColorHex(argb: Int): String =
        "#%06X".format(sanitizeCustomColorArgb(argb) and 0xFFFFFF)

    private fun parseColorHex(raw: String): Int? {
        val cleaned = raw.trim().removePrefix("#")
        if (cleaned.length != 6 && cleaned.length != 8) return null
        if (!cleaned.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        val parsed = cleaned.toLongOrNull(16) ?: return null
        val argb = if (cleaned.length == 6) {
            (0xFF000000L or parsed).toInt()
        } else {
            parsed.toInt()
        }
        return sanitizeCustomColorArgb(argb)
    }

    private sealed interface HeadersParse {
        data class Ok(val headers: List<CustomHeader>?) : HeadersParse
        data class Error(val message: String) : HeadersParse
    }

    private fun parseHeaders(raw: Any?): HeadersParse {
        if (raw == null) return HeadersParse.Ok(null)
        val entries: List<Pair<Any?, Any?>> = when (raw) {
            is List<*> -> raw.map { item -> item to null }
            is Map<*, *> -> raw.entries.map { (key, value) -> key to value }
            else -> return HeadersParse.Error("`headers` debe ser una lista o un mapa")
        }
        val headers = mutableListOf<CustomHeader>()
        for ((index, entry) in entries.withIndex()) {
            val name: String?
            val value: String?
            if (raw is List<*>) {
                val map = entry.first.asStringMap()
                    ?: return HeadersParse.Error("La cabecera #${index + 1} debe ser un mapa")
                name = map["name"].asStringOrNull()
                value = map["value"].asStringOrNull() ?: ""
            } else {
                name = entry.first?.toString()
                value = entry.second?.toString() ?: ""
            }
            if (name.isNullOrBlank()) {
                return HeadersParse.Error("La cabecera #${index + 1} no tiene `name`")
            }
            val trimmedName = name.trim()
            if (!trimmedName.isValidHeaderName()) {
                return HeadersParse.Error("La cabecera #${index + 1} tiene un nombre inválido")
            }
            if (!value.isSafeHeaderValue()) {
                return HeadersParse.Error("La cabecera $trimmedName tiene un valor inválido")
            }
            headers += CustomHeader(name = trimmedName, value = value)
        }
        return HeadersParse.Ok(headers)
    }

    private sealed interface RuleParse {
        data class Ok(val rule: ScrobbleRule) : RuleParse
        data class Error(val message: String) : RuleParse
    }

    private fun parseRule(item: Any?, index: Int): RuleParse {
        val map = item.asStringMap()
            ?: return RuleParse.Error("La regla #${index + 1} debe ser un mapa")
        val type = map["type"].asStringOrNull()
            ?: return RuleParse.Error("La regla #${index + 1} no tiene `type`")
        val id = map["id"].asStringOrNull()?.takeIf { it.isNotBlank() }
            ?: return RuleParse.Error("La regla #${index + 1} no tiene `id`")
        val name = map["name"].asStringOrNull() ?: ""
        val apps = map["apps"].asStringList().toSet()
        val enabled = (map["enabled"] as? Boolean) ?: true
        val caseSensitive = (map["case_sensitive"] as? Boolean) ?: true
        val continueOnMatch = (map["continue_on_match"] as? Boolean) ?: true

        return when (type.lowercase()) {
            "replacement" -> {
                val replacementsRaw = map["replacements"]
                val fieldReplacements = linkedMapOf<RuleField, FieldReplacement>()
                if (replacementsRaw != null) {
                    val replacementsMap = replacementsRaw.asStringMap()
                        ?: return RuleParse.Error("Regla $id: `replacements` debe ser un mapa")
                    for ((fieldName, value) in replacementsMap) {
                        val field = RuleField.fromYamlName(fieldName)
                            ?: return RuleParse.Error("Regla $id: campo desconocido `$fieldName`")
                        val opMap = value.asStringMap()
                            ?: return RuleParse.Error("Regla $id: el reemplazo de `$fieldName` debe ser un mapa")
                        val opPattern = opMap["pattern"].asStringOrNull()
                            ?: return RuleParse.Error("Regla $id: el reemplazo de `$fieldName` no tiene `pattern`")
                        validateRegex(opPattern)?.let { error ->
                            return RuleParse.Error("Regla $id ($fieldName): $error")
                        }
                        fieldReplacements[field] = FieldReplacement(
                            pattern = opPattern,
                            replacement = opMap["replacement"].asStringOrNull() ?: "",
                        )
                    }
                }

                val fields = if (fieldReplacements.isNotEmpty()) {
                    if (!map.containsKey("fields")) {
                        emptySet()
                    } else {
                        val fieldsRaw = map["fields"].asStringList()
                        val parsedFields = fieldsRaw.mapNotNull { RuleField.fromYamlName(it) }.toSet()
                        if (fieldsRaw.isNotEmpty() && parsedFields.isEmpty()) {
                            return RuleParse.Error("Regla $id: `fields` no contiene campos válidos")
                        }
                        parsedFields
                    }
                } else {
                    val fieldsRaw = map["fields"].asStringList()
                    if (fieldsRaw.isEmpty()) {
                        setOf(RuleField.TITLE)
                    } else {
                        val parsedFields = fieldsRaw.mapNotNull { RuleField.fromYamlName(it) }.toSet()
                        if (parsedFields.isEmpty()) {
                            return RuleParse.Error("Regla $id: `fields` no contiene campos válidos")
                        }
                        parsedFields
                    }
                }

                val pattern = map["pattern"].asStringOrNull()
                if (fieldReplacements.isEmpty()) {
                    val requiredPattern = pattern
                        ?: return RuleParse.Error("La regla $id no tiene `pattern`")
                    validateRegex(requiredPattern)?.let { error ->
                        return RuleParse.Error("Regla $id: $error")
                    }
                } else {
                    pattern?.let { validateRegex(it)?.let { error -> return RuleParse.Error("Regla $id: $error") } }
                }
                val replacement = map["replacement"].asStringOrNull() ?: ""
                val replaceAll = (map["replace_all"] as? Boolean) ?: true
                RuleParse.Ok(
                    ScrobbleRule.Replacement(
                        id = id,
                        pattern = pattern ?: "",
                        replacement = replacement,
                        fields = fields,
                        apps = apps,
                        enabled = enabled,
                        name = name,
                        replacements = fieldReplacements,
                        caseSensitive = caseSensitive,
                        continueOnMatch = continueOnMatch,
                        replaceAll = replaceAll,
                    ),
                )
            }

            "block" -> {
                val pattern = map["pattern"].asStringOrNull()
                    ?: return RuleParse.Error("La regla $id no tiene `pattern`")
                validateRegex(pattern)?.let { error ->
                    return RuleParse.Error("Regla $id: $error")
                }
                val fieldName = map["field"].asStringOrNull()
                val field = fieldName?.let {
                    RuleField.fromYamlName(it)
                        ?: return RuleParse.Error("Regla $id: campo desconocido `$it`")
                }
                RuleParse.Ok(
                    ScrobbleRule.Block(
                        id = id,
                        pattern = pattern,
                        field = field,
                        exact = (map["exact"] as? Boolean) ?: false,
                        apps = apps,
                        enabled = enabled,
                        name = name,
                        caseSensitive = caseSensitive,
                        continueOnMatch = continueOnMatch,
                        unlessMetadataKey = map["unless_metadata_key"].asStringOrNull()
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() },
                    ),
                )
            }

            "extract" -> {
                val pattern = map["pattern"].asStringOrNull()
                    ?: return RuleParse.Error("La regla $id no tiene `pattern`")
                validateRegex(pattern)?.let { error ->
                    return RuleParse.Error("Regla $id: $error")
                }
                RuleParse.Ok(
                    ScrobbleRule.Extract(
                        id = id,
                        pattern = pattern,
                        apps = apps,
                        enabled = enabled,
                        name = name,
                        caseSensitive = caseSensitive,
                        continueOnMatch = continueOnMatch,
                    ),
                )
            }

            else -> RuleParse.Error("Regla $id: tipo desconocido `$type`")
        }
    }

    private fun ruleToMap(rule: ScrobbleRule): Map<String, Any?> = when (rule) {
        is ScrobbleRule.Replacement -> linkedMapOf(
            "type" to "replacement",
            "id" to rule.id,
            "name" to rule.name,
            "pattern" to rule.pattern,
            "replacement" to rule.replacement,
            "fields" to rule.fields.map { it.yamlName }.sorted(),
            "apps" to rule.apps.sorted(),
            "enabled" to rule.enabled,
            "case_sensitive" to rule.caseSensitive,
            "continue_on_match" to rule.continueOnMatch,
            "replace_all" to rule.replaceAll,
        ).apply {
            if (rule.replacements.isNotEmpty()) {
                val map = linkedMapOf<String, Any?>()
                for ((field, op) in rule.replacements.entries.sortedBy { it.key.yamlName }) {
                    map[field.yamlName] = linkedMapOf<String, Any?>(
                        "pattern" to op.pattern,
                        "replacement" to op.replacement,
                    )
                }
                put("replacements", map)
            }
        }

        is ScrobbleRule.Block -> linkedMapOf(
            "type" to "block",
            "id" to rule.id,
            "name" to rule.name,
            "pattern" to rule.pattern,
            "field" to rule.field?.yamlName,
            "exact" to rule.exact,
            "apps" to rule.apps.sorted(),
            "enabled" to rule.enabled,
            "case_sensitive" to rule.caseSensitive,
            "continue_on_match" to rule.continueOnMatch,
        ).apply {
            rule.unlessMetadataKey?.let { put("unless_metadata_key", it) }
        }

        is ScrobbleRule.Extract -> linkedMapOf(
            "type" to "extract",
            "id" to rule.id,
            "name" to rule.name,
            "pattern" to rule.pattern,
            "apps" to rule.apps.sorted(),
            "enabled" to rule.enabled,
            "case_sensitive" to rule.caseSensitive,
            "continue_on_match" to rule.continueOnMatch,
        )
    }

    private fun Any?.asStringMap(): Map<String, Any?>? {
        val map = this as? Map<*, *> ?: return null
        return map.entries.associate { (key, value) -> key.toString() to value }
    }

    private fun Any?.asStringOrNull(): String? = this?.toString()?.takeIf { it.isNotEmpty() }

    private fun Any?.asStringList(): List<String> =
        (this as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
}
