package dev.elogisss.majoscrobbler.ui.appearance

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientRotationDirection
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.DEFAULT_DENSITY_SCALE
import dev.elogisss.majoscrobbler.appearance.DEFAULT_TEXT_SCALE
import dev.elogisss.majoscrobbler.appearance.FestiveMode
import dev.elogisss.majoscrobbler.appearance.HapticStrength
import dev.elogisss.majoscrobbler.appearance.MAX_DENSITY_SCALE
import dev.elogisss.majoscrobbler.appearance.MAX_TEXT_SCALE
import dev.elogisss.majoscrobbler.appearance.MIN_DENSITY_SCALE
import dev.elogisss.majoscrobbler.appearance.MIN_TEXT_SCALE
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import dev.elogisss.majoscrobbler.appearance.SCALE_SLIDER_STEP
import dev.elogisss.majoscrobbler.appearance.ShapeIntensity
import dev.elogisss.majoscrobbler.appearance.SnowflakeStyle
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.appearance.resolveFestiveSeason
import dev.elogisss.majoscrobbler.ui.background.AmbientShapeStyle
import dev.elogisss.majoscrobbler.ui.background.MAX_AMBIENT_FIGURES
import dev.elogisss.majoscrobbler.ui.background.MIN_AMBIENT_FIGURES
import dev.elogisss.majoscrobbler.ui.background.MIN_SNOWFLAKE_MULTIPLIER
import dev.elogisss.majoscrobbler.ui.background.MAX_SNOWFLAKE_MULTIPLIER
import dev.elogisss.majoscrobbler.ui.background.ambientDrawAlpha
import dev.elogisss.majoscrobbler.ui.background.ambientFiguresFor
import dev.elogisss.majoscrobbler.ui.background.ambientFpsOptions
import dev.elogisss.majoscrobbler.ui.background.ambientShapeStyleFor
import dev.elogisss.majoscrobbler.ui.background.defaultAmbientFps
import dev.elogisss.majoscrobbler.ui.background.effectiveAmbientAlpha
import dev.elogisss.majoscrobbler.ui.background.isLightSurfaceColor
import dev.elogisss.majoscrobbler.ui.background.nearestAmbientFpsOption
import dev.elogisss.majoscrobbler.ui.background.rememberDisplayRefreshRateHz
import dev.elogisss.majoscrobbler.ui.background.resolveAmbientFps
import dev.elogisss.majoscrobbler.ui.background.snowflakeCountFor
import dev.elogisss.majoscrobbler.ui.background.snowflakesFor
import dev.elogisss.majoscrobbler.ui.components.ExpressiveSlider
import dev.elogisss.majoscrobbler.ui.components.OptionCard
import dev.elogisss.majoscrobbler.ui.components.OptionCardGroup
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.SliderPreset
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.optionCardShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import java.time.LocalDate

/**
 * Controles de apariencia reutilizados por la subpantalla interna de Ajustes.
 */
