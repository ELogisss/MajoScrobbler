package dev.elogisss.majoscrobbler.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.ChartTrack
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import dev.elogisss.majoscrobbler.ui.components.ConfirmDialog
import dev.elogisss.majoscrobbler.ui.components.ListRow
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PathPullToRefreshBox
import dev.elogisss.majoscrobbler.ui.components.SearchField
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.expressiveItemModifier
import dev.elogisss.majoscrobbler.ui.components.listGroupShape
import dev.elogisss.majoscrobbler.ui.components.rememberUserRefreshController
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading

/**
 * Expressive plan (Canciones sin álbum):
 * - Formas: filas ListRow con ShapedIconBadge/ListRow por índice y listGroupShape en extremos;
 *   TonalCard para selección, mensajes y estados; botones con ButtonDefaults.shapes().
 * - Movimiento: LoadingIndicator y LinearWavyProgressIndicator durante la cola de borrado;
 *   aparición de barra de selección/mensajes con expressiveItemModifier y TonalCard animada.
 * - Componentes: PageHeader, ListRow con pulsación larga, TonalCard, ButtonGroup conectado,
 *   ConfirmDialog para borrar y fusionar, Checkbox de selección y banners del viewer.
 * - Énfasis: resumen con Cookie12Sided, filtro, dos columnas desde 600 dp, selección en título medio y acciones
 *   destructivas con colores de error del tema.
 * - Ajustes: tokens del tema, fondo transparente, LocalBottomBarInset, strings.xml y sin
 *   animaciones fijas.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlbumlessTracksScreen(
    onBack: (() -> Unit)? = null,
    onOpenTrack: (List<String>, String) -> Unit = { _, _ -> },
    onOpenSettings: (() -> Unit)? = null,
    viewModel: AlbumlessTracksViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val section = state.section
    val tracks = section.data
    val bottomInset = LocalBottomBarInset.current
    val refreshController = rememberUserRefreshController(isRefreshing = section.loading)
    val selectionMode = state.selectedKeys.isNotEmpty()
    var pendingDelete by rememberSaveable { mutableStateOf(false) }
    var showMerge by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(tracks, query) {
        val needle = query.trim()
        tracks.orEmpty().filter { chart ->
            needle.isEmpty() ||
                chart.track.title.contains(needle, ignoreCase = true) ||
                chart.track.artists.any { it.contains(needle, ignoreCase = true) }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshAdminAvailability()
    }
    BackHandler(enabled = selectionMode) {
        if (!state.busy) viewModel.clearSelection()
    }
    val startRefresh: (Boolean) -> Unit = { pull ->
        if (!state.busy) {
            refreshController.start(pull)
            viewModel.refresh()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
            PathPullToRefreshBox(
                isRefreshing = section.loading && refreshController.fromPull,
                onRefresh = { startRefresh(true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val columns = if (maxWidth >= 600.dp) 2 else 1
                val rows = visible.chunked(columns)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 24.dp,
                        top = 24.dp,
                        end = 24.dp,
                        bottom = 24.dp + bottomInset,
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    item(key = "header") {
                        PageHeader(
                            title = stringResource(R.string.albumless_tracks_title),
                            onBack = onBack,
                            onRefresh = { startRefresh(false) },
                            refreshing = section.loading && refreshController.headerRefreshing,
                            refreshEnabled = !section.loading && !state.busy,
                        )
                    }

                    if (!tracks.isNullOrEmpty()) {
                        item(key = "summary") {
                            AlbumlessSummary(
                                count = state.count,
                                scrobbles = tracks.sumOf { it.scrobbles.toLong() },
                            )
                        }
                        item(key = "filter") {
                            SearchField(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = stringResource(R.string.albumless_redesign_filter),
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }

                    state.message?.let { message ->
                        item(key = "message") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(expressiveItemModifier())
                                    .padding(top = 8.dp),
                            ) {
                                AlbumlessMessageBanner(
                                    message = message,
                                    onDismiss = viewModel::clearMessage,
                                )
                            }
                        }
                    }

                    if (tracks != null && tracks.isNotEmpty() && !state.adminAvailable) {
                        item(key = "admin_required") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(expressiveItemModifier())
                                    .padding(top = 8.dp),
                            ) {
                                AdminRequiredBanner(onOpenSettings = onOpenSettings)
                            }
                        }
                    }

                    if (selectionMode) {
                        item(key = "selection") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(expressiveItemModifier())
                                    .padding(top = 8.dp, bottom = 8.dp),
                            ) {
                                AlbumlessSelectionCard(
                                    state = state,
                                    onClear = viewModel::clearSelection,
                                    onMerge = { showMerge = true },
                                    onDelete = { pendingDelete = true },
                                )
                            }
                        }
                    }

                    if (section.offline) {
                        item(key = "offline") {
                            OfflineBanner(onRetry = { startRefresh(false) })
                        }
                    }

                    when {
                        section.loading && tracks == null -> item(key = "loading") {
                            TonalCard { ViewerLoading() }
                        }

                        section.error != null && tracks == null -> item(key = "error") {
                            TonalCard {
                                ViewerErrorState(
                                    error = section.error,
                                    onRetry = { startRefresh(false) },
                                    onOpenSettings = onOpenSettings,
                                )
                            }
                        }

                        tracks != null && tracks.isEmpty() -> item(key = "empty") {
                            ViewerEmptyState(
                                title = stringResource(R.string.albumless_tracks_empty_title),
                            )
                        }

                        tracks != null && visible.isEmpty() -> item(key = "no_match") {
                            ViewerEmptyState(
                                title = stringResource(R.string.search_empty_title),
                                message = stringResource(R.string.manual_scrobble_search_empty),
                            )
                        }

                        tracks != null -> itemsIndexed(
                            items = rows,
                            key = { index, row -> "${albumlessTrackKey(row.first())}|$index" },
                        ) { rowIndex, row ->
                            Row(
                                modifier = Modifier
                                    .animateItem(
                                        fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                        placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                        fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                    )
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                row.forEachIndexed { column, track ->
                                    AlbumlessTrackRow(
                                        track = track,
                                        index = rowIndex * columns + column,
                                        row = rowIndex,
                                        rowCount = rows.size,
                                        selectionMode = selectionMode,
                                        selected = albumlessTrackKey(track) in state.selectedKeys,
                                        enabled = !state.busy,
                                        onClick = {
                                            if (selectionMode) {
                                                viewModel.toggleSelection(track)
                                            } else if (!state.busy) {
                                                onOpenTrack(track.track.artists, track.track.title)
                                            }
                                        },
                                        onLongClick = {
                                            if (!state.busy) viewModel.toggleSelection(track)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(columns - row.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    if (pendingDelete) {
        val count = state.selectedTracks.size
        ConfirmDialog(
            onDismissRequest = { pendingDelete = false },
            title = stringResource(R.string.albumless_delete_confirm_title),
            message = stringResource(R.string.albumless_delete_confirm_message, count),
            confirmLabel = stringResource(R.string.albumless_delete_confirm),
            dismissLabel = stringResource(R.string.detail_admin_cancel),
            onConfirm = {
                pendingDelete = false
                viewModel.deleteSelected()
            },
            icon = Icons.Filled.Delete,
            destructive = true,
        )
    }

    if (showMerge) {
        val first = state.selectedTracks.firstOrNull()
        if (first != null) {
            MergeTracksDialog(
                first = first,
                selectedCount = state.selectedTracks.size,
                onDismiss = { showMerge = false },
                onConfirm = { artists, title ->
                    showMerge = false
                    viewModel.mergeSelected(artists, title)
                },
            )
        } else {
            showMerge = false
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlbumlessSummary(count: Int, scrobbles: Long) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(
                        color = MaterialTheme.colorScheme.tertiary,
                        shape = MaterialShapes.Cookie12Sided.toShape(),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Album,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.size(32.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pluralStringResource(R.plurals.albumless_tracks_count, count, count),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
                Text(
                    text = stringResource(R.string.albumless_redesign_total, scrobbles),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlbumlessSelectionCard(
    state: AlbumlessTracksUiState,
    onClear: () -> Unit,
    onMerge: () -> Unit,
    onDelete: () -> Unit,
) {
    TonalCard {
        if (state.deleting) {
            val progress = state.deleteProgress
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LoadingIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (progress != null) {
                        Text(
                            text = stringResource(
                                R.string.albumless_delete_progress,
                                progress.currentIndex.coerceAtMost(progress.total),
                                progress.total,
                                progress.currentTitle,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        LinearWavyProgressIndicator(
                            progress = {
                                if (progress.total <= 0) {
                                    0f
                                } else {
                                    progress.currentIndex.toFloat() / progress.total.toFloat()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.albumless_selection_count,
                        state.selectedTracks.size,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalIconButton(
                    onClick = onClear,
                    enabled = !state.busy,
                    modifier = Modifier.size(48.dp),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.albumless_selection_clear),
                    )
                }
            }
            ButtonGroup(
                modifier = Modifier.fillMaxWidth(),
                overflowIndicator = { menuState ->
                    ButtonGroupDefaults.OverflowIndicator(menuState)
                },
                horizontalArrangement = Arrangement.spacedBy(
                    ButtonGroupDefaults.ConnectedSpaceBetween,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val groupScope = this
                customItem(
                    buttonGroupContent = {
                        FilledTonalButton(
                            onClick = onMerge,
                            enabled = !state.busy,
                            shapes = ButtonDefaults.shapes(),
                            modifier = with(groupScope) {
                                Modifier.weight(1f)
                            }.height(ButtonDefaults.MinHeight),
                            contentPadding = ButtonDefaults.contentPaddingFor(
                                ButtonDefaults.MinHeight,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.CallMerge,
                                contentDescription = null,
                                modifier = Modifier.size(
                                    ButtonDefaults.iconSizeFor(ButtonDefaults.MinHeight),
                                ),
                            )
                            Text(
                                text = stringResource(R.string.albumless_action_merge),
                                style = ButtonDefaults.textStyleFor(
                                    ButtonDefaults.MinHeight,
                                ),
                                modifier = Modifier.padding(
                                    start = ButtonDefaults.iconSpacingFor(
                                        ButtonDefaults.MinHeight,
                                    ),
                                ),
                            )
                        }
                    },
                    menuContent = { menuState ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.albumless_action_merge)) },
                            enabled = !state.busy,
                            onClick = {
                                onMerge()
                                menuState.dismiss()
                            },
                        )
                    },
                )
                customItem(
                    buttonGroupContent = {
                        FilledTonalButton(
                            onClick = onDelete,
                            enabled = !state.busy,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            shapes = ButtonDefaults.shapes(),
                            modifier = with(groupScope) {
                                Modifier.weight(1f)
                            }.height(ButtonDefaults.MinHeight),
                            contentPadding = ButtonDefaults.contentPaddingFor(
                                ButtonDefaults.MinHeight,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(
                                    ButtonDefaults.iconSizeFor(ButtonDefaults.MinHeight),
                                ),
                            )
                            Text(
                                text = stringResource(R.string.albumless_action_delete),
                                style = ButtonDefaults.textStyleFor(
                                    ButtonDefaults.MinHeight,
                                ),
                                modifier = Modifier.padding(
                                    start = ButtonDefaults.iconSpacingFor(
                                        ButtonDefaults.MinHeight,
                                    ),
                                ),
                            )
                        }
                    },
                    menuContent = { menuState ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.albumless_action_delete)) },
                            enabled = !state.busy,
                            onClick = {
                                onDelete()
                                menuState.dismiss()
                            },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun AlbumlessMessageBanner(
    message: AlbumlessActionMessage,
    onDismiss: () -> Unit,
) {
    val isError = when (message) {
        is AlbumlessActionMessage.Deleted -> message.failed > 0 || message.deleted == 0
        is AlbumlessActionMessage.Merged -> false
        else -> true
    }
    val text = when (message) {
        is AlbumlessActionMessage.Deleted -> if (message.failed == 0) {
            stringResource(R.string.albumless_delete_result, message.deleted)
        } else {
            stringResource(
                R.string.albumless_delete_result_partial,
                message.deleted,
                message.failed,
            )
        }

        is AlbumlessActionMessage.Merged ->
            stringResource(R.string.albumless_merge_result, message.mergedCount)

        AlbumlessActionMessage.InvalidTarget ->
            stringResource(R.string.detail_admin_invalid_target)

        AlbumlessActionMessage.SameTarget ->
            stringResource(R.string.detail_admin_same_target)

        AlbumlessActionMessage.NotConfigured ->
            stringResource(R.string.albumless_not_configured)

        AlbumlessActionMessage.AccessDenied ->
            stringResource(R.string.albumless_access_denied)

        AlbumlessActionMessage.ProxyAuthRequired ->
            stringResource(R.string.albumless_proxy_auth)

        AlbumlessActionMessage.NetworkError ->
            stringResource(R.string.albumless_network)

        is AlbumlessActionMessage.ServerError ->
            stringResource(R.string.albumless_http_error, message.statusCode)

        is AlbumlessActionMessage.ApiError ->
            stringResource(R.string.albumless_http_error, message.statusCode)
    }
    val containerColor = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (isError) Icons.Filled.Info else Icons.Filled.Check,
                contentDescription = null,
                tint = contentColor,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.detail_admin_dismiss),
                    color = contentColor,
                )
            }
        }
    }
}

@Composable
private fun AdminRequiredBanner(onOpenSettings: (() -> Unit)?) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                text = stringResource(R.string.albumless_admin_required),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f),
            )
            if (onOpenSettings != null) {
                TextButton(onClick = onOpenSettings) {
                    Text(
                        text = stringResource(R.string.state_error_open_settings),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun MergeTracksDialog(
    first: ChartTrack,
    selectedCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (List<String>, String) -> Unit,
) {
    val initialKey = "${albumlessTrackKey(first)}|${first.track.artists.joinToString(",")}"
    var artistsText by rememberSaveable(initialKey) {
        mutableStateOf(first.track.artists.joinToString("\n"))
    }
    var titleText by rememberSaveable(initialKey) {
        mutableStateOf(first.track.title)
    }
    ConfirmDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.albumless_merge_dialog_title),
        message = stringResource(R.string.albumless_merge_dialog_message) + "\n\n" +
            stringResource(R.string.albumless_merge_source_count, selectedCount),
        confirmLabel = stringResource(R.string.albumless_merge_confirm),
        dismissLabel = stringResource(R.string.detail_admin_cancel),
        onConfirm = {
            val artists = artistsText.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
            onConfirm(artists, titleText)
        },
        confirmEnabled = titleText.isNotBlank() &&
            artistsText.split('\n').any { it.isNotBlank() },
        icon = Icons.AutoMirrored.Filled.CallMerge,
        destructive = true,
        content = {
            OutlinedTextField(
                value = artistsText,
                onValueChange = { artistsText = it },
                label = { Text(stringResource(R.string.detail_merge_target_artists)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = { Text(stringResource(R.string.detail_merge_target_track)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlbumlessTrackRow(
    track: ChartTrack,
    index: Int,
    row: Int,
    rowCount: Int,
    selectionMode: Boolean,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val artists = track.track.artists.joinToString(", ").takeIf { it.isNotBlank() }
    ListRow(
        icon = Icons.Filled.MusicNote,
        title = track.track.title.ifBlank { "—" },
        summary = artists,
        shape = listGroupShape(index = row, count = rowCount),
        badgeShape = badgeShapeFor(index),
        tone = badgeToneFor(index),
        onClick = onClick,
        onLongClick = onLongClick,
        enabled = enabled,
        containerColor = if (selected) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            null
        },
        modifier = modifier,
        trailing = {
            if (selectionMode) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    enabled = enabled,
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        text = track.scrobbles.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        },
    )
}
