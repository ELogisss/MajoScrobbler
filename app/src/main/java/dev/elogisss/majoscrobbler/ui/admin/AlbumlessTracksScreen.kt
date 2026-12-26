package dev.elogisss.majoscrobbler.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.ChartTrack
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import dev.elogisss.majoscrobbler.ui.components.ListRow
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PathPullToRefreshBox
import dev.elogisss.majoscrobbler.ui.components.rememberUserRefreshController
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.listGroupShape
import dev.elogisss.majoscrobbler.ui.viewer.OfflineBanner
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading

/**
 * Expressive plan (Tracks sin álbum):
 * - Formas: filas ShapedIconBadge/ListRow con badgeShapeFor por índice y listGroupShape de
 *   esquinas grandes solo en los extremos; TonalCard para estados.
 * - Movimiento: LoadingIndicator para carga y refresco en cabecera con motionScheme; sin
 *   animaciones fijas.
 * - Componentes: PageHeader con volver y refrescar, TonalCard, ListRow, ViewerLoading,
 *   ViewerEmptyState, ViewerErrorState y OfflineBanner.
 * - Énfasis: contador N tracks en titleLarge primary y conteo de scrobbles en titleLarge primary
 *   al final de cada fila.
 * - Ajustes: tokens del tema, fondo transparente, LocalBottomBarInset y textos en strings.xml.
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
    val startRefresh: (Boolean) -> Unit = { pull ->
        refreshController.start(pull)
        viewModel.refresh()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
            PathPullToRefreshBox(
                isRefreshing = section.loading && refreshController.fromPull,
                onRefresh = { startRefresh(true) },
                modifier = Modifier.fillMaxSize(),
            ) {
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
                        refreshEnabled = !section.loading,
                    )
                }

                if (tracks != null) {
                    item(key = "count") {
                        Text(
                            text = pluralStringResource(
                                R.plurals.albumless_tracks_count,
                                state.count,
                                state.count,
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
                        )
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

                    tracks != null -> itemsIndexed(
                        items = tracks,
                        key = { index, track ->
                            "${index}|${track.track.artists.joinToString(",")}|${track.track.title}"
                        },
                    ) { index, track ->
                        AlbumlessTrackRow(
                            track = track,
                            index = index,
                            count = tracks.size,
                            onOpenTrack = onOpenTrack,
                        )
                    }
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlbumlessTrackRow(
    track: ChartTrack,
    index: Int,
    count: Int,
    onOpenTrack: (List<String>, String) -> Unit,
) {
    val artists = track.track.artists.joinToString(", ").takeIf { it.isNotBlank() }
    ListRow(
        icon = Icons.Filled.MusicNote,
        title = track.track.title.ifBlank { "—" },
        summary = artists,
        shape = listGroupShape(index = index, count = count),
        badgeShape = badgeShapeFor(index),
        tone = badgeToneFor(index),
        onClick = { onOpenTrack(track.track.artists, track.track.title) },
        trailing = {
            Text(
                text = track.scrobbles.toString(),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        },
    )
}
