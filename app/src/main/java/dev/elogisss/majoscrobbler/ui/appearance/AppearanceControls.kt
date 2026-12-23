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
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.DensityLevel
import dev.elogisss.majoscrobbler.appearance.FestiveMode
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import dev.elogisss.majoscrobbler.appearance.resolveFestiveSeason
import dev.elogisss.majoscrobbler.appearance.ShapeIntensity
import dev.elogisss.majoscrobbler.appearance.TextSize
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.ui.background.AmbientShapeStyle
import dev.elogisss.majoscrobbler.ui.background.ambientShapeStyleFor
import dev.elogisss.majoscrobbler.ui.background.ambientFiguresFor
import dev.elogisss.majoscrobbler.ui.background.snowflakeCountFor
import dev.elogisss.majoscrobbler.ui.background.snowflakesFor
import dev.elogisss.majoscrobbler.ui.components.OptionCard
import dev.elogisss.majoscrobbler.ui.components.OptionCardGroup
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.optionCardShape
import kotlin.math.PI
import kotlin.math.cos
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
    onDensityChange: (DensityLevel) -> Unit,
    onTextSizeChange: (TextSize) -> Unit,
    onMotionStyleChange: (MotionStyle) -> Unit,
    onAmbientBackgroundChange: (AmbientBackground) -> Unit,
    onAmbientSpeedChange: (AmbientSpeed) -> Unit,
    onFestiveModeChange: (FestiveMode) -> Unit,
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
            val baseCount = 6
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
                AppearanceOptionCard(
                    index = 2,
                    count = baseCount,
                    icon = Icons.Filled.FormatSize,
                    title = stringResource(R.string.appearance_text_size_title),
                    summary = stringResource(R.string.appearance_text_size_summary),
                    options = listOf(
                        TextSize.SMALL to stringResource(R.string.appearance_text_size_small),
                        TextSize.DEFAULT to stringResource(R.string.appearance_text_size_default),
                        TextSize.LARGE to stringResource(R.string.appearance_text_size_large),
                    ),
                    selected = options.textSize,
                    onSelect = onTextSizeChange,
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
                AppearanceOptionCard(
                    index = 4,
                    count = baseCount,
                    icon = Icons.Filled.AspectRatio,
                    title = stringResource(R.string.appearance_density_title),
                    summary = stringResource(R.string.appearance_density_summary),
                    options = listOf(
                        DensityLevel.COMPACT to stringResource(R.string.appearance_density_compact),
                        DensityLevel.DEFAULT to stringResource(R.string.appearance_density_default),
                        DensityLevel.COMFORTABLE to stringResource(R.string.appearance_density_comfortable),
                    ),
                    selected = options.density,
                    onSelect = onDensityChange,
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
                    modifier = Modifier.toggleable(
                        value = resolveFestiveSeason(options.festiveMode, LocalDate.now().monthValue),
                        role = Role.Switch,
                        onValueChange = { enabled ->
                            onFestiveModeChange(if (enabled) FestiveMode.ON else FestiveMode.OFF)
                        },
                    ),
                    trailing = {
                        Switch(
                            checked = resolveFestiveSeason(options.festiveMode, LocalDate.now().monthValue),
                            onCheckedChange = null,
                        )
                    },
                )
            }
        }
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
    val fillColors = listOf(
        scheme.primaryContainer,
        scheme.tertiaryContainer,
        scheme.secondaryContainer,
    )
    val lineColors = listOf(scheme.primary, scheme.tertiary, scheme.secondary)
    val alpha = when (options.ambientBackground) {
        AmbientBackground.OFF -> 0f
        AmbientBackground.SUBTLE -> 0.65f
        AmbientBackground.NORMAL -> 0.95f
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
                    val color = lineColors[index % lineColors.size].copy(alpha = 0.85f)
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
