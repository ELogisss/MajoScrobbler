package dev.elogisss.majoscrobbler.ui.pending

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import dev.elogisss.majoscrobbler.ui.BrandMark
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.ListRow
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.listGroupShape
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth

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
    val canRetry = canRetryQueue(queue)
    val bottomInset = LocalBottomBarInset.current

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, top = 24.dp, end = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PageHeader(
                title = stringResource(R.string.pending_title),
                onBack = onBack,
            )
            Button(
                onClick = viewModel::retryFailed,
                enabled = canRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ButtonDefaults.MinHeight),
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
            ) {
                Text(
                    text = stringResource(R.string.pending_retry_all),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                )
            }
            TonalCard {
                PendingQueueTransfer(
                    exportJsonl = viewModel::exportPendingJsonl,
                    importJsonl = viewModel::importPendingJsonl,
                    showHelp = false,
                )
            }
            SectionLabel(stringResource(R.string.pending_section_queue))
            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = bottomInset),
                    contentAlignment = Alignment.Center,
                ) {
                    PendingEmptyState()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = bottomInset + 24.dp),
                ) {
                    itemsIndexed(
                        items = queue,
                        key = { _, item -> item.id },
                    ) { index, item ->
                        PendingItem(
                            item = item,
                            index = index,
                            count = queue.size,
                            onDiscard = { viewModel.discard(item.id) },
                        )
                    }
                }
            }
        }
    
        }}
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
        icon = if (isFailed) Icons.Filled.Warning else Icons.Filled.PlayArrow,
        title = item.title,
        summary = item.artists.joinToString(", "),
        shape = listGroupShape(index = index, count = count),
        badgeShape = badgeShapeFor(index),
        tone = badgeToneFor(index),
        onClick = null,
        trailing = {
            TextButton(onClick = onDiscard) {
                Text(
                    text = stringResource(R.string.pending_discard),
                    color = if (isFailed) scheme.onErrorContainer else scheme.primary,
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
