package dev.elogisss.majoscrobbler.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.ui.BrandMark
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.ListRow
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PathPullToRefreshBox
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.listGroupShape
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import dev.elogisss.majoscrobbler.ui.viewer.formatScrobbleTime
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth

/**
 * Expressive plan (Historial):
 * - Formas: BrandMark en el estado vacío, insignias ShapedIconBadge con forma distinta por fila
 *   (badgeShapeFor) y filas agrupadas con esquinas grandes solo en los extremos (listGroupShape).
 * - Movimiento: pull-to-refresh, carga progresiva y borrado en curso con LoadingIndicator;
 *   háptico al borrar y al terminar el refresco.
 * - Componentes: PageHeader con refresco, una sola LazyColumn con cabecera, filtros, banners,
 *   etiqueta, filas y pie; búsqueda y ToggleButton conectado Artista/Título, ListRow con
 *   ShapedIconBadge, ButtonDefaults.shapes() y AlertDialog; sin botón de pendientes.
 * - Énfasis: BrandMark en vacío, título de canción, fecha labelSmall primaria y acciones
 *   destructivas en color de error; búsqueda con estado estable al escribir y hacer scroll.
 * - Ajustes: roles de color, tipografía y formas del tema; BrandMark usa primary; LazyColumn
 *   respeta LocalBottomBarInset e imePadding para que el teclado no tape los resultados.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onOpenTrack: (List<String>, String) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    viewModel: HistoryViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val visibleScrobbles = state.visibleScrobbles
    val haptics = rememberAppHaptics()
    val bottomInset = LocalBottomBarInset.current
    var pendingDelete by remember { mutableStateOf<Scrobble?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshAdminAvailability()
    }
    var refreshFromPull by remember { mutableStateOf(false) }
    var refreshFromUser by remember { mutableStateOf(false) }
    val startRefresh: (Boolean) -> Unit = { pull ->
        refreshFromPull = pull
        refreshFromUser = true
        viewModel.refresh()
    }
    LaunchedEffect(state.refreshing) {
        if (!state.refreshing && refreshFromUser) {
            haptics.light()
            refreshFromUser = false
            refreshFromPull = false
        }
    }

    val listState = rememberLazyListState()
    val hasRows = visibleScrobbles.isNotEmpty()
    LaunchedEffect(listState, hasRows) {
        if (!hasRows) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }
            .distinctUntilChanged()
            .collect { (lastVisible, total) ->
                if (total > 0 && lastVisible >= total - 3) {
                    viewModel.loadMore()
                }
            }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        color = Color.Transparent,
    ) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
            PathPullToRefreshBox(
                isRefreshing = state.refreshing && refreshFromPull,
                onRefresh = { startRefresh(true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = listState,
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
                            title = stringResource(R.string.history_title),
                            onRefresh = { startRefresh(false) },
                            refreshing = state.refreshing && refreshFromUser && !refreshFromPull,
                        )
                    }

                    item(key = "filters_label") {
                        Box(modifier = Modifier.padding(top = 14.dp)) {
                            SectionLabel(stringResource(R.string.history_section_filters))
                        }
                    }

                    item(key = "filters") {
                        Box(modifier = Modifier.padding(top = 14.dp)) {
                            TonalCard {
                                OutlinedTextField(
                                    value = state.searchQuery,
                                    onValueChange = viewModel::onSearchQueryChange,
                                    label = { Text(stringResource(R.string.history_search_label)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = null,
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                val searchFields = HistorySearchField.entries
                                OptionToggleGroup(
                                    labels = searchFields.map { field ->
                                        stringResource(
                                            if (field == HistorySearchField.ARTIST) {
                                                R.string.history_search_artist
                                            } else {
                                                R.string.history_search_title
                                            },
                                        )
                                    },
                                    icons = listOf(
                                        Icons.Filled.Person,
                                        Icons.Filled.MusicNote,
                                    ),
                                    selectedIndex = searchFields.indexOf(state.searchField),
                                    onSelect = { index ->
                                        viewModel.onSearchFieldChange(searchFields[index])
                                    },
                                )
                                if (state.searching) {
                                    LinearWavyProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    if (state.offline) {
                        item(key = "offline") {
                            Box(modifier = Modifier.padding(top = 14.dp)) {
                                OfflineBanner(onRetry = { startRefresh(false) })
                            }
                        }
                    } else if (state.scrobbles.isNotEmpty() && state.error != null) {
                        item(key = "cached_error") {
                            Box(modifier = Modifier.padding(top = 14.dp)) {
                                OfflineBanner(
                                    onRetry = { startRefresh(false) },
                                    notice = stringResource(R.string.state_error_cached_notice),
                                )
                            }
                        }
                    }

                    if (state.scrobbles.isNotEmpty() && !state.adminAvailable) {
                        item(key = "admin_required") {
                            Box(modifier = Modifier.padding(top = 14.dp)) {
                                AdminRequiredBanner(onOpenSettings = onOpenSettings)
                            }
                        }
                    }
                    state.deleteMessage?.let { message ->
                        item(key = "delete_message") {
                            Box(modifier = Modifier.padding(top = 14.dp)) {
                                DeleteMessageBanner(
                                    message = message,
                                    onDismiss = viewModel::clearDeleteMessage,
                                )
                            }
                        }
                    }

                    item(key = "scrobbles_label") {
                        Box(modifier = Modifier.padding(top = 14.dp)) {
                            SectionLabel(stringResource(R.string.history_section_scrobbles))
                        }
                    }

                    when {
                        state.initialLoading && visibleScrobbles.isEmpty() && state.scrobbles.isEmpty() -> {
                            item(key = "loading") {
                                Box(modifier = Modifier.padding(top = 14.dp)) {
                                    ViewerLoading()
                                }
                            }
                        }

                        state.error != null && state.scrobbles.isEmpty() -> {
                            item(key = "error") {
                                Box(modifier = Modifier.padding(top = 14.dp)) {
                                    ViewerErrorState(
                                        error = state.error ?: ViewerError.Network,
                                        onRetry = { startRefresh(false) },
                                        onOpenSettings = onOpenSettings,
                                    )
                                }
                            }
                        }

                        visibleScrobbles.isEmpty() && !state.initialLoading && !state.searching && state.error == null -> {
                            item(key = "empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TonalCard {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            BrandMark(size = 64.dp)
                                            ViewerEmptyState(
                                                title = stringResource(
                                                    if (state.isSearchActive) {
                                                        R.string.history_search_empty_title
                                                    } else {
                                                        R.string.history_empty_title
                                                    },
                                                ),
                                                message = stringResource(
                                                    if (state.isSearchActive) {
                                                        R.string.history_search_empty_message
                                                    } else {
                                                        R.string.history_empty_message
                                                    },
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        state.initialLoading && visibleScrobbles.isEmpty() -> {
                            item(key = "loading") {
                                Box(modifier = Modifier.padding(top = 14.dp)) {
                                    ViewerLoading()
                                }
                            }
                        }

                        visibleScrobbles.isNotEmpty() -> {
                            itemsIndexed(
                                items = visibleScrobbles,
                                key = { _, scrobble -> scrobble.stableKey() },
                            ) { index, scrobble ->
                                ScrobbleRow(
                                    scrobble = scrobble,
                                    index = index,
                                    count = visibleScrobbles.size,
                                    deleteEnabled = state.adminAvailable && state.deletingTime == null,
                                    deleting = state.deletingTime == scrobble.time,
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                        placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                        fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                    ),
                                    onClick = {
                                        onOpenTrack(scrobble.track.artists, scrobble.track.title)
                                    },
                                    onDelete = { pendingDelete = scrobble },
                                )
                            }
                            item(key = "footer") {
                                HistoryFooter(
                                    loadingMore = state.loadingMore,
                                    endReached = state.endReached,
                                    loadMoreError = state.loadMoreError,
                                    onLoadMore = viewModel::loadMore,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { scrobble ->
        val title = scrobble.track.title.ifBlank { "—" }
        val artists = scrobble.track.artists.joinToString(", ").ifBlank { "—" }
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.history_delete_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.history_delete_confirm_message,
                        title,
                        artists,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        viewModel.deleteScrobble(scrobble)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.history_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.history_delete_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrobbleRow(
    scrobble: Scrobble,
    index: Int,
    count: Int,
    deleteEnabled: Boolean,
    deleting: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val time = formatScrobbleTime(scrobble.time)
    val artists = scrobble.track.artists.joinToString(", ")
    val album = scrobble.track.album?.albumtitle?.takeIf { it.isNotBlank() }
    val supporting = listOfNotNull(
        artists.takeIf { it.isNotBlank() },
        album,
    ).joinToString(" · ")
    ListRow(
        icon = Icons.Filled.PlayArrow,
        title = scrobble.track.title.ifBlank { "—" },
        summary = supporting.takeIf { it.isNotBlank() },
        shape = listGroupShape(index = index, count = count),
        badgeShape = badgeShapeFor(index),
        tone = badgeToneFor(index),
        onClick = onClick,
        modifier = modifier,
        trailing = {
            if (deleting) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                IconButton(
                    onClick = onDelete,
                    enabled = deleteEnabled,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.history_delete_action),
                    )
                }
            }
        },
        extra = if (time.isNotBlank()) {
            {
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        } else {
            null
        },
    )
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
                text = stringResource(R.string.history_admin_required),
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
private fun DeleteMessageBanner(
    message: DeleteScrobbleMessage,
    onDismiss: () -> Unit,
) {
    val isError = message !is DeleteScrobbleMessage.Deleted
    val text = when (message) {
        is DeleteScrobbleMessage.Deleted ->
            stringResource(R.string.history_delete_success, message.title.ifBlank { "—" })

        DeleteScrobbleMessage.NotConfigured ->
            stringResource(R.string.history_delete_not_configured)

        DeleteScrobbleMessage.AccessDenied ->
            stringResource(R.string.history_delete_access_denied)

        DeleteScrobbleMessage.ProxyAuthRequired ->
            stringResource(R.string.state_error_proxy_auth_message)

        DeleteScrobbleMessage.NetworkError ->
            stringResource(R.string.history_delete_network)

        is DeleteScrobbleMessage.ServerError -> if (message.statusCode == 500) {
            stringResource(R.string.history_delete_http_500_warning)
        } else {
            stringResource(R.string.history_delete_http_error, message.statusCode)
        }

        is DeleteScrobbleMessage.ApiError ->
            stringResource(R.string.history_delete_http_error, message.statusCode)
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
                    text = stringResource(R.string.history_delete_dismiss),
                    color = contentColor,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistoryFooter(
    loadingMore: Boolean,
    endReached: Boolean,
    loadMoreError: ViewerError?,
    onLoadMore: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            loadingMore -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LoadingIndicator(
                        modifier = Modifier.size(32.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.history_loading_more),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            loadMoreError != null -> {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.history_error_more),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                        )
                        FilledTonalButton(
                            onClick = onLoadMore,
                            shapes = ButtonDefaults.shapes(),
                            contentPadding = ButtonDefaults.contentPaddingFor(
                                ButtonDefaults.MinHeight,
                            ),
                            modifier = Modifier.height(ButtonDefaults.MinHeight),
                        ) {
                            Text(
                                text = stringResource(R.string.retry),
                                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                            )
                        }
                    }
                }
            }

            endReached -> {
                Text(
                    text = stringResource(R.string.history_end),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            else -> {
                FilledTonalButton(
                    onClick = onLoadMore,
                    modifier = Modifier.height(ButtonDefaults.MinHeight),
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
                ) {
                    Text(
                        text = stringResource(R.string.history_load_more),
                        style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                    )
                }
            }
        }
    }
}
