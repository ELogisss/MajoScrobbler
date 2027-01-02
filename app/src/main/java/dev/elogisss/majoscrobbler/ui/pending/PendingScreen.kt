package dev.elogisss.majoscrobbler.ui.pending

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import dev.elogisss.majoscrobbler.ui.BrandMark
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import dev.elogisss.majoscrobbler.ui.components.ExpressiveAnimatedVisibility
import dev.elogisss.majoscrobbler.ui.components.ListRow
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PathPullToRefreshBox
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import dev.elogisss.majoscrobbler.ui.components.expressiveItemModifier
import dev.elogisss.majoscrobbler.ui.components.listGroupShape
import dev.elogisss.majoscrobbler.ui.components.rememberUserRefreshController

/**
 * Expressive plan (Pendientes):
 * - Formas: BrandMark en el estado vacío sobre TonalCard; insignias ShapedIconBadge con forma
 *   distinta por fila (badgeShapeFor) y filas agrupadas con esquinas grandes solo en extremos.
 * - Movimiento: entrada del logo en vacío con defaultSpatialSpec de motionScheme.
 * - Componentes: PageHeader con botón de volver en círculo (opcional: sin flecha cuando va
 *   integrada en Ajustes ancho), Button con shapes(), TextButton de descartar y ListRow con
 *   Warning/PlayArrow; fallidos en errorContainer/onErrorContainer.
 * - Énfasis: logo teñido, título headlineMedium y estado fallido en color de error.
 * - Ajustes: colores, tipografía y formas del tema; BrandMark usa primary y sigue el color dinámico.
 */
internal fun canRetryQueue(queue: List<PendingScrobble>): Boolean =
    queue.any { it.status == ScrobbleStatus.PENDING || it.status == ScrobbleStatus.FAILED }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PendingScreen(
    onBack: (() -> Unit)? = null,
    viewModel: PendingViewModel = viewModel(),
) {
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val discarded by viewModel.discarded.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val bottomInset = LocalBottomBarInset.current
    val refreshController = rememberUserRefreshController(isRefreshing = refreshing)
    val startRefresh: (Boolean) -> Unit = { pull ->
        refreshController.start(pull)
        viewModel.refresh()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                PathPullToRefreshBox(
                    isRefreshing = refreshing && refreshController.fromPull,
                    onRefresh = { startRefresh(true) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 24.dp,
                            top = 24.dp,
                            end = 24.dp,
                            // Deja sitio a la barra de deshacer para no tapar la última fila.
                            bottom = bottomInset + if (discarded.isEmpty()) 24.dp else 104.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        item(key = "header") {
                            Column(
                                modifier = Modifier.padding(bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                PageHeader(
                                    title = stringResource(R.string.pending_title),
                                    onBack = onBack,
                                    onRefresh = { startRefresh(false) },
                                    refreshing = refreshController.headerRefreshing,
                                )
                                QueueHero(
                                    queue = queue,
                                    refreshing = refreshing,
                                    onRetry = viewModel::retryFailed,
                                )
                                PendingQueueTransfer(
                                    exportJsonl = viewModel::exportPendingJsonl,
                                    importJsonl = viewModel::importPendingJsonl,
                                    showHelp = false,
                                )
                                if (queue.isNotEmpty()) {
                                    SectionLabel(stringResource(R.string.pending_section_queue))
                                }
                            }
                        }
                        if (queue.isEmpty()) {
                            item(key = "empty") { PendingEmptyState() }
                        } else {
                            itemsIndexed(
                                items = queue,
                                key = { _, item -> item.id },
                            ) { index, item ->
                                Box(modifier = expressiveItemModifier()) {
                                    PendingItem(
                                        item = item,
                                        index = index,
                                        count = queue.size,
                                        onDiscard = { viewModel.discard(item) },
                                    )
                                }
                            }
                        }
                    }
                }
                ExpressiveAnimatedVisibility(
                    visible = discarded.isNotEmpty(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 16.dp, end = 16.dp, bottom = bottomInset + 16.dp),
                ) {
                    UndoBar(
                        discarded = discarded,
                        onUndo = viewModel::undoDiscard,
                        onClose = viewModel::clearDiscarded,
                    )
                }
            }
        }
    }
}

/** Resumen de la cola: número grande, fallidos y envío. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QueueHero(
    queue: List<PendingScrobble>,
    refreshing: Boolean,
    onRetry: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val failed = queue.count { it.status == ScrobbleStatus.FAILED }
    Surface(
        modifier = Modifier.fillMaxWidth().expressiveContentSize(),
        shape = MaterialTheme.shapes.extraLarge,
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(text = queue.size.toString(), style = MaterialTheme.typography.displayLarge)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.pending_section_queue),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = stringResource(R.string.pending_hero_failed, failed),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (refreshing) {
                LinearWavyProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    trackColor = scheme.surfaceContainerHighest,
                )
            }
            Button(
                onClick = onRetry,
                enabled = canRetryQueue(queue),
                modifier = Modifier.fillMaxWidth(),
                shapes = ButtonDefaults.shapes(),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                Text(
                    text = stringResource(R.string.pending_retry_all),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UndoBar(
    discarded: List<PendingScrobble>,
    onUndo: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.pending_discarded_count, discarded.size),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = discarded.lastOrNull()?.title.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(onClick = onUndo, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.pending_undo))
            }
            IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.pending_undo_close),
                )
            }
        }
    }
}

@Composable
private fun PendingEmptyState() {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val scale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.85f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "pendingEmptyBrandScale",
    )
    TonalCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BrandMark(
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
                size = 64.dp,
            )
            Text(
                text = stringResource(R.string.pending_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PendingItem(
    item: PendingScrobble,
    index: Int,
    count: Int,
    onDiscard: () -> Unit,
) {
    val isFailed = item.status == ScrobbleStatus.FAILED
    val scheme = MaterialTheme.colorScheme
    val statusLabel = stringResource(
        if (isFailed) R.string.pending_status_failed else R.string.pending_status_pending,
    )
    val statusLine = stringResource(
        R.string.pending_status_line,
        statusLabel,
        stringResource(R.string.pending_attempts, item.attempts),
    )
    val supportingColor = if (isFailed) scheme.onErrorContainer else scheme.onSurfaceVariant

    ListRow(
        icon = if (isFailed) Icons.Filled.Warning else Icons.Filled.Schedule,
        title = item.title,
        summary = item.artists.joinToString(", "),
        shape = listGroupShape(index = index, count = count),
        badgeShape = badgeShapeFor(index),
        tone = badgeToneFor(index),
        onClick = null,
        trailing = {
            IconButton(onClick = onDiscard, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.pending_discard),
                    tint = if (isFailed) scheme.onErrorContainer else scheme.primary,
                )
            }
        },
        containerColor = if (isFailed) scheme.errorContainer else null,
        contentColor = if (isFailed) scheme.onErrorContainer else null,
        extra = {
            Text(
                text = statusLine,
                style = MaterialTheme.typography.labelMedium,
                color = supportingColor,
            )
            item.lastError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = supportingColor,
                )
            }
        },
    )
}
