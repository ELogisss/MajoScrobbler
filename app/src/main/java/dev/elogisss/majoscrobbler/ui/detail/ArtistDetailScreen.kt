package dev.elogisss.majoscrobbler.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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
import dev.elogisss.majoscrobbler.ui.components.EntityImageBadge
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.AppSnackbarEffect
import dev.elogisss.majoscrobbler.ui.components.AppSnackbarHost
import dev.elogisss.majoscrobbler.ui.components.PathPullToRefreshBox
import dev.elogisss.majoscrobbler.ui.components.rememberUserRefreshController
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.insights.InsightsKind
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import dev.elogisss.majoscrobbler.viewer.ChartEntity
import dev.elogisss.majoscrobbler.viewer.ChartsFilterRequest
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.HistoryFilterRequest
import dev.elogisss.majoscrobbler.viewer.ReportStep
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth

/**
 * Expressive plan (Artista):
 * - Formas: retrato y portadas de álbumes/canciones con MaterialShapes.Cookie9Sided, avatares
 *   asociados Cookie4Sided en ListGroup y botón con ButtonDefaults.shapes().
 * - Movimiento: fade de la imagen con defaultEffectsSpec, LoadingIndicator en carga y barras
 *   onduladas animadas (quietas si el sistema quita animaciones).
 * - Componentes: PageHeader, SectionLabel, TonalCard, ListGroup/ListRow, AlbumShowcaseRow,
 *   TopTracksRows, InsightsPair con OptionToggleGroup, RecentScrobblesSection y estados del viewer.
 * - Énfasis: nombre en displaySmall y cifras en headlineLarge sobre tarjetas tonales; Insights
 *   enseña 12 periodos con conteos/rankings teñidos por rol.
 * - Ajustes: roles del tema, fondo transparente, LocalBottomBarInset y offline con caché.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ArtistDetailScreen(
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    onOpenTrack: (List<String>, String) -> Unit = { _, _ -> },
    onOpenAlbum: (List<String>, String) -> Unit = { _, _ -> },
    onOpenChartsFiltered: (ChartsFilterRequest) -> Unit = {},
    onOpenHistoryFiltered: (HistoryFilterRequest) -> Unit = {},
    onOpenInsights: (InsightsKind, EntityFilter?, ReportStep?) -> Unit = { _, _, _ -> },
    viewModel: ArtistDetailViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val section = state.section
    val data = section.data
    val bottomInset = LocalBottomBarInset.current
    val avatarShape = MaterialShapes.Cookie4Sided.toShape()
    val refreshController = rememberUserRefreshController(isRefreshing = section.loading)
    val startRefresh: (Boolean) -> Unit = { pull ->
        refreshController.start(pull)
        viewModel.refresh()
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val adminMessage = state.adminMessage
    val adminMessageText = if (adminMessage == null) null else adminMessage.toText()
    AppSnackbarEffect(
        message = adminMessageText,
        hostState = snackbarHostState,
        onShown = viewModel::clearAdminMessage,
    )
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshAdminAvailability()
    }
    LaunchedEffect(state.mergeSucceeded) {
        if (state.mergeSucceeded) onBack()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        Box(modifier = Modifier.fillMaxSize()) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
        PathPullToRefreshBox(
            isRefreshing = section.loading && refreshController.fromPull,
            onRefresh = { startRefresh(true) },
            modifier = Modifier.fillMaxSize(),
        ) {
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
                title = stringResource(R.string.detail_artist_title),
                onBack = onBack,
                onRefresh = { startRefresh(false) },
                refreshing = section.loading && refreshController.headerRefreshing,
                refreshEnabled = !section.loading,
            )

            if (section.offline) {
                OfflineBanner(onRetry = { startRefresh(false) })
            } else if (data != null && section.error != null) {
                OfflineBanner(
                    onRetry = { startRefresh(false) },
                    notice = stringResource(R.string.state_error_cached_notice),
                )
            }

            when {
                section.loading && data == null -> TonalCard { ViewerLoading() }

                section.error != null && data == null -> TonalCard {
                    ViewerErrorState(
                        error = section.error ?: ViewerError.Network,
                        onRetry = { startRefresh(false) },
                        onOpenSettings = onOpenSettings,
                    )
                }

                data != null && data.artist.isBlank() -> TonalCard {
                    ViewerEmptyState(
                        title = stringResource(R.string.detail_artist_title),
                        message = stringResource(R.string.detail_artist_empty),
                    )
                }

                data != null -> {
                    val filter = EntityFilter.Artist(data.artist)
                    ViewerEntityImage(
                        image = state.image,
                        contentDescription = stringResource(R.string.detail_artist_image, data.artist),
                        placeholderIcon = Icons.Filled.Person,
                        modifier = Modifier.size(160.dp),
                        onRetry = viewModel::retryImage,
                    )
                    DetailEntityText(
                        text = data.artist,
                        style = MaterialTheme.typography.displaySmall,
                    )
                    if (data.replace != null) {
                        Text(
                            text = stringResource(R.string.detail_artist_replaced),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            onOpenChartsFiltered(detailChartsRequest(ChartEntity.ARTISTS))
                        },
                        onTopWeeksClick = {
                            onOpenInsights(InsightsKind.PERFORMANCE, filter, ReportStep.WEEKLY)
                        },
                    )
                    if (data.associated.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.detail_associated_artists))
                        ListGroup(
                            entries = data.associated.mapIndexed { index, associated ->
                                ListGroupEntry(
                                    icon = null,
                                    title = associated,
                                    onClick = { onOpenArtist(associated) },
                                    badgeShape = avatarShape,
                                    tone = badgeToneFor(index),
                                    leading = {
                                        EntityImageBadge(
                                            resolution = state.extras.relatedArtistImages[associated],
                                            hasImageId = true,
                                            contentDescription = associated,
                                            shape = avatarShape,
                                            modifier = Modifier.size(48.dp),
                                            placeholder = {
                                                Icon(
                                                    imageVector = Icons.Filled.Person,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            },
                                            onRetry = {
                                                viewModel.retryRelatedArtistImage(associated)
                                            },
                                        )
                                    },
                                )
                            },
                        )
                    }
                    DetailSectionHeader(
                        title = stringResource(R.string.detail_albums_title),
                        onClick = {
                            onOpenChartsFiltered(detailAlbumsChartsRequest(filter))
                        },
                    )
                    DetailSectionViewer(
                        section = state.extras.albums,
                        emptyTitle = stringResource(R.string.detail_albums_title),
                        emptyMessage = stringResource(R.string.detail_albums_empty),
                        onRetry = { startRefresh(false) },
                        isEmpty = { it.list.isEmpty() },
                        placeholderHeight = 240.dp,
                    ) { albums ->
                        AlbumShowcaseRow(
                            albums = albums.list,
                            onOpenAlbum = onOpenAlbum,
                            images = state.extras.albumImages,
                            onRetryAlbumImage = viewModel::retryAlbumImage,
                        )
                    }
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
                        onRetry = { startRefresh(false) },
                        isEmpty = { it.list.isEmpty() },
                        placeholderHeight = 360.dp,
                    ) { tracks ->
                        TopTracksRows(
                            tracks = tracks.list,
                            onOpenTrack = onOpenTrack,
                            images = state.extras.topTrackImages,
                            onRetryTrackImage = viewModel::retryTrackImage,
                            primaryArtist = data.artist,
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
                        onRetry = { startRefresh(false) },
                        onOpenPulseRange = { range ->
                            onOpenHistoryFiltered(
                                HistoryFilterRequest(range = range, filter = filter),
                            )
                        },
                    )
                    RecentScrobblesSection(
                        section = state.extras.lastScrobbles,
                        images = state.extras.recentImages,
                        onOpenTrack = onOpenTrack,
                        onOpenHistory = {
                            onOpenHistoryFiltered(detailHistoryFilterRequest(filter))
                        },
                        onRetry = { startRefresh(false) },
                    )
                    EntityAdminControls(
                        currentName = data.artist,
                        renameLabel = stringResource(R.string.detail_admin_rename_label),
                        mergeFields = listOf(
                            EntityMergeField(
                                label = stringResource(R.string.detail_merge_target_artist),
                                initialValue = "",
                            ),
                        ),
                        adminAvailable = state.adminAvailable,
                        busy = state.adminBusy,
                        onRename = viewModel::renameEntity,
                        onMerge = { values ->
                            viewModel.mergeEntity(values.firstOrNull().orEmpty())
                        },
                        onOpenSettings = onOpenSettings,
                        extraContent = {
                            ArtistAdminActions(state = state, viewModel = viewModel)
                        },
                    )
                }

                section.loading -> TonalCard { ViewerLoading() }
            }
        }
        }
        }
        AppSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        }
        }
}
