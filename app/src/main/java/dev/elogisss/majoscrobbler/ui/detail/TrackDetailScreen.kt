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
import androidx.compose.material.icons.filled.PlayArrow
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
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth

/**
 * Expressive plan (Canción):
 * - Formas: portada Cookie9Sided, artistas/álbum en ListGroup con insignias de MaterialShapes
 *   (Cookie4Sided para avatares de artistas) y botón con ButtonDefaults.shapes().
 * - Movimiento: fade de imagen con defaultEffectsSpec y LoadingIndicator.
 * - Componentes: PageHeader, SectionLabel, TonalCard, ListGroup/ListRow y estados del viewer.
 * - Énfasis: título displaySmall y cifras headlineLarge sobre contenedores tonales.
 * - Ajustes: tokens del tema y caché/offline con indicador; un 500 mantiene la copia previa.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TrackDetailScreen(
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (List<String>, String) -> Unit,
    onOpenCharts: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    viewModel: TrackDetailViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val section = state.section
    val data = section.data
    val bottomInset = LocalBottomBarInset.current
    val avatarShape = MaterialShapes.Cookie4Sided.toShape()
    val albumBadgeShape = badgeShapeFor(2)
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
                title = stringResource(R.string.detail_track_title),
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

                data != null && data.track.title.isBlank() -> TonalCard {
                    ViewerEmptyState(
                        title = stringResource(R.string.detail_track_title),
                        message = stringResource(R.string.detail_track_empty),
                    )
                }

                data != null -> {
                    ViewerEntityImage(
                        image = state.image,
                        contentDescription = data.track.title,
                        placeholderIcon = Icons.Filled.PlayArrow,
                        modifier = Modifier.size(160.dp),
                        onRetry = viewModel::retryImage,
                    )
                    DetailEntityText(
                        text = data.track.title.ifBlank { emptyValue },
                        style = MaterialTheme.typography.displaySmall,
                    )
                    if (data.track.artists.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.detail_track_artists))
                        ListGroup(
                            entries = data.track.artists.mapIndexed { index, artist ->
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
                    data.track.album?.takeIf { it.albumtitle.isNotBlank() }?.let { album ->
                        SectionLabel(stringResource(R.string.detail_album_section))
                        ListGroup(
                            entries = listOf(
                                ListGroupEntry(
                                    icon = Icons.Filled.Star,
                                    title = album.albumtitle,
                                    summary = stringResource(R.string.detail_open_album),
                                    onClick = { onOpenAlbum(album.artists, album.albumtitle) },
                                    badgeShape = albumBadgeShape,
                                    tone = badgeToneFor(2),
                                ),
                            ),
                        )
                    }
                    DetailStats(
                        scrobbles = data.scrobbles,
                        position = data.position,
                        topweeks = data.topweeks,
                        medals = data.medals,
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
                        currentName = data.track.title,
                        renameLabel = stringResource(R.string.detail_admin_rename_label),
                        mergeFields = listOf(
                            EntityMergeField(
                                label = stringResource(R.string.detail_merge_target_artists),
                                initialValue = data.track.artists.joinToString(", "),
                            ),
                            EntityMergeField(
                                label = stringResource(R.string.detail_merge_target_track),
                                initialValue = data.track.title,
                            ),
                        ),
                        adminAvailable = state.adminAvailable,
                        busy = state.adminBusy,
                        message = state.adminMessage,
                        onRename = viewModel::renameEntity,
                        onMerge = { values ->
                            viewModel.mergeEntity(
                                targetArtists = values.getOrElse(0) { "" }
                                    .split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() },
                                targetTitle = values.getOrElse(1) { "" },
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
