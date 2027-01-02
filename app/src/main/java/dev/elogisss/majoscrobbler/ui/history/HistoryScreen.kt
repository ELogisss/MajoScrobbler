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
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.ui.BrandMark
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.ActiveFilterBar
import dev.elogisss.majoscrobbler.ui.components.ConfirmDialog
import dev.elogisss.majoscrobbler.ui.components.EntityImageBadge
import dev.elogisss.majoscrobbler.ui.components.FilterSearchField
import dev.elogisss.majoscrobbler.ui.components.ListRow
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PathPullToRefreshBox
import dev.elogisss.majoscrobbler.ui.components.PeriodDropdown
import dev.elogisss.majoscrobbler.ui.components.PeriodOption
import dev.elogisss.majoscrobbler.ui.components.rememberUserRefreshController
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.SearchHeaderAction
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import dev.elogisss.majoscrobbler.ui.components.expressiveItemModifier
import dev.elogisss.majoscrobbler.ui.components.listGroupShape
import dev.elogisss.majoscrobbler.ui.components.rememberAppLocale
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import dev.elogisss.majoscrobbler.ui.viewer.formatScrobbleTime
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.HistoryPeriod
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Expressive plan (Historial):
 * - Formas: BrandMark en el estado vacío, insignias ShapedIconBadge con forma distinta por fila
 *   (badgeShapeFor), filas agrupadas con esquinas grandes solo en los extremos (listGroupShape) y
 *   botones de rango con IconButtonDefaults.shapes().
 * - Movimiento: pull-to-refresh, carga progresiva y borrado en curso con LoadingIndicator;
 *   barras onduladas (LinearWavyProgressIndicator) para búsqueda y conteo; animación de filas con
 *   motionScheme; háptico al borrar y al terminar el refresco.
 * - Componentes: PageHeader con refresco, una sola LazyColumn con cabecera, TonalCard de rango
 *   (OptionToggleGroup de periodos, FilledTonalIconButton 48dp anterior/siguiente, conteo y filtro
 *   activo con OptionToggleGroup Asociados/Exclusivos), búsqueda, banners, etiqueta, filas y pie;
 *   ListRow con ShapedIconBadge, ButtonDefaults.shapes() y AlertDialog; sin botón de pendientes.
 * - Énfasis: BrandMark en vacío, conteo en primary, título de canción, fecha labelSmall primaria y
 *   acciones destructivas en color de error; búsqueda con estado estable al escribir y hacer scroll.
 * - Ajustes: roles de color, tipografía y formas del tema; BrandMark usa primary; LazyColumn
 *   respeta LocalBottomBarInset e imePadding para que el teclado no tape los resultados.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onOpenTrack: (List<String>, String) -> Unit,
    onBack: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onOpenSearch: (() -> Unit)? = null,
    onFilterActiveChange: (Boolean) -> Unit = {},
    filterLocked: Boolean = false,
    viewModel: HistoryViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filterActive = state.filter != null
    LaunchedEffect(filterActive) { onFilterActiveChange(filterActive) }
    val searchAction: (@Composable () -> Unit)? = if (onOpenSearch != null) {
        { SearchHeaderAction(onClick = onOpenSearch) }
    } else {
        null
    }
    val appLocale = rememberAppLocale()
    val visibleScrobbles = state.visibleScrobbles
    val haptics = rememberAppHaptics()
    val bottomInset = LocalBottomBarInset.current
    var pendingDeleteKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showRangePicker by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshAdminAvailability()
    }
    val refreshController = rememberUserRefreshController(
        isRefreshing = state.refreshing,
        resetKey = state.range to state.filter,
    )
    val startRefresh: (Boolean) -> Unit = { pull ->
        refreshController.start(pull)
        viewModel.refresh()
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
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
                isRefreshing = state.refreshing && refreshController.fromPull,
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
                    overscrollEffect = null,
                ) {
                    item(key = "header") {
                        PageHeader(
                            title = stringResource(R.string.history_title),
                            onBack = onBack,
                            onRefresh = { startRefresh(false) },
                            refreshing = state.refreshing && refreshController.headerRefreshing,
                            actions = searchAction,
                        )
                    }

                    item(key = "range_filters") {
                        Box(modifier = Modifier.then(expressiveItemModifier()).padding(top = 14.dp)) {
                            TonalCard {
                                val periods = HistoryPeriod.entries
                                PeriodDropdown(
                                    options = periods.map { period ->
                                        PeriodOption(
                                            value = period,
                                            label = stringResource(historyPeriodLabelRes(period)),
                                            icon = historyPeriodIcon(period),
                                        )
                                    },
                                    selected = state.range.period,
                                    onSelect = viewModel::selectPeriod,
                                    contentDescription = stringResource(R.string.history_range_label),
                                )
                                if (state.range.period != HistoryPeriod.ALL) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        FilledTonalIconButton(
                                            onClick = viewModel::previousPeriod,
                                            modifier = Modifier.size(48.dp),
                                            shapes = IconButtonDefaults.shapes(),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ChevronLeft,
                                                contentDescription = stringResource(
                                                    R.string.history_range_previous,
                                                ),
                                            )
                                        }
                                        Surface(
                                            onClick = { showRangePicker = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .padding(horizontal = 4.dp),
                                            shape = MaterialTheme.shapes.large,
                                            color = Color.Transparent,
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxSize(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                            ) {
                                                Text(
                                                    text = historyRangeLabel(state.range, appLocale),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                Icon(
                                                    imageVector = Icons.Filled.ArrowDropDown,
                                                    contentDescription = stringResource(
                                                        R.string.history_picker_change,
                                                    ),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            }
                                        }
                                        FilledTonalIconButton(
                                            onClick = viewModel::nextPeriod,
                                            modifier = Modifier.size(48.dp),
                                            shapes = IconButtonDefaults.shapes(),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ChevronRight,
                                                contentDescription = stringResource(
                                                    R.string.history_range_next,
                                                ),
                                            )
                                        }
                                    }
                                }
                                if (state.filterLoading && !state.fromCache) {
                                    LinearWavyProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    item(key = "filters") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(expressiveItemModifier())
                                .expressiveContentSize()
                                .padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (filterLocked) {
                                state.filter?.let { filter ->
                                    ActiveFilterBar(
                                        filter = filter,
                                        onClear = null,
                                    )
                                }
                            } else {
                                FilterSearchField(
                                    query = state.searchQuery,
                                    onQueryChange = viewModel::onSearchQueryChange,
                                    filter = state.filter,
                                    onClearFilter = viewModel::clearFilter,
                                    onSelectSuggestion = { filter ->
                                        viewModel.applyFilter(filter)
                                        coroutineScope.launch { listState.scrollToItem(0) }
                                    },
                                    searchSection = state.searchSection,
                                    placeholder = stringResource(R.string.history_search_label),
                                    suggestionImages = state.suggestionImages,
                                    onRetry = { viewModel.onSearchQueryChange(state.searchQuery) },
                                )
                            }
                            if (state.filter is EntityFilter.Artist) {
                                OptionToggleGroup(
                                    labels = listOf(
                                        stringResource(R.string.history_filter_associated),
                                        stringResource(R.string.history_filter_exclusive),
                                    ),
                                    selectedIndex = if (state.associated) 0 else 1,
                                    onSelect = { index ->
                                        viewModel.setAssociated(index == 0)
                                    },
                                )
                            }
                        }
                    }

                    if (state.offline) {
                        item(key = "offline") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(expressiveItemModifier())
                                    .padding(top = 14.dp),
                            ) {
                                OfflineBanner(onRetry = { startRefresh(false) })
                            }
                        }
                    } else if (state.scrobbles.isNotEmpty() && state.error != null) {
                        item(key = "cached_error") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(expressiveItemModifier())
                                    .padding(top = 14.dp),
                            ) {
                                OfflineBanner(
                                    onRetry = { startRefresh(false) },
                                    notice = stringResource(R.string.state_error_cached_notice),
                                )
                            }
                        }
                    }

                    if (state.scrobbles.isNotEmpty() && !state.adminAvailable) {
                        item(key = "admin_required") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(expressiveItemModifier())
                                    .padding(top = 14.dp),
                            ) {
                                AdminRequiredBanner(onOpenSettings = onOpenSettings)
                            }
                        }
                    }
                    state.deleteMessage?.let { message ->
                        item(key = "delete_message") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(expressiveItemModifier())
                                    .padding(top = 14.dp),
                            ) {
                                DeleteMessageBanner(
                                    message = message,
                                    onDismiss = viewModel::clearDeleteMessage,
                                )
                            }
                        }
                    }
                    state.reparseMessage?.let { message ->
                        item(key = "reparse_message") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(expressiveItemModifier())
                                    .padding(top = 14.dp),
                            ) {
                                ReparseMessageBanner(
                                    message = message,
                                    onDismiss = viewModel::clearReparseMessage,
                                )
                            }
                        }
                    }

                    item(key = "scrobbles_label") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(expressiveItemModifier())
                                .padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(end = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                SectionLabel(stringResource(R.string.history_section_scrobbles))
                                val countText = when {
                                    state.totalCount != null -> pluralStringResource(
                                        R.plurals.history_scrobble_count,
                                        state.totalCount ?: 0,
                                        state.totalCount ?: 0,
                                    )

                                    !state.filterLoading -> stringResource(
                                        R.string.history_scrobble_count_unavailable,
                                    )

                                    else -> null
                                }
                                if (countText != null) {
                                    Text(
                                        text = countText,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            if (state.filterLoading && !state.fromCache) {
                                LinearWavyProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    when {
                        state.initialLoading && visibleScrobbles.isEmpty() && state.scrobbles.isEmpty() -> {
                            item(key = "loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(expressiveItemModifier())
                                        .padding(top = 14.dp),
                                ) {
                                    ViewerLoading()
                                }
                            }
                        }

                        state.error != null && state.scrobbles.isEmpty() -> {
                            item(key = "error") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(expressiveItemModifier())
                                        .padding(top = 14.dp),
                                ) {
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
                                        .then(expressiveItemModifier())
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
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(expressiveItemModifier())
                                        .padding(top = 14.dp),
                                ) {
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
                                    image = state.images[scrobble.track],
                                    index = index,
                                    count = visibleScrobbles.size,
                                    deleteEnabled = state.adminAvailable &&
                                        state.deletingTime == null &&
                                        state.reparsingTime == null,
                                    reparseEnabled = state.adminAvailable &&
                                        state.deletingTime == null &&
                                        state.reparsingTime == null,
                                    deleting = state.deletingTime == scrobble.time,
                                    reparsing = state.reparsingTime == scrobble.time,
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                        placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                        fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                    ),
                                    onClick = {
                                        onOpenTrack(scrobble.track.artists, scrobble.track.title)
                                    },
                                    onDelete = { pendingDeleteKey = scrobble.stableKey() },
                                    onReparse = { viewModel.reparseScrobble(scrobble) },
                                )
                            }
                            item(key = "footer") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(expressiveItemModifier()),
                                ) {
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
    }

    if (showRangePicker) {
        HistoryRangePickerDialog(
            current = state.range,
            onDismiss = { showRangePicker = false },
            onSelect = { range ->
                showRangePicker = false
                viewModel.selectRange(range)
            },
        )
    }

    val pendingDelete = pendingDeleteKey?.let { key ->
        state.scrobbles.firstOrNull { it.stableKey() == key }
            ?: visibleScrobbles.firstOrNull { it.stableKey() == key }
    }
    pendingDelete?.let { scrobble ->
        val title = scrobble.track.title.ifBlank { "—" }
        val artists = scrobble.track.artists.joinToString(", ").ifBlank { "—" }
        ConfirmDialog(
            onDismissRequest = { pendingDeleteKey = null },
            title = stringResource(R.string.history_delete_confirm_title),
            message = stringResource(
                R.string.history_delete_confirm_message,
                title,
                artists,
            ),
            confirmLabel = stringResource(R.string.history_delete_confirm),
            dismissLabel = stringResource(R.string.history_delete_cancel),
            onConfirm = {
                pendingDeleteKey = null
                viewModel.deleteScrobble(scrobble)
            },
            icon = Icons.Filled.Delete,
            destructive = true,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrobbleRow(
    scrobble: Scrobble,
    image: ImageResolution?,
    index: Int,
    count: Int,
    deleteEnabled: Boolean,
    reparseEnabled: Boolean,
    deleting: Boolean,
    reparsing: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onReparse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appLocale = rememberAppLocale()
    val time = formatScrobbleTime(scrobble.time, appLocale)
    val artists = scrobble.track.artists.joinToString(", ")
    val album = scrobble.track.album?.albumtitle?.takeIf { it.isNotBlank() }
    val supporting = listOfNotNull(
        artists.takeIf { it.isNotBlank() },
        album,
    ).joinToString(" · ")
    val coverShape = MaterialShapes.Cookie9Sided.toShape()
    ListRow(
        icon = null,
        title = scrobble.track.title.ifBlank { "—" },
        summary = supporting.takeIf { it.isNotBlank() },
        shape = listGroupShape(index = index, count = count),
        badgeShape = badgeShapeFor(index),
        tone = badgeToneFor(index),
        onClick = onClick,
        modifier = modifier,
        leading = {
            EntityImageBadge(
                resolution = image,
                hasImageId = true,
                contentDescription = scrobble.track.title,
                shape = coverShape,
                modifier = Modifier.size(48.dp),
                loadingSize = 20.dp,
                placeholder = {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                },
            )
        },
        trailing = {
            if (deleting || reparsing) {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onReparse,
                        enabled = reparseEnabled,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Autorenew,
                            contentDescription = stringResource(R.string.history_reparse_action),
                        )
                    }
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

private fun historyPeriodLabelRes(period: HistoryPeriod): Int = when (period) {
    HistoryPeriod.DAY -> R.string.history_period_today
    HistoryPeriod.WEEK -> R.string.history_period_week
    HistoryPeriod.MONTH -> R.string.history_period_month
    HistoryPeriod.YEAR -> R.string.history_period_year
    HistoryPeriod.ALL -> R.string.history_period_all
}

private fun historyPeriodIcon(period: HistoryPeriod): ImageVector = when (period) {
    HistoryPeriod.DAY -> Icons.Filled.Today
    HistoryPeriod.WEEK -> Icons.Filled.ViewWeek
    HistoryPeriod.MONTH -> Icons.Filled.CalendarMonth
    HistoryPeriod.YEAR -> Icons.Filled.DateRange
    HistoryPeriod.ALL -> Icons.Filled.AllInclusive
}

@Composable
private fun historyRangeLabel(range: HistoryRange, locale: Locale): String {
    val anchor = range.anchor
    return when (range.period) {
        HistoryPeriod.DAY -> anchor?.let {
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(locale)
                .format(it)
        }.orEmpty()

        HistoryPeriod.WEEK -> anchor?.let {
            val (year, week) = HistoryRange.weekNumber(it)
            stringResource(R.string.history_range_week, week, year)
        }.orEmpty()

        HistoryPeriod.MONTH -> anchor?.let {
            DateTimeFormatter.ofPattern("MMMM yyyy", locale).format(it)
        }.orEmpty()

        HistoryPeriod.YEAR -> anchor?.year?.toString().orEmpty()

        HistoryPeriod.ALL -> stringResource(R.string.history_period_all)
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
private fun ReparseMessageBanner(
    message: ReparseScrobbleMessage,
    onDismiss: () -> Unit,
) {
    val isError = message !is ReparseScrobbleMessage.Reparsed &&
        message !is ReparseScrobbleMessage.NoChange
    val text = when (message) {
        is ReparseScrobbleMessage.Reparsed ->
            stringResource(R.string.history_reparse_success, message.title.ifBlank { "—" })

        is ReparseScrobbleMessage.NoChange ->
            stringResource(R.string.history_reparse_no_change, message.title.ifBlank { "—" })

        ReparseScrobbleMessage.NotConfigured ->
            stringResource(R.string.history_delete_not_configured)

        ReparseScrobbleMessage.AccessDenied ->
            stringResource(R.string.history_delete_access_denied)

        ReparseScrobbleMessage.ProxyAuthRequired ->
            stringResource(R.string.state_error_proxy_auth_message)

        ReparseScrobbleMessage.NetworkError ->
            stringResource(R.string.history_delete_network)

        is ReparseScrobbleMessage.ServerError -> stringResource(
            R.string.history_delete_http_error,
            message.statusCode,
        )

        is ReparseScrobbleMessage.ApiError -> stringResource(
            R.string.history_delete_http_error,
            message.statusCode,
        )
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
                imageVector = if (isError) Icons.Filled.Info else Icons.Filled.Autorenew,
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
