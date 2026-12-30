package dev.elogisss.majoscrobbler.ui.appearance

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.CustomContrast
import dev.elogisss.majoscrobbler.appearance.CustomPalette
import dev.elogisss.majoscrobbler.appearance.CustomPaletteStyle
import dev.elogisss.majoscrobbler.appearance.CustomPalettes
import dev.elogisss.majoscrobbler.appearance.CustomThemeEngine
import dev.elogisss.majoscrobbler.appearance.CustomThemeSpec
import dev.elogisss.majoscrobbler.appearance.CustomThemeSwatch
import dev.elogisss.majoscrobbler.appearance.PaletteFamily
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.appearance.barFractionFromSeed
import dev.elogisss.majoscrobbler.appearance.customSystemColorsAvailable
import dev.elogisss.majoscrobbler.appearance.effectiveColorMode
import dev.elogisss.majoscrobbler.appearance.hueFromBarFraction
import dev.elogisss.majoscrobbler.appearance.seedWithHue
import dev.elogisss.majoscrobbler.ui.components.BadgeTone
import dev.elogisss.majoscrobbler.ui.components.ExpressiveAnimatedVisibility
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.expressiveItemModifier
import dev.elogisss.majoscrobbler.ui.components.expressiveSpatialSpec
import dev.elogisss.majoscrobbler.ui.theme.brandColorScheme
import dev.elogisss.majoscrobbler.ui.theme.hueSpectrumStops
import kotlin.math.roundToInt

@Composable
internal fun rememberThemeIsDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

internal fun paletteIsSelected(
    palette: CustomPalette,
    seedArgb: Int,
    paletteStyle: CustomPaletteStyle,
): Boolean {
    val sameSeed = (palette.seedArgb and 0xFFFFFF) == (seedArgb and 0xFFFFFF)
    if (!sameSeed) return false
    return palette.paletteStyle == null || palette.paletteStyle == paletteStyle
}

@Composable
internal fun colorThemeSummary(options: AppearanceOptions): String {
    val theme = when (options.themeMode) {
        ThemeMode.SYSTEM -> stringResource(R.string.appearance_theme_system)
        ThemeMode.LIGHT -> stringResource(R.string.appearance_theme_light)
        ThemeMode.DARK -> stringResource(R.string.appearance_theme_dark)
    }
    val color = when (effectiveColorMode(options.colorMode, Build.VERSION.SDK_INT)) {
        ColorMode.DYNAMIC -> stringResource(R.string.appearance_color_system)
        ColorMode.OWN -> stringResource(R.string.appearance_color_brand)
        ColorMode.CUSTOM -> {
            val preset = CustomPalettes.firstOrNull {
                paletteIsSelected(it, options.customColorArgb, options.customPaletteStyle)
            }
            preset?.let { stringResource(it.nameRes) }
                ?: stringResource(R.string.appearance_color_custom)
        }
    }
    return stringResource(R.string.appearance_color_theme_summary, theme, color)
}

@Composable
internal fun rememberColorThemeScheme(
    options: AppearanceOptions,
    isDark: Boolean,
): ColorScheme {
    val context = LocalContext.current
    val effectiveMode = effectiveColorMode(options.colorMode, Build.VERSION.SDK_INT)
    return remember(
        effectiveMode,
        options.customColorArgb,
        options.customPaletteStyle,
        options.customContrast,
        isDark,
        context,
    ) {
        when (effectiveMode) {
            ColorMode.DYNAMIC -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                brandColorScheme(isDark)
            }

            ColorMode.OWN -> brandColorScheme(isDark)
            ColorMode.CUSTOM -> CustomThemeEngine.previewScheme(
                CustomThemeSpec(
                    seedArgb = options.customColorArgb,
                    paletteStyle = options.customPaletteStyle,
                    contrast = options.customContrast,
                    isDark = isDark,
                ),
            )
        }
    }
}

