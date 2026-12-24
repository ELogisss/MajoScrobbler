package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first

/**
 * Enlace entre el gesto de refrescar y el botón de la cabecera: el botón publica su posición
 * (de donde sale su copia viajera) y se oculta mientras esta está fuera.
 */
@Stable
class PullRefreshAnchor {
    var buttonCenterInRoot by mutableStateOf(Offset.Unspecified)
    var indicatorOut by mutableStateOf(false)
}

val LocalPullRefreshAnchor = compositionLocalOf<PullRefreshAnchor?> { null }

/**
 * Punto del recorrido (curva cuadrática) desde [start] hasta [end]: primero baja acompañando al
 * dedo y al final se desvía hacia el centro. [progress] se recorta a 0..1.
 */
internal fun refreshPathPoint(start: Offset, end: Offset, progress: Float): Offset {
    val t = progress.coerceIn(0f, 1f)
    val u = 1f - t
    val control = Offset(start.x, end.y)
    return Offset(
        x = u * u * start.x + 2f * u * t * control.x + t * t * end.x,
        y = u * u * start.y + 2f * u * t * control.y + t * t * end.y,
    )
}

/** Distancia de arrastre (ya amortiguada) a partir de la cual soltar recarga. */
private val RefreshThreshold = 120.dp

/** Cuánto baja el punto de llegada respecto al botón. */
private val RefreshTargetDrop = 96.dp
private val RefreshIndicatorSize = 48.dp

/** Las recargas son muy rápidas: se mantiene el indicador lo suficiente para ver las formas. */
private const val MIN_REFRESH_VISIBLE_MS = 900L
private const val FULL_TURN_DEGREES = 360f

/** Copia del botón de la cabecera que viaja con el dedo; gana fondo al llegar al punto de recarga. */
@Composable
private fun TravelingRefreshButton(ready: Boolean, rotation: () -> Float) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (ready) colors.primaryContainer else colors.primaryContainer.copy(alpha = 0f),
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "pullRefreshContainer",
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(container, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = null,
            tint = if (ready) colors.onPrimaryContainer else colors.primary,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer { rotationZ = rotation() },
        )
    }
}

/**
 * Expressive plan:
 * - Formas: el botón circular se transforma en ContainedLoadingIndicator con formas de Material.
 * - Movimiento: el botón de actualizar entero sigue al dedo por una curva y su flecha gira; al
 *   soltar, el estado de pull-to-refresh lo asienta o lo devuelve a la cabecera.
 * - Componentes: Modifier.pullToRefresh y ContainedLoadingIndicator.
 * - Énfasis: contenedor tonal sobre el contenido; vibración ligera al llegar al punto de recarga.
 * - Ajustes: colores del tema, vibración y "quitar animaciones" (sin recorrido).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PathPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = rememberPullToRefreshState()
    val anchor = remember { PullRefreshAnchor() }
    val haptics = rememberAppHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val currentRefreshing by rememberUpdatedState(isRefreshing)
    var holding by remember { mutableStateOf(false) }
    var containerPosition by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(holding) {
        if (holding) {
            delay(MIN_REFRESH_VISIBLE_MS)
            snapshotFlow { currentRefreshing }.first { !it }
            holding = false
        }
    }
    val ready by remember { derivedStateOf { state.distanceFraction >= 1f } }
    LaunchedEffect(state) {
        // Solo al cruzar el punto arrastrando: no debe vibrar otra vez al terminar la recarga.
        snapshotFlow { state.distanceFraction >= 1f }
            .distinctUntilChanged()
            .filter { it && !holding }
            .collect { currentHaptics.light() }
    }

    val visible by remember { derivedStateOf { holding || state.distanceFraction > 0f } }
    LaunchedEffect(visible) { anchor.indicatorOut = visible }
    DisposableEffect(anchor) { onDispose { anchor.indicatorOut = false } }

    val density = LocalDensity.current
    val sizePx = with(density) { RefreshIndicatorSize.toPx() }
    val dropPx = with(density) { RefreshTargetDrop.toPx() }

    Box(
        modifier = modifier
            .onGloballyPositioned { containerPosition = it.positionInRoot() }
            .onSizeChanged { containerSize = it }
            .pullToRefresh(
                isRefreshing = holding,
                state = state,
                threshold = RefreshThreshold,
                onRefresh = {
                    holding = true
                    onRefresh()
                },
            ),
    ) {
        CompositionLocalProvider(LocalPullRefreshAnchor provides anchor) { content() }

        if (visible) {
            val indicatorModifier = Modifier
                .offset {
                    val button = anchor.buttonCenterInRoot
                    val start = if (button == Offset.Unspecified) {
                        Offset(containerSize.width - sizePx, sizePx)
                    } else {
                        button - containerPosition
                    }
                    val end = Offset(containerSize.width / 2f, start.y + dropPx)
                    val progress = if (animationsEnabled) state.distanceFraction else 1f
                    val point = refreshPathPoint(start, end, progress)
                    IntOffset(
                        (point.x - sizePx / 2f).roundToInt(),
                        (point.y - sizePx / 2f).roundToInt(),
                    )
                }
                .size(RefreshIndicatorSize)
            val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            AnimatedContent(
                targetState = holding,
                transitionSpec = { fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec) },
                modifier = indicatorModifier,
                label = "pullRefreshButton",
            ) { loading ->
                if (loading) {
                    ContainedLoadingIndicator(modifier = Modifier.fillMaxSize())
                } else {
                    TravelingRefreshButton(
                        ready = ready,
                        rotation = {
                            if (animationsEnabled) state.distanceFraction * FULL_TURN_DEGREES else 0f
                        },
                    )
                }
            }
        }
    }
}
