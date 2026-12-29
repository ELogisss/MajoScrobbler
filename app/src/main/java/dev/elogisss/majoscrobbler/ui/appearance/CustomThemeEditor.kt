package dev.elogisss.majoscrobbler.ui.appearance

import android.os.Build
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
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
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.CustomColorStyle
import dev.elogisss.majoscrobbler.appearance.CustomContrast
import dev.elogisss.majoscrobbler.appearance.CustomPalettePresets
import dev.elogisss.majoscrobbler.appearance.CustomPaletteStyle
import dev.elogisss.majoscrobbler.appearance.CustomSchemeSource
import dev.elogisss.majoscrobbler.appearance.CustomThemeEngine
import dev.elogisss.majoscrobbler.appearance.CustomThemeSpec
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.appearance.customSystemColorsAvailable
import dev.elogisss.majoscrobbler.appearance.sanitizeCustomColorArgb
import dev.elogisss.majoscrobbler.ui.components.BadgeTone
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PagedTabs
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import dev.elogisss.majoscrobbler.ui.nav.settingsBackProgressToOverlay
import dev.elogisss.majoscrobbler.ui.nav.settingsMainClipTopY
import dev.elogisss.majoscrobbler.ui.nav.settingsMainFadeAlpha
import dev.elogisss.majoscrobbler.ui.nav.settingsOverlayMotionSpec
import dev.elogisss.majoscrobbler.ui.nav.settingsOverlayOffsetY
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

@Composable
internal fun rememberThemeIsDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
internal fun rememberCustomThemeScheme(
    options: AppearanceOptions,
    isDark: Boolean,
    lightweight: Boolean = false,
): ColorScheme {
    val context = LocalContext.current
    val source = customThemePreviewSource(options.customUseSystemColors, Build.VERSION.SDK_INT)
    return remember(
        options.customColorArgb,
        options.customPaletteStyle,
        options.customContrast,
        options.customStyle,
        options.customUseSystemColors,
        isDark,
        source,
        context,
    ) {
        if (
            source == CustomSchemeSource.DYNAMIC_SYSTEM &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            val spec = CustomThemeSpec(
                seedArgb = options.customColorArgb,
                paletteStyle = options.customPaletteStyle,
                contrast = options.customContrast,
                colorStyle = options.customStyle,
                isDark = isDark,
            )
            if (lightweight) {
                CustomThemeEngine.previewScheme(spec)
            } else {
                CustomThemeEngine.scheme(spec)
            }
        }
    }
}

