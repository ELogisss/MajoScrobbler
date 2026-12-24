package dev.elogisss.majoscrobbler.appearance

import android.content.Context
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
class AppearanceRepository(context: Context) {
    private val appContext = context.applicationContext

    val options: Flow<AppearanceOptions> = appContext.appearanceDataStore.data.map(::toOptions)

    suspend fun update(options: AppearanceOptions) {
        appContext.appearanceDataStore.edit { prefs ->
            prefs[KEY_COLOR] = options.colorMode.yamlName
            prefs[KEY_THEME] = options.themeMode.yamlName
            prefs[KEY_SHAPES] = options.shapeIntensity.yamlName
            prefs[KEY_DENSITY_SCALE] = sanitizeDensityScale(options.densityScale)
            prefs[KEY_TEXT_SCALE] = sanitizeTextScale(options.textScale)
            prefs.remove(KEY_LEGACY_DENSITY)
            prefs.remove(KEY_LEGACY_TEXT_SIZE)
            prefs[KEY_MOTION] = options.motionStyle.yamlName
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

    suspend fun setColorMode(mode: ColorMode) {
        appContext.appearanceDataStore.edit { it[KEY_COLOR] = mode.yamlName }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.appearanceDataStore.edit { it[KEY_THEME] = mode.yamlName }
    }

    suspend fun setShapeIntensity(intensity: ShapeIntensity) {
        appContext.appearanceDataStore.edit { it[KEY_SHAPES] = intensity.yamlName }
    }

    suspend fun setDensityScale(scale: Float) {
        appContext.appearanceDataStore.edit {
            it[KEY_DENSITY_SCALE] = sanitizeDensityScale(scale)
            it.remove(KEY_LEGACY_DENSITY)
        }
    }

    suspend fun setTextScale(scale: Float) {
        appContext.appearanceDataStore.edit {
            it[KEY_TEXT_SCALE] = sanitizeTextScale(scale)
            it.remove(KEY_LEGACY_TEXT_SIZE)
        }
    }

    suspend fun setMotionStyle(style: MotionStyle) {
        appContext.appearanceDataStore.edit { it[KEY_MOTION] = style.yamlName }
    }

    suspend fun setNavBarStyle(style: NavBarStyle) {
        appContext.appearanceDataStore.edit { it[KEY_NAV_BAR_STYLE] = style.yamlName }
    }

    suspend fun setNavBarTone(tone: NavBarTone) {
        appContext.appearanceDataStore.edit { it[KEY_NAV_BAR_TONE] = tone.yamlName }
    }

    suspend fun setTabLabelMode(mode: TabLabelMode) {
        appContext.appearanceDataStore.edit { it[KEY_TAB_LABEL_MODE] = mode.yamlName }
    }

    suspend fun setHideNavOnScroll(hide: Boolean) {
        appContext.appearanceDataStore.edit { it[KEY_HIDE_NAV_ON_SCROLL] = hide }
    }

    suspend fun setAmbientBackground(ambient: AmbientBackground) {
        appContext.appearanceDataStore.edit { it[KEY_AMBIENT_BACKGROUND] = ambient.yamlName }
    }

    suspend fun setAmbientSpeed(speed: AmbientSpeed) {
        appContext.appearanceDataStore.edit { it[KEY_AMBIENT_SPEED] = speed.yamlName }
    }

    suspend fun setFestiveMode(mode: FestiveMode) {
        appContext.appearanceDataStore.edit {
            it[KEY_FESTIVE_MODE] = mode.yamlName
            it.remove(KEY_LEGACY_FESTIVE_MODE)
        }
    }

    suspend fun setAmbientFigureCount(count: Int) {
        appContext.appearanceDataStore.edit { it[KEY_AMBIENT_FIGURES] = count }
    }

    suspend fun setSnowflakeMultiplier(multiplier: Float) {
        appContext.appearanceDataStore.edit { it[KEY_SNOWFLAKE_MULTIPLIER] = multiplier }
    }

    suspend fun setAmbientScale(scale: Float) {
        appContext.appearanceDataStore.edit { it[KEY_AMBIENT_SCALE] = scale }
    }

    suspend fun setAmbientOpacity(opacity: Float) {
        appContext.appearanceDataStore.edit { it[KEY_AMBIENT_OPACITY] = opacity }
    }

    suspend fun setAmbientRotationSpeed(speed: Float) {
        appContext.appearanceDataStore.edit { it[KEY_AMBIENT_ROTATION_SPEED] = speed }
    }

    suspend fun setAmbientRotationDirection(direction: AmbientRotationDirection) {
        appContext.appearanceDataStore.edit { it[KEY_AMBIENT_ROTATION_DIRECTION] = direction.yamlName }
    }

    suspend fun setAmbientSway(sway: Float) {
        appContext.appearanceDataStore.edit { it[KEY_AMBIENT_SWAY] = sway }
    }

    suspend fun setSnowflakeDropSpeed(speed: Float) {
        appContext.appearanceDataStore.edit { it[KEY_SNOWFLAKE_DROP_SPEED] = speed }
    }

    suspend fun setSnowflakeStyle(style: SnowflakeStyle) {
        appContext.appearanceDataStore.edit { it[KEY_SNOWFLAKE_STYLE] = style.yamlName }
    }

    suspend fun setHapticStrength(strength: HapticStrength) {
        appContext.appearanceDataStore.edit { it[KEY_HAPTIC_STRENGTH] = strength.yamlName }
    }

    suspend fun setAmbientFps(fps: Int) {
        appContext.appearanceDataStore.edit { it[KEY_AMBIENT_FPS] = sanitizeAmbientFps(fps) }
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
            return AppearanceOptions(
                colorMode = ColorMode.fromYaml(prefs[KEY_COLOR]) ?: defaults.colorMode,
                themeMode = ThemeMode.fromYaml(prefs[KEY_THEME]) ?: defaults.themeMode,
                shapeIntensity = ShapeIntensity.fromYaml(prefs[KEY_SHAPES]) ?: defaults.shapeIntensity,
                densityScale = prefs[KEY_DENSITY_SCALE]?.let(::sanitizeDensityScale)
                    ?: legacyDensity?.scale
                    ?: defaults.densityScale,
                textScale = prefs[KEY_TEXT_SCALE]?.let(::sanitizeTextScale)
                    ?: legacyTextSize?.scale
                    ?: defaults.textScale,
                motionStyle = MotionStyle.fromYaml(prefs[KEY_MOTION]) ?: defaults.motionStyle,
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
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_SHAPES = stringPreferencesKey("shape_intensity")
        private val KEY_DENSITY_SCALE = floatPreferencesKey("density_scale")
        private val KEY_TEXT_SCALE = floatPreferencesKey("text_scale")
        private val KEY_LEGACY_DENSITY = stringPreferencesKey("density")
        private val KEY_LEGACY_TEXT_SIZE = stringPreferencesKey("text_size")
        private val KEY_MOTION = stringPreferencesKey("motion_style")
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
