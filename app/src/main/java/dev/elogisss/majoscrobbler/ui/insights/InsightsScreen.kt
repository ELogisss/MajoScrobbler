package dev.elogisss.majoscrobbler.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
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
import dev.elogisss.majoscrobbler.ui.components.ActiveFilterChip
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import dev.elogisss.majoscrobbler.ui.components.HeaderIconAction
import dev.elogisss.majoscrobbler.ui.components.LabeledPeriodDropdown
import dev.elogisss.majoscrobbler.ui.components.ListRow
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PathPullToRefreshBox
import dev.elogisss.majoscrobbler.ui.components.PeriodDropdown
import dev.elogisss.majoscrobbler.ui.components.PeriodOption
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.ShapedBadge
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.contentColor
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
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.ReportMode
import dev.elogisss.majoscrobbler.viewer.ReportStep

/**
 * Expressive plan (Insights):
 * - Formas: filas unidas con listGroupShape, TonalCard y estados vacíos con MaterialShapes.
 * - Movimiento: PathPullToRefreshBox, animación de filas con motionScheme, barras onduladas
 *   proporcionales y háptico al terminar un refresco manual.
 * - Componentes: PageHeader con volver, refresco y cambio Pulse/Rendimiento como icono,
 *   TonalCard con tres PeriodDropdown compactos en fila, OptionToggleGroup para
 *   Asociados/Exclusivos o Juntos/Separados solo con artista, ListRow y estados del viewer.
 * - Énfasis: conteo en titleLarge primary, rango de Rendimiento en titleLarge teñido por tier
 *   y etiqueta de periodo en titleMedium.
 * - Ajustes: solo tokens de color/tipografía/formas del tema, fondo transparente,
 *   LocalBottomBarInset, CenteredMaxWidth y textos en strings.xml.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    kind: InsightsKind,
    onBack: () -> Unit,
    onSwitchKind: (EntityFilter?, InsightsParams) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    onClearFilter: (InsightsParams) -> Unit = {},
    viewModel: InsightsViewModel = viewModel(
        key = "insights-${kind.name}",
        factory = InsightsViewModel.factory(kind),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val section = state.section
    val rows = section.data.orEmpty()
    val bottomInset = LocalBottomBarInset.current
    val listState = rememberLazyListState()
    val guarded = state.kind == InsightsKind.PERFORMANCE && state.filter == null
    val refreshController = rememberUserRefreshController(
        isRefreshing = state.refreshing,
        resetKey = state.kind,
    )
    val startRefresh: (Boolean) -> Unit = { pull ->
        if (!guarded) {
            refreshController.start(pull)
            viewModel.refresh()
        }
    }

    val title = stringResource(
        when (state.kind) {
            InsightsKind.PULSE -> R.string.insights_title_pulse
            InsightsKind.PERFORMANCE -> R.string.insights_title_performance
        },
    )
    val switchLabel = stringResource(
        when (state.kind) {
            InsightsKind.PULSE -> R.string.insights_switch_performance
            InsightsKind.PERFORMANCE -> R.string.insights_switch_pulse
        },
    )
    val switchIcon = when (state.kind) {
        InsightsKind.PULSE -> Icons.Filled.Star
        InsightsKind.PERFORMANCE -> Icons.Filled.Speed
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
                                    title = title,
                                    onBack = onBack,
                                    onRefresh = { startRefresh(false) },
                                    refreshing = state.refreshing &&
                                        refreshController.headerRefreshing,
                                    refreshEnabled = !guarded,
                                    titleStyle = MaterialTheme.typography.titleMedium,
                                    titleMaxLines = 1,
                                    actions = if (showInsightsKindSwitch(state.filter)) {
                                        {
                                            HeaderIconAction(
                                                icon = switchIcon,
                                                contentDescription = switchLabel,
                                                onClick = {
                                                    onSwitchKind(state.filter, state.params)
                                                },
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                )

                                state.filter?.let { filter ->
                                    ActiveFilterChip(
                                        filter = filter,
                                        onClear = if (state.kind == InsightsKind.PULSE) {
                                            { onClearFilter(state.params) }
                                        } else {
                                            null
                                        },
                                    )
                                }

                                TonalCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Bottom,
                                    ) {
                                        LabeledPeriodDropdown(
                                            label = stringResource(R.string.insights_range_label),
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
                                                        icon = insightsChartPeriodIcon(period),
                                                    )
                                                },
                                                selected = state.params.range,
                                                onSelect = viewModel::selectRange,
                                                modifier = Modifier.fillMaxWidth(),
                                                compact = true,
                                                contentDescription = stringResource(
                                                    R.string.insights_range_label,
                                                ),
                                            )
                                        }
                                        LabeledPeriodDropdown(
                                            label = stringResource(R.string.insights_step_label),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            PeriodDropdown(
                                                options = ReportStep.entries.map { step ->
                                                    PeriodOption(
                                                        value = step,
                                                        label = InsightsStepLabels(step),
                                                        icon = insightsReportStepIcon(step),
                                                    )
                                                },
                                                selected = state.params.step,
                                                onSelect = viewModel::selectStep,
                                                modifier = Modifier.fillMaxWidth(),
                                                compact = true,
                                                contentDescription = stringResource(
                                                    R.string.insights_step_label,
                                                ),
                                            )
                                        }
                                    }
                                    LabeledPeriodDropdown(
                                        label = stringResource(R.string.insights_mode_label),
                                    ) {
                                        PeriodDropdown(
                                            options = ReportMode.entries.map { mode ->
                                                PeriodOption(
                                                    value = mode,
                                                    label = InsightsModeLabels(mode),
                                                    icon = insightsReportModeIcon(mode),
                                                )
                                            },
                                            selected = state.params.mode,
                                            onSelect = viewModel::selectMode,
                                            compact = true,
                                            contentDescription = stringResource(
                                                R.string.insights_mode_label,
                                            ),
                                        )
                                    }

                                    if (state.filter is EntityFilter.Artist) {
                                        when (state.kind) {
                                            InsightsKind.PULSE -> OptionToggleGroup(
                                                labels = listOf(
                                                    stringResource(R.string.insights_associated),
                                                    stringResource(R.string.insights_exclusive),
                                                ),
                                                selectedIndex = insightsAssociatedSelectedIndex(
                                                    state.params.associated,
                                                ),
                                                onSelect = { index ->
                                                    viewModel.setAssociated(
                                                        insightsAssociatedFromSelection(index),
                                                    )
                                                },
                                            )

                                            InsightsKind.PERFORMANCE -> OptionToggleGroup(
                                                labels = listOf(
                                                    stringResource(R.string.insights_combined),
                                                    stringResource(R.string.insights_separate),
                                                ),
                                                selectedIndex = if (state.params.separate) 1 else 0,
                                                onSelect = { index ->
                                                    viewModel.setSeparate(index == 1)
                                                },
                                            )
                                        }
                                    }
                                }

                                if (!guarded) {
                                    if (section.offline) {
                                        OfflineBanner(onRetry = { startRefresh(false) })
                                    } else if (section.data != null && section.error != null) {
                                        OfflineBanner(
                                            onRetry = { startRefresh(false) },
                                            notice = stringResource(
                                                R.string.state_error_cached_notice,
                                            ),
                                        )
                                    }
                                }
                            }
                        }

                        when {
                            guarded -> item(key = "no_entity") {
                                ViewerEmptyState(
                                    title = stringResource(R.string.insights_no_entity_title),
                                    message = stringResource(R.string.insights_no_entity_message),
                                    modifier = Modifier
                                        .then(expressiveItemModifier())
                                        .padding(top = 14.dp),
                                )
                            }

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
                                    title = stringResource(R.string.insights_empty_title),
                                    modifier = Modifier
                                        .then(expressiveItemModifier())
                                        .padding(top = 14.dp),
                                )
                            }

                            rows.isNotEmpty() -> {
                                item(key = "rows_top_gap") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(expressiveItemModifier())
                                            .expressiveContentSize()
                                            .padding(top = 14.dp, bottom = 8.dp),
                                    ) {
                                        SectionLabel(
                                            stringResource(
                                                if (state.kind == InsightsKind.PULSE) {
                                                    R.string.insights_section_pulse_rows
                                                } else {
                                                    R.string.insights_section_performance_rows
                                                },
                                            ),
                                        )
                                    }
                                }
                                itemsIndexed(
                                    items = rows,
                                    key = { index, row ->
                                        "${state.kind.name}:${row.label}:${row.rank}:$index"
                                    },
                                ) { index, row ->
                                    val badgeShape = badgeShapeFor(index)
                                    val tier = row.tier
                                    val tierColor = when (tier) {
                                        RankTier.GOLD -> MaterialTheme.colorScheme.primary
                                        RankTier.SILVER -> MaterialTheme.colorScheme.secondary
                                        RankTier.BRONZE -> MaterialTheme.colorScheme.tertiary
                                        RankTier.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    val rowTint = if (state.kind == InsightsKind.PULSE) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        tierColor
                                    }
                                    val trailingText = when (state.kind) {
                                        InsightsKind.PULSE -> row.count.toString()
                                        InsightsKind.PERFORMANCE -> row.rank
                                            ?.let { stringResource(R.string.charts_rank, it) }
                                            ?: stringResource(R.string.insights_na)
                                    }
                                    ListRow(
                                        icon = null,
                                        title = row.label.ifBlank { "—" },
                                        summary = stringResource(
                                            if (state.kind == InsightsKind.PULSE) {
                                                R.string.insights_pulse_row_summary
                                            } else {
                                                R.string.insights_performance_row_summary
                                            },
                                        ),
                                        shape = listGroupShape(index = index, count = rows.size),
                                        badgeShape = badgeShape,
                                        tone = badgeToneFor(index),
                                        onClick = null,
                                        leading = if (state.kind == InsightsKind.PULSE) {
                                            {
                                                ShapedIconBadge(
                                                    icon = insightsReportStepIcon(state.params.step),
                                                    shape = badgeShape,
                                                    tone = badgeToneFor(index),
                                                )
                                            }
                                        } else {
                                            {
                                                ShapedBadge(
                                                    shape = badgeShape,
                                                    tone = badgeToneFor(index),
                                                ) {
                                                    Text(
                                                        text = row.rank?.toString() ?: "—",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = badgeToneFor(index).contentColor(),
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = MaterialTheme.motionScheme
                                                .defaultEffectsSpec(),
                                            placementSpec = MaterialTheme.motionScheme
                                                .defaultSpatialSpec(),
                                            fadeOutSpec = MaterialTheme.motionScheme
                                                .defaultEffectsSpec(),
                                        ),
                                        trailing = {
                                            Text(
                                                text = trailingText,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = rowTint,
                                            )
                                        },
                                        extra = {
                                            LinearWavyProgressIndicator(
                                                progress = {
                                                    row.barFraction.coerceIn(0f, 1f)
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 4.dp),
                                                color = rowTint,
                                                trackColor = MaterialTheme.colorScheme
                                                    .surfaceVariant,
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
private fun InsightsStepLabels(step: ReportStep): String = stringResource(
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
private fun InsightsModeLabels(mode: ReportMode): String = stringResource(
    when (mode) {
        ReportMode.STANDARD -> R.string.top_history_mode_standard
        ReportMode.TRAILING -> R.string.top_history_mode_trailing
        ReportMode.LONG_TRAILING -> R.string.top_history_mode_long_trailing
        ReportMode.INERT -> R.string.top_history_mode_inert
        ReportMode.CUMULATIVE -> R.string.top_history_mode_cumulative
    },
)

private fun insightsChartPeriodIcon(period: ChartPeriod): ImageVector = when (period) {
    ChartPeriod.TODAY -> Icons.Filled.Today
    ChartPeriod.WEEK -> Icons.Filled.ViewWeek
    ChartPeriod.MONTH -> Icons.Filled.CalendarMonth
    ChartPeriod.YEAR -> Icons.Filled.DateRange
    ChartPeriod.ALL -> Icons.Filled.AllInclusive
}

private fun insightsReportStepIcon(step: ReportStep): ImageVector = when (step) {
    ReportStep.DAILY -> Icons.Filled.Today
    ReportStep.WEEKLY -> Icons.Filled.ViewWeek
    ReportStep.FORTNIGHTLY -> Icons.Filled.ViewWeek
    ReportStep.MONTHLY -> Icons.Filled.CalendarMonth
    ReportStep.QUARTERLY -> Icons.Filled.DateRange
    ReportStep.YEARLY -> Icons.Filled.DateRange
}

private fun insightsReportModeIcon(mode: ReportMode): ImageVector = when (mode) {
    ReportMode.STANDARD -> Icons.AutoMirrored.Filled.List
    ReportMode.TRAILING -> Icons.Filled.Autorenew
    ReportMode.LONG_TRAILING -> Icons.Filled.Autorenew
    ReportMode.INERT -> Icons.Filled.Pause
    ReportMode.CUMULATIVE -> Icons.Filled.DateRange
}

/** El cambio Pulse/Rendimiento solo está disponible cuando hay una entidad filtrada. */
internal fun showInsightsKindSwitch(filter: EntityFilter?): Boolean = filter != null

/** Opción seleccionada del grupo Asociados/Exclusivos (Asociados = índice 0). */
internal fun insightsAssociatedSelectedIndex(associated: Boolean): Int =
    if (associated) 0 else 1

/** Valor de `associated` al elegir una opción del grupo Asociados/Exclusivos. */
internal fun insightsAssociatedFromSelection(index: Int): Boolean = index == 0
