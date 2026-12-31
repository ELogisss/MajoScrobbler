package dev.elogisss.majoscrobbler.appearance

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.appearanceDataStore by preferencesDataStore(name = "appearance")

/** Persiste las opciones de apariencia en DataStore y las expone como Flow. */
class AppearanceRepository(
    context: Context,
    private val dataStore: DataStore<Preferences> = context.applicationContext.appearanceDataStore,
) {
    val options: Flow<AppearanceOptions> = dataStore.data.map(::toOptions)

    suspend fun update(options: AppearanceOptions) {
        dataStore.edit { prefs ->
            writeColorTheme(prefs, options.toColorThemeState())
            prefs[KEY_SHAPES] = options.shapeIntensity.yamlName
            prefs[KEY_DENSITY_SCALE] = sanitizeDensityScale(options.densityScale)
            prefs[KEY_TEXT_SCALE] = sanitizeTextScale(options.textScale)
            // Importar YAML o actualizar opciones completas cuenta como valor elegido por el
            // usuario: el ajuste automático nunca lo sobrescribirá.
            prefs[KEY_TEXT_SCALE_USER_SET] = true
            prefs.remove(KEY_LEGACY_DENSITY)
            prefs.remove(KEY_LEGACY_TEXT_SIZE)
            val springIntensity = sanitizeSpringIntensity(options.springIntensity)
            prefs[KEY_SPRING_INTENSITY] = springIntensity
            prefs[KEY_MOTION] = if (springIntensity > 0f) {
                MotionStyle.EXPRESSIVE.yamlName
            } else {
                MotionStyle.STANDARD.yamlName
            }
            prefs[KEY_NAV_BAR_STYLE] = options.navBarStyle.yamlName
            prefs[KEY_NAV_BAR_TONE] = options.navBarTone.yamlName
            prefs[KEY_TAB_LABEL_MODE] = options.tabLabelMode.yamlName
            prefs[KEY_HIDE_NAV_ON_SCROLL] = options.hideNavOnScroll
            prefs[KEY_AMBIENT_BACKGROUND] = options.ambientBackground.yamlName
            prefs[KEY_AMBIENT_SPEED] = options.ambientSpeed.yamlName
            prefs[KEY_FESTIVE_MODE] = options.festiveMode.yamlName
            prefs.remove(KEY_LEGACY_FESTIVE_MODE)
            prefs[KEY_AMBIENT_FIGURES] = options.ambientFigureCount
            prefs[KEY_SNOWFLAKE_MULTIPLIER] = options.snowflakeMultiplier
            prefs[KEY_AMBIENT_SCALE] = options.ambientScale
            prefs[KEY_AMBIENT_OPACITY] = options.ambientOpacity
            prefs[KEY_AMBIENT_ROTATION_SPEED] = options.ambientRotationSpeed
            prefs[KEY_AMBIENT_ROTATION_DIRECTION] = options.ambientRotationDirection.yamlName
            prefs[KEY_AMBIENT_SWAY] = options.ambientSway
            prefs[KEY_SNOWFLAKE_DROP_SPEED] = options.snowflakeDropSpeed
            prefs[KEY_SNOWFLAKE_STYLE] = options.snowflakeStyle.yamlName
            prefs[KEY_HAPTIC_STRENGTH] = options.hapticStrength.yamlName
            prefs[KEY_AMBIENT_FPS] = sanitizeAmbientFps(options.ambientFps)
        }
    }

    suspend fun editColorTheme(transform: (ColorThemeState) -> ColorThemeState) {
        dataStore.edit { prefs ->
            val current = optionsFromPreferences(prefs).toColorThemeState()
            writeColorTheme(prefs, transform(current))
        }
    }

    suspend fun setColorThemeState(state: ColorThemeState) {
        dataStore.edit { prefs -> writeColorTheme(prefs, state) }
    }

    private fun writeColorTheme(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        state: ColorThemeState,
    ) {
        prefs[KEY_COLOR] = state.colorMode.yamlName
        prefs[KEY_CUSTOM_COLOR] = sanitizeCustomSeedArgb(state.customColorArgb)
        prefs[KEY_CUSTOM_PALETTE_STYLE] = state.customPaletteStyle.yamlName
        prefs[KEY_CUSTOM_CONTRAST] = state.customContrast.yamlName
        prefs[KEY_SAVED_CUSTOM_COLOR] = sanitizeCustomSeedArgb(state.savedCustomColorArgb)
        prefs[KEY_SAVED_CUSTOM_PALETTE_STYLE] = state.savedCustomPaletteStyle.yamlName
        prefs[KEY_SAVED_CUSTOM_CONTRAST] = state.savedCustomContrast.yamlName
        val paletteSeed = state.selectedPaletteSeed?.let(::sanitizeCustomSeedArgb)
        if (paletteSeed != null) {
            prefs[KEY_SELECTED_PALETTE_SEED] = paletteSeed
        } else {
            prefs.remove(KEY_SELECTED_PALETTE_SEED)
        }
        prefs[KEY_RANDOM_PREVIEW] = state.randomPreview
        prefs[KEY_THEME] = state.themeMode.yamlName
        prefs.remove(KEY_LEGACY_CUSTOM_STYLE)
        prefs.remove(KEY_LEGACY_CUSTOM_USE_SYSTEM_COLORS)
    }

    suspend fun setShapeIntensity(intensity: ShapeIntensity) {
        dataStore.edit { it[KEY_SHAPES] = intensity.yamlName }
    }

    suspend fun setDensityScale(scale: Float) {
        dataStore.edit {
            it[KEY_DENSITY_SCALE] = sanitizeDensityScale(scale)
            it.remove(KEY_LEGACY_DENSITY)
        }
    }

    suspend fun setTextScale(scale: Float) {
        dataStore.edit {
            it[KEY_TEXT_SCALE] = sanitizeTextScale(scale)
            it[KEY_TEXT_SCALE_USER_SET] = true
            it.remove(KEY_LEGACY_TEXT_SIZE)
        }
    }

    /**
     * Estado previo al ajuste automático de texto. [existingCustomScale] solo es no nulo si el
     * usuario ya tocó el tamaño de texto o lo importó desde YAML.
     */
    suspend fun textScaleInitializationState(): TextScaleInitializationState {
        val prefs = dataStore.data.first()
        val initialized = prefs.contains(KEY_RECOMMENDED_TEXT_SCALE)
        val legacyScale = TextSize.fromYaml(prefs[KEY_LEGACY_TEXT_SIZE])?.scale
        val storedScale = prefs[KEY_TEXT_SCALE]?.let(::sanitizeTextScale) ?: legacyScale
        val hasCustomValue = prefs[KEY_TEXT_SCALE_USER_SET] == true ||
            prefs.contains(KEY_TEXT_SCALE) ||
            legacyScale != null
        return TextScaleInitializationState(
            initialized = initialized,
            existingCustomScale = storedScale?.takeIf { hasCustomValue },
        )
    }

    /**
     * Guarda la recomendación una sola vez. No sobrescribe un valor manual/YAML; si el ajuste
     * seguía sin tocar, aplica la escala recomendada.
     */
    suspend fun initializeRecommendedTextScale(recommendation: TextScaleRecommendation) {
        dataStore.edit { prefs ->
            if (!prefs.contains(KEY_RECOMMENDED_TEXT_SCALE)) {
                val recommended = sanitizeTextScale(recommendation.recommendedTextScale)
                prefs[KEY_RECOMMENDED_TEXT_SCALE] = recommended
                val hasCustomValue = prefs[KEY_TEXT_SCALE_USER_SET] == true ||
                    prefs.contains(KEY_TEXT_SCALE) ||
                    prefs.contains(KEY_LEGACY_TEXT_SIZE)
                if (recommendation.appliesToCurrentSetting && !hasCustomValue) {
                    prefs[KEY_TEXT_SCALE] = sanitizeTextScale(recommendation.textScale)
                }
            }
        }
    }

    suspend fun setMotionStyle(style: MotionStyle) {
        dataStore.edit {
            it[KEY_MOTION] = style.yamlName
            it[KEY_SPRING_INTENSITY] = if (style == MotionStyle.EXPRESSIVE) {
                MAX_SPRING_INTENSITY
            } else {
                MIN_SPRING_INTENSITY
            }
        }
    }

    suspend fun setSpringIntensity(intensity: Float) {
        val safe = sanitizeSpringIntensity(intensity)
        dataStore.edit {
            it[KEY_SPRING_INTENSITY] = safe
            it[KEY_MOTION] = if (safe > 0f) {
                MotionStyle.EXPRESSIVE.yamlName
            } else {
                MotionStyle.STANDARD.yamlName
            }
        }
    }

    suspend fun setNavBarStyle(style: NavBarStyle) {
        dataStore.edit { it[KEY_NAV_BAR_STYLE] = style.yamlName }
    }

    suspend fun setNavBarTone(tone: NavBarTone) {
        dataStore.edit { it[KEY_NAV_BAR_TONE] = tone.yamlName }
    }

    suspend fun setTabLabelMode(mode: TabLabelMode) {
        dataStore.edit { it[KEY_TAB_LABEL_MODE] = mode.yamlName }
    }

    suspend fun setHideNavOnScroll(hide: Boolean) {
        dataStore.edit { it[KEY_HIDE_NAV_ON_SCROLL] = hide }
    }

    suspend fun setAmbientBackground(ambient: AmbientBackground) {
        dataStore.edit { it[KEY_AMBIENT_BACKGROUND] = ambient.yamlName }
    }

    suspend fun setAmbientSpeed(speed: AmbientSpeed) {
        dataStore.edit { it[KEY_AMBIENT_SPEED] = speed.yamlName }
    }

    suspend fun setFestiveMode(mode: FestiveMode) {
        dataStore.edit {
            it[KEY_FESTIVE_MODE] = mode.yamlName
            it.remove(KEY_LEGACY_FESTIVE_MODE)
        }
    }

    suspend fun setAmbientFigureCount(count: Int) {
        dataStore.edit { it[KEY_AMBIENT_FIGURES] = count }
    }

    suspend fun setSnowflakeMultiplier(multiplier: Float) {
        dataStore.edit { it[KEY_SNOWFLAKE_MULTIPLIER] = multiplier }
    }

    suspend fun setAmbientScale(scale: Float) {
        dataStore.edit { it[KEY_AMBIENT_SCALE] = scale }
    }

    suspend fun setAmbientOpacity(opacity: Float) {
        dataStore.edit { it[KEY_AMBIENT_OPACITY] = opacity }
    }

    suspend fun setAmbientRotationSpeed(speed: Float) {
        dataStore.edit { it[KEY_AMBIENT_ROTATION_SPEED] = speed }
    }

    suspend fun setAmbientRotationDirection(direction: AmbientRotationDirection) {
        dataStore.edit { it[KEY_AMBIENT_ROTATION_DIRECTION] = direction.yamlName }
    }

    suspend fun setAmbientSway(sway: Float) {
        dataStore.edit { it[KEY_AMBIENT_SWAY] = sway }
    }

    suspend fun setSnowflakeDropSpeed(speed: Float) {
        dataStore.edit { it[KEY_SNOWFLAKE_DROP_SPEED] = speed }
    }

    suspend fun setSnowflakeStyle(style: SnowflakeStyle) {
        dataStore.edit { it[KEY_SNOWFLAKE_STYLE] = style.yamlName }
    }

    suspend fun setHapticStrength(strength: HapticStrength) {
        dataStore.edit { it[KEY_HAPTIC_STRENGTH] = strength.yamlName }
    }

    suspend fun setAmbientFps(fps: Int) {
        dataStore.edit { it[KEY_AMBIENT_FPS] = sanitizeAmbientFps(fps) }
    }

    suspend fun current(): AppearanceOptions = options.first()

    private fun toOptions(prefs: androidx.datastore.preferences.core.Preferences): AppearanceOptions =
        optionsFromPreferences(prefs)

    internal companion object {
        fun optionsFromPreferences(
            prefs: androidx.datastore.preferences.core.Preferences,
        ): AppearanceOptions {
            val defaults = AppearanceOptions()
            val ambientBackground = AmbientBackground.fromYaml(prefs[KEY_AMBIENT_BACKGROUND])
                ?: defaults.ambientBackground
            val festiveMode = FestiveMode.fromYaml(prefs[KEY_FESTIVE_MODE])
                ?: if (prefs[KEY_LEGACY_FESTIVE_MODE] == true) FestiveMode.ON else defaults.festiveMode
            val legacyDensity = DensityLevel.fromYaml(prefs[KEY_LEGACY_DENSITY])
            val legacyTextSize = TextSize.fromYaml(prefs[KEY_LEGACY_TEXT_SIZE])
            val legacyMotion = MotionStyle.fromYaml(prefs[KEY_MOTION])
            val storedSpring = prefs[KEY_SPRING_INTENSITY]?.let(::sanitizeSpringIntensity)
            val springIntensity = storedSpring ?: when (legacyMotion) {
                MotionStyle.STANDARD -> MIN_SPRING_INTENSITY
                MotionStyle.EXPRESSIVE -> MAX_SPRING_INTENSITY
                null -> defaults.springIntensity
            }
            val motionStyle = if (storedSpring != null) {
                if (springIntensity > 0f) MotionStyle.EXPRESSIVE else MotionStyle.STANDARD
            } else {
                legacyMotion ?: if (springIntensity > 0f) MotionStyle.EXPRESSIVE else MotionStyle.STANDARD
            }
            val storedColorMode = ColorMode.fromYaml(prefs[KEY_COLOR]) ?: defaults.colorMode
            val colorMode = if (
                storedColorMode == ColorMode.CUSTOM &&
                prefs[KEY_LEGACY_CUSTOM_USE_SYSTEM_COLORS] == true
            ) {
                ColorMode.DYNAMIC
            } else {
                storedColorMode
            }
            val activeColor = prefs[KEY_CUSTOM_COLOR]?.let(::sanitizeCustomSeedArgb)
                ?: defaults.customColorArgb
            val savedColor = prefs[KEY_SAVED_CUSTOM_COLOR]?.let(::sanitizeCustomSeedArgb)
                ?: activeColor
            val activeStyle = CustomPaletteStyle.fromYaml(prefs[KEY_CUSTOM_PALETTE_STYLE])
                ?: defaults.customPaletteStyle
            val savedStyle = CustomPaletteStyle.fromYaml(prefs[KEY_SAVED_CUSTOM_PALETTE_STYLE])
                ?: activeStyle
            val activeContrast = CustomContrast.fromYaml(prefs[KEY_CUSTOM_CONTRAST])
                ?: defaults.customContrast
            val savedContrast = CustomContrast.fromYaml(prefs[KEY_SAVED_CUSTOM_CONTRAST])
                ?: activeContrast
            val selectedPaletteSeed = prefs[KEY_SELECTED_PALETTE_SEED]
                ?.let(::sanitizeCustomSeedArgb)
            return AppearanceOptions(
                colorMode = colorMode,
                customColorArgb = activeColor,
                customPaletteStyle = activeStyle,
                customContrast = activeContrast,
                savedCustomColorArgb = savedColor,
                savedCustomPaletteStyle = savedStyle,
                savedCustomContrast = savedContrast,
                selectedPaletteSeed = selectedPaletteSeed,
                randomPreview = prefs[KEY_RANDOM_PREVIEW] ?: defaults.randomPreview,
                themeMode = ThemeMode.fromYaml(prefs[KEY_THEME]) ?: defaults.themeMode,
                shapeIntensity = ShapeIntensity.fromYaml(prefs[KEY_SHAPES]) ?: defaults.shapeIntensity,
                densityScale = prefs[KEY_DENSITY_SCALE]?.let(::sanitizeDensityScale)
                    ?: legacyDensity?.scale
                    ?: defaults.densityScale,
                textScale = prefs[KEY_TEXT_SCALE]?.let(::sanitizeTextScale)
                    ?: legacyTextSize?.scale
                    ?: defaults.textScale,
                recommendedTextScale = prefs[KEY_RECOMMENDED_TEXT_SCALE]
                    ?.let(::sanitizeTextScale)
                    ?: defaults.recommendedTextScale,
                motionStyle = motionStyle,
                springIntensity = springIntensity,
                navBarStyle = NavBarStyle.fromYaml(prefs[KEY_NAV_BAR_STYLE]) ?: defaults.navBarStyle,
                navBarTone = NavBarTone.fromYaml(prefs[KEY_NAV_BAR_TONE]) ?: defaults.navBarTone,
                tabLabelMode = TabLabelMode.fromYaml(prefs[KEY_TAB_LABEL_MODE]) ?: defaults.tabLabelMode,
                hideNavOnScroll = prefs[KEY_HIDE_NAV_ON_SCROLL] ?: defaults.hideNavOnScroll,
                ambientBackground = ambientBackground,
                ambientSpeed = AmbientSpeed.fromYaml(prefs[KEY_AMBIENT_SPEED])
                    ?: defaults.ambientSpeed,
                festiveMode = festiveMode,
                ambientFigureCount = prefs[KEY_AMBIENT_FIGURES] ?: defaults.ambientFigureCount,
                snowflakeMultiplier = prefs[KEY_SNOWFLAKE_MULTIPLIER] ?: defaults.snowflakeMultiplier,
                ambientScale = prefs[KEY_AMBIENT_SCALE] ?: defaults.ambientScale,
                ambientOpacity = prefs[KEY_AMBIENT_OPACITY] ?: defaults.ambientOpacity,
                ambientRotationSpeed = prefs[KEY_AMBIENT_ROTATION_SPEED] ?: defaults.ambientRotationSpeed,
                ambientRotationDirection = AmbientRotationDirection.fromYaml(prefs[KEY_AMBIENT_ROTATION_DIRECTION])
                    ?: defaults.ambientRotationDirection,
                ambientSway = prefs[KEY_AMBIENT_SWAY] ?: defaults.ambientSway,
                snowflakeDropSpeed = prefs[KEY_SNOWFLAKE_DROP_SPEED] ?: defaults.snowflakeDropSpeed,
                snowflakeStyle = SnowflakeStyle.fromYaml(prefs[KEY_SNOWFLAKE_STYLE])
                    ?: defaults.snowflakeStyle,
                hapticStrength = HapticStrength.fromYaml(prefs[KEY_HAPTIC_STRENGTH])
                    ?: defaults.hapticStrength,
                ambientFps = prefs[KEY_AMBIENT_FPS]?.let(::sanitizeAmbientFps)
                    ?: defaults.ambientFps,
            )
        }

        private val KEY_COLOR = stringPreferencesKey("color_mode")
        private val KEY_CUSTOM_COLOR = intPreferencesKey("custom_color_argb")
        private val KEY_CUSTOM_PALETTE_STYLE = stringPreferencesKey("custom_palette_style")
        private val KEY_CUSTOM_CONTRAST = stringPreferencesKey("custom_contrast")
        private val KEY_SAVED_CUSTOM_COLOR = intPreferencesKey("saved_custom_color_argb")
        private val KEY_SAVED_CUSTOM_PALETTE_STYLE = stringPreferencesKey("saved_custom_palette_style")
        private val KEY_SAVED_CUSTOM_CONTRAST = stringPreferencesKey("saved_custom_contrast")
        private val KEY_SELECTED_PALETTE_SEED = intPreferencesKey("selected_palette_seed")
        private val KEY_RANDOM_PREVIEW = booleanPreferencesKey("random_preview")
        private val KEY_LEGACY_CUSTOM_STYLE = stringPreferencesKey("custom_style")
        private val KEY_LEGACY_CUSTOM_USE_SYSTEM_COLORS = booleanPreferencesKey("custom_use_system_colors")
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_SHAPES = stringPreferencesKey("shape_intensity")
        private val KEY_DENSITY_SCALE = floatPreferencesKey("density_scale")
        private val KEY_TEXT_SCALE = floatPreferencesKey("text_scale")
        private val KEY_RECOMMENDED_TEXT_SCALE = floatPreferencesKey("recommended_text_scale")
        private val KEY_TEXT_SCALE_USER_SET = booleanPreferencesKey("text_scale_user_set")
        private val KEY_LEGACY_DENSITY = stringPreferencesKey("density")
        private val KEY_LEGACY_TEXT_SIZE = stringPreferencesKey("text_size")
        private val KEY_MOTION = stringPreferencesKey("motion_style")
        private val KEY_SPRING_INTENSITY = floatPreferencesKey("spring_intensity")
        private val KEY_NAV_BAR_STYLE = stringPreferencesKey("nav_bar_style")
        private val KEY_NAV_BAR_TONE = stringPreferencesKey("nav_bar_tone")
        private val KEY_TAB_LABEL_MODE = stringPreferencesKey("tab_label_mode")
        private val KEY_HIDE_NAV_ON_SCROLL = booleanPreferencesKey("hide_nav_on_scroll")
        private val KEY_AMBIENT_BACKGROUND = stringPreferencesKey("ambient_background")
        private val KEY_AMBIENT_SPEED = stringPreferencesKey("ambient_speed")
        private val KEY_FESTIVE_MODE = stringPreferencesKey("festive_mode_v2")
        private val KEY_LEGACY_FESTIVE_MODE = booleanPreferencesKey("festive_mode")
        private val KEY_AMBIENT_FIGURES = intPreferencesKey("ambient_figures")
        private val KEY_SNOWFLAKE_MULTIPLIER = floatPreferencesKey("snowflake_multiplier")
        private val KEY_AMBIENT_SCALE = floatPreferencesKey("ambient_scale")
        private val KEY_AMBIENT_OPACITY = floatPreferencesKey("ambient_opacity")
        private val KEY_AMBIENT_ROTATION_SPEED = floatPreferencesKey("ambient_rotation_speed")
        private val KEY_AMBIENT_ROTATION_DIRECTION = stringPreferencesKey("ambient_rotation_direction")
        private val KEY_AMBIENT_SWAY = floatPreferencesKey("ambient_sway")
        private val KEY_SNOWFLAKE_DROP_SPEED = floatPreferencesKey("snowflake_drop_speed")
        private val KEY_SNOWFLAKE_STYLE = stringPreferencesKey("snowflake_style")
        private val KEY_HAPTIC_STRENGTH = stringPreferencesKey("haptic_strength")
        private val KEY_AMBIENT_FPS = intPreferencesKey("ambient_fps")
    }
}

internal fun appearanceOptionsFromPreferences(
    prefs: androidx.datastore.preferences.core.Preferences,
): AppearanceOptions = AppearanceRepository.optionsFromPreferences(prefs)
