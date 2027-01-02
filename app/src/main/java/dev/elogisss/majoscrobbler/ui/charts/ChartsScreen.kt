package dev.elogisss.majoscrobbler.ui.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.BrandMark
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.ActiveFilterBar
import dev.elogisss.majoscrobbler.ui.components.EntityImageBadge
import dev.elogisss.majoscrobbler.ui.components.FilterSearchField
import dev.elogisss.majoscrobbler.ui.components.HeaderIconAction
import dev.elogisss.majoscrobbler.ui.components.ListRow
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PathPullToRefreshBox
import dev.elogisss.majoscrobbler.ui.components.PeriodDropdown
import dev.elogisss.majoscrobbler.ui.components.PeriodOption
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.SearchHeaderAction
import dev.elogisss.majoscrobbler.ui.components.rememberUserRefreshController
import dev.elogisss.majoscrobbler.ui.components.ShapedBadge
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.contentColor
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import dev.elogisss.majoscrobbler.ui.components.expressiveItemModifier
import dev.elogisss.majoscrobbler.ui.components.listGroupShape
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.OverlayUpdatingIndicator
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import dev.elogisss.majoscrobbler.viewer.ChartEntity
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ChartRow
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.TopHistoryEntity
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Expressive plan (Charts):
 * - Formas: BrandMark en el estado vacío, insignia Cookie4Sided y tarjetas con shapes del tema.
 * - Movimiento: estados de carga/actualización con LoadingIndicator sin ocultar los datos previos,
 *   PathPullToRefreshBox, barras onduladas y háptico al terminar el refresco.
 * - Componentes: PageHeader, OptionToggleGroup para entidad y Juntos/Separados, TonalCard con
 *   filtro activo y PeriodDropdown, ListGroup con ShapedBadge de ranking, TextButton para #1 y
 *   vacío con marca.
 * - Énfasis: logo teñido en el vacío, número de scrobbles y título grande frente a etiquetas pequeñas.
 * - Ajustes: tokens de color/tipografía/formas del tema; BrandMark usa primary (color dinámico).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChartsScreen(
    onOpenArtist: (String) -> Unit,
    onOpenTrack: (List<String>, String) -> Unit,
    onOpenAlbum: (List<String>, String) -> Unit,
    onOpenTopHistory: (ChartEntity) -> Unit = {},
    onOpenSettings: (() -> Unit)? = null,
    onOpenSearch: (() -> Unit)? = null,
    mini: Boolean = false,
    onBack: (() -> Unit)? = null,
    viewModel: ChartsViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val section = state.section
    val entityLabel = stringResource(
        when (state.entity) {
            ChartEntity.ARTISTS -> R.string.charts_entity_artists
            ChartEntity.ALBUMS -> R.string.charts_entity_albums
            ChartEntity.TRACKS -> R.string.charts_entity_tracks
        },
    )
    val searchAction: (@Composable () -> Unit)? = if (mini) {
        null
    } else {
        {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeaderIconAction(
                    icon = Icons.AutoMirrored.Filled.List,
                    contentDescription = stringResource(
                        R.string.charts_open_top_history,
                        entityLabel,
                    ),
                    onClick = { onOpenTopHistory(state.entity) },
                )
                if (onOpenSearch != null) {
                    SearchHeaderAction(onClick = onOpenSearch)
                }
            }
        }
    }
    val bottomInset = LocalBottomBarInset.current
    val refreshController = rememberUserRefreshController(
        isRefreshing = state.refreshing,
        resetKey = state.entity to state.period,
    )
    val startRefresh: (Boolean) -> Unit = { pull ->
        refreshController.start(pull)
        viewModel.refresh()
    }

    val maxScrobbles = state.allRows.maxOfOrNull { it.scrobbles }?.coerceAtLeast(1) ?: 1
    val visibleRows = state.visibleRows
    val rowCount = visibleRows.size
    val sectionSpacing = 14.dp
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val hasMore = state.hasMore
    LaunchedEffect(listState, rowCount > 0, hasMore, section.loading) {
        if (rowCount == 0 || !hasMore || section.loading) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }
            .distinctUntilChanged()
            .collect { (lastVisible, total) ->
                if (shouldAutoLoadMoreCharts(lastVisible, total, hasMore)) {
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
                Box(modifier = Modifier.fillMaxSize()) {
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
                    item(key = "top") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(expressiveItemModifier())
                                .expressiveContentSize(),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            PageHeader(
                                title = stringResource(R.string.charts_title),
                                onBack = if (mini) onBack else null,
                                onRefresh = { startRefresh(false) },
                                refreshing = state.refreshing && refreshController.headerRefreshing,
                                actions = searchAction,
                            )

                            if (!mini) {
                                TonalCard {
                                    OptionToggleGroup(
                                        labels = listOf(
                                            stringResource(R.string.charts_entity_artists),
                                            stringResource(R.string.charts_entity_albums),
                                            stringResource(R.string.charts_entity_tracks),
                                        ),
                                        icons = listOf(
                                            Icons.Filled.Person,
                                            Icons.Filled.Album,
                                            Icons.Filled.MusicNote,
                                        ),
                                        selectedIndex = state.entity.ordinal,
                                        onSelect = { index -> viewModel.selectEntity(ChartEntity.entries[index]) },
                                        compact = true,
                                    )
                                    if (state.entity == ChartEntity.ARTISTS) {
                                        OptionToggleGroup(
                                            labels = listOf(
                                                stringResource(R.string.charts_combined),
                                                stringResource(R.string.charts_separate),
                                            ),
                                            icons = listOf(
                                                Icons.Filled.Group,
                                                Icons.Filled.Person,
                                            ),
                                            selectedIndex = if (state.separate) 1 else 0,
                                            onSelect = { index -> viewModel.selectSeparate(index == 1) },
                                        )
                                    }
                                    PeriodDropdown(
                                        options = ChartPeriod.entries.map { period ->
                                            PeriodOption(
                                                value = period,
                                                label = stringResource(
                                                    when (period) {
                                                        ChartPeriod.TODAY -> R.string.charts_period_today
                                                        ChartPeriod.WEEK -> R.string.charts_period_week
                                                        ChartPeriod.MONTH -> R.string.charts_period_month
                                                        ChartPeriod.YEAR -> R.string.charts_period_year
                                                        ChartPeriod.ALL -> R.string.charts_period_all
                                                    },
                                                ),
                                                icon = when (period) {
                                                    ChartPeriod.TODAY -> Icons.Filled.Today
                                                    ChartPeriod.WEEK -> Icons.Filled.ViewWeek
                                                    ChartPeriod.MONTH -> Icons.Filled.CalendarMonth
                                                    ChartPeriod.YEAR -> Icons.Filled.DateRange
                                                    ChartPeriod.ALL -> Icons.Filled.AllInclusive
                                                },
                                            )
                                        },
                                        selected = state.period,
                                        onSelect = viewModel::selectPeriod,
                                    )
                                }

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
                                    placeholder = stringResource(R.string.charts_filter_placeholder),
                                    includeTrackSuggestions = false,
                                    showSuggestions = false,
                                    onRetry = { viewModel.onSearchQueryChange(state.searchQuery) },
                                )
                            } else {
                                state.filter?.let { filter ->
                                    ActiveFilterBar(
                                        filter = filter,
                                        onClear = null,
                                    )
                                }
                            }

                            if (section.offline) {
                                OfflineBanner(onRetry = { startRefresh(false) })
                            } else if (section.data != null && section.error != null) {
                                OfflineBanner(
                                    onRetry = { startRefresh(false) },
                                    notice = stringResource(R.string.state_error_cached_notice),
                                )
                            }
                        }
                    }

                    when {
                        section.loading && section.data == null -> item(key = "loading") {
                            Box(modifier = Modifier.then(expressiveItemModifier())) {
                                ViewerLoading(modifier = Modifier.padding(top = sectionSpacing))
                            }
                        }

                        section.error != null && section.data == null -> item(key = "error") {
                            Box(modifier = Modifier.then(expressiveItemModifier())) {
                                ViewerErrorState(
                                    error = section.error ?: dev.elogisss.majoscrobbler.viewer.ViewerError.Network,
                                    onRetry = { startRefresh(false) },
                                    onOpenSettings = onOpenSettings,
                                    modifier = Modifier.padding(top = sectionSpacing),
                                )
                            }
                        }

                        section.data != null && state.matchingRows.isEmpty() && !section.loading -> item(
                            key = "empty",
                        ) {
                            val hasRows = state.allRows.isNotEmpty()
                            TonalCard(
                                modifier = Modifier
                                    .then(expressiveItemModifier())
                                    .padding(top = sectionSpacing),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    BrandMark(size = 64.dp)
                                    ViewerEmptyState(
                                        title = stringResource(
                                            if (hasRows) {
                                                R.string.charts_filter_empty_title
                                            } else {
                                                R.string.charts_empty_title
                                            },
                                        ),
                                        message = stringResource(
                                            if (hasRows) {
                                                R.string.charts_filter_empty_message
                                            } else {
                                                R.string.charts_empty_message
                                            },
                                        ),
                                    )
                                }
                            }
                        }

                        state.matchingRows.isNotEmpty() -> {
                            item(key = "results_header") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(expressiveItemModifier())
                                        .expressiveContentSize()
                                        .padding(
                                            top = sectionSpacing,
                                            bottom = sectionSpacing,
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    SectionLabel(stringResource(R.string.charts_section_results))
                                    Text(
                                        text = stringResource(
                                            R.string.charts_showing,
                                            visibleRows.size,
                                            state.matchingRows.size,
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 16.dp),
                                    )
                                }
                            }
                            itemsIndexed(
                                items = visibleRows,
                                key = { index, row ->
                                    "${state.entity.name}:${row.entityId ?: -1}:${row.rank}:$index"
                                },
                            ) { index, row ->
                                val onClick: () -> Unit = when (state.entity) {
                                    ChartEntity.ARTISTS -> {
                                        { onOpenArtist(row.title) }
                                    }

                                    ChartEntity.ALBUMS -> {
                                        {
                                            onOpenAlbum(
                                                row.albumArtists.ifEmpty { row.artists },
                                                row.albumTitle ?: row.title,
                                            )
                                        }
                                    }

                                    ChartEntity.TRACKS -> {
                                        { onOpenTrack(row.artists, row.title) }
                                    }
                                }
                                val progress = (row.scrobbles.toFloat() / maxScrobbles.toFloat())
                                    .coerceIn(0f, 1f)
                                val badgeShape = badgeShapeFor(index)
                                val badgeTone = badgeToneFor(index)
                                val imageId = row.entityId?.takeIf { it > 0L }
                                val image = imageId?.let { state.images[it] }
                                LaunchedEffect(state.entity, imageId) {
                                    viewModel.requestImage(row)
                                }
                                ListRow(
                                    icon = null,
                                    title = row.title.ifBlank { "—" },
                                    summary = row.subtitle,
                                    shape = listGroupShape(index = index, count = rowCount),
                                    badgeShape = badgeShape,
                                    tone = badgeTone,
                                    onClick = onClick,
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                        placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                        fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                    ),
                                    leading = {
                                        EntityImageBadge(
                                            resolution = image,
                                            hasImageId = imageId != null,
                                            contentDescription = row.title,
                                            shape = badgeShape,
                                            modifier = Modifier.size(48.dp),
                                            placeholder = {
                                                ShapedBadge(
                                                    shape = badgeShape,
                                                    tone = badgeTone,
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.charts_rank, row.rank),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = badgeTone.contentColor(),
                                                    )
                                                }
                                            },
                                            onRetry = { viewModel.retryImage(row) },
                                        )
                                    },
                                    trailing = {
                                        Text(
                                            text = row.scrobbles.toString(),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    },
                                    extra = {
                                        LinearWavyProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier.fillMaxWidth(),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        )
                                    },
                                )
                            }
                            if (state.hasMore) {
                                item(key = "load_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(expressiveItemModifier())
                                            .padding(top = sectionSpacing),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Button(
                                            onClick = viewModel::loadMore,
                                            modifier = Modifier.height(
                                                ButtonDefaults.ExtraSmallContainerHeight,
                                            ),
                                            shapes = ButtonDefaults.shapes(),
                                            contentPadding = ButtonDefaults.contentPaddingFor(
                                                ButtonDefaults.ExtraSmallContainerHeight,
                                            ),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.charts_load_more),
                                                style = ButtonDefaults.textStyleFor(
                                                    ButtonDefaults.ExtraSmallContainerHeight,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        section.loading -> item(key = "loading_fallback") {
                            Box(modifier = Modifier.then(expressiveItemModifier())) {
                                ViewerLoading(modifier = Modifier.padding(top = sectionSpacing))
                            }
                        }
                    }
                }
                    OverlayUpdatingIndicator(
                        visible = section.loading &&
                            state.allRows.isNotEmpty() &&
                            !state.refreshing &&
                            !section.fromCache,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 16.dp, end = 24.dp),
                    )
                }
            }
        }
    }
}

internal fun ChartEntity.toTopHistoryEntity(): TopHistoryEntity = when (this) {
    ChartEntity.ARTISTS -> TopHistoryEntity.ARTISTS
    ChartEntity.TRACKS -> TopHistoryEntity.TRACKS
    ChartEntity.ALBUMS -> TopHistoryEntity.ALBUMS
}

