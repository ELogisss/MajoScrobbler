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
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Check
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
import androidx.graphics.shapes.Morph
import androidx.compose.material3.toPath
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientRotationDirection
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.CustomColorPresets
import dev.elogisss.majoscrobbler.appearance.DEFAULT_DENSITY_SCALE
import dev.elogisss.majoscrobbler.appearance.DEFAULT_SPRING_INTENSITY
import dev.elogisss.majoscrobbler.appearance.DEFAULT_TEXT_SCALE
import dev.elogisss.majoscrobbler.appearance.FestiveMode
import dev.elogisss.majoscrobbler.appearance.HapticStrength
import dev.elogisss.majoscrobbler.appearance.MAX_DENSITY_SCALE
import dev.elogisss.majoscrobbler.appearance.MAX_SPRING_INTENSITY
import dev.elogisss.majoscrobbler.appearance.MAX_TEXT_SCALE
import dev.elogisss.majoscrobbler.appearance.MIN_DENSITY_SCALE
import dev.elogisss.majoscrobbler.appearance.MIN_SPRING_INTENSITY
import dev.elogisss.majoscrobbler.appearance.MIN_TEXT_SCALE
import dev.elogisss.majoscrobbler.appearance.SCALE_SLIDER_STEP
import dev.elogisss.majoscrobbler.appearance.SPRING_INTENSITY_STEP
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
    onCustomColorChange: (Int) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onShapeIntensityChange: (ShapeIntensity) -> Unit,
    onDensityScaleChange: (Float) -> Unit,
    onTextScaleChange: (Float) -> Unit,
    onSpringIntensityChange: (Float) -> Unit,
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
    val context = LocalContext.current
    val percentValueText: (Float) -> String = { value ->
        context.getString(
            R.string.appearance_ambient_percent,
            (value * 100f).roundToInt(),
        )
    }
    val customColorLabel: (Int) -> String = { argb ->
        context.getString(
            R.string.appearance_custom_color_option,
            "#%06X".format(argb and 0xFFFFFF),
        )
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (showBaseAppearance) {
            if (showPreview) {
                AppearancePreview()
            }
            SectionLabel(stringResource(R.string.appearance_section_theme))
            OptionCardGroup {
                AppearanceOptionCard(
                    index = 0,
                    count = 3,
                    icon = Icons.Filled.Palette,
                    title = stringResource(R.string.appearance_color_title),
                    summary = stringResource(R.string.appearance_color_summary),
                    options = listOf(
                        ColorMode.DYNAMIC to stringResource(R.string.appearance_color_dynamic),
                        ColorMode.OWN to stringResource(R.string.appearance_color_own),
                        ColorMode.CUSTOM to stringResource(R.string.appearance_color_custom),
                    ),
                    selected = options.colorMode,
                    onSelect = onColorModeChange,
                    content = if (options.colorMode == ColorMode.CUSTOM) {
                        {
                            CustomColorPicker(
                                selected = options.customColorArgb,
                                onSelect = onCustomColorChange,
                                label = customColorLabel,
                            )
                        }
                    } else {
                        null
                    },
                )
                AppearanceOptionCard(
                    index = 1,
                    count = 3,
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
            }
            SectionLabel(stringResource(R.string.appearance_section_scale))
            OptionCardGroup {
                val recommendedTextScale = options.recommendedTextScale.coerceIn(
                    MIN_TEXT_SCALE,
                    MAX_TEXT_SCALE,
                )
                AppearanceSliderCard(
                    index = 0,
                    count = 2,
                    icon = Icons.Filled.FormatSize,
                    title = stringResource(R.string.appearance_text_size_title),
                    summary = stringResource(R.string.appearance_text_size_summary),
                    value = options.textScale,
                    valueText = percentValueText,
                    valueRange = MIN_TEXT_SCALE..MAX_TEXT_SCALE,
                    steps = ((MAX_TEXT_SCALE - MIN_TEXT_SCALE) / SCALE_SLIDER_STEP)
                        .roundToInt() - 1,
                    defaultValue = recommendedTextScale,
                    presets = scalePresets(
                        small = stringResource(R.string.appearance_text_size_small),
                        normal = stringResource(R.string.appearance_text_size_recommended),
                        large = stringResource(R.string.appearance_text_size_large),
                        min = MIN_TEXT_SCALE,
                        default = recommendedTextScale,
                        max = MAX_TEXT_SCALE,
                    ),
                    compactPresets = true,
                    onValueChange = onTextScaleChange,
                )
                AppearanceSliderCard(
                    index = 1,
                    count = 2,
                    icon = Icons.Filled.AspectRatio,
                    title = stringResource(R.string.appearance_density_title),
                    summary = stringResource(R.string.appearance_density_summary),
                    value = options.densityScale,
                    valueText = percentValueText,
                    valueRange = MIN_DENSITY_SCALE..MAX_DENSITY_SCALE,
                    steps = ((MAX_DENSITY_SCALE - MIN_DENSITY_SCALE) / SCALE_SLIDER_STEP)
                        .roundToInt() - 1,
                    defaultValue = DEFAULT_DENSITY_SCALE,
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
            }
            SectionLabel(stringResource(R.string.appearance_section_motion))
            OptionCardGroup {
                AppearanceOptionCard(
                    index = 0,
                    count = 3,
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
                    index = 1,
                    count = 3,
                    icon = Icons.Filled.Animation,
                    title = stringResource(R.string.appearance_motion_title),
                    summary = stringResource(R.string.appearance_motion_summary),
                    value = options.springIntensity,
                    valueText = percentValueText,
                    valueRange = MIN_SPRING_INTENSITY..MAX_SPRING_INTENSITY,
                    steps = ((MAX_SPRING_INTENSITY - MIN_SPRING_INTENSITY) / SPRING_INTENSITY_STEP)
                        .roundToInt() - 1,
                    defaultValue = DEFAULT_SPRING_INTENSITY,
                    presets = scalePresets(
                        small = stringResource(R.string.appearance_motion_spring_none),
                        normal = stringResource(R.string.appearance_motion_spring_normal),
                        large = stringResource(R.string.appearance_motion_spring_expressive),
                        min = MIN_SPRING_INTENSITY,
                        default = DEFAULT_SPRING_INTENSITY,
                        max = MAX_SPRING_INTENSITY,
                    ),
                    onValueChange = onSpringIntensityChange,
                )
                val hapticLabels = listOf(
                    stringResource(R.string.appearance_haptics_none),
                    stringResource(R.string.appearance_haptics_subtle),
                    stringResource(R.string.appearance_haptics_normal),
                )
                AppearanceOptionCard(
                    index = 2,
                    count = 3,
                    icon = Icons.Filled.Vibration,
                    title = stringResource(R.string.appearance_haptics_title),
                    summary = stringResource(R.string.appearance_haptics_summary),
                    options = HapticStrength.entries.mapIndexed { index, strength ->
                        strength to hapticLabels[index]
                    },
                    selected = options.hapticStrength,
                    onSelect = onHapticStrengthChange,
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
            val maxRefreshRateHz = rememberDisplayRefreshRateHz()
            val fpsOptions = ambientFpsOptions(maxRefreshRateHz)
            val resolvedFps = resolveAmbientFps(options.ambientFps, maxRefreshRateHz)
            val selectedFps = nearestAmbientFpsOption(resolvedFps, fpsOptions)
            val defaultFps = nearestAmbientFpsOption(
                defaultAmbientFps(maxRefreshRateHz),
                fpsOptions,
            )
            SectionLabel(stringResource(R.string.appearance_section_ambient_background))
            OptionCardGroup {
                OptionCard(
                    icon = Icons.Filled.BlurOn,
                    title = stringResource(R.string.appearance_ambient_title),
                    summary = stringResource(R.string.appearance_ambient_summary),
                    shape = optionCardShape(0, 3),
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
                    shape = optionCardShape(1, 3),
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
                    shape = optionCardShape(2, 3),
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
            }
            SectionLabel(stringResource(R.string.appearance_section_ambient_render))
            OptionCardGroup {
                OptionCard(
                    icon = Icons.Filled.Speed,
                    title = stringResource(R.string.appearance_ambient_fps_title),
                    summary = stringResource(R.string.appearance_ambient_fps_summary),
                    shape = optionCardShape(0, 1),
                    badgeShape = badgeShapeFor(0),
                    tone = badgeToneFor(0),
                ) {
                    AmbientFpsSlider(
                        options = fpsOptions,
                        selected = selectedFps,
                        defaultFps = defaultFps,
                        onSelect = onAmbientFpsChange,
                    )
                }
            }
            SectionLabel(stringResource(R.string.appearance_section_ambient_size))
            OptionCardGroup {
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
                    shape = optionCardShape(0, 3),
                    badgeShape = badgeShapeFor(0),
                    tone = badgeToneFor(0),
                ) {
                    if (isSnow) {
                        AmbientValueSlider(
                            valueText = { value ->
                                context.getString(
                                    R.string.appearance_ambient_multiplier_value,
                                    value,
                                )
                            },
                            value = options.snowflakeMultiplier,
                            valueRange = MIN_SNOWFLAKE_MULTIPLIER..MAX_SNOWFLAKE_MULTIPLIER,
                            steps = 18,
                            defaultValue = 1f,
                            onValueChange = onSnowflakeMultiplierChange,
                        )
                    } else {
                        AmbientValueSlider(
                            valueText = { value -> value.roundToInt().toString() },
                            value = options.ambientFigureCount.toFloat(),
                            valueRange = MIN_AMBIENT_FIGURES.toFloat()..MAX_AMBIENT_FIGURES.toFloat(),
                            steps = (MAX_AMBIENT_FIGURES - MIN_AMBIENT_FIGURES) - 1,
                            defaultValue = 5f,
                            onValueChange = { onAmbientFigureCountChange(it.roundToInt()) },
                        )
                    }
                }
                OptionCard(
                    icon = Icons.Filled.AspectRatio,
                    title = stringResource(R.string.appearance_ambient_scale_title),
                    summary = stringResource(R.string.appearance_ambient_scale_summary),
                    shape = optionCardShape(1, 3),
                    badgeShape = badgeShapeFor(1),
                    tone = badgeToneFor(1),
                ) {
                    AmbientValueSlider(
                        valueText = percentValueText,
                        value = options.ambientScale,
                        valueRange = 0.5f..2f,
                        steps = 14,
                        defaultValue = 1f,
                        onValueChange = onAmbientScaleChange,
                    )
                }
                OptionCard(
                    icon = Icons.Filled.BlurOn,
                    title = stringResource(R.string.appearance_ambient_opacity_title),
                    summary = stringResource(R.string.appearance_ambient_opacity_summary),
                    shape = optionCardShape(2, 3),
                    badgeShape = badgeShapeFor(2),
                    tone = badgeToneFor(2),
                ) {
                    AmbientValueSlider(
                        valueText = percentValueText,
                        value = options.ambientOpacity,
                        valueRange = 0.02f..0.10f,
                        steps = 7,
                        defaultValue = 0.05f,
                        onValueChange = onAmbientOpacityChange,
                    )
                }
            }
            SectionLabel(stringResource(R.string.appearance_section_ambient_motion))
            OptionCardGroup {
                OptionCard(
                    icon = Icons.Filled.Animation,
                    title = stringResource(R.string.appearance_ambient_rotation_title),
                    summary = stringResource(R.string.appearance_ambient_rotation_summary),
                    shape = optionCardShape(0, 2),
                    badgeShape = badgeShapeFor(7),
                    tone = badgeToneFor(7),
                ) {
                    AmbientValueSlider(
                        valueText = percentValueText,
                        value = options.ambientRotationSpeed,
                        valueRange = 0f..2f,
                        steps = 19,
                        defaultValue = 1f,
                        onValueChange = onAmbientRotationSpeedChange,
                    )
                }
                OptionCard(
                    icon = Icons.Filled.AutoAwesome,
                    title = stringResource(R.string.appearance_ambient_sway_title),
                    summary = stringResource(R.string.appearance_ambient_sway_summary),
                    shape = optionCardShape(1, 2),
                    badgeShape = badgeShapeFor(1),
                    tone = badgeToneFor(1),
                ) {
                    AmbientValueSlider(
                        valueText = percentValueText,
                        value = options.ambientSway,
                        valueRange = 0f..2f,
                        steps = 19,
                        defaultValue = 1f,
                        onValueChange = onAmbientSwayChange,
                    )
                }
            }
            SectionLabel(stringResource(R.string.appearance_section_ambient_rotation_direction))
            OptionCardGroup {
                OptionCard(
                    icon = Icons.Filled.Autorenew,
                    title = stringResource(R.string.appearance_ambient_direction_title),
                    summary = stringResource(R.string.appearance_ambient_direction_summary),
                    shape = optionCardShape(0, 1),
                    badgeShape = badgeShapeFor(8),
                    tone = badgeToneFor(8),
                ) {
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
            }
                if (isSnow) {
                    SectionLabel(stringResource(R.string.appearance_section_ambient_snow))
                    OptionCardGroup {
                    OptionCard(
                        icon = Icons.Filled.Star,
                        title = stringResource(R.string.appearance_ambient_snowflake_style_title),
                        summary = stringResource(R.string.appearance_ambient_snowflake_style_summary),
                        shape = optionCardShape(0, 2),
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
                        shape = optionCardShape(1, 2),
                        badgeShape = badgeShapeFor(10),
                        tone = badgeToneFor(10),
                    ) {
                        AmbientValueSlider(
                            valueText = percentValueText,
                            value = options.snowflakeDropSpeed,
                            valueRange = 0.5f..2f,
                            steps = 14,
                            defaultValue = 1f,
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
    valueText: (Float) -> String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    defaultValue: Float,
    onValueChange: (Float) -> Unit,
) {
    ExpressiveSlider(
        value = value,
        valueRange = valueRange,
        steps = steps,
        valueText = valueText,
        onValueChange = onValueChange,
        defaultValue = defaultValue,
        presets = emptyList(),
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
    val context = LocalContext.current
    val selectedIndex = options.indexOf(selected).takeIf { it >= 0 }
        ?: options.indices.minByOrNull { kotlin.math.abs(options[it] - selected) } ?: 0
    val defaultIndex = options.indexOf(defaultFps).takeIf { it >= 0 }
        ?: options.indices.minByOrNull { kotlin.math.abs(options[it] - defaultFps) } ?: 0
    if (options.size <= 4) {
        OptionToggleGroup(
            labels = options.map { fps ->
                stringResource(R.string.appearance_ambient_fps_value, fps)
            },
            selectedIndex = selectedIndex,
            onSelect = { index ->
                onSelect(options[index.coerceIn(0, options.lastIndex)])
            },
        )
    } else {
        ExpressiveSlider(
            value = selectedIndex.toFloat(),
            valueRange = 0f..options.lastIndex.toFloat(),
            steps = (options.size - 2).coerceAtLeast(0),
            valueText = { raw ->
                val fps = options[raw.roundToInt().coerceIn(0, options.lastIndex)]
                context.getString(R.string.appearance_ambient_fps_value, fps)
            },
            onValueChange = { raw ->
                onSelect(options[raw.roundToInt().coerceIn(0, options.lastIndex)])
            },
            defaultValue = defaultIndex.toFloat(),
            presets = emptyList(),
        )
    }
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
    valueText: (Float) -> String,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    defaultValue: Float,
    presets: List<SliderPreset>,
    onValueChange: (Float) -> Unit,
    compactPresets: Boolean = false,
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
            presets = presets,
            compactPresets = compactPresets,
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
    content: (@Composable () -> Unit)? = null,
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
        content?.invoke()
    }
}

@Composable
private fun CustomColorPicker(
    selected: Int,
    onSelect: (Int) -> Unit,
    label: (Int) -> String,
) {
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CustomColorPresets.forEach { argb ->
            val isSelected = (argb and 0xFFFFFF) == (selected and 0xFFFFFF)
            val swatch = Color(argb)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = { onSelect(argb) },
                    )
                    .padding(4.dp)
                    .clip(shape)
                    .background(swatch),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = label(argb),
                        tint = if (swatch.luminance() > 0.5f) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

/**
 * Vista previa del fondo ambiental: figuras MaterialShapes (o copos si festiveMode) teñidas
 * con los roles fuertes primary/secondary/tertiary del esquema activo en claro y oscuro.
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
    val fillColors = listOf(scheme.primary, scheme.tertiary, scheme.secondary)
    val lineColors = listOf(scheme.primary, scheme.tertiary, scheme.secondary)
    val alpha = when (options.ambientBackground) {
        AmbientBackground.OFF -> 0f
        AmbientBackground.SUBTLE -> 0.75f
        AmbientBackground.NORMAL -> 1f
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
                    val color = lineColors[index % lineColors.size]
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

/**
 * Expressive plan (vista previa de Apariencia):
 * - Formas: carátula con Morph entre Cookie9Sided y Clover4Leaf, figuras MaterialShapes de
 *   fondo (Flower/Pill) y contenedor extraLarge.
 * - Movimiento: morph y escala de la carátula con defaultSpatialSpec; la onda también responde
 *   al botón de reproducir/pausar con el motionScheme del tema.
 * - Componentes: OptionToggleGroup conectado, LinearWavyProgressIndicator y Button con shapes().
 * - Énfasis: carátula grande, titular titleLarge y métrica de scrobbles en primary.
 * - Ajustes: solo roles y formas del tema; respeta Movimiento y "quitar animaciones".
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppearancePreview() {
    var playing by remember { mutableStateOf(true) }
    var period by remember { mutableStateOf(0) }
    val scheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val artScale by animateFloatAsState(
        targetValue = if (playing) 1f else 0.88f,
        animationSpec = motionScheme.defaultSpatialSpec(),
        label = "appearancePreviewArtScale",
    )
    val artMorphProgress by animateFloatAsState(
        targetValue = if (playing) 0f else 1f,
        animationSpec = motionScheme.defaultSpatialSpec(),
        label = "appearancePreviewArtMorph",
    )
    val artMorph = remember { Morph(MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf) }
    val artShape = remember(artMorphProgress) {
        appearanceMorphShape(artMorph, artMorphProgress)
    }
    val decorativeFlower = MaterialShapes.Flower.toShape()
    val decorativePill = MaterialShapes.Pill.toShape()
    val periods = listOf(
        stringResource(R.string.appearance_preview_week),
        stringResource(R.string.appearance_preview_month),
        stringResource(R.string.appearance_preview_year),
    )
    val statusContainer = if (playing) scheme.primaryContainer else scheme.tertiaryContainer
    val statusContent = if (playing) scheme.onPrimaryContainer else scheme.onTertiaryContainer

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = scheme.surfaceContainerHigh,
    ) {
        Box {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(MaterialTheme.shapes.extraLarge),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 48.dp, y = (-48).dp)
                        .size(156.dp)
                        .graphicsLayer {
                            alpha = 0.16f
                            rotationZ = 18f
                            scaleX = artScale
                            scaleY = artScale
                        }
                        .clip(decorativeFlower)
                        .background(scheme.tertiary),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (-40).dp, y = 44.dp)
                        .size(120.dp)
                        .graphicsLayer {
                            alpha = 0.12f
                            rotationZ = -24f
                        }
                        .clip(decorativePill)
                        .background(scheme.secondary),
                )
            }
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.appearance_preview_eyebrow),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = statusContainer,
                        contentColor = statusContent,
                    ) {
                        Text(
                            text = stringResource(
                                if (playing) {
                                    R.string.appearance_preview_playing
                                } else {
                                    R.string.appearance_preview_paused
                                },
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(modifier = Modifier.size(104.dp)) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer {
                                    rotationZ = if (playing) 10f else -8f
                                    scaleX = 1.08f
                                    scaleY = 1.08f
                                }
                                .clip(decorativeFlower)
                                .background(scheme.tertiaryContainer),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = artScale
                                    scaleY = artScale
                                }
                                .clip(artShape)
                                .background(scheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = stringResource(R.string.appearance_preview_album_art),
                                tint = scheme.onPrimaryContainer,
                                modifier = Modifier.size(44.dp),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.appearance_preview_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.appearance_preview_artist),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = scheme.surfaceContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.appearance_preview_scrobbles),
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = scheme.surfaceContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = periods[period],
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = stringResource(R.string.appearance_preview_scrobbles),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        LinearWavyProgressIndicator(
                            progress = { if (playing) 0.62f else 0.38f },
                            modifier = Modifier.fillMaxWidth(),
                            color = scheme.primary,
                            trackColor = scheme.surfaceVariant,
                        )
                    }
                }
                OptionToggleGroup(
                    labels = periods,
                    selectedIndex = period,
                    onSelect = { period = it },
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
}

/** Forma animada para la carátula: normaliza el path del [Morph] al tamaño del composable. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun appearanceMorphShape(morph: Morph, progress: Float): Shape {
    val basePath = morph.toPath(progress)
    return object : Shape {
        override fun createOutline(
            size: Size,
            layoutDirection: LayoutDirection,
            density: Density,
        ): Outline {
            val path = Path()
            path.addPath(basePath)
            path.transform(Matrix().apply { scale(size.width, size.height) })
            val bounds = path.getBounds()
            val centerX = (bounds.left + bounds.right) / 2f
            val centerY = (bounds.top + bounds.bottom) / 2f
            path.translate(Offset(size.width / 2f - centerX, size.height / 2f - centerY))
            return Outline.Generic(path)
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
