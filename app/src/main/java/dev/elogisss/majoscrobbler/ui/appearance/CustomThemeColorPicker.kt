package dev.elogisss.majoscrobbler.ui.appearance

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.CustomSeedChoices
import dev.elogisss.majoscrobbler.appearance.CustomThemeEngine
import dev.elogisss.majoscrobbler.appearance.CustomThemeSpec
import dev.elogisss.majoscrobbler.appearance.barFractionFromSeed
import dev.elogisss.majoscrobbler.appearance.hueFromBarFraction
import dev.elogisss.majoscrobbler.appearance.seedWithHue
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import kotlin.math.roundToInt

/** Contenido visual del submenú anidado Selector de color; la animación vive en el editor. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CustomColorPickerContent(
    options: AppearanceOptions,
    isDark: Boolean,
    controlsEnabled: Boolean,
    systemColorsAvailable: Boolean,
    bottomInset: Dp,
    onBack: () -> Unit,
    onSeedPreview: (Int) -> Unit,
    onSeedChange: (Int) -> Unit,
    onUseSystemColorsChange: (Boolean) -> Unit,
    onRandomSeed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, top = 24.dp, end = 24.dp),
        ) {
            PageHeader(
                title = stringResource(R.string.appearance_custom_color_picker_title),
                onBack = onBack,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 24.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionLabel(
                text = stringResource(R.string.appearance_custom_base_color_title),
                startPadding = 0.dp,
            )
            HueBar(
                options = options,
                enabled = controlsEnabled,
                onSeedPreview = onSeedPreview,
                onSeedChange = onSeedChange,
            )
            if (!systemColorsAvailable) {
                TonalCard {
                    Text(
                        text = stringResource(R.string.appearance_custom_system_colors_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SeedGrid(
                options = options,
                isDark = isDark,
                enabled = controlsEnabled,
                onSeedChange = onSeedChange,
            )
            ListGroup(
                entries = listOf(
                    ListGroupEntry(
                        icon = Icons.Filled.AutoAwesome,
                        title = stringResource(R.string.appearance_custom_system_colors_title),
                        summary = if (systemColorsAvailable) {
                            stringResource(R.string.appearance_custom_system_colors_summary)
                        } else {
                            stringResource(R.string.appearance_custom_system_colors_unavailable)
                        },
                        enabled = systemColorsAvailable,
                        switchChecked = options.customUseSystemColors,
                        onSwitchChange = onUseSystemColorsChange,
                        badgeShape = badgeShapeFor(0),
                        tone = badgeToneFor(0),
                    ),
                ),
            )
            FilledTonalButton(
                onClick = onRandomSeed,
                enabled = controlsEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ButtonDefaults.MinHeight)
                    .then(if (controlsEnabled) Modifier else Modifier.disabledControl(false)),
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
            ) {
                Text(
                    text = stringResource(R.string.appearance_custom_random),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                )
            }
            if (options.customUseSystemColors && systemColorsAvailable) {
                TonalCard {
                    Text(
                        text = stringResource(R.string.appearance_custom_system_colors_active),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun HueBar(
    options: AppearanceOptions,
    enabled: Boolean,
    onSeedPreview: (Int) -> Unit,
    onSeedChange: (Int) -> Unit,
) {
    val currentOnSeedChange by rememberUpdatedState(onSeedChange)
    val currentOnSeedPreview by rememberUpdatedState(onSeedPreview)
    val currentBaseSeed by rememberUpdatedState(options.customColorArgb)
    var dragSeed by remember { mutableStateOf<Int?>(null) }
    val displayedSeed = dragSeed ?: options.customColorArgb
    val fraction = barFractionFromSeed(displayedSeed)
    val barFraction = fraction.coerceIn(0f, 1f)
    val hueStops = remember {
        listOf(
            Color.hsl(0f, 0.9f, 0.55f),
            Color.hsl(60f, 0.9f, 0.55f),
            Color.hsl(120f, 0.9f, 0.55f),
            Color.hsl(180f, 0.9f, 0.55f),
            Color.hsl(240f, 0.9f, 0.55f),
            Color.hsl(300f, 0.9f, 0.55f),
            Color.hsl(360f, 0.9f, 0.55f),
        )
    }
    val hueDescription = stringResource(R.string.appearance_custom_hue_bar_description)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(barFraction, 0f..1f)
                contentDescription = hueDescription
            }
            .then(if (enabled) Modifier else Modifier.disabledControl(false))
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    fun seedForX(x: Float): Int =
                        seedWithHue(currentBaseSeed, hueFromBarFraction(x / width))

                    var latest = seedForX(down.position.x)
                    dragSeed = latest
                    currentOnSeedPreview(latest)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        latest = seedForX(change.position.x)
                        dragSeed = latest
                        currentOnSeedPreview(latest)
                        change.consume()
                    }
                    currentOnSeedChange(latest)
                    dragSeed = null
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
private fun SeedGrid(
    options: AppearanceOptions,
    isDark: Boolean,
    enabled: Boolean,
    onSeedChange: (Int) -> Unit,
) {
    val currentSeed = options.customColorArgb
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CustomSeedChoices.chunked(5).forEach { rowChoices ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowChoices.forEach { choice ->
                    val selected = isCustomSeedSelected(currentSeed, choice)
                    val scheme = remember(
                        choice,
                        options.customPaletteStyle,
                        options.customContrast,
                        options.customStyle,
                        isDark,
                    ) {
                        CustomThemeEngine.scheme(
                            CustomThemeSpec(
                                seedArgb = choice,
                                paletteStyle = options.customPaletteStyle,
                                contrast = options.customContrast,
                                colorStyle = options.customStyle,
                                isDark = isDark,
                            ),
                        )
                    }
                    val label = stringResource(
                        R.string.appearance_custom_seed_choice_description,
                        "#%06X".format(choice and 0xFFFFFF),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .aspectRatio(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .then(if (enabled) Modifier else Modifier.disabledControl(false))
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { onSeedChange(choice) },
                                enabled = enabled,
                            )
                            .semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(scheme.primary),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .fillMaxSize(0.52f)
                                .clip(MaterialTheme.shapes.medium)
                                .background(scheme.primaryContainer),
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = scheme.onPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
                repeat(5 - rowChoices.size) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
