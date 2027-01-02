package dev.elogisss.majoscrobbler.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.metadata.MetadataProvider
import dev.elogisss.majoscrobbler.settings.ArtistSeparator
import dev.elogisss.majoscrobbler.settings.ArtistSeparators
import dev.elogisss.majoscrobbler.settings.METADATA_SOURCE_MALOJA
import dev.elogisss.majoscrobbler.settings.isEnabled
import dev.elogisss.majoscrobbler.settings.splitArtists
import dev.elogisss.majoscrobbler.ui.components.BrandLogo
import dev.elogisss.majoscrobbler.ui.components.BrandLogoBadge
import dev.elogisss.majoscrobbler.ui.components.BrandSectionLabel
import dev.elogisss.majoscrobbler.ui.components.ExpressiveAnimatedVisibility
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.brandLogo
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import dev.elogisss.majoscrobbler.ui.components.expressiveItemModifier
import dev.elogisss.majoscrobbler.ui.components.expressivePressScale
import dev.elogisss.majoscrobbler.ui.components.expressiveSpatialSpec
import dev.elogisss.majoscrobbler.ui.components.listGroupShape
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics

internal fun metadataProviderRequiresConfig(provider: MetadataProvider): Boolean =
    provider == MetadataProvider.LASTFM || provider == MetadataProvider.SPOTIFY

internal fun metadataSectionForProvider(provider: MetadataProvider): SettingsSection = when (provider) {
    MetadataProvider.LASTFM -> SettingsSection.METADATA_LASTFM
    MetadataProvider.SPOTIFY -> SettingsSection.METADATA_SPOTIFY
    MetadataProvider.MUSICBRAINZ,
    MetadataProvider.DEEZER,
    -> SettingsSection.METADATA
}

@Composable
internal fun metadataProviderLabel(provider: MetadataProvider): String = stringResource(
    when (provider) {
        MetadataProvider.MUSICBRAINZ -> R.string.settings_metadata_provider_musicbrainz
        MetadataProvider.LASTFM -> R.string.settings_metadata_provider_lastfm
        MetadataProvider.SPOTIFY -> R.string.settings_metadata_provider_spotify
        MetadataProvider.DEEZER -> R.string.settings_metadata_provider_deezer
    },
)

@Composable
internal fun metadataFallbackSummary(state: SettingsUiState): String {
    if (!state.metadataFallbackEnabled) return stringResource(R.string.settings_metadata_status_off)
    val enabled = state.metadataSourceOrder.filterNot { it in state.metadataDisabledSources }
    if (enabled.isEmpty()) return stringResource(R.string.settings_metadata_status_no_sources)
    val names = mutableListOf<String>()
    enabled.forEach { storage ->
        names += if (storage == METADATA_SOURCE_MALOJA) {
            stringResource(R.string.settings_metadata_primary_source_title)
        } else {
            metadataProviderLabel(MetadataProvider.fromStorage(storage))
        }
    }
    return stringResource(
        R.string.settings_metadata_status_active_sources,
        names.joinToString(" → "),
    )
}

private fun metadataProviderForStorage(storage: String): MetadataProvider? =
    if (storage == METADATA_SOURCE_MALOJA) null else MetadataProvider.fromStorage(storage)

@Composable
internal fun MetadataSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenConfig: (MetadataProvider) -> Unit,
) {
    val sources = metadataSourcesLayout(
        order = state.metadataSourceOrder,
        disabled = state.metadataDisabledSources,
        externalEnabled = state.metadataFallbackEnabled,
        hasLastfmKey = state.hasSavedLastfmApiKey,
        hasSpotifyCredentials = state.hasSavedSpotifyCredentials,
    )
    SectionLabel(stringResource(R.string.settings_metadata_covers_section))
    ExternalCoversCard(
        checked = state.metadataFallbackEnabled,
        malojaEnabled = METADATA_SOURCE_MALOJA !in state.metadataDisabledSources,
        onCheckedChange = viewModel::setMetadataFallbackEnabled,
    )
    DraggableMetadataSourcesList(
        rows = sources.rows,
        fullOrder = state.metadataSourceOrder,
        viewModel = viewModel,
        onOpenConfig = onOpenConfig,
    )
    ExpressiveAnimatedVisibility(visible = sources.missing.isNotEmpty()) {
        MissingSources(providers = sources.missing, onOpenConfig = onOpenConfig)
    }
    SectionLabel(stringResource(R.string.settings_artist_separators_section))
    ArtistSplitPreview(state.artistSeparators)
    ArtistSeparatorGrid(
        separators = state.artistSeparators,
        onChange = viewModel::setArtistSeparator,
    )
}

