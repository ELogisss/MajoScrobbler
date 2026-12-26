package dev.elogisss.majoscrobbler.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ChartEntity
import dev.elogisss.majoscrobbler.viewer.ChartsFilterRequest
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.HistoryFilterRequest
import dev.elogisss.majoscrobbler.viewer.ReportStep
import dev.elogisss.majoscrobbler.ui.insights.InsightsKind
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth

/**
 * Expressive plan (Álbum):
 * - Formas: portada y carátulas de canciones con MaterialShapes.Cookie9Sided, artistas
 *   Cookie4Sided en ListGroup y botón con ButtonDefaults.shapes().
 * - Movimiento: fade de imagen con defaultEffectsSpec, LoadingIndicator y barras onduladas
 *   animadas (quietas si el sistema quita animaciones).
 * - Componentes: PageHeader, SectionLabel, TonalCard, ListGroup/ListRow, TopTracksRows,
 *   InsightsPair con OptionToggleGroup, RecentScrobblesSection y estados del viewer.
 * - Énfasis: título displaySmall, estadísticas en headlineLarge con contenedores tonales y
 *   widgets de 12 periodos con conteos/rankings.
 * - Ajustes: tokens del tema, fondo transparente, LocalBottomBarInset y caché offline con aviso.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlbumDetailScreen(
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenCharts: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    onOpenTrack: (List<String>, String) -> Unit = { _, _ -> },
    onOpenChartsFiltered: (ChartsFilterRequest) -> Unit = {},
    onOpenHistoryFiltered: (HistoryFilterRequest) -> Unit = {},
    onOpenInsights: (InsightsKind, EntityFilter?, ReportStep?) -> Unit = { _, _, _ -> },
    viewModel: AlbumDetailViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val section = state.section
    val data = section.data
    val bottomInset = LocalBottomBarInset.current
    val avatarShape = MaterialShapes.Cookie4Sided.toShape()
    val emptyValue = stringResource(R.string.detail_position_none)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshAdminAvailability()
    }
    LaunchedEffect(state.mergeSucceeded) {
        if (state.mergeSucceeded) onBack()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 24.dp,
                    top = 24.dp,
                    end = 24.dp,
                    bottom = 24.dp + bottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DetailHeader(
                title = stringResource(R.string.detail_album_title),
                onBack = onBack,
                onRefresh = viewModel::refresh,
                refreshing = section.loading && section.data != null,
                refreshEnabled = !section.loading,
            )

            if (section.offline) {
                OfflineBanner(onRetry = viewModel::refresh)
            } else if (data != null && section.error != null) {
                OfflineBanner(
                    onRetry = viewModel::refresh,
                    notice = stringResource(R.string.state_error_cached_notice),
                )
            }

            when {
                section.loading && data == null -> TonalCard { ViewerLoading() }

                section.error != null && data == null -> TonalCard {
                    ViewerErrorState(
                        error = section.error ?: ViewerError.Network,
                        onRetry = viewModel::refresh,
                        onOpenSettings = onOpenSettings,
                    )
                }

                data != null && data.album.albumtitle.isBlank() -> TonalCard {
                    ViewerEmptyState(
                        title = stringResource(R.string.detail_album_title),
                        message = stringResource(R.string.detail_album_empty),
                    )
                }

                data != null -> {
                    val filter = EntityFilter.Album(
                        artists = data.album.artists,
                        title = data.album.albumtitle,
                    )
                    ViewerEntityImage(
                        image = state.image,
                        contentDescription = data.album.albumtitle,
                        placeholderIcon = Icons.Filled.Star,
                        modifier = Modifier.size(160.dp),
                        onRetry = viewModel::retryImage,
                    )
                    DetailEntityText(
                        text = data.album.albumtitle.ifBlank { emptyValue },
                        style = MaterialTheme.typography.displaySmall,
                    )
                    if (data.album.artists.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.detail_album_artists))
                        ListGroup(
                            entries = data.album.artists.mapIndexed { index, artist ->
                                ListGroupEntry(
                                    icon = Icons.Filled.Person,
                                    title = artist,
                                    onClick = { onOpenArtist(artist) },
                                    badgeShape = avatarShape,
                                    tone = badgeToneFor(index),
                                )
                            },
                        )
                    }
                    DetailStats(
                        scrobbles = data.scrobbles,
                        position = data.position,
                        topweeks = data.topweeks,
                        medals = data.medals,
                        onScrobblesClick = {
                            onOpenHistoryFiltered(detailHistoryFilterRequest(filter))
                        },
                        onPositionClick = {
                            onOpenChartsFiltered(ChartsFilterRequest(entity = ChartEntity.ALBUMS))
                        },
                        onTopWeeksClick = {
                            onOpenInsights(InsightsKind.PERFORMANCE, filter, ReportStep.WEEKLY)
                        },
                    )
                    DetailSectionHeader(
                        title = stringResource(R.string.detail_top_tracks_title),
                        onClick = {
                            onOpenChartsFiltered(detailTopTracksChartsRequest(filter))
                        },
                    )
                    DetailSectionViewer(
                        section = state.extras.topTracks,
                        emptyTitle = stringResource(R.string.detail_top_tracks_title),
                        emptyMessage = stringResource(R.string.detail_top_tracks_empty),
                        onRetry = viewModel::refresh,
                        isEmpty = { it.list.isEmpty() },
                    ) { tracks ->
                        TopTracksRows(
                            tracks = tracks.list,
                            onOpenTrack = onOpenTrack,
                            onOpenArtist = onOpenArtist,
                            images = state.extras.topTrackImages,
                            onRetryTrackImage = viewModel::retryTrackImage,
                        )
                    }
                    InsightsPair(
                        pulseSection = state.extras.pulse,
                        performanceSection = state.extras.performance,
                        period = state.extras.insightsPeriod,
                        onSelectPeriod = viewModel::selectInsightsPeriod,
                        onOpenPulse = {
                            onOpenInsights(
                                InsightsKind.PULSE,
                                filter,
                                state.extras.insightsPeriod.step,
                            )
                        },
                        onOpenPerformance = {
                            onOpenInsights(
                                InsightsKind.PERFORMANCE,
                                filter,
                                state.extras.insightsPeriod.step,
                            )
                        },
                        onRetry = viewModel::refresh,
                    )
                    RecentScrobblesSection(
                        section = state.extras.lastScrobbles,
                        onOpenTrack = onOpenTrack,
                        onOpenHistory = {
                            onOpenHistoryFiltered(detailHistoryFilterRequest(filter))
                        },
                        onRetry = viewModel::refresh,
                    )
                    Button(
                        onClick = onOpenCharts,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ButtonDefaults.LargeContainerHeight),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.LargeContainerHeight),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_view_charts),
                            style = ButtonDefaults.textStyleFor(ButtonDefaults.LargeContainerHeight),
                        )
                    }
                    EntityAdminControls(
                        currentName = data.album.albumtitle,
                        renameLabel = stringResource(R.string.detail_admin_rename_label),
                        mergeFields = listOf(
                            EntityMergeField(
                                label = stringResource(R.string.detail_merge_target_artists),
                                initialValue = DetailRoutes.formatArtistLines(data.album.artists),
                                singleLine = false,
                            ),
                            EntityMergeField(
                                label = stringResource(R.string.detail_merge_target_album),
                                initialValue = data.album.albumtitle,
                            ),
                        ),
                        adminAvailable = state.adminAvailable,
                        busy = state.adminBusy,
                        message = state.adminMessage,
                        onRename = viewModel::renameEntity,
                        onMerge = { values ->
                            viewModel.mergeEntity(
                                targetArtists = DetailRoutes.parseArtistLines(
                                    values.getOrElse(0) { "" },
                                ),
                                targetAlbumTitle = values.getOrElse(1) { "" },
                            )
                        },
                        onDismissMessage = viewModel::clearAdminMessage,
                        onOpenSettings = onOpenSettings,
                    )
                }

                section.loading -> TonalCard { ViewerLoading() }
            }
        }
    
        }}
}
