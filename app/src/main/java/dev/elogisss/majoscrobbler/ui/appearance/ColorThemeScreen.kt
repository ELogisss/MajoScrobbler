package dev.elogisss.majoscrobbler.ui.appearance

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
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
import dev.elogisss.majoscrobbler.appearance.CustomPalettesByHueTone
import dev.elogisss.majoscrobbler.appearance.CustomThemeEngine
import dev.elogisss.majoscrobbler.appearance.CustomThemeSpec
import dev.elogisss.majoscrobbler.appearance.CustomThemeSwatch
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.appearance.argbToHct
import dev.elogisss.majoscrobbler.appearance.argbToHex
import dev.elogisss.majoscrobbler.appearance.argbToRgb
import dev.elogisss.majoscrobbler.appearance.barFractionFromSeed
import dev.elogisss.majoscrobbler.appearance.customSystemColorsAvailable
import dev.elogisss.majoscrobbler.appearance.effectiveColorMode
import dev.elogisss.majoscrobbler.appearance.formatHctValue
import dev.elogisss.majoscrobbler.appearance.formatRgbChannel
import dev.elogisss.majoscrobbler.appearance.galleryPaletteOrder
import dev.elogisss.majoscrobbler.appearance.hctToArgb
import dev.elogisss.majoscrobbler.appearance.hueFromBarFraction
import dev.elogisss.majoscrobbler.appearance.isCustomSelection
import dev.elogisss.majoscrobbler.appearance.isPaletteSelection
import dev.elogisss.majoscrobbler.appearance.isRandomPreview
import dev.elogisss.majoscrobbler.appearance.parseHctValue
import dev.elogisss.majoscrobbler.appearance.parseHexColorOrNull
import dev.elogisss.majoscrobbler.appearance.rgbToArgb
import dev.elogisss.majoscrobbler.appearance.seedWithHue
import dev.elogisss.majoscrobbler.ui.components.BadgeTone
import dev.elogisss.majoscrobbler.ui.components.ExpressiveAnimatedVisibility
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import dev.elogisss.majoscrobbler.ui.components.expressiveItemModifier
import dev.elogisss.majoscrobbler.ui.components.expressiveSpatialSpec
import dev.elogisss.majoscrobbler.ui.theme.hueSpectrumStops
import dev.elogisss.majoscrobbler.ui.theme.rememberResolvedColorScheme
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val GallerySwatchSize = 52.dp
private val GallerySpacing = 8.dp
private const val GALLERY_ROWS = 6
private val GalleryHeight = GallerySwatchSize * GALLERY_ROWS + GallerySpacing * (GALLERY_ROWS - 1)
private val CustomRowSwatchSize = 56.dp
private val HueBarHeight = 56.dp
private val HueBarThumbSize = 28.dp
private val HueBarBubbleSize = 36.dp
private val HistoryFadeWidth = 32.dp
private val GalleryMinCellWidth = 52.dp
private val SwatchBadgeSize = 20.dp
private const val DisabledHueAlpha = 0.38f
private val GalleryStaticColumns = listOf(16, 12, 8)

/** Columnas para mostrar todas las paletas sin scroll, o null si el ancho no alcanza. */
internal fun galleryStaticColumns(fittingColumns: Int, total: Int): Int? =
    GalleryStaticColumns.firstOrNull { it <= fittingColumns && total % it == 0 }

@Composable
internal fun rememberThemeIsDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

internal fun paletteIsSelected(palette: CustomPalette, options: AppearanceOptions): Boolean =
    options.isPaletteSelection &&
        options.selectedPaletteSeed?.let { (it and 0xFFFFFF) == (palette.seedArgb and 0xFFFFFF) } == true