/** Interruptor maestro de los servicios de terceros; Maloja se controla en su propia fila. */
@Composable
private fun ExternalCoversCard(
    checked: Boolean,
    malojaEnabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .expressivePressScale(interaction)
            .clip(shape)
            .toggleable(
                value = checked,
                role = Role.Switch,
                interactionSource = interaction,
                indication = LocalIndication.current,
                onValueChange = onCheckedChange,
            ),
        shape = shape,
        color = if (checked) scheme.primaryContainer else scheme.surfaceContainer,
        contentColor = if (checked) scheme.onPrimaryContainer else scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(20.dp).expressiveContentSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_metadata_external_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(
                        when {
                            checked -> R.string.settings_metadata_external_on
                            malojaEnabled -> R.string.settings_metadata_external_off
                            else -> R.string.settings_metadata_external_off_no_images
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

/** Fuentes sin credenciales: accesos para añadirlas en lugar de filas desactivadas. */
@Composable
private fun MissingSources(
    providers: List<MetadataProvider>,
    onOpenConfig: (MetadataProvider) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 300.dp * fontScale) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            providers.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { provider ->
                        MissingSourceCard(
                            provider = provider,
                            onClick = { onOpenConfig(provider) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingSourceCard(
    provider: MetadataProvider,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.expressivePressScale(interaction),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        interactionSource = interaction,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BrandLogoBadge(
                logo = provider.brandLogo(),
                shape = badgeShapeFor(provider.ordinal),
                tone = badgeToneFor(provider.ordinal),
            )
            Column {
                Text(
                    text = metadataProviderLabel(provider),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(
                        if (provider == MetadataProvider.SPOTIFY) {
                            R.string.settings_metadata_add_credentials
                        } else {
                            R.string.settings_metadata_add_api_key
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** Ejemplo en vivo, dividido con la misma función que usa el resto de la app. */
@Composable
private fun ArtistSplitPreview(separators: ArtistSeparators) {
    val sample = stringResource(R.string.settings_artist_separators_sample)
    val artists = splitArtists(sample, separators)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(20.dp).expressiveContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = sample, style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                artists.forEach { artist ->
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            Text(
                text = pluralStringResource(
                    R.plurals.settings_artist_separators_result,
                    artists.size,
                    artists.size,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun ArtistSeparatorGrid(
    separators: ArtistSeparators,
    onChange: (ArtistSeparator, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArtistSeparator.entries.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { separator ->
                    ArtistSeparatorTile(
                        separator = separator,
                        checked = separators.isEnabled(separator),
                        onCheckedChange = { onChange(separator, it) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArtistSeparatorTile(
    separator: ArtistSeparator,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val base = MaterialTheme.shapes.large
    val accent = MaterialTheme.shapes.extraLarge
    // Cada botón activo agranda su esquina exterior dentro de la cuadrícula.
    val checkedShape = when (separator) {
        ArtistSeparator.COMMA -> base.copy(topStart = accent.topStart)
        ArtistSeparator.AMPERSAND -> base.copy(topEnd = accent.topEnd)
        ArtistSeparator.FEAT -> base.copy(bottomStart = accent.bottomStart)
        ArtistSeparator.CROSS -> base.copy(bottomEnd = accent.bottomEnd)
    }
    val stateText = stringResource(
        if (checked) R.string.settings_artist_separator_on else R.string.settings_artist_separator_off,
    )
    ToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier
            .heightIn(min = 112.dp)
            .semantics {
                role = Role.Switch
                stateDescription = stateText
            },
        shapes = ToggleButtonShapes(
            shape = base,
            pressedShape = MaterialTheme.shapes.small,
            checkedShape = checkedShape,
        ),
        colors = ToggleButtonDefaults.colors(
            containerColor = scheme.surfaceContainer,
            contentColor = scheme.onSurfaceVariant,
            checkedContainerColor = scheme.tertiaryContainer,
            checkedContentColor = scheme.onTertiaryContainer,
        ),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(artistSeparatorGlyph(separator)),
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.clearAndSetSemantics {},
            )
            Text(
                text = stringResource(
                    R.string.settings_artist_separator_label,
                    stringResource(artistSeparatorTitle(separator)),
                    stateText,
                ),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

private fun artistSeparatorTitle(separator: ArtistSeparator): Int = when (separator) {
    ArtistSeparator.COMMA -> R.string.settings_artist_separator_comma_title
    ArtistSeparator.AMPERSAND -> R.string.settings_artist_separator_ampersand_title
    ArtistSeparator.FEAT -> R.string.settings_artist_separator_feat_title
    ArtistSeparator.CROSS -> R.string.settings_artist_separator_cross_title
}

private fun artistSeparatorGlyph(separator: ArtistSeparator): Int = when (separator) {
    ArtistSeparator.COMMA -> R.string.settings_artist_separator_comma_glyph
    ArtistSeparator.AMPERSAND -> R.string.settings_artist_separator_ampersand_glyph
    ArtistSeparator.FEAT -> R.string.settings_artist_separator_feat_glyph
    ArtistSeparator.CROSS -> R.string.settings_artist_separator_cross_glyph
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DraggableMetadataSourcesList(
    rows: List<MetadataSourceRowState>,
    fullOrder: List<String>,
    viewModel: SettingsViewModel,
    onOpenConfig: (MetadataProvider) -> Unit,
) {
    val density = LocalDensity.current
    val rowHeight = 88.dp * density.fontScale.coerceAtLeast(1f)
    val rowHeightPx = with(density) { rowHeight.toPx() }
    val spacing = 2.dp
    val listHeight = rowHeight * rows.size + spacing * (rows.size - 1).coerceAtLeast(0)
    var draggingStorage by remember { mutableStateOf<String?>(null) }
    // El gesto de arrastre sobrevive a la recomposición: necesita las listas actuales.
    val currentRows by rememberUpdatedState(rows)
    val currentOrder by rememberUpdatedState(fullOrder)

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .height(listHeight),
        verticalArrangement = Arrangement.spacedBy(spacing),
        userScrollEnabled = false,
    ) {
        itemsIndexed(
            items = rows,
            key = { _, row -> row.storage },
        ) { index, row ->
            val storage = row.storage
            val provider = metadataProviderForStorage(storage)
            MetadataSourceRow(
                provider = provider,
                storage = storage,
                index = index,
                count = rows.size,
                row = row,
                rowHeight = rowHeight,
                rowHeightPx = rowHeightPx,
                dragging = draggingStorage == storage,
                onDragStateChange = { dragging ->
                    draggingStorage = if (dragging) storage else null
                },
                onToggle = { checked ->
                    viewModel.setMetadataSourceEnabled(storage, checked)
                },
                onOpenConfig = if (provider != null && metadataProviderRequiresConfig(provider)) {
                    { onOpenConfig(provider) }
                } else {
                    null
                },
                onMove = { offset ->
                    val full = metadataMoveOffset(currentOrder, currentRows, storage, offset)
                    viewModel.moveMetadataSource(storage, full)
                },
                modifier = Modifier.then(expressiveItemModifier()),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MetadataSourceRow(
    storage: String,
    provider: MetadataProvider?,
    index: Int,
    count: Int,
    row: MetadataSourceRowState,
    rowHeight: Dp,
    rowHeightPx: Float,
    dragging: Boolean,
    onDragStateChange: (Boolean) -> Unit,
    onToggle: (Boolean) -> Unit,
    onOpenConfig: (() -> Unit)?,
    onMove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val enabled = row.enabled
    val status = stringResource(
        when (row.role) {
            MetadataSourceRole.FIRST -> R.string.settings_metadata_role_first
            MetadataSourceRole.FALLBACK -> R.string.settings_metadata_role_fallback
            MetadataSourceRole.PAUSED -> R.string.settings_metadata_role_paused
            MetadataSourceRole.DISABLED -> R.string.settings_metadata_source_disabled_summary
        },
    )
    val shape = listGroupShape(index = index, count = count)
    val container = if (enabled) scheme.surfaceContainer else scheme.surfaceContainerLow
    val content = if (enabled) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.58f)
    val secondary = if (enabled) scheme.onSurfaceVariant else scheme.onSurfaceVariant.copy(alpha = 0.42f)
    val scale by animateFloatAsState(
        targetValue = if (dragging) 1.02f else 1f,
        animationSpec = expressiveSpatialSpec(),
        label = "metadataSourceScale",
    )
    var dragAccum by remember(storage) { mutableFloatStateOf(0f) }
    val haptics = rememberAppHaptics()
    val handleInteraction = remember { MutableInteractionSource() }
    val title = if (provider == null) {
        stringResource(R.string.settings_metadata_primary_source_title)
    } else {
        metadataProviderLabel(provider)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = shape,
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box {
                BrandLogoBadge(
                    logo = provider?.brandLogo() ?: BrandLogo.MALOJA,
                    shape = badgeShapeFor(index),
                    tone = badgeToneFor(index),
                    enabled = row.position != null,
                )
                row.position?.let { position ->
                    Surface(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        shape = CircleShape,
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                    ) {
                        Text(
                            text = position.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onOpenConfig != null) {
                IconButton(
                    onClick = onOpenConfig,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(
                            R.string.settings_metadata_configure,
                            title,
                        ),
                        tint = if (enabled) scheme.onSurfaceVariant else secondary,
                    )
                }
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(scheme.surfaceContainerHigh)
                    .clickable(
                        interactionSource = handleInteraction,
                        indication = null,
                        onClick = {},
                    )
                    .pointerInput(storage, rowHeightPx) {
                        detectDragGestures(
                            onDragStart = {
                                dragAccum = 0f
                                onDragStateChange(true)
                            },
                            onDragEnd = {
                                dragAccum = 0f
                                onDragStateChange(false)
                            },
                            onDragCancel = {
                                dragAccum = 0f
                                onDragStateChange(false)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragAccum += dragAmount.y
                                val threshold = rowHeightPx * 0.55f
                                if (dragAccum > threshold) {
                                    onMove(1)
                                    dragAccum = 0f
                                    haptics.light()
                                } else if (dragAccum < -threshold) {
                                    onMove(-1)
                                    dragAccum = 0f
                                    haptics.light()
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.DragHandle,
                    contentDescription = stringResource(R.string.settings_metadata_drag_handle),
                    tint = if (enabled) scheme.onSurfaceVariant else secondary,
                )
            }
        }
    }
}

@Composable
internal fun MetadataProviderConfigContent(
    provider: MetadataProvider,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    when (provider) {
        MetadataProvider.LASTFM -> {
            BrandSectionLabel(
                logo = BrandLogo.LASTFM,
                text = stringResource(R.string.settings_metadata_lastfm_section),
            )
            TonalCard {
                OutlinedTextField(
                    value = state.lastfmApiKeyInput,
                    onValueChange = viewModel::onLastfmApiKeyChange,
                    label = { Text(stringResource(R.string.settings_metadata_lastfm_key_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = viewModel::saveLastfmApiKey,
                        enabled = state.lastfmApiKeyInput.isNotBlank(),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
                        modifier = Modifier.height(ButtonDefaults.MinHeight),
                    ) {
                        Text(stringResource(R.string.settings_metadata_save_key))
                    }
                    if (state.hasSavedLastfmApiKey) {
                        TextButton(
                            onClick = viewModel::clearLastfmApiKey,
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(stringResource(R.string.settings_metadata_clear_key))
                        }
                    }
                }
            }
            if (state.lastfmKeySavedNotice) {
                SettingsInfoCard(text = stringResource(R.string.settings_metadata_key_saved_notice))
            } else if (state.lastfmKeyError) {
                SettingsInfoCard(
                    text = stringResource(R.string.settings_metadata_key_save_error),
                    tone = SettingsInfoTone.WARNING,
                )
            }
        }

        MetadataProvider.SPOTIFY -> {
            BrandSectionLabel(
                logo = BrandLogo.SPOTIFY,
                text = stringResource(R.string.settings_metadata_spotify_section),
            )
            SettingsInfoCard(text = stringResource(R.string.settings_metadata_spotify_guide))
            TonalCard {
                OutlinedTextField(
                    value = state.spotifyClientIdInput,
                    onValueChange = viewModel::onSpotifyClientIdChange,
                    label = { Text(stringResource(R.string.settings_metadata_spotify_client_id)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.spotifyClientSecretInput,
                    onValueChange = viewModel::onSpotifyClientSecretChange,
                    label = { Text(stringResource(R.string.settings_metadata_spotify_client_secret)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = viewModel::saveSpotifyCredentials,
                        enabled = state.spotifyClientIdInput.isNotBlank() &&
                            (state.spotifyClientSecretInput.isNotBlank() ||
                                state.hasSavedSpotifyCredentials),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
                        modifier = Modifier.height(ButtonDefaults.MinHeight),
                    ) {
                        Text(stringResource(R.string.settings_metadata_save_key))
                    }
                    if (state.hasSavedSpotifyCredentials) {
                        TextButton(
                            onClick = viewModel::clearSpotifyCredentials,
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(stringResource(R.string.settings_metadata_clear_key))
                        }
                    }
                }
            }
            if (state.spotifyCredentialsSavedNotice) {
                SettingsInfoCard(
                    text = stringResource(R.string.settings_metadata_spotify_saved_notice),
                )
            } else if (state.spotifyCredentialsError) {
                SettingsInfoCard(
                    text = stringResource(R.string.settings_metadata_spotify_save_error),
                    tone = SettingsInfoTone.WARNING,
                )
            }
        }

        MetadataProvider.MUSICBRAINZ,
        MetadataProvider.DEEZER,
        -> Unit
    }
}