/** Entrada compacta en Apariencia → Tema para abrir el editor de tema personalizado. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CustomThemeEntryCard(
    options: AppearanceOptions,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = rememberThemeIsDark(options.themeMode)
    val scheme = rememberCustomThemeScheme(options, isDark, lightweight = true)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                scheme.primary,
                scheme.primaryContainer,
                scheme.secondaryContainer,
                scheme.tertiaryContainer,
            ).forEach { color ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .background(color, MaterialTheme.shapes.small),
                )
            }
        }
        FilledTonalButton(
            onClick = onOpen,
            modifier = Modifier
                .fillMaxWidth()
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = stringResource(R.string.appearance_custom_theme_edit),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CustomThemeScreen(
    options: AppearanceOptions,
    isDark: Boolean,
    animationsEnabled: Boolean,
    isExpressiveMotion: Boolean,
    colorPickerOpen: Boolean,
    onColorPickerOpenChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onPaletteStyleChange: (CustomPaletteStyle) -> Unit,
    onContrastChange: (CustomContrast) -> Unit,
    onColorStyleChange: (CustomColorStyle) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSeedChange: (Int) -> Unit,
    onUseSystemColorsChange: (Boolean) -> Unit,
    onRandomSeed: () -> Unit,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val systemAvailable = customSystemColorsAvailable(Build.VERSION.SDK_INT)
    val controlsEnabled = customThemeControlsEnabled(
        useSystemColors = options.customUseSystemColors,
        sdkInt = Build.VERSION.SDK_INT,
    )
    var previewSeed by remember { mutableStateOf<Int?>(null) }
    val effectiveOptions = if (previewSeed != null) {
        options.copy(customColorArgb = previewSeed!!)
    } else {
        options
    }
    val previewScheme = rememberCustomThemeScheme(effectiveOptions, isDark, lightweight = true)
    LaunchedEffect(options.customColorArgb) { previewSeed = null }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var displayedPicker by remember { mutableStateOf(colorPickerOpen) }
    val pickerProgress = remember { Animatable(if (colorPickerOpen) 1f else 0f) }

    LaunchedEffect(colorPickerOpen) {
        if (colorPickerOpen) {
            displayedPicker = true
            if (!animationsEnabled) {
                pickerProgress.snapTo(1f)
            } else {
                pickerProgress.snapTo(0f)
                pickerProgress.animateTo(1f, settingsOverlayMotionSpec())
            }
        } else if (displayedPicker) {
            if (!animationsEnabled) {
                pickerProgress.snapTo(0f)
            } else {
                pickerProgress.animateTo(0f, settingsOverlayMotionSpec())
            }
            if (!colorPickerOpen) displayedPicker = false
        }
    }

    PredictiveBackHandler(enabled = colorPickerOpen && displayedPicker) { backEvent ->
        try {
            backEvent.collect { event ->
                if (animationsEnabled) {
                    pickerProgress.snapTo(settingsBackProgressToOverlay(event.progress))
                }
            }
            onColorPickerOpenChange(false)
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                if (animationsEnabled) {
                    pickerProgress.animateTo(1f, settingsOverlayMotionSpec())
                } else {
                    pickerProgress.snapTo(1f)
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (displayedPicker) {
                        Modifier
                            .clearAndSetSemantics {}
                            .pointerInput(displayedPicker) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                            .then(
                                if (isExpressiveMotion) {
                                    Modifier.drawWithContent {
                                        val clipTop = settingsMainClipTopY(
                                            overlayProgress = pickerProgress.value,
                                            heightPx = size.height,
                                        )
                                        when {
                                            clipTop <= 0f -> drawContent()
                                            clipTop < size.height -> clipRect(
                                                left = 0f,
                                                top = clipTop,
                                                right = size.width,
                                                bottom = size.height,
                                            ) {
                                                this@drawWithContent.drawContent()
                                            }
                                        }
                                    }
                                } else {
                                    Modifier.graphicsLayer {
                                        alpha = settingsMainFadeAlpha(pickerProgress.value)
                                    }
                                },
                            )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 24.dp, end = 24.dp),
            ) {
                PageHeader(
                    title = stringResource(R.string.appearance_custom_theme_title),
                    onBack = onBack,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
            PagedTabs(
                tabs = listOf(
                    stringResource(R.string.appearance_custom_tab_palette),
                    stringResource(R.string.appearance_custom_tab_color),
                ),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                statePrefix = "customTheme",
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) { page ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 16.dp, bottom = 24.dp + bottomInset),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CustomThemePreview(
                        scheme = previewScheme,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    when (page) {
                        0 -> CustomThemePaletteTab(
                            options = effectiveOptions,
                            isDark = isDark,
                            controlsEnabled = controlsEnabled,
                            animationsEnabled = animationsEnabled,
                            onPaletteStyleChange = onPaletteStyleChange,
                            onSeedChange = onSeedChange,
                        )

                        else -> CustomThemeColorTab(
                            options = effectiveOptions,
                            controlsEnabled = controlsEnabled,
                            systemAvailable = systemAvailable,
                            onContrastChange = onContrastChange,
                            onThemeModeChange = onThemeModeChange,
                            onColorStyleChange = onColorStyleChange,
                            onColorPickerOpenChange = onColorPickerOpenChange,
                            onUseSystemColorsChange = onUseSystemColorsChange,
                            onRandomSeed = onRandomSeed,
                        )
                    }
                }
            }
        }
        if (displayedPicker) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = if (isExpressiveMotion) {
                            settingsOverlayOffsetY(pickerProgress.value, size.height)
                        } else {
                            0f
                        }
                        alpha = if (isExpressiveMotion) 1f else pickerProgress.value
                    },
            ) {
                CustomColorPickerContent(
                    options = effectiveOptions,
                    isDark = isDark,
                    controlsEnabled = controlsEnabled,
                    systemColorsAvailable = systemAvailable,
                    bottomInset = bottomInset,
                    onBack = { onColorPickerOpenChange(false) },
                    onSeedPreview = { previewSeed = it },
                    onSeedChange = onSeedChange,
                    onSeedCancel = { previewSeed = null },
                    onUseSystemColorsChange = onUseSystemColorsChange,
                    onRandomSeed = onRandomSeed,
                )
            }
        }
    }
}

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
        var demoSelected by remember { mutableIntStateOf(0) }
        var demoPlaying by remember { mutableStateOf(false) }
        TonalCard(modifier = modifier) {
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
            OptionToggleGroup(
                labels = listOf(
                    stringResource(R.string.appearance_preview_week),
                    stringResource(R.string.appearance_preview_month),
                    stringResource(R.string.appearance_preview_year),
                ),
                selectedIndex = demoSelected,
                onSelect = { demoSelected = it },
                compact = true,
            )
            Button(
                onClick = { demoPlaying = !demoPlaying },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ButtonDefaults.MinHeight),
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
            ) {
                Text(
                    text = stringResource(
                        if (demoPlaying) {
                            R.string.appearance_preview_pause
                        } else {
                            R.string.appearance_custom_preview_play
                        },
                    ),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CustomThemePaletteTab(
    options: AppearanceOptions,
    isDark: Boolean,
    controlsEnabled: Boolean,
    animationsEnabled: Boolean,
    onPaletteStyleChange: (CustomPaletteStyle) -> Unit,
    onSeedChange: (Int) -> Unit,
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
        modifier = Modifier.fillMaxWidth(),
        enabled = controlsEnabled,
    )
    SectionLabel(
        text = stringResource(R.string.appearance_custom_palette_section),
        startPadding = 0.dp,
    )
    val paletteGroups = CustomPalettePresets.chunked(2)
    paletteGroups.forEachIndexed { rowIndex, rowPresets ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            rowPresets.forEachIndexed { columnIndex, preset ->
                val presetIndex = rowIndex * 2 + columnIndex + 1
                val selected = isPresetActive(options.customColorArgb, preset)
                val swatch = remember(
                    preset,
                    options.customPaletteStyle,
                    options.customContrast,
                    options.customStyle,
                    isDark,
                ) {
                    CustomThemeEngine.swatch(
                        CustomThemeSpec(
                            seedArgb = preset,
                            paletteStyle = options.customPaletteStyle,
                            contrast = options.customContrast,
                            colorStyle = options.customStyle,
                            isDark = isDark,
                        ),
                    )
                }
                val label = stringResource(R.string.appearance_custom_preset_label, presetIndex)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 96.dp)
                        .clip(MaterialTheme.shapes.large)
                        .then(if (controlsEnabled) Modifier else Modifier.disabledControl(false))
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { if (controlsEnabled) onSeedChange(preset) },
                            enabled = controlsEnabled,
                        )
                        .semantics { contentDescription = label }
                        .expressiveContentSize(),
                    shape = MaterialTheme.shapes.large,
                    color = swatch.surfaceContainer,
                    contentColor = swatch.onSurface,
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp)
                                    .background(swatch.primary, MaterialTheme.shapes.medium),
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = swatch.primary,
                                    modifier = Modifier.padding(start = 4.dp).size(20.dp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .height(14.dp)
                                .background(swatch.primaryContainer, MaterialTheme.shapes.small),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(12.dp)
                                .background(swatch.secondaryContainer, MaterialTheme.shapes.small),
                        )
                    }
                }
            }
            if (rowPresets.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
        if (rowIndex < paletteGroups.lastIndex) {
            LinearWavyProgressIndicator(
                progress = { 1f },
                modifier = Modifier.fillMaxWidth().height(18.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
                trackColor = Color.Transparent,
                amplitude = { 1f },
                waveSpeed = if (animationsEnabled) {
                    WavyProgressIndicatorDefaults.LinearDeterminateWavelength
                } else {
                    0.dp
                },
                stopSize = 0.dp,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CustomThemeColorTab(
    options: AppearanceOptions,
    controlsEnabled: Boolean,
    systemAvailable: Boolean,
    onContrastChange: (CustomContrast) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorStyleChange: (CustomColorStyle) -> Unit,
    onColorPickerOpenChange: (Boolean) -> Unit,
    onUseSystemColorsChange: (Boolean) -> Unit,
    onRandomSeed: () -> Unit,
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
        modifier = Modifier.fillMaxWidth(),
        enabled = controlsEnabled,
    )
    SectionLabel(
        text = stringResource(R.string.appearance_custom_theme_section),
        startPadding = 0.dp,
    )
    OptionToggleGroup(
        labels = ThemeMode.entries.map { themeModeLabel(it) },
        selectedIndex = options.themeMode.ordinal,
        onSelect = { index ->
            ThemeMode.entries.getOrNull(index)?.let(onThemeModeChange)
        },
        modifier = Modifier.fillMaxWidth(),
    )
    SectionLabel(
        text = stringResource(R.string.appearance_custom_color_style_section),
        startPadding = 0.dp,
    )
    OptionToggleGroup(
        labels = CustomColorStyle.entries.map { colorStyleLabel(it) },
        selectedIndex = options.customStyle.ordinal,
        onSelect = { index ->
            CustomColorStyle.entries.getOrNull(index)?.let(onColorStyleChange)
        },
        modifier = Modifier.fillMaxWidth(),
        enabled = controlsEnabled,
    )
    val seedColor = Color(sanitizeCustomColorArgb(options.customColorArgb))
    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = Icons.Filled.Palette,
                title = stringResource(R.string.appearance_custom_base_color_title),
                summary = stringResource(R.string.appearance_custom_base_color_summary),
                enabled = controlsEnabled,
                onClick = { if (controlsEnabled) onColorPickerOpenChange(true) },
                badgeShape = badgeShapeFor(0),
                tone = badgeToneFor(0),
                trailing = {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(seedColor, MaterialTheme.shapes.medium),
                    )
                },
            ),
        ),
    )
    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = Icons.Filled.Star,
                title = stringResource(R.string.appearance_custom_system_colors_title),
                summary = if (systemAvailable) {
                    stringResource(R.string.appearance_custom_system_colors_summary)
                } else {
                    null
                },
                enabled = systemAvailable,
                switchChecked = options.customUseSystemColors && systemAvailable,
                onSwitchChange = onUseSystemColorsChange,
                badgeShape = badgeShapeFor(1),
                tone = badgeToneFor(1),
            ),
        ),
    )
    if (!systemAvailable) {
        TonalCard {
            Text(
                text = stringResource(R.string.appearance_custom_system_colors_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else if (!controlsEnabled) {
        TonalCard {
            Text(
                text = stringResource(R.string.appearance_custom_system_colors_active),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    FilledTonalButton(
        onClick = onRandomSeed,
        enabled = controlsEnabled,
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
private fun colorStyleLabel(style: CustomColorStyle): String = stringResource(
    when (style) {
        CustomColorStyle.PASTEL -> R.string.appearance_custom_color_style_pastel
        CustomColorStyle.BOLD -> R.string.appearance_custom_color_style_bold
        CustomColorStyle.VIBRANT -> R.string.appearance_custom_color_style_vibrant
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