@Composable
internal fun colorThemeSummary(options: AppearanceOptions): String {
    val theme = when (options.themeMode) {
        ThemeMode.SYSTEM -> stringResource(R.string.appearance_theme_system)
        ThemeMode.LIGHT -> stringResource(R.string.appearance_theme_light)
        ThemeMode.DARK -> stringResource(R.string.appearance_theme_dark)
    }
    val color = when (effectiveColorMode(options.colorMode, Build.VERSION.SDK_INT)) {
        ColorMode.DYNAMIC -> stringResource(R.string.appearance_color_dynamic)
        ColorMode.OWN -> stringResource(R.string.appearance_color_brand)
        ColorMode.CUSTOM -> {
            val palette = options.selectedPaletteSeed
                ?.takeIf { options.isPaletteSelection }
                ?.let { seed -> CustomPalettes.firstOrNull { it.seedArgb == seed } }
            palette?.let { stringResource(it.nameRes) }
                ?: stringResource(R.string.appearance_color_custom)
        }
    }
    val alwaysShowStyle = options.colorMode == ColorMode.CUSTOM
    val modifiedStyle = options.customPaletteStyle != CustomPaletteStyle.TONAL_SPOT ||
        options.customContrast != CustomContrast.MEDIUM
    return if (alwaysShowStyle || modifiedStyle) {
        stringResource(
            R.string.appearance_color_theme_summary_detailed,
            theme,
            color,
            paletteStyleLabel(options.customPaletteStyle),
            contrastLabel(options.customContrast),
        )
    } else {
        stringResource(R.string.appearance_color_theme_summary, theme, color)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ColorThemeScreen(
    options: AppearanceOptions,
    isDark: Boolean,
    bottomInset: Dp,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onBack: () -> Unit,
    onLeave: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSelectDynamic: () -> Unit,
    onSelectBrand: () -> Unit,
    onSelectPalette: (CustomPalette) -> Unit,
    onSelectCustom: () -> Unit,
    onPaletteStyleChange: (CustomPaletteStyle) -> Unit,
    onContrastChange: (CustomContrast) -> Unit,
    onCustomColorChange: (Int) -> Unit,
    onCustomColorEdited: (Int) -> Unit,
    onRandomColorEdited: (Int) -> Unit,
    onRandomTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val systemAvailable = customSystemColorsAvailable(Build.VERSION.SDK_INT)
    val effectiveMode = effectiveColorMode(options.colorMode, Build.VERSION.SDK_INT)
    val currentOnLeave by rememberUpdatedState(onLeave)
    DisposableEffect(Unit) {
        onDispose { currentOnLeave() }
    }

    var previewSeed by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(options.customColorArgb) { previewSeed = null }

    var colorDialog by remember { mutableStateOf<ColorValueDialogTarget?>(null) }

    val effectivePreviewOptions = if (previewSeed != null) {
        options.copy(customColorArgb = previewSeed!!)
    } else {
        options
    }
    val activeScheme = rememberResolvedColorScheme(effectivePreviewOptions, isDark)
    val activeSwatch = remember(activeScheme) { activeScheme.toSwatch() }
    val dynamicOptionScheme = rememberResolvedColorScheme(
        options.copy(
            colorMode = ColorMode.DYNAMIC,
            selectedPaletteSeed = null,
            randomPreview = false,
        ),
        isDark,
    )
    val brandOptionScheme = rememberResolvedColorScheme(
        options.copy(
            colorMode = ColorMode.OWN,
            selectedPaletteSeed = null,
            randomPreview = false,
        ),
        isDark,
    )
    val savedCustomScheme = rememberResolvedColorScheme(
        options.copy(
            colorMode = ColorMode.CUSTOM,
            customColorArgb = options.savedCustomColorArgb,
            customPaletteStyle = options.savedCustomPaletteStyle,
            customContrast = options.savedCustomContrast,
            selectedPaletteSeed = null,
            randomPreview = false,
        ),
        isDark,
    )
    val savedCustomSwatch = remember(savedCustomScheme) { savedCustomScheme.toSwatch() }
    val customIconScheme = if (options.colorMode == ColorMode.CUSTOM) activeScheme else savedCustomScheme
    val customIconSwatch = remember(customIconScheme) { customIconScheme.toSwatch() }

    val galleryPalettes = remember { galleryPaletteOrder(rows = GALLERY_ROWS) }
    val defaultPaletteSwatches = remember(isDark) {
        CustomPalettes.associateWith { palette ->
            CustomThemeEngine.swatch(
                CustomThemeSpec(
                    seedArgb = palette.seedArgb,
                    paletteStyle = palette.paletteStyle ?: CustomPaletteStyle.TONAL_SPOT,
                    contrast = CustomContrast.MEDIUM,
                    isDark = isDark,
                ),
            )
        }
    }
    val selectedPaletteSeed = options.selectedPaletteSeed?.takeIf { options.isPaletteSelection }
    val gallerySwatches = remember(
        defaultPaletteSwatches,
        selectedPaletteSeed,
        options.customPaletteStyle,
        options.customContrast,
        isDark,
    ) {
        if (selectedPaletteSeed == null) {
            defaultPaletteSwatches
        } else {
            val selectedSwatch = CustomThemeEngine.swatch(
                CustomThemeSpec(
                    seedArgb = selectedPaletteSeed,
                    paletteStyle = options.customPaletteStyle,
                    contrast = options.customContrast,
                    isDark = isDark,
                ),
            )
            CustomPalettes.associateWith { palette ->
                if (palette.seedArgb == selectedPaletteSeed) {
                    selectedSwatch
                } else {
                    defaultPaletteSwatches.getValue(palette)
                }
            }
        }
    }

    val galleryState = rememberLazyGridState()
    var canScrollGalleryLeft by remember { mutableStateOf(false) }
    var canScrollGalleryRight by remember { mutableStateOf(false) }
    LaunchedEffect(galleryState, galleryPalettes.size) {
        snapshotFlow {
            val info = galleryState.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()
            val last = info.visibleItemsInfo.lastOrNull()
            val left = galleryState.firstVisibleItemIndex > 0 ||
                galleryState.firstVisibleItemScrollOffset > 0
            val right = last != null &&
                (last.index < info.totalItemsCount - 1 || galleryState.canScrollForward)
            left to right
        }.collect { (left, right) ->
            canScrollGalleryLeft = left
            canScrollGalleryRight = right
        }
    }

    val hueEnabled = options.colorMode == ColorMode.CUSTOM &&
        (options.randomPreview || options.selectedPaletteSeed == null)
    val hueSeed = when {
        options.randomPreview || options.isCustomSelection -> effectivePreviewOptions.customColorArgb
        else -> options.savedCustomColorArgb
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val gridColumns = if (maxWidth >= 600.dp) 2 else 1
        LazyVerticalGrid(
            columns = GridCells.Fixed(gridColumns),
            modifier = Modifier.fillMaxSize().testTag("colorThemeGrid"),
            contentPadding = PaddingValues(
                start = 24.dp,
                top = 24.dp,
                end = 24.dp,
                bottom = 24.dp + bottomInset,
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                PageHeader(
                    title = stringResource(R.string.appearance_color_theme_title),
                    onBack = onBack,
                    actions = {
                        HistoryHeaderActions(
                            canUndo = canUndo,
                            canRedo = canRedo,
                            onUndo = onUndo,
                            onRedo = onRedo,
                        )
                    },
                )
            }

            item(key = "preview", span = { GridItemSpan(maxLineSpan) }) {
                CustomThemePreview(
                    scheme = activeScheme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("colorThemePreview")
                        .then(expressiveItemModifier()),
                )
            }

            item(key = "theme", span = { GridItemSpan(maxLineSpan) }) {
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

            item(key = "color", span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(expressiveItemModifier()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionLabel(
                        text = stringResource(R.string.appearance_color_title),
                        startPadding = 0.dp,
                    )
                    val optionKinds = buildList {
                        if (systemAvailable) add(ColorOptionKind.DYNAMIC)
                        add(ColorOptionKind.BRAND)
                        add(ColorOptionKind.PROPIO)
                    }
                    val dynamicLabel = stringResource(R.string.appearance_color_dynamic)
                    val brandLabel = stringResource(R.string.appearance_color_brand)
                    val brandShortLabel = stringResource(R.string.appearance_color_brand_short)
                    val propioLabel = stringResource(R.string.appearance_color_custom)
                    val labels = optionKinds.map { kind ->
                        when (kind) {
                            ColorOptionKind.DYNAMIC -> dynamicLabel
                            ColorOptionKind.BRAND -> brandLabel
                            ColorOptionKind.PROPIO -> propioLabel
                        }
                    }
                    val shortLabels = optionKinds.map { kind ->
                        when (kind) {
                            ColorOptionKind.DYNAMIC -> dynamicLabel
                            ColorOptionKind.BRAND -> brandShortLabel
                            ColorOptionKind.PROPIO -> propioLabel
                        }
                    }
                    val leading = optionKinds.map { kind ->
                        val swatch = when (kind) {
                            ColorOptionKind.DYNAMIC -> dynamicOptionScheme.toSwatch()
                            ColorOptionKind.BRAND -> brandOptionScheme.toSwatch()
                            ColorOptionKind.PROPIO -> customIconSwatch
                        }
                        val shapeIndex = when (kind) {
                            ColorOptionKind.DYNAMIC -> 0
                            ColorOptionKind.BRAND -> 1
                            ColorOptionKind.PROPIO -> 2
                        }
                        @Composable {
                            MiniColorModeIcon(
                                swatch = swatch,
                                shapeIndex = shapeIndex,
                                showPencil = kind == ColorOptionKind.PROPIO,
                            )
                        }
                    }
                    val selectedOption = when {
                        options.randomPreview -> -1
                        effectiveMode == ColorMode.DYNAMIC -> optionKinds.indexOf(ColorOptionKind.DYNAMIC)
                        effectiveMode == ColorMode.OWN -> optionKinds.indexOf(ColorOptionKind.BRAND)
                        else -> optionKinds.indexOf(ColorOptionKind.PROPIO)
                    }
                    OptionToggleGroup(
                        labels = labels,
                        alternateLabels = shortLabels,
                        leading = leading,
                        compact = true,
                        selectedIndex = selectedOption,
                        onSelect = { index ->
                            when (optionKinds.getOrNull(index)) {
                                ColorOptionKind.DYNAMIC -> onSelectDynamic()
                                ColorOptionKind.BRAND -> onSelectBrand()
                                ColorOptionKind.PROPIO -> onSelectCustom()
                                null -> Unit
                            }
                        },
                    )
                }
            }

            item(key = "propio", span = { GridItemSpan(maxLineSpan) }) {
                ExpressiveAnimatedVisibility(visible = options.colorMode == ColorMode.CUSTOM) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(expressiveItemModifier()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .expressiveContentSize(),
                        ) {
                            val columns = galleryStaticColumns(
                                fittingColumns = (maxWidth / GalleryMinCellWidth).toInt(),
                                total = galleryPalettes.size,
                            )
                            val swatch: @Composable (Int, CustomPalette) -> Unit = { index, palette ->
                                PaletteSwatch(
                                    name = stringResource(palette.nameRes),
                                    swatch = gallerySwatches.getValue(palette),
                                    selected = paletteIsSelected(palette, options),
                                    shapeIndex = index,
                                    onClick = { onSelectPalette(palette) },
                                    modifier = Modifier.size(GallerySwatchSize),
                                )
                            }
                            if (columns != null) {
                                // Caben todas: se reparten en el ancho, con menos filas cuanto más ancha la pantalla.
                                Column(
                                    modifier = Modifier.fillMaxWidth().testTag("colorGalleryGrid"),
                                    verticalArrangement = Arrangement.spacedBy(GallerySpacing),
                                ) {
                                    CustomPalettesByHueTone.chunked(columns).forEachIndexed { row, palettes ->
                                        Row(modifier = Modifier.fillMaxWidth()) {
                                            repeat(columns) { column ->
                                                Box(
                                                    modifier = Modifier.weight(1f),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    palettes.getOrNull(column)?.let {
                                                        swatch(row * columns + column, it)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                LazyHorizontalGrid(
                                    rows = GridCells.Fixed(GALLERY_ROWS),
                                    state = galleryState,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(GalleryHeight)
                                        .galleryEdgeFade(canScrollGalleryLeft, canScrollGalleryRight)
                                        .testTag("colorGalleryGrid"),
                                    contentPadding = PaddingValues(0.dp),
                                    horizontalArrangement = Arrangement.spacedBy(GallerySpacing),
                                    verticalArrangement = Arrangement.spacedBy(GallerySpacing),
                                ) {
                                    itemsIndexed(
                                        items = galleryPalettes,
                                        key = { _, palette -> "palette-${palette.nameRes}" },
                                    ) { index, palette ->
                                        swatch(index, palette)
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PaletteSwatch(
                                name = stringResource(R.string.appearance_color_custom),
                                swatch = if (options.isCustomSelection) activeSwatch else savedCustomSwatch,
                                selected = options.isCustomSelection,
                                shapeIndex = 2,
                                onClick = onSelectCustom,
                                onLongClick = {
                                    colorDialog = ColorValueDialogTarget.Custom
                                },
                                modifier = Modifier.size(CustomRowSwatchSize),
                            )
                            HueBar(
                                modifier = Modifier.weight(1f),
                                seedArgb = hueSeed,
                                enabled = hueEnabled,
                                bubbleColor = activeScheme.primary,
                                onSeedPreview = { previewSeed = it },
                                onSeedChange = { seed ->
                                    previewSeed = seed
                                    onCustomColorChange(seed)
                                },
                                onSeedCancel = { previewSeed = null },
                            )
                            RandomButton(
                                active = options.randomPreview,
                                swatch = if (options.randomPreview) activeSwatch else null,
                                onClick = onRandomTheme,
                                onLongClick = {
                                    if (options.randomPreview) {
                                        colorDialog = ColorValueDialogTarget.Random
                                    }
                                },
                                modifier = Modifier.size(CustomRowSwatchSize),
                            )
                        }
                    }
                }
            }

            item(key = "style") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(expressiveItemModifier()),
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
                }
            }

            item(key = "contrast") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(expressiveItemModifier()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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

    when (val target = colorDialog) {
        null -> Unit
        ColorValueDialogTarget.Custom -> ColorValueDialog(
            title = stringResource(R.string.appearance_color_value_custom_title),
            initialArgb = options.savedCustomColorArgb,
            onDismiss = { colorDialog = null },
            onConfirm = { argb ->
                colorDialog = null
                onCustomColorEdited(argb)
            },
        )
        ColorValueDialogTarget.Random -> ColorValueDialog(
            title = stringResource(R.string.appearance_color_value_random_title),
            initialArgb = options.customColorArgb,
            onDismiss = { colorDialog = null },
            onConfirm = { argb ->
                colorDialog = null
                onRandomColorEdited(argb)
            },
        )
    }
}

private enum class ColorOptionKind { DYNAMIC, BRAND, PROPIO }

private enum class ColorValueDialogTarget { Custom, Random }

private enum class ColorValueMode { HCT, RGB, HEX }

@Composable
private fun HistoryHeaderActions(
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        HistoryHeaderAction(
            visible = canUndo,
            icon = Icons.AutoMirrored.Filled.Undo,
            description = stringResource(R.string.appearance_undo),
            onClick = onUndo,
        )
        HistoryHeaderAction(
            visible = canRedo,
            icon = Icons.AutoMirrored.Filled.Redo,
            description = stringResource(R.string.appearance_redo),
            onClick = onRedo,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistoryHeaderAction(
    visible: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val spatialSpec = expressiveSpatialSpec<Float>()
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(effectsSpec) + scaleIn(spatialSpec, initialScale = 0.6f),
        exit = fadeOut(effectsSpec) + scaleOut(spatialSpec, targetScale = 0.6f),
    ) {
        val scope = rememberCoroutineScope()
        val bounce = remember { Animatable(1f) }
        val fastSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
        val defaultSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        IconButton(
            onClick = {
                scope.launch {
                    bounce.animateTo(0.82f, fastSpec)
                    bounce.animateTo(1f, defaultSpec)
                }
                onClick()
            },
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.size(48.dp),
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = bounce.value
                        scaleY = bounce.value
                    },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MiniColorModeIcon(
    swatch: CustomThemeSwatch,
    shapeIndex: Int,
    showPencil: Boolean,
) {
    val basePath = staticShapePath(shapeIndex)
    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = normalizedPath(basePath, size)
            clipPath(path) {
                drawPaletteBands(
                    primary = swatch.primary,
                    secondary = swatch.secondary,
                    tertiary = swatch.tertiary,
                )
            }
        }
        if (showPencil) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = null,
                tint = swatch.onSurface,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(13.dp)
                    .background(swatch.surfaceContainer, MaterialTheme.shapes.extraSmall)
                    .padding(1.dp),
            )
        }
    }
}

@Composable
private fun Modifier.galleryEdgeFade(
    canScrollLeft: Boolean,
    canScrollRight: Boolean,
): Modifier {
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val leftAlpha by animateFloatAsState(
        targetValue = if (canScrollLeft) 1f else 0f,
        animationSpec = effectsSpec,
        label = "galleryFadeLeft",
    )
    val rightAlpha by animateFloatAsState(
        targetValue = if (canScrollRight) 1f else 0f,
        animationSpec = effectsSpec,
        label = "galleryFadeRight",
    )
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
                drawContent()
                val fadePx = HistoryFadeWidth.toPx().coerceAtMost(size.width / 2f)
                if (leftAlpha > 0.001f) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = leftAlpha),
                                Color.Transparent,
                            ),
                            startX = 0f,
                            endX = fadePx,
                        ),
                        topLeft = Offset.Zero,
                        size = Size(fadePx, size.height),
                        blendMode = BlendMode.DstOut,
                    )
                }
                if (rightAlpha > 0.001f) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = rightAlpha),
                            ),
                            startX = size.width - fadePx,
                            endX = size.width,
                        ),
                        topLeft = Offset(size.width - fadePx, 0f),
                        size = Size(fadePx, size.height),
                        blendMode = BlendMode.DstOut,
                    )
                }
        }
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
    onLongClick: (() -> Unit)? = null,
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
    val interactionModifier = if (onLongClick != null) {
        Modifier
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                role = Role.RadioButton,
            )
            .semantics {
                this.selected = selected
                contentDescription = name
            }
    } else {
        Modifier
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = name }
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .heightIn(min = 48.dp)
            .then(interactionModifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
        ) {
            val path = normalizedPath(basePath, size)
            clipPath(path) {
                drawPaletteBands(
                    primary = swatch.primary,
                    secondary = swatch.secondary,
                    tertiary = swatch.tertiary,
                )
            }
        }
        if (checkProgress > 0f) {
            val badgeModifier = Modifier
                .align(Alignment.BottomEnd)
                .size(SwatchBadgeSize)
                .graphicsLayer {
                    alpha = checkProgress
                    scaleX = 0.6f + 0.4f * checkProgress
                    scaleY = 0.6f + 0.4f * checkProgress
                }
                .clip(CircleShape)
                .background(swatch.surfaceContainer)
            Box(
                modifier = badgeModifier,
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = swatch.onSurface,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RandomButton(
    active: Boolean,
    swatch: CustomThemeSwatch?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val morphPair = swatchShapePairs[3]
    val morph = remember(morphPair) { Morph(morphPair.first, morphPair.second) }
    val morphProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = expressiveSpatialSpec(),
        label = "randomButtonMorph",
    )
    val checkProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "randomButtonCheck",
    )
    val basePath = remember(morph, morphProgress) { morph.toPath(morphProgress) }
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.appearance_custom_random)
    val interactionModifier = if (onLongClick != null) {
        Modifier
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                role = Role.Button,
            )
            .semantics {
                this.selected = active
                contentDescription = description
            }
    } else {
        Modifier
            .selectable(
                selected = active,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = description }
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .heightIn(min = 48.dp)
            .then(interactionModifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
        ) {
            val path = normalizedPath(basePath, size)
            clipPath(path) {
                if (active && swatch != null) {
                    drawPaletteBands(
                        primary = swatch.primary,
                        secondary = swatch.secondary,
                        tertiary = swatch.tertiary,
                    )
                } else {
                    drawRect(color = colors.primaryContainer)
                }
            }
        }
        if (active && swatch != null) {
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
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .background(swatch.surfaceContainer, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = null,
                    tint = swatch.onSurface,
                    modifier = Modifier.size(12.dp),
                )
            }
        } else {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
            )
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
private fun staticShapePath(shapeIndex: Int): Path =
    when (shapeIndex.mod(swatchShapePairs.size)) {
        0 -> MaterialShapes.Cookie9Sided.toPath()
        1 -> MaterialShapes.Sunny.toPath()
        2 -> MaterialShapes.Pill.toPath()
        else -> MaterialShapes.SoftBurst.toPath()
    }