/**
 * Expressive plan (Color y tema):
 * - Formas: muestras con MaterialShapes (morph en la seleccionada) y formas del tema.
 * - Movimiento: morph, HueBar y bloques de estilo/contraste con motionScheme y
 *   ExpressiveAnimatedVisibility; respeta "quitar animaciones".
 * - Componentes: PageHeader, SectionLabel, TonalCard, OptionToggleGroup, FilledTonalButton con
 *   ButtonDefaults.shapes() y LinearWavyProgressIndicator.
 * - Énfasis: vista previa compacta, muestras >=48dp y nombres accesibles.
 * - Ajustes: roles/formas/motionScheme del tema, strings.xml y API para colores del sistema.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ColorThemeScreen(
    options: AppearanceOptions,
    isDark: Boolean,
    bottomInset: Dp,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorModeChange: (ColorMode) -> Unit,
    onPaletteSelected: (CustomPalette) -> Unit,
    onPaletteStyleChange: (CustomPaletteStyle) -> Unit,
    onContrastChange: (CustomContrast) -> Unit,
    onCustomColorChange: (Int) -> Unit,
    onRandomPalette: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val systemAvailable = customSystemColorsAvailable(Build.VERSION.SDK_INT)
    val effectiveMode = effectiveColorMode(options.colorMode, Build.VERSION.SDK_INT)
    var previewSeed by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(options.customColorArgb) { previewSeed = null }
    var customExpanded by rememberSaveable {
        mutableStateOf(
            effectiveMode == ColorMode.CUSTOM &&
                CustomPalettes.none {
                    paletteIsSelected(it, options.customColorArgb, options.customPaletteStyle)
                },
        )
    }
    LaunchedEffect(effectiveMode, options.customColorArgb, options.customPaletteStyle) {
        if (effectiveMode != ColorMode.CUSTOM) {
            customExpanded = false
        } else if (
            previewSeed == null &&
            CustomPalettes.none {
                paletteIsSelected(it, options.customColorArgb, options.customPaletteStyle)
            }
        ) {
            customExpanded = true
        }
    }

    val effectiveOptions = if (previewSeed != null) {
        options.copy(customColorArgb = previewSeed!!)
    } else {
        options
    }
    val previewScheme = rememberColorThemeScheme(effectiveOptions, isDark)

    val paletteSwatches = remember(
        options.customPaletteStyle,
        options.customContrast,
        isDark,
    ) {
        CustomPalettes.associateWith { palette ->
            CustomThemeEngine.swatch(
                CustomThemeSpec(
                    seedArgb = palette.seedArgb,
                    paletteStyle = palette.paletteStyle ?: options.customPaletteStyle,
                    contrast = options.customContrast,
                    isDark = isDark,
                ),
            )
        }
    }
    val brandSwatch = remember(isDark) { brandColorScheme(isDark).toSwatch() }
    val systemSwatch = remember(isDark, systemAvailable, context) {
        if (systemAvailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).toSwatch()
        } else {
            brandSwatch
        }
    }
    val customSwatch = remember(
        effectiveOptions.customColorArgb,
        options.customPaletteStyle,
        options.customContrast,
        isDark,
    ) {
        CustomThemeEngine.swatch(
            CustomThemeSpec(
                seedArgb = effectiveOptions.customColorArgb,
                paletteStyle = options.customPaletteStyle,
                contrast = options.customContrast,
                isDark = isDark,
            ),
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val contentWidth = maxWidth - 48.dp
        val swatchColumns = ((contentWidth + 8.dp) / (64.dp + 8.dp))
            .toInt()
            .coerceIn(3, 6)

        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 24.dp,
                top = 24.dp,
                end = 24.dp,
                bottom = 24.dp + bottomInset,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header") {
                PageHeader(
                    title = stringResource(R.string.appearance_color_theme_title),
                    onBack = onBack,
                )
            }

            item(key = "preview") {
                CustomThemePreview(
                    scheme = previewScheme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("colorThemePreview")
                        .then(expressiveItemModifier()),
                )
            }

            item(key = "theme") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(expressiveItemModifier()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionLabel(
                        text = stringResource(R.string.appearance_theme_title),
                        startPadding = 0.dp,
                    )
                    OptionToggleGroup(
                        labels = ThemeMode.entries.map { themeModeLabel(it) },
                        selectedIndex = options.themeMode.ordinal,
                        onSelect = { index ->
                            ThemeMode.entries.getOrNull(index)?.let(onThemeModeChange)
                        },
                    )
                }
            }

            item(key = "color") {
                SectionLabel(
                    text = stringResource(R.string.appearance_color_title),
                    startPadding = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "special") {
                val items = buildList {
                    if (systemAvailable) {
                        add(
                            SwatchItem(
                                key = "system",
                                name = stringResource(R.string.appearance_color_system),
                                swatch = systemSwatch,
                                selected = effectiveMode == ColorMode.DYNAMIC,
                                onClick = {
                                    customExpanded = false
                                    onColorModeChange(ColorMode.DYNAMIC)
                                },
                            ),
                        )
                    }
                    add(
                        SwatchItem(
                            key = "brand",
                            name = stringResource(R.string.appearance_color_brand),
                            swatch = brandSwatch,
                            selected = effectiveMode == ColorMode.OWN,
                            onClick = {
                                customExpanded = false
                                onColorModeChange(ColorMode.OWN)
                            },
                        ),
                    )
                }
                SwatchGrid(
                    items = items,
                    columns = swatchColumns,
                    firstShapeIndex = 1,
                    modifier = Modifier.fillMaxWidth().then(expressiveItemModifier()),
                )
            }

            items(
                items = PaletteFamily.entries,
                key = { it.name },
            ) { family ->
                val familyItems = CustomPalettes.withIndex()
                    .filter { it.value.family == family }
                    .map { (globalIndex, palette) ->
                        SwatchItem(
                            key = "palette-${palette.nameRes}",
                            name = stringResource(palette.nameRes),
                            swatch = paletteSwatches.getValue(palette),
                            selected = effectiveMode == ColorMode.CUSTOM &&
                                !customExpanded &&
                                paletteIsSelected(
                                    palette,
                                    options.customColorArgb,
                                    options.customPaletteStyle,
                                ),
                            onClick = {
                                customExpanded = false
                                onPaletteSelected(palette)
                            },
                            shapeIndex = globalIndex + 4,
                        )
                    }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(expressiveItemModifier()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionLabel(
                        text = stringResource(family.labelRes),
                        startPadding = 0.dp,
                    )
                    SwatchGrid(
                        items = familyItems,
                        columns = swatchColumns,
                    )
                }
            }

            item(key = "custom") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(expressiveItemModifier()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SwatchGrid(
                        items = listOf(
                            SwatchItem(
                                key = "custom-color",
                                name = stringResource(R.string.appearance_color_custom),
                                swatch = customSwatch,
                                selected = effectiveMode == ColorMode.CUSTOM &&
                                    (customExpanded ||
                                        CustomPalettes.none {
                                            paletteIsSelected(
                                                it,
                                                options.customColorArgb,
                                                options.customPaletteStyle,
                                            )
                                        }),
                                onClick = {
                                    customExpanded = true
                                    onColorModeChange(ColorMode.CUSTOM)
                                },
                            ),
                        ),
                        columns = swatchColumns,
                        firstShapeIndex = 3,
                    )
                    ExpressiveAnimatedVisibility(visible = customExpanded) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SectionLabel(
                                text = stringResource(R.string.appearance_custom_base_color_title),
                                startPadding = 0.dp,
                            )
                            HueBar(
                                seedArgb = effectiveOptions.customColorArgb,
                                onSeedPreview = { previewSeed = it },
                                onSeedChange = { seed ->
                                    previewSeed = seed
                                    onCustomColorChange(seed)
                                },
                                onSeedCancel = { previewSeed = null },
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            customExpanded = false
                            onRandomPalette()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ButtonDefaults.MinHeight),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
                    ) {
                        Text(
                            text = stringResource(R.string.appearance_custom_random),
                            style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                        )
                    }
                }
            }

            item(key = "style-contrast") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(expressiveItemModifier()),
                ) {
                ExpressiveAnimatedVisibility(visible = effectiveMode == ColorMode.CUSTOM) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SectionLabel(
                            text = stringResource(R.string.appearance_custom_palette_style_section),
                            startPadding = 0.dp,
                        )
                        OptionToggleGroup(
                            labels = CustomPaletteStyle.entries.map { paletteStyleLabel(it) },
                            selectedIndex = options.customPaletteStyle.ordinal,
                            onSelect = { index ->
                                CustomPaletteStyle.entries.getOrNull(index)?.let(onPaletteStyleChange)
                            },
                        )
                        SectionLabel(
                            text = stringResource(R.string.appearance_custom_contrast_section),
                            startPadding = 0.dp,
                        )
                        OptionToggleGroup(
                            labels = CustomContrast.entries.map { contrastLabel(it) },
                            selectedIndex = options.customContrast.ordinal,
                            onSelect = { index ->
                                CustomContrast.entries.getOrNull(index)?.let(onContrastChange)
                            },
                        )
                    }
                }
                }
            }
        }
    }
}

private data class SwatchItem(
    val key: String,
    val name: String,
    val swatch: CustomThemeSwatch,
    val selected: Boolean,
    val onClick: () -> Unit,
    val shapeIndex: Int = 0,
)

@Composable
private fun SwatchGrid(
    items: List<SwatchItem>,
    columns: Int,
    modifier: Modifier = Modifier,
    firstShapeIndex: Int = 0,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems.forEachIndexed { columnIndex, item ->
                    PaletteSwatch(
                        name = item.name,
                        swatch = item.swatch,
                        selected = item.selected,
                        shapeIndex = if (item.shapeIndex == 0) {
                            firstShapeIndex + columnIndex
                        } else {
                            item.shapeIndex
                        },
                        onClick = item.onClick,
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val swatchShapePairs: List<Pair<RoundedPolygon, RoundedPolygon>> by lazy {
    listOf(
        MaterialShapes.Cookie9Sided to MaterialShapes.Clover4Leaf,
        MaterialShapes.Sunny to MaterialShapes.Flower,
        MaterialShapes.Pill to MaterialShapes.Puffy,
        MaterialShapes.SoftBurst to MaterialShapes.Gem,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PaletteSwatch(
    name: String,
    swatch: CustomThemeSwatch,
    selected: Boolean,
    shapeIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val morphPair = swatchShapePairs[shapeIndex.mod(swatchShapePairs.size)]
    val morph = remember(morphPair) { Morph(morphPair.first, morphPair.second) }
    val morphProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = expressiveSpatialSpec(),
        label = "paletteSwatchMorph",
    )
    val checkProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "paletteSwatchCheck",
    )
    val basePath = remember(morph, morphProgress) { morph.toPath(morphProgress) }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
        ) {
            val path = normalizedMorphPath(basePath, size)
            clipPath(path) {
                drawPaletteBands(
                    primary = swatch.primary,
                    secondary = swatch.secondary,
                    tertiary = swatch.tertiary,
                )
            }
        }
        if (checkProgress > 0f) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        alpha = checkProgress
                        scaleX = 0.6f + 0.4f * checkProgress
                        scaleY = 0.6f + 0.4f * checkProgress
                    }
                    .background(swatch.surfaceContainer, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = swatch.onSurface,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private fun normalizedMorphPath(basePath: Path, size: Size): Path {
    val path = Path()
    path.addPath(basePath)
    path.transform(Matrix().apply { scale(size.width, size.height) })
    val bounds = path.getBounds()
    val centerX = (bounds.left + bounds.right) / 2f
    val centerY = (bounds.top + bounds.bottom) / 2f
    path.translate(Offset(size.width / 2f - centerX, size.height / 2f - centerY))
    return path
}

private fun DrawScope.drawPaletteBands(
    primary: Color,
    secondary: Color,
    tertiary: Color,
) {
    val width = size.width
    val height = size.height
    drawRect(color = primary)
    val secondaryPath = Path().apply {
        moveTo(width * 0.44f, 0f)
        lineTo(width, 0f)
        lineTo(width, height)
        lineTo(width * 0.22f, height)
        close()
    }
    drawPath(path = secondaryPath, color = secondary)
    val tertiaryPath = Path().apply {
        moveTo(width * 0.74f, 0f)
        lineTo(width, 0f)
        lineTo(width, height)
        lineTo(width * 0.52f, height)
        close()
    }
    drawPath(path = tertiaryPath, color = tertiary)
}

private fun ColorScheme.toSwatch(): CustomThemeSwatch = CustomThemeSwatch(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    secondary = secondary,
    secondaryContainer = secondaryContainer,
    tertiary = tertiary,
    surfaceContainer = surfaceContainer,
    onSurface = onSurface,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CustomThemePreview(
    scheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MaterialTheme.motionScheme,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
    ) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ShapedIconBadge(
                        icon = Icons.Filled.Star,
                        shape = MaterialShapes.Cookie9Sided.toShape(),
                        tone = BadgeTone.PRIMARY,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.appearance_custom_preview_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.appearance_custom_preview_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.appearance_custom_preview_stat),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                LinearWavyProgressIndicator(
                    progress = { 0.72f },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HueBar(
    seedArgb: Int,
    onSeedPreview: (Int) -> Unit,
    onSeedChange: (Int) -> Unit,
    onSeedCancel: () -> Unit,
) {
    val currentOnSeedChange by rememberUpdatedState(onSeedChange)
    val currentOnSeedPreview by rememberUpdatedState(onSeedPreview)
    val currentOnSeedCancel by rememberUpdatedState(onSeedCancel)
    val currentBaseSeed by rememberUpdatedState(seedArgb)
    var dragSeed by remember { mutableStateOf<Int?>(null) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val displayedSeed = dragSeed ?: seedArgb
    val seedFraction = barFractionFromSeed(displayedSeed).coerceIn(0f, 1f)
    val barFraction = dragFraction ?: seedFraction
    val hueStops = remember { hueSpectrumStops() }
    val hueDescription = stringResource(R.string.appearance_custom_hue_bar_description)
    val percent = stringResource(
        R.string.appearance_ambient_percent,
        (barFraction * 100f).roundToInt(),
    )
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(barFraction, 0f..1f)
                contentDescription = hueDescription
                stateDescription = percent
                setProgress { target ->
                    val seed = seedWithHue(
                        currentBaseSeed,
                        hueFromBarFraction(target.coerceIn(0f, 1f)),
                    )
                    currentOnSeedPreview(seed)
                    currentOnSeedChange(seed)
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    var latestSeed: Int? = null
                    var completed = false
                    try {
                        val down = awaitFirstDown()
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val gestureBaseSeed = currentBaseSeed
                        fun update(x: Float) {
                            val fraction = (x / width).coerceIn(0f, 1f)
                            val seed = seedWithHue(
                                gestureBaseSeed,
                                hueFromBarFraction(fraction),
                            )
                            dragFraction = fraction
                            dragSeed = seed
                            latestSeed = seed
                            currentOnSeedPreview(seed)
                        }

                        update(down.position.x)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            update(change.position.x)
                            change.consume()
                        }
                        completed = true
                    } finally {
                        val finalSeed = latestSeed
                        if (completed && finalSeed != null) {
                            currentOnSeedChange(finalSeed)
                        } else {
                            currentOnSeedCancel()
                        }
                        dragSeed = null
                        dragFraction = null
                    }
                }
            },
    ) {
        val thumbSize = 28.dp
        val thumbX = (maxWidth - thumbSize) * barFraction
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .align(Alignment.CenterStart)
                .clip(MaterialTheme.shapes.large),
        ) {
            drawRect(brush = Brush.horizontalGradient(colors = hueStops))
        }
        Box(
            modifier = Modifier
                .size(thumbSize)
                .offset(x = thumbX)
                .align(Alignment.CenterStart)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surface)
                .border(2.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium),
        )
    }
}

@Composable
private fun paletteStyleLabel(style: CustomPaletteStyle): String = stringResource(
    when (style) {
        CustomPaletteStyle.TONAL_SPOT -> R.string.appearance_custom_palette_tonal_spot
        CustomPaletteStyle.VIBRANT -> R.string.appearance_custom_palette_vibrant
        CustomPaletteStyle.EXPRESSIVE -> R.string.appearance_custom_palette_expressive
        CustomPaletteStyle.FRUIT_SALAD -> R.string.appearance_custom_palette_fruit_salad
        CustomPaletteStyle.RAINBOW -> R.string.appearance_custom_palette_rainbow
        CustomPaletteStyle.MONOCHROME -> R.string.appearance_custom_palette_monochrome
    },
)

@Composable
private fun contrastLabel(contrast: CustomContrast): String = stringResource(
    when (contrast) {
        CustomContrast.LOW -> R.string.appearance_custom_contrast_low
        CustomContrast.MEDIUM -> R.string.appearance_custom_contrast_medium
        CustomContrast.HIGH -> R.string.appearance_custom_contrast_high
    },
)

@Composable
private fun themeModeLabel(mode: ThemeMode): String = stringResource(
    when (mode) {
        ThemeMode.SYSTEM -> R.string.appearance_theme_system
        ThemeMode.LIGHT -> R.string.appearance_theme_light
        ThemeMode.DARK -> R.string.appearance_theme_dark
    },
)