@Composable
fun AppearanceOptionsContent(
    options: AppearanceOptions,
    animationsEnabled: Boolean,
    onColorModeChange: (ColorMode) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onShapeIntensityChange: (ShapeIntensity) -> Unit,
    onDensityScaleChange: (Float) -> Unit,
    onTextScaleChange: (Float) -> Unit,
    onMotionStyleChange: (MotionStyle) -> Unit,
    onAmbientBackgroundChange: (AmbientBackground) -> Unit,
    onAmbientSpeedChange: (AmbientSpeed) -> Unit,
    onFestiveModeChange: (FestiveMode) -> Unit,
    onAmbientFigureCountChange: (Int) -> Unit,
    onSnowflakeMultiplierChange: (Float) -> Unit,
    onAmbientScaleChange: (Float) -> Unit,
    onAmbientOpacityChange: (Float) -> Unit,
    onAmbientRotationSpeedChange: (Float) -> Unit,
    onAmbientRotationDirectionChange: (AmbientRotationDirection) -> Unit,
    onAmbientSwayChange: (Float) -> Unit,
    onSnowflakeDropSpeedChange: (Float) -> Unit,
    onSnowflakeStyleChange: (SnowflakeStyle) -> Unit,
    onHapticStrengthChange: (HapticStrength) -> Unit,
    onAmbientFpsChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showPreview: Boolean = true,
    showBaseAppearance: Boolean = true,
    showAmbient: Boolean = true,
    showAmbientSectionLabel: Boolean = true,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (showBaseAppearance) {
            if (showPreview) {
                AppearancePreview()
            }
            val baseCount = 7
            OptionCardGroup {
                AppearanceOptionCard(
                    index = 0,
                    count = baseCount,
                    icon = Icons.Filled.Palette,
                    title = stringResource(R.string.appearance_color_title),
                    summary = stringResource(R.string.appearance_color_summary),
                    options = listOf(
                        ColorMode.DYNAMIC to stringResource(R.string.appearance_color_dynamic),
                        ColorMode.OWN to stringResource(R.string.appearance_color_own),
                    ),
                    selected = options.colorMode,
                    onSelect = onColorModeChange,
                )
                AppearanceOptionCard(
                    index = 1,
                    count = baseCount,
                    icon = Icons.Filled.Brightness6,
                    title = stringResource(R.string.appearance_theme_title),
                    summary = stringResource(R.string.appearance_theme_summary),
                    options = listOf(
                        ThemeMode.SYSTEM to stringResource(R.string.appearance_theme_system),
                        ThemeMode.LIGHT to stringResource(R.string.appearance_theme_light),
                        ThemeMode.DARK to stringResource(R.string.appearance_theme_dark),
                    ),
                    selected = options.themeMode,
                    onSelect = onThemeModeChange,
                )
                AppearanceSliderCard(
                    index = 2,
                    count = baseCount,
                    icon = Icons.Filled.FormatSize,
                    title = stringResource(R.string.appearance_text_size_title),
                    summary = stringResource(R.string.appearance_text_size_summary),
                    value = options.textScale,
                    valueText = stringResource(
                        R.string.appearance_ambient_percent,
                        (options.textScale * 100f).roundToInt(),
                    ),
                    valueRange = MIN_TEXT_SCALE..MAX_TEXT_SCALE,
                    steps = ((MAX_TEXT_SCALE - MIN_TEXT_SCALE) / SCALE_SLIDER_STEP)
                        .roundToInt() - 1,
                    defaultValue = DEFAULT_TEXT_SCALE,
                    tickLabels = listOf(
                        stringResource(R.string.appearance_text_size_small),
                        stringResource(R.string.appearance_text_size_default),
                        stringResource(R.string.appearance_text_size_large),
                    ),
                    presets = scalePresets(
                        small = stringResource(R.string.appearance_text_size_small),
                        normal = stringResource(R.string.appearance_text_size_default),
                        large = stringResource(R.string.appearance_text_size_large),
                        min = MIN_TEXT_SCALE,
                        default = DEFAULT_TEXT_SCALE,
                        max = MAX_TEXT_SCALE,
                    ),
                    onValueChange = onTextScaleChange,
                )
                AppearanceOptionCard(
                    index = 3,
                    count = baseCount,
                    icon = Icons.Filled.AutoAwesome,
                    title = stringResource(R.string.appearance_shapes_title),
                    summary = stringResource(R.string.appearance_shapes_summary),
                    options = listOf(
                        ShapeIntensity.SUBTLE to stringResource(R.string.appearance_shapes_subtle),
                        ShapeIntensity.BALANCED to stringResource(R.string.appearance_shapes_balanced),
                        ShapeIntensity.BOLD to stringResource(R.string.appearance_shapes_bold),
                    ),
                    selected = options.shapeIntensity,
                    onSelect = onShapeIntensityChange,
                )
                AppearanceSliderCard(
                    index = 4,
                    count = baseCount,
                    icon = Icons.Filled.AspectRatio,
                    title = stringResource(R.string.appearance_density_title),
                    summary = stringResource(R.string.appearance_density_summary),
                    value = options.densityScale,
                    valueText = stringResource(
                        R.string.appearance_ambient_percent,
                        (options.densityScale * 100f).roundToInt(),
                    ),
                    valueRange = MIN_DENSITY_SCALE..MAX_DENSITY_SCALE,
                    steps = ((MAX_DENSITY_SCALE - MIN_DENSITY_SCALE) / SCALE_SLIDER_STEP)
                        .roundToInt() - 1,
                    defaultValue = DEFAULT_DENSITY_SCALE,
                    tickLabels = listOf(
                        stringResource(R.string.appearance_density_compact),
                        stringResource(R.string.appearance_density_default),
                        stringResource(R.string.appearance_density_comfortable),
                    ),
                    presets = scalePresets(
                        small = stringResource(R.string.appearance_density_compact),
                        normal = stringResource(R.string.appearance_density_default),
                        large = stringResource(R.string.appearance_density_comfortable),
                        min = MIN_DENSITY_SCALE,
                        default = DEFAULT_DENSITY_SCALE,
                        max = MAX_DENSITY_SCALE,
                    ),
                    onValueChange = onDensityScaleChange,
                )
                AppearanceOptionCard(
                    index = 5,
                    count = baseCount,
                    icon = Icons.Filled.Animation,
                    title = stringResource(R.string.appearance_motion_title),
                    summary = stringResource(R.string.appearance_motion_summary),
                    options = listOf(
                        MotionStyle.EXPRESSIVE to stringResource(R.string.appearance_motion_expressive),
                        MotionStyle.STANDARD to stringResource(R.string.appearance_motion_standard),
                    ),
                    selected = options.motionStyle,
                    onSelect = onMotionStyleChange,
                )
                val hapticLabels = listOf(
                    stringResource(R.string.appearance_haptics_none),
                    stringResource(R.string.appearance_haptics_subtle),
                    stringResource(R.string.appearance_haptics_normal),
                )
                AppearanceSliderCard(
                    index = 6,
                    count = baseCount,
                    icon = Icons.Filled.Vibration,
                    title = stringResource(R.string.appearance_haptics_title),
                    summary = stringResource(R.string.appearance_haptics_summary),
                    value = options.hapticStrength.ordinal.toFloat(),
                    valueText = hapticLabels[options.hapticStrength.ordinal],
                    valueRange = 0f..2f,
                    steps = 1,
                    defaultValue = HapticStrength.SUBTLE.ordinal.toFloat(),
                    tickLabels = hapticLabels,
                    presets = hapticLabels.mapIndexed { index, label ->
                        SliderPreset(label, index.toFloat())
                    },
                    onValueChange = { value ->
                        onHapticStrengthChange(
                            HapticStrength.entries[value.roundToInt().coerceIn(0, 2)],
                        )
                    },
                )
            }

            if (!animationsEnabled) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Text(
                        text = stringResource(R.string.appearance_motion_reduced),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }

        if (showAmbient) {
            if (showAmbientSectionLabel) {
                SectionLabel(stringResource(R.string.appearance_ambient_title))
            }
            val isSnow = ambientShapeStyleFor(
                resolveFestiveSeason(options.festiveMode, LocalDate.now().monthValue),
            ) == AmbientShapeStyle.SNOWFLAKES
            val ambientCardCount = if (isSnow) 11 else 9
            val maxRefreshRateHz = rememberDisplayRefreshRateHz()
            val fpsOptions = ambientFpsOptions(maxRefreshRateHz)
            val resolvedFps = resolveAmbientFps(options.ambientFps, maxRefreshRateHz)
            val selectedFps = nearestAmbientFpsOption(resolvedFps, fpsOptions)
            val defaultFps = nearestAmbientFpsOption(
                defaultAmbientFps(maxRefreshRateHz),
                fpsOptions,
            )
            OptionCardGroup {
                OptionCard(
                    icon = Icons.Filled.BlurOn,
                    title = stringResource(R.string.appearance_ambient_title),
                    summary = stringResource(R.string.appearance_ambient_summary),
                    shape = optionCardShape(0, ambientCardCount),
                    badgeShape = badgeShapeFor(0),
                    tone = badgeToneFor(0),
                ) {
                    OptionToggleGroup(
                        labels = listOf(
                            stringResource(R.string.appearance_ambient_off),
                            stringResource(R.string.appearance_ambient_subtle),
                            stringResource(R.string.appearance_ambient_normal),
                        ),
                        selectedIndex = options.ambientBackground.ordinal,
                        onSelect = { index ->
                            onAmbientBackgroundChange(AmbientBackground.entries[index])
                        },
                    )
                    AmbientBackgroundPreview(options)
                }
                OptionCard(
                    icon = Icons.Filled.Speed,
                    title = stringResource(R.string.appearance_ambient_speed_title),
                    summary = stringResource(R.string.appearance_ambient_speed_summary),
                    shape = optionCardShape(1, ambientCardCount),
                    badgeShape = badgeShapeFor(1),
                    tone = badgeToneFor(1),
                ) {
                    OptionToggleGroup(
                        labels = listOf(
                            stringResource(R.string.appearance_ambient_speed_slow),
                            stringResource(R.string.appearance_ambient_speed_normal),
                        ),
                        selectedIndex = options.ambientSpeed.ordinal,
                        onSelect = { index ->
                            onAmbientSpeedChange(AmbientSpeed.entries[index])
                        },
                    )
                }
                OptionCard(
                    icon = Icons.Filled.Celebration,
                    title = stringResource(R.string.appearance_festive_title),
                    summary = stringResource(R.string.appearance_festive_summary),
                    shape = optionCardShape(2, ambientCardCount),
                    badgeShape = badgeShapeFor(2),
                    tone = badgeToneFor(2),
                ) {
                    OptionToggleGroup(
                        labels = listOf(
                            stringResource(R.string.appearance_festive_auto),
                            stringResource(R.string.appearance_festive_on),
                            stringResource(R.string.appearance_festive_off),
                        ),
                        selectedIndex = options.festiveMode.ordinal,
                        onSelect = { index ->
                            onFestiveModeChange(FestiveMode.entries[index])
                        },
                    )
                }
                OptionCard(
                    icon = Icons.Filled.Speed,
                    title = stringResource(R.string.appearance_ambient_fps_title),
                    summary = stringResource(R.string.appearance_ambient_fps_summary),
                    shape = optionCardShape(3, ambientCardCount),
                    badgeShape = badgeShapeFor(3),
                    tone = badgeToneFor(3),
                ) {
                    AmbientFpsSlider(
                        options = fpsOptions,
                        selected = selectedFps,
                        defaultFps = defaultFps,
                        onSelect = onAmbientFpsChange,
                    )
                }
                OptionCard(
                    icon = Icons.Filled.Star,
                    title = stringResource(
                        if (isSnow) {
                            R.string.appearance_ambient_multiplier_title
                        } else {
                            R.string.appearance_ambient_count_title
                        },
                    ),
                    summary = stringResource(
                        if (isSnow) {
                            R.string.appearance_ambient_multiplier_summary
                        } else {
                            R.string.appearance_ambient_count_summary
                        },
                    ),
                    shape = optionCardShape(4, ambientCardCount),
                    badgeShape = badgeShapeFor(4),
                    tone = badgeToneFor(4),
                ) {
                    if (isSnow) {
                        AmbientValueSlider(
                            valueText = stringResource(
                                R.string.appearance_ambient_multiplier_value,
                                options.snowflakeMultiplier,
                            ),
                            value = options.snowflakeMultiplier,
                            valueRange = MIN_SNOWFLAKE_MULTIPLIER..MAX_SNOWFLAKE_MULTIPLIER,
                            steps = 18,
                            defaultValue = 1f,
                            tickLabels = listOf(
                                stringResource(
                                    R.string.appearance_ambient_multiplier_value,
                                    MIN_SNOWFLAKE_MULTIPLIER,
                                ),
                                stringResource(
                                    R.string.appearance_ambient_multiplier_value,
                                    MAX_SNOWFLAKE_MULTIPLIER,
                                ),
                            ),
                            onValueChange = onSnowflakeMultiplierChange,
                        )
                    } else {
                        AmbientValueSlider(
                            valueText = options.ambientFigureCount.toString(),
                            value = options.ambientFigureCount.toFloat(),
                            valueRange = MIN_AMBIENT_FIGURES.toFloat()..MAX_AMBIENT_FIGURES.toFloat(),
                            steps = (MAX_AMBIENT_FIGURES - MIN_AMBIENT_FIGURES) - 1,
                            defaultValue = 5f,
                            tickLabels = listOf(
                                MIN_AMBIENT_FIGURES.toString(),
                                MAX_AMBIENT_FIGURES.toString(),
                            ),
                            onValueChange = { onAmbientFigureCountChange(it.roundToInt()) },
                        )
                    }
                }
                OptionCard(
                    icon = Icons.Filled.AspectRatio,
                    title = stringResource(R.string.appearance_ambient_scale_title),
                    summary = stringResource(R.string.appearance_ambient_scale_summary),
                    shape = optionCardShape(5, ambientCardCount),
                    badgeShape = badgeShapeFor(5),
                    tone = badgeToneFor(5),
                ) {
                    AmbientValueSlider(
                        valueText = stringResource(
                            R.string.appearance_ambient_percent,
                            (options.ambientScale * 100f).roundToInt(),
                        ),
                        value = options.ambientScale,
                        valueRange = 0.5f..2f,
                        steps = 14,
                        defaultValue = 1f,
                        tickLabels = listOf(
                            stringResource(R.string.appearance_ambient_percent, 50),
                            stringResource(R.string.appearance_ambient_percent, 200),
                        ),
                        onValueChange = onAmbientScaleChange,
                    )
                }
                OptionCard(
                    icon = Icons.Filled.BlurOn,
                    title = stringResource(R.string.appearance_ambient_opacity_title),
                    summary = stringResource(R.string.appearance_ambient_opacity_summary),
                    shape = optionCardShape(6, ambientCardCount),
                    badgeShape = badgeShapeFor(6),
                    tone = badgeToneFor(6),
                ) {
                    AmbientValueSlider(
                        valueText = stringResource(
                            R.string.appearance_ambient_percent,
                            (options.ambientOpacity * 100f).roundToInt(),
                        ),
                        value = options.ambientOpacity,
                        valueRange = 0.02f..0.10f,
                        steps = 7,
                        defaultValue = 0.05f,
                        tickLabels = listOf(
                            stringResource(R.string.appearance_ambient_percent, 2),
                            stringResource(R.string.appearance_ambient_percent, 10),
                        ),
                        onValueChange = onAmbientOpacityChange,
                    )
                }
                OptionCard(
                    icon = Icons.Filled.Animation,
                    title = stringResource(R.string.appearance_ambient_rotation_title),
                    summary = stringResource(R.string.appearance_ambient_rotation_summary),
                    shape = optionCardShape(7, ambientCardCount),
                    badgeShape = badgeShapeFor(7),
                    tone = badgeToneFor(7),
                ) {
                    AmbientValueSlider(
                        valueText = stringResource(
                            R.string.appearance_ambient_percent,
                            (options.ambientRotationSpeed * 100f).roundToInt(),
                        ),
                        value = options.ambientRotationSpeed,
                        valueRange = 0f..2f,
                        steps = 19,
                        defaultValue = 1f,
                        tickLabels = listOf(
                            stringResource(R.string.appearance_ambient_percent, 0),
                            stringResource(R.string.appearance_ambient_percent, 200),
                        ),
                        onValueChange = onAmbientRotationSpeedChange,
                    )
                    OptionToggleGroup(
                        labels = listOf(
                            stringResource(R.string.appearance_ambient_rotation_clockwise),
                            stringResource(R.string.appearance_ambient_rotation_counterclockwise),
                            stringResource(R.string.appearance_ambient_rotation_alternating),
                        ),
                        selectedIndex = options.ambientRotationDirection.ordinal,
                        onSelect = { index ->
                            onAmbientRotationDirectionChange(AmbientRotationDirection.entries[index])
                        },
                    )
                }
                OptionCard(
                    icon = Icons.Filled.AutoAwesome,
                    title = stringResource(R.string.appearance_ambient_sway_title),
                    summary = stringResource(R.string.appearance_ambient_sway_summary),
                    shape = optionCardShape(8, ambientCardCount),
                    badgeShape = badgeShapeFor(8),
                    tone = badgeToneFor(8),
                ) {
                    AmbientValueSlider(
                        valueText = stringResource(
                            R.string.appearance_ambient_percent,
                            (options.ambientSway * 100f).roundToInt(),
                        ),
                        value = options.ambientSway,
                        valueRange = 0f..2f,
                        steps = 19,
                        defaultValue = 1f,
                        tickLabels = listOf(
                            stringResource(R.string.appearance_ambient_percent, 0),
                            stringResource(R.string.appearance_ambient_percent, 200),
                        ),
                        onValueChange = onAmbientSwayChange,
                    )
                }
                if (isSnow) {
                    OptionCard(
                        icon = Icons.Filled.Star,
                        title = stringResource(R.string.appearance_ambient_snowflake_style_title),
                        summary = stringResource(R.string.appearance_ambient_snowflake_style_summary),
                        shape = optionCardShape(9, ambientCardCount),
                        badgeShape = badgeShapeFor(9),
                        tone = badgeToneFor(9),
                    ) {
                        OptionToggleGroup(
                            labels = listOf(
                                stringResource(R.string.appearance_ambient_snowflake_star),
                                stringResource(R.string.appearance_ambient_snowflake_classic),
                                stringResource(R.string.appearance_ambient_snowflake_dot),
                                stringResource(R.string.appearance_ambient_snowflake_mixed),
                            ),
                            selectedIndex = options.snowflakeStyle.ordinal,
                            onSelect = { index ->
                                onSnowflakeStyleChange(SnowflakeStyle.entries[index])
                            },
                        )
                    }
                    OptionCard(
                        icon = Icons.Filled.Speed,
                        title = stringResource(R.string.appearance_ambient_drop_title),
                        summary = stringResource(R.string.appearance_ambient_drop_summary),
                        shape = optionCardShape(10, ambientCardCount),
                        badgeShape = badgeShapeFor(10),
                        tone = badgeToneFor(10),
                    ) {
                        AmbientValueSlider(
                            valueText = stringResource(
                                R.string.appearance_ambient_percent,
                                (options.snowflakeDropSpeed * 100f).roundToInt(),
                            ),
                            value = options.snowflakeDropSpeed,
                            valueRange = 0.5f..2f,
                            steps = 14,
                            defaultValue = 1f,
                            tickLabels = listOf(
                                stringResource(R.string.appearance_ambient_percent, 50),
                                stringResource(R.string.appearance_ambient_percent, 200),
                            ),
                            onValueChange = onSnowflakeDropSpeedChange,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AmbientValueSlider(
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    defaultValue: Float,
    onValueChange: (Float) -> Unit,
    tickLabels: List<String> = emptyList(),
) {
    ExpressiveSlider(
        value = value,
        valueRange = valueRange,
        steps = steps,
        valueText = valueText,
        onValueChange = onValueChange,
        defaultValue = defaultValue,
        tickLabels = tickLabels,
    )
}

@Composable
private fun AmbientFpsSlider(
    options: List<Int>,
    selected: Int,
    defaultFps: Int,
    onSelect: (Int) -> Unit,
) {
    if (options.isEmpty()) return
    val selectedIndex = options.indexOf(selected).takeIf { it >= 0 }
        ?: options.indices.minByOrNull { kotlin.math.abs(options[it] - selected) } ?: 0
    val defaultIndex = options.indexOf(defaultFps).takeIf { it >= 0 }
        ?: options.indices.minByOrNull { kotlin.math.abs(options[it] - defaultFps) } ?: 0
    ExpressiveSlider(
        value = selectedIndex.toFloat(),
        valueRange = 0f..options.lastIndex.toFloat(),
        steps = (options.size - 2).coerceAtLeast(0),
        valueText = stringResource(R.string.appearance_ambient_fps_value, options[selectedIndex]),
        onValueChange = { raw ->
            onSelect(options[raw.roundToInt().coerceIn(0, options.lastIndex)])
        },
        defaultValue = defaultIndex.toFloat(),
        presets = if (options.size > 1) {
            options.mapIndexed { index, fps -> SliderPreset(fps.toString(), index.toFloat()) }
        } else {
            emptyList()
        },
    )
}

private fun scalePresets(
    small: String,
    normal: String,
    large: String,
    min: Float,
    default: Float,
    max: Float,
): List<SliderPreset> = listOf(
    SliderPreset(small, min),
    SliderPreset(normal, default),
    SliderPreset(large, max),
)

@Composable
private fun AppearanceSliderCard(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    summary: String,
    value: Float,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    defaultValue: Float,
    tickLabels: List<String>,
    presets: List<SliderPreset>,
    onValueChange: (Float) -> Unit,
) {
    OptionCard(
        icon = icon,
        title = title,
        summary = summary,
        shape = optionCardShape(index, count),
        badgeShape = badgeShapeFor(index),
        tone = badgeToneFor(index),
    ) {
        ExpressiveSlider(
            value = value,
            valueRange = valueRange,
            steps = steps,
            valueText = valueText,
            onValueChange = onValueChange,
            defaultValue = defaultValue,
            tickLabels = tickLabels,
            presets = presets,
        )
    }
}

@Composable
private fun <T> AppearanceOptionCard(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    summary: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    OptionCard(
        icon = icon,
        title = title,
        summary = summary,
        shape = optionCardShape(index, count),
        badgeShape = badgeShapeFor(index),
        tone = badgeToneFor(index),
    ) {
        OptionToggleGroup(
            labels = options.map { it.second },
            selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0),
            onSelect = { optionIndex -> onSelect(options[optionIndex].first) },
        )
    }
}

/**
 * Vista previa del fondo ambiental: figuras MaterialShapes (o copos si festiveMode) teñidas
 * con los contenedores primary/secondary/tertiary del esquema activo.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AmbientBackgroundPreview(options: AppearanceOptions) {
    val scheme = MaterialTheme.colorScheme
    val festive = resolveFestiveSeason(options.festiveMode, LocalDate.now().monthValue)
    val shapeStyle = ambientShapeStyleFor(festive)
    val figures = if (options.ambientBackground == AmbientBackground.OFF) {
        emptyList()
    } else {
        ambientFiguresFor(options.ambientFigureCount)
    }
    val snowflakes = if (options.ambientBackground == AmbientBackground.OFF) {
        emptyList()
    } else {
        snowflakesFor(
            count = snowflakeCountFor(options.snowflakeMultiplier),
            style = options.snowflakeStyle,
            multiplier = options.snowflakeMultiplier,
        )
    }
    val previewShapes = listOf(
        MaterialShapes.Cookie9Sided,
        MaterialShapes.Clover4Leaf,
        MaterialShapes.Sunny,
        MaterialShapes.Flower,
        MaterialShapes.Puffy,
    )
    val light = isLightSurfaceColor(scheme.surface)
    val fillColors = if (light) {
        listOf(scheme.primary, scheme.tertiary, scheme.secondary)
    } else {
        listOf(
            scheme.primaryContainer,
            scheme.tertiaryContainer,
            scheme.secondaryContainer,
        )
    }
    val lineColors = listOf(scheme.primary, scheme.tertiary, scheme.secondary)
    val alpha = when (options.ambientBackground) {
        AmbientBackground.OFF -> 0f
        AmbientBackground.SUBTLE -> if (light) 0.75f else 0.65f
        AmbientBackground.NORMAL -> if (light) 1f else 0.95f
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(MaterialTheme.shapes.large)
            .background(scheme.surfaceContainerHighest),
    ) {
        if (options.ambientBackground == AmbientBackground.OFF) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.appearance_ambient_preview_off),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        } else if (shapeStyle == AmbientShapeStyle.SNOWFLAKES) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                snowflakes.forEachIndexed { index, spec ->
                    val radius = minOf(size.width, size.height) *
                        spec.sizeFraction * options.ambientScale * 0.55f
                    val centerX = size.width * spec.baseX
                    val centerY = size.height * ((spec.baseY + index * 0.137f) % 1f)
                    val color = lineColors[index % lineColors.size].copy(
                        alpha = if (light) 1f else 0.85f,
                    )
                    if (spec.variant == 0) {
                        drawCircle(
                            color = color,
                            radius = radius.coerceAtLeast(1.5f),
                            center = Offset(centerX, centerY),
                        )
                    } else {
                        drawPreviewSnowflake(
                            center = Offset(centerX, centerY),
                            radius = radius.coerceAtLeast(2f),
                            color = color,
                            strokeWidth = (radius * 0.22f).coerceAtLeast(1.2f),
                        )
                    }
                }
            }
        } else {
            figures.forEachIndexed { index, spec ->
                val diameter = maxWidth * spec.sizeFraction * options.ambientScale * 0.82f
                Box(
                    modifier = Modifier
                        .offset(
                            x = maxWidth * spec.baseX - diameter / 2,
                            y = maxHeight * spec.baseY - diameter / 2,
                        )
                        .size(diameter)
                        .graphicsLayer {
                            rotationZ = spec.phaseRadians * 28f
                            this.alpha = alpha
                        }
                        .clip(previewShapes[spec.shapeIndex % previewShapes.size].toShape())
                        .background(fillColors[spec.colorIndex % fillColors.size]),
                )
            }
        }
    }
}

private fun DrawScope.drawPreviewSnowflake(
    center: Offset,
    radius: Float,
    color: Color,
    strokeWidth: Float,
) {
    val arms = 6
    val branchLength = radius * 0.36f
    val branchAngle = 0.61f
    repeat(arms) { index ->
        val angle = index * (2f * PI.toFloat() / arms)
        val dx = cos(angle) * radius
        val dy = sin(angle) * radius
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x + dx, center.y + dy),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        val branchCenter = Offset(
            center.x + dx * 0.62f,
            center.y + dy * 0.62f,
        )
        listOf(angle - branchAngle, angle + branchAngle).forEach { branchDirection ->
            drawLine(
                color = color,
                start = branchCenter,
                end = Offset(
                    branchCenter.x + cos(branchDirection) * branchLength,
                    branchCenter.y + sin(branchDirection) * branchLength,
                ),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppearancePreview() {
    var playing by remember { mutableStateOf(true) }
    var period by remember { mutableStateOf(0) }
    val artScale by animateFloatAsState(
        targetValue = if (playing) 1f else 0.86f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "appearancePreviewArtScale",
    )
    val artShape = MaterialShapes.Cookie9Sided.toShape()
    val periods = listOf(
        stringResource(R.string.appearance_preview_week),
        stringResource(R.string.appearance_preview_month),
        stringResource(R.string.appearance_preview_year),
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.appearance_preview_eyebrow),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .graphicsLayer {
                            scaleX = artScale
                            scaleY = artScale
                        }
                        .clip(artShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = stringResource(R.string.appearance_preview_album_art),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (playing) {
                                R.string.appearance_preview_playing
                            } else {
                                R.string.appearance_preview_paused
                            },
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    Text(
                        text = stringResource(R.string.appearance_preview_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.appearance_preview_artist),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OptionToggleGroup(
                labels = periods,
                selectedIndex = period,
                onSelect = { period = it },
            )
            Text(
                text = stringResource(R.string.appearance_preview_scrobbles),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            LinearWavyProgressIndicator(
                progress = { 0.62f },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Button(
                onClick = { playing = !playing },
                modifier = Modifier.fillMaxWidth(),
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
            ) {
                Icon(
                    imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MinHeight)),
                )
                Text(
                    text = stringResource(
                        if (playing) R.string.appearance_preview_pause else R.string.appearance_preview_play,
                    ),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun <T> OptionSelectorContent(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    icons: List<ImageVector?> = emptyList(),
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    OptionToggleGroup(
        labels = options.map { it.second },
        selectedIndex = options.indexOfFirst { it.first == selected },
        onSelect = { index -> onSelect(options[index].first) },
        icons = icons,
    )
}
