package dev.elogisss.majoscrobbler.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.metadata.MetadataProvider
import dev.elogisss.majoscrobbler.ui.components.BrandLogo
import dev.elogisss.majoscrobbler.ui.components.BrandLogoBadge
import dev.elogisss.majoscrobbler.ui.components.BrandSectionLabel
import dev.elogisss.majoscrobbler.ui.components.ExpressiveAnimatedVisibility
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.brandLogo
import dev.elogisss.majoscrobbler.ui.components.expressiveItemModifier
import dev.elogisss.majoscrobbler.ui.components.expressiveSpatialSpec
import dev.elogisss.majoscrobbler.ui.components.listGroupShape
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics
import androidx.compose.foundation.gestures.detectDragGestures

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
internal fun metadataSourceStatus(
    provider: MetadataProvider,
    state: SettingsUiState,
): String = stringResource(
    when {
        provider == MetadataProvider.LASTFM && !state.hasSavedLastfmApiKey ->
            R.string.settings_metadata_source_lastfm_missing
        provider == MetadataProvider.SPOTIFY && !state.hasSavedSpotifyCredentials ->
            R.string.settings_metadata_source_spotify_missing
        else -> R.string.settings_metadata_source_ready
    },
)

@Composable
internal fun metadataFallbackSummary(state: SettingsUiState): String {
    if (!state.metadataFallbackEnabled) return stringResource(R.string.settings_metadata_status_off)
    val enabled = state.metadataSourceOrder.filterNot { it in state.metadataDisabledSources }
    if (enabled.isEmpty()) return stringResource(R.string.settings_metadata_status_no_sources)
    val names = mutableListOf<String>()
    enabled.forEach { storage ->
        names += metadataProviderLabel(MetadataProvider.fromStorage(storage))
    }
    return stringResource(
        R.string.settings_metadata_status_active_sources,
        names.joinToString(" → "),
    )
}

private fun metadataRowHeight(provider: MetadataProvider?, fontScale: Float): Dp {
    val base = if (provider != null && metadataProviderRequiresConfig(provider)) 100.dp else 84.dp
    return base * fontScale.coerceAtLeast(1f)
}

@Composable
internal fun MetadataSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenConfig: (MetadataProvider) -> Unit,
) {
    SectionLabel(stringResource(R.string.settings_metadata_section))
    SettingsInfoCard(text = stringResource(R.string.settings_metadata_help))
    TonalCard {
        ListGroup(
            entries = listOf(
                ListGroupEntry(
                    icon = Icons.Filled.Settings,
                    title = stringResource(R.string.settings_metadata_enable_title),
                    summary = stringResource(R.string.settings_metadata_enable_summary),
                    badgeShape = badgeShapeFor(0),
                    tone = badgeToneFor(0),
                    switchChecked = state.metadataFallbackEnabled,
                    onSwitchChange = viewModel::setMetadataFallbackEnabled,
                ),
            ),
            firstTone = 1,
        )
    }

    ExpressiveAnimatedVisibility(visible = state.metadataFallbackEnabled) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionLabel(stringResource(R.string.settings_metadata_sources_section))
            DraggableMetadataSourcesList(
                state = state,
                viewModel = viewModel,
                onOpenConfig = onOpenConfig,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DraggableMetadataSourcesList(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenConfig: (MetadataProvider) -> Unit,
) {
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val rowHeights = state.metadataSourceOrder.map { storage ->
        metadataRowHeight(MetadataProvider.fromStorage(storage), fontScale)
    }
    val malojaHeight = metadataRowHeight(null, fontScale)
    val spacing = 2.dp
    val totalRows = state.metadataSourceOrder.size + 1
    val listHeight = malojaHeight +
        rowHeights.fold(0.dp) { total, height -> total + height } +
        spacing * (totalRows - 1)
    var draggingStorage by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .height(listHeight),
        verticalArrangement = Arrangement.spacedBy(spacing),
        userScrollEnabled = false,
    ) {
        item(key = "maloja_primary") {
            MalojaPrimaryRow(
                rowHeight = malojaHeight,
                shape = listGroupShape(index = 0, count = totalRows),
                modifier = Modifier.then(expressiveItemModifier()),
            )
        }
        itemsIndexed(
            items = state.metadataSourceOrder,
            key = { _, storage -> storage },
        ) { index, storage ->
            val provider = MetadataProvider.fromStorage(storage)
            val rowHeight = rowHeights[index]
            val rowHeightPx = with(density) { rowHeight.toPx() }
            val enabled = storage !in state.metadataDisabledSources
            MetadataSourceRow(
                provider = provider,
                index = index + 1,
                count = totalRows,
                priority = index + 1,
                enabled = enabled,
                status = metadataSourceStatus(provider, state),
                rowHeight = rowHeight,
                rowHeightPx = rowHeightPx,
                dragging = draggingStorage == storage,
                onDragStateChange = { dragging ->
                    draggingStorage = if (dragging) storage else null
                },
                onToggle = { checked ->
                    viewModel.setMetadataSourceEnabled(provider, checked)
                },
                onOpenConfig = if (metadataProviderRequiresConfig(provider)) {
                    { onOpenConfig(provider) }
                } else {
                    null
                },
                onMove = { offset -> viewModel.moveMetadataSource(provider, offset) },
                modifier = Modifier.then(expressiveItemModifier()),
            )
        }
    }
}

@Composable
private fun MalojaPrimaryRow(
    rowHeight: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BrandLogoBadge(
                logo = BrandLogo.MALOJA,
                shape = badgeShapeFor(0),
                tone = badgeToneFor(0),
                logoSize = 30.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_metadata_primary_source_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.settings_metadata_primary_source_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MetadataSourceRow(
    provider: MetadataProvider,
    index: Int,
    count: Int,
    priority: Int,
    enabled: Boolean,
    status: String,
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
    val shape = listGroupShape(index = index, count = count)
    val container = if (enabled) scheme.surfaceContainer else scheme.surfaceContainerLow
    val content = if (enabled) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.58f)
    val secondary = if (enabled) scheme.onSurfaceVariant else scheme.onSurfaceVariant.copy(alpha = 0.42f)
    val scale by animateFloatAsState(
        targetValue = if (dragging) 1.02f else 1f,
        animationSpec = expressiveSpatialSpec(),
        label = "metadataSourceScale",
    )
    var dragAccum by remember(provider.storageName) { mutableFloatStateOf(0f) }
    val haptics = rememberAppHaptics()
    val handleInteraction = remember { MutableInteractionSource() }
    val title = metadataProviderLabel(provider)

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
            BrandLogoBadge(
                logo = provider.brandLogo(),
                shape = badgeShapeFor(index),
                tone = badgeToneFor(index),
                enabled = enabled,
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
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
                }
                Text(
                    text = stringResource(
                        R.string.settings_metadata_priority_rank,
                        priority,
                        status,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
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
                    .pointerInput(provider.storageName, rowHeightPx) {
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
                Text(
                    text = stringResource(
                        if (state.hasSavedLastfmApiKey) {
                            R.string.settings_metadata_lastfm_key_saved
                        } else {
                            R.string.settings_metadata_lastfm_key_missing
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                Text(
                    text = stringResource(
                        if (state.hasSavedSpotifyCredentials) {
                            R.string.settings_metadata_spotify_saved
                        } else {
                            R.string.settings_metadata_spotify_missing
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