private fun normalizedPath(basePath: Path, size: Size): Path {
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
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary,
                            MaterialTheme.colorScheme.tertiary,
                        ).forEach { dot ->
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .background(color = dot, shape = CircleShape),
                            )
                        }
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
    enabled: Boolean,
    bubbleColor: Color,
    onSeedPreview: (Int) -> Unit,
    onSeedChange: (Int) -> Unit,
    onSeedCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnSeedChange by rememberUpdatedState(onSeedChange)
    val currentOnSeedPreview by rememberUpdatedState(onSeedPreview)
    val currentOnSeedCancel by rememberUpdatedState(onSeedCancel)
    val currentBaseSeed by rememberUpdatedState(seedArgb)
    val currentEnabled by rememberUpdatedState(enabled)
    var dragSeed by remember { mutableStateOf<Int?>(null) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var dragging by remember { mutableStateOf(false) }
    val displayedSeed = dragSeed ?: seedArgb
    val seedFraction = barFractionFromSeed(displayedSeed).coerceIn(0f, 1f)
    val barFraction = dragFraction ?: seedFraction
    val colorStops = remember { hueSpectrumStops() }
    val activeProgress by animateFloatAsState(
        targetValue = if (enabled) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "hueBarActive",
    )
    val bubbleProgress by animateFloatAsState(
        targetValue = if (dragging && enabled) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "hueBarBubble",
    )
    val hueDescription = stringResource(R.string.appearance_custom_hue_bar_description)
    val percent = stringResource(
        R.string.appearance_ambient_percent,
        (barFraction * 100f).roundToInt(),
    )
    val baseModifier = if (enabled) {
        modifier
            .fillMaxWidth()
            .height(HueBarHeight)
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
                            dragging = true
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
                        dragging = false
                    }
                }
            }
    } else {
        modifier
            .fillMaxWidth()
            .height(HueBarHeight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(barFraction, 0f..1f)
                contentDescription = hueDescription
                stateDescription = percent
                disabled()
            }
    }

    val outlineColor = MaterialTheme.colorScheme.outline
    BoxWithConstraints(modifier = baseModifier) {
        val barTop = (HueBarHeight - HueBarThumbSize) / 2
        val bubbleTop = barTop - HueBarBubbleSize - 4.dp
        val barFractionPos = barFraction
        val thumbX = (maxWidth - HueBarThumbSize) * barFractionPos
        val bubbleX = ((maxWidth - HueBarBubbleSize) * barFractionPos)
            .coerceIn(0.dp, (maxWidth - HueBarBubbleSize).coerceAtLeast(0.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(HueBarThumbSize)
                .align(Alignment.CenterStart)
                .graphicsLayer { alpha = DisabledHueAlpha + (1f - DisabledHueAlpha) * activeProgress }
                .clip(MaterialTheme.shapes.large),
        ) {
            drawRect(brush = Brush.horizontalGradient(colors = colorStops))
        }
        if (!enabled) {
            Box(
                modifier = Modifier
                    .size(HueBarThumbSize)
                    .offset(
                        x = thumbX,
                        y = barTop,
                    )
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(2.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium),
            )
        } else if (bubbleProgress < 0.001f) {
            Box(
                modifier = Modifier
                    .size(HueBarThumbSize)
                    .offset(
                        x = thumbX,
                        y = barTop,
                    )
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(HueBarBubbleSize)
                    .offset(
                        x = bubbleX,
                        y = bubbleTop,
                    )
                    .graphicsLayer {
                        alpha = bubbleProgress
                        scaleX = 0.7f + 0.3f * bubbleProgress
                        scaleY = 0.7f + 0.3f * bubbleProgress
                    }
                    .clip(CircleShape)
                    .background(bubbleColor)
                    .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape),
            )
            Canvas(
                modifier = Modifier.fillMaxSize(),
            ) {
                val stemX = thumbX.toPx() + HueBarThumbSize.toPx() / 2f
                val bubbleBottom = (bubbleTop + HueBarBubbleSize).toPx()
                val thumbCenterY = barTop.toPx() + HueBarThumbSize.toPx() / 2f
                drawLine(
                    color = outlineColor.copy(alpha = bubbleProgress),
                    start = Offset(stemX, bubbleBottom),
                    end = Offset(stemX, thumbCenterY),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        }
    }
}

@Composable
private fun ColorValueDialog(
    title: String,
    initialArgb: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var draftArgb by remember { mutableIntStateOf(initialArgb) }
    var mode by rememberSaveable { mutableStateOf(ColorValueMode.HCT) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OptionToggleGroup(
                    labels = listOf(
                        stringResource(R.string.appearance_color_value_hct),
                        stringResource(R.string.appearance_color_value_rgb),
                        stringResource(R.string.appearance_color_value_hex),
                    ),
                    selectedIndex = mode.ordinal,
                    onSelect = { index ->
                        ColorValueMode.entries.getOrNull(index)?.let { mode = it }
                    },
                    compact = true,
                )
                when (mode) {
                    ColorValueMode.HCT -> HctValueFields(
                        argb = draftArgb,
                        onArgbChange = { draftArgb = it },
                    )

                    ColorValueMode.RGB -> RgbValueFields(
                        argb = draftArgb,
                        onArgbChange = { draftArgb = it },
                    )

                    ColorValueMode.HEX -> HexValueField(
                        argb = draftArgb,
                        onArgbChange = { draftArgb = it },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(draftArgb) }) {
                Text(
                    text = stringResource(R.string.settings_save),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_profiles_cancel),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}

@Composable
private fun HctValueFields(
    argb: Int,
    onArgbChange: (Int) -> Unit,
) {
    val initial = remember { argbToHct(argb) }
    var hueText by remember { mutableStateOf(formatHctValue(initial.hue)) }
    var chromaText by remember { mutableStateOf(formatHctValue(initial.chroma)) }
    var toneText by remember { mutableStateOf(formatHctValue(initial.tone)) }
    fun commit() {
        val hue = parseHctValue(hueText) ?: return
        val chroma = parseHctValue(chromaText) ?: return
        val tone = parseHctValue(toneText) ?: return
        onArgbChange(hctToArgb(hue, chroma, tone))
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = hueText,
            onValueChange = {
                hueText = it
                commit()
            },
            label = { Text(stringResource(R.string.appearance_color_value_hue)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = chromaText,
            onValueChange = {
                chromaText = it
                commit()
            },
            label = { Text(stringResource(R.string.appearance_color_value_chroma)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = toneText,
            onValueChange = {
                toneText = it
                commit()
            },
            label = { Text(stringResource(R.string.appearance_color_value_tone)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RgbValueFields(
    argb: Int,
    onArgbChange: (Int) -> Unit,
) {
    val initial = remember { argbToRgb(argb) }
    var redText by remember { mutableStateOf(formatRgbChannel(initial.red)) }
    var greenText by remember { mutableStateOf(formatRgbChannel(initial.green)) }
    var blueText by remember { mutableStateOf(formatRgbChannel(initial.blue)) }
    fun commit() {
        val red = redText.trim().toIntOrNull() ?: return
        val green = greenText.trim().toIntOrNull() ?: return
        val blue = blueText.trim().toIntOrNull() ?: return
        onArgbChange(rgbToArgb(red, green, blue))
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = redText,
            onValueChange = {
                redText = it
                commit()
            },
            label = { Text(stringResource(R.string.appearance_color_value_red)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = greenText,
            onValueChange = {
                greenText = it
                commit()
            },
            label = { Text(stringResource(R.string.appearance_color_value_green)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = blueText,
            onValueChange = {
                blueText = it
                commit()
            },
            label = { Text(stringResource(R.string.appearance_color_value_blue)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun HexValueField(
    argb: Int,
    onArgbChange: (Int) -> Unit,
) {
    var hexText by remember { mutableStateOf(argbToHex(argb)) }
    Column {
        OutlinedTextField(
            value = hexText,
            onValueChange = { value ->
                hexText = value
                parseHexColorOrNull(value)?.let(onArgbChange)
            },
            label = { Text(stringResource(R.string.appearance_color_value_hex_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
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
