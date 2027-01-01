package dev.elogisss.majoscrobbler.ui.top

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import dev.elogisss.majoscrobbler.ui.components.LabeledPeriodDropdown
import dev.elogisss.majoscrobbler.ui.components.ListRow
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PathPullToRefreshBox
import dev.elogisss.majoscrobbler.ui.components.PeriodDropdown
import dev.elogisss.majoscrobbler.ui.components.PeriodOption
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import dev.elogisss.majoscrobbler.ui.components.expressiveItemModifier
import dev.elogisss.majoscrobbler.ui.components.listGroupShape
import dev.elogisss.majoscrobbler.ui.components.rememberUserRefreshController
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.OverlayUpdatingIndicator
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ReportMode
import dev.elogisss.majoscrobbler.viewer.ReportStep
import dev.elogisss.majoscrobbler.viewer.TopHistoryEntity

/**
 * Expressive plan (Históricos #1):
 * - Formas: filas unidas con listGroupShape, TonalCard y estados vacíos del tema.
 * - Movimiento: PathPullToRefreshBox, animación de filas con motionScheme, barras onduladas
 *   proporcionales y háptico al terminar un refresco manual.
 * - Componentes: PageHeader con volver y refresco, TonalCard con tres PeriodDropdown compactos
 *   en fila, OptionToggleGroup Juntos/Separados solo en artistas, ListRow, banners y estados
 *   de vacío/error/carga.
 * - Énfasis: conteo en titleLarge primary, etiqueta de periodo en labelMedium primary y título de
 *   entidad en titleMedium.
 * - Ajustes: tokens de color/tipografía/formas del tema, sin colores fijos, fondo transparente,
 *   LocalBottomBarInset y CenteredMaxWidth.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TopHistoryScreen(
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenTrack: (List<String>, String) -> Unit,
    onOpenAlbum: (List<String>, String) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    viewModel: TopHistoryViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val section = state.section
    val rows = section.data.orEmpty()
    val bottomInset = LocalBottomBarInset.current
    val listState = rememberLazyListState()
    val maxScrobbles = rows.maxOfOrNull { it.scrobbles }?.coerceAtLeast(1) ?: 1
    val refreshController = rememberUserRefreshController(
        isRefreshing = state.refreshing,
        resetKey = state.entity to state.params,
    )
    val startRefresh: (Boolean) -> Unit = { pull ->
        refreshController.start(pull)
        viewModel.refresh()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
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
                                    title = stringResource(R.string.top_history_title),
                                    onBack = onBack,
                                    onRefresh = { startRefresh(false) },
                                    refreshing = state.refreshing &&
                                        refreshController.headerRefreshing,
                                )

                                TonalCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Bottom,
                                    ) {
                                        LabeledPeriodDropdown(
                                            label = stringResource(
                                                R.string.top_history_range_label,
                                            ),
                                            modifier = Modifier.weight(1f),
                                        ) {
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
                                                        icon = chartPeriodIcon(period),
                                                    )
                                                },
                                                selected = state.params.range,
                                                onSelect = viewModel::selectRange,
                                                modifier = Modifier.fillMaxWidth(),
                                                compact = true,
                                                contentDescription = stringResource(
                                                    R.string.top_history_range_label,
                                                ),
                                            )
                                        }
                                        LabeledPeriodDropdown(
                                            label = stringResource(
                                                R.string.top_history_step_label,
                                            ),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            PeriodDropdown(
                                                options = ReportStep.entries.map { step ->
                                                    PeriodOption(
                                                        value = step,
                                                        label = TopHistoryStepLabels(step),
                                                        icon = reportStepIcon(step),
                                                    )
                                                },
                                                selected = state.params.step,
                                                onSelect = viewModel::selectStep,
                                                modifier = Modifier.fillMaxWidth(),
                                                compact = true,
                                                contentDescription = stringResource(
                                                    R.string.top_history_step_label,
                                                ),
                                            )
                                        }
                                    }
                                    LabeledPeriodDropdown(
                                        label = stringResource(
                                            R.string.top_history_mode_label,
                                        ),
                                    ) {
                                        PeriodDropdown(
                                            options = ReportMode.entries.map { mode ->
                                                PeriodOption(
                                                    value = mode,
                                                    label = TopHistoryModeLabels(mode),
                                                    icon = reportModeIcon(mode),
                                                )
                                            },
                                            selected = state.params.mode,
                                            onSelect = viewModel::selectMode,
                                            compact = true,
                                            contentDescription = stringResource(
                                                R.string.top_history_mode_label,
                                            ),
                                        )
                                    }

                                    if (state.entity == TopHistoryEntity.ARTISTS) {
                                        OptionToggleGroup(
                                            labels = listOf(
                                                stringResource(R.string.top_history_combined),
                                                stringResource(R.string.top_history_separate),
                                            ),
                                            selectedIndex = if (state.params.separate) 1 else 0,
                                            onSelect = { index -> viewModel.setSeparate(index == 1) },
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.charts_artist_grouping_help,
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 4.dp),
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
                                    ViewerLoading(modifier = Modifier.padding(top = 14.dp))
                                }
                            }

                            section.error != null && section.data == null -> item(key = "error") {
                                ViewerErrorState(
                                    error = section.error
                                        ?: dev.elogisss.majoscrobbler.viewer.ViewerError.Network,
                                    onRetry = { startRefresh(false) },
                                    onOpenSettings = onOpenSettings,
                                    modifier = Modifier
                                        .then(expressiveItemModifier())
                                        .padding(top = 14.dp),
                                )
                            }

                            section.data != null && rows.isEmpty() && !section.loading -> item(
                                key = "empty",
                            ) {
                                ViewerEmptyState(
                                    title = stringResource(R.string.top_history_empty_title),
                                    modifier = Modifier
                                        .then(expressiveItemModifier())
                                        .padding(top = 14.dp),
                                )
                            }

                            rows.isNotEmpty() -> {
                                item(key = "rows_top_gap") {
                                    Spacer(
                                        Modifier
                                            .then(expressiveItemModifier())
                                            .height(14.dp),
                                    )
                                }
                                itemsIndexed(
                                    items = rows,
                                    key = { index, row ->
                                        "${row.entity.name}:${row.periodLabel}:${row.title}:$index"
                                    },
                                ) { index, row ->
                                    val onClick: (() -> Unit)? = when (row.entity) {
                                        TopHistoryEntity.ARTISTS -> row.artist?.let { artist ->
                                            { onOpenArtist(artist) }
                                        }

                                        TopHistoryEntity.TRACKS -> row.track?.let { track ->
                                            { onOpenTrack(track.artists, track.title) }
                                        }

                                        TopHistoryEntity.ALBUMS -> row.album?.let { album ->
                                            { onOpenAlbum(album.artists, album.albumtitle) }
                                        }
                                    }
                                    val progress = (row.scrobbles.toFloat() / maxScrobbles.toFloat())
                                        .coerceIn(0f, 1f)
                                    ListRow(
                                        icon = null,
                                        title = row.title.ifBlank { "—" },
                                        summary = row.subtitle,
                                        shape = listGroupShape(index = index, count = rows.size),
                                        badgeShape = badgeShapeFor(index),
                                        onClick = onClick,
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                            placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                            fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                        ),
                                        trailing = {
                                            Text(
                                                text = row.scrobbles.toString(),
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        },
                                        extra = {
                                            Text(
                                                text = row.periodLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                            LinearWavyProgressIndicator(
                                                progress = { progress },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 4.dp),
                                                color = MaterialTheme.colorScheme.primary,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            )
                                        },
                                    )
                                }
                            }

                            section.loading -> item(key = "loading_fallback") {
                                Box(modifier = Modifier.then(expressiveItemModifier())) {
                                    ViewerLoading(modifier = Modifier.padding(top = 14.dp))
                                }
                            }
                        }
                    }

                    OverlayUpdatingIndicator(
                        visible = section.loading &&
                            rows.isNotEmpty() &&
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

@Composable
private fun TopHistoryStepLabels(step: ReportStep): String = stringResource(
    when (step) {
        ReportStep.DAILY -> R.string.top_history_step_daily
        ReportStep.WEEKLY -> R.string.top_history_step_weekly
        ReportStep.FORTNIGHTLY -> R.string.top_history_step_fortnightly
        ReportStep.MONTHLY -> R.string.top_history_step_monthly
        ReportStep.QUARTERLY -> R.string.top_history_step_quarterly
        ReportStep.YEARLY -> R.string.top_history_step_yearly
    },
)

@Composable
private fun TopHistoryModeLabels(mode: ReportMode): String = stringResource(
    when (mode) {
        ReportMode.STANDARD -> R.string.top_history_mode_standard
        ReportMode.TRAILING -> R.string.top_history_mode_trailing
        ReportMode.LONG_TRAILING -> R.string.top_history_mode_long_trailing
        ReportMode.INERT -> R.string.top_history_mode_inert
        ReportMode.CUMULATIVE -> R.string.top_history_mode_cumulative
    },
)

private fun chartPeriodIcon(period: ChartPeriod): ImageVector = when (period) {
    ChartPeriod.TODAY -> Icons.Filled.Today
    ChartPeriod.WEEK -> Icons.Filled.ViewWeek
    ChartPeriod.MONTH -> Icons.Filled.CalendarMonth
    ChartPeriod.YEAR -> Icons.Filled.DateRange
    ChartPeriod.ALL -> Icons.Filled.AllInclusive
}

private fun reportStepIcon(step: ReportStep): ImageVector = when (step) {
    ReportStep.DAILY -> Icons.Filled.Today
    ReportStep.WEEKLY -> Icons.Filled.ViewWeek
    ReportStep.FORTNIGHTLY -> Icons.Filled.ViewWeek
    ReportStep.MONTHLY -> Icons.Filled.CalendarMonth
    ReportStep.QUARTERLY -> Icons.Filled.DateRange
    ReportStep.YEARLY -> Icons.Filled.DateRange
}

private fun reportModeIcon(mode: ReportMode): ImageVector = when (mode) {
    ReportMode.STANDARD -> Icons.AutoMirrored.Filled.List
    ReportMode.TRAILING -> Icons.Filled.Autorenew
    ReportMode.LONG_TRAILING -> Icons.Filled.Autorenew
    ReportMode.INERT -> Icons.Filled.Pause
    ReportMode.CUMULATIVE -> Icons.Filled.DateRange
}
