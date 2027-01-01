package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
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
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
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

/**
 * Estado compartido de una recarga pedida por el usuario (botón de cabecera o gesto de tirar).
 * La cabecera solo gira cuando la recarga la pidió el usuario y no vino del gesto; al terminar se
 * emite un háptico ligero una sola vez. La carga automática no activa ninguna de las dos cosas.
 */
@Stable
class UserRefreshController {
    var fromPull: Boolean = false
        private set
    var fromUser: Boolean = false
        private set

    val headerRefreshing: Boolean get() = fromUser && !fromPull

    fun start(pull: Boolean) {
        fromPull = pull
        fromUser = true
    }

    fun finish() {
        fromPull = false
        fromUser = false
    }
}

@Composable
fun rememberUserRefreshController(
    isRefreshing: Boolean,
    resetKey: Any? = Unit,
): UserRefreshController {
    val controller = remember { UserRefreshController() }
    val haptics = rememberAppHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    LaunchedEffect(resetKey) {
        controller.finish()
    }
    LaunchedEffect(isRefreshing) {
        if (!isRefreshing && controller.fromUser) {
            currentHaptics.light()
            controller.finish()
        }
    }
    return controller
}

/** Distancia de arrastre (ya amortiguada) a partir de la cual soltar recarga. */
private val RefreshThreshold = 120.dp

/** Cuánto baja el punto de llegada respecto al botón. */
private val RefreshTargetDrop = 96.dp
private val RefreshIndicatorSize = 48.dp

/** Escala base del desplazamiento a la izquierda al seguir tirando tras el centro. */
private val RefreshOverscroll = 36.dp

/** Las recargas son muy rápidas: se mantiene el indicador lo suficiente para ver las formas. */
private const val MIN_REFRESH_VISIBLE_MS = 600L
private const val FULL_TURN_DEGREES = 360f

/** Factores del rebote inercial al sobrepasar el centro y al soltar. */
private const val OVERSHOOT_PULL_FACTOR = 0.18f
private const val OVERSHOOT_VELOCITY_SECONDS = 0.02f
private const val RELEASE_VELOCITY_FACTOR = 0.55f
private const val RELEASE_MAX_OFFSETS_PER_SECOND = 12f

/**
 * Desplazamiento a la izquierda (px) cuando el dedo pasa del centro de recarga. No hay tope:
 * el coste de mover el icono crece al cuadrado con la distancia recorrida, así que cada vez
 * cuesta más seguir tirando, pero siempre se puede mover un poco más.
 */
internal fun refreshOverscrollOffsetPx(
    extraPullPx: Float,
    dragVelocityPxPerSec: Float,
    scalePx: Float,
): Float {
    if (scalePx <= 0f) return 0f
    val raw = extraPullPx.coerceAtLeast(0f) * OVERSHOOT_PULL_FACTOR +
        dragVelocityPxPerSec.coerceAtLeast(0f) * OVERSHOOT_VELOCITY_SECONDS
    if (raw <= 0f) return 0f
    val ratio = 2f * raw / scalePx
    return scalePx * (sqrt(1f + ratio) - 1f)
}

/**
 * Velocidad inicial (px/s hacia la izquierda) con la que el resorte devuelve el botón al centro
 * al soltar: conserva parte del impulso del dedo para que continúe un poco y rebote.
 */
internal fun refreshReleaseVelocityPx(
    dragVelocityPxPerSec: Float,
    scalePx: Float,
): Float {
    if (scalePx <= 0f) return 0f
    return (dragVelocityPxPerSec.coerceAtLeast(0f) * RELEASE_VELOCITY_FACTOR)
        .coerceAtMost(scalePx * RELEASE_MAX_OFFSETS_PER_SECOND)
}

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
 * - Movimiento: el botón de actualizar entero sigue al dedo por una curva; al pasar del centro
 *   se va a la izquierda con inercia y una resistencia que crece al cuadrado, sin tope, y al
 *   soltar el resorte rápido del tema lo devuelve al centro con un pequeño rebote mientras
 *   arranca la carga. Su flecha gira.
 * - Componentes: Modifier.pullToRefresh y ContainedLoadingIndicator.
 * - Énfasis: contenedor tonal sobre el contenido; vibración ligera al llegar al punto de recarga.
 * - Ajustes: colores del tema, vibración y "quitar animaciones" (sin recorrido ni inercia).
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
    val motionScheme = MaterialTheme.motionScheme
    var holding by remember { mutableStateOf(false) }
    var containerPosition by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var dragVelocityY by remember { mutableFloatStateOf(0f) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var centerPullY by remember { mutableFloatStateOf(Float.NaN) }
    var dragging by remember { mutableStateOf(false) }
    var releaseStartPx by remember { mutableFloatStateOf(0f) }
    var releaseVelocityPx by remember { mutableFloatStateOf(0f) }
    var releaseInProgress by remember { mutableStateOf(false) }
    val settleOffset = remember { Animatable(0f) }
    val extraPullPx = remember {
        derivedStateOf {
            if (centerPullY.isFinite()) {
                (pointerY - centerPullY).coerceAtLeast(0f)
            } else {
                0f
            }
        }
    }

    LaunchedEffect(holding, animationsEnabled, motionScheme) {
        if (holding && animationsEnabled) {
            settleOffset.snapTo(releaseStartPx)
            releaseInProgress = true
            settleOffset.animateTo(
                targetValue = 0f,
                animationSpec = motionScheme.fastSpatialSpec(),
                initialVelocity = releaseVelocityPx,
            )
        } else {
            releaseInProgress = false
            settleOffset.snapTo(0f)
        }
    }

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
            .collect { reached ->
                centerPullY = if (reached) pointerY else Float.NaN
                if (reached && !holding) currentHaptics.light()
            }
    }

    val visible by remember { derivedStateOf { holding || state.distanceFraction > 0f } }
    LaunchedEffect(visible) { anchor.indicatorOut = visible }
    DisposableEffect(anchor) { onDispose { anchor.indicatorOut = false } }

    val density = LocalDensity.current
    val sizePx = with(density) { RefreshIndicatorSize.toPx() }
    val dropPx = with(density) { RefreshTargetDrop.toPx() }
    val overscrollScalePx = with(density) { RefreshOverscroll.toPx() }

    Box(
        modifier = modifier
            .onGloballyPositioned { containerPosition = it.positionInRoot() }
            .onSizeChanged { containerSize = it }
            .pointerInput(Unit) {
                // Observa el dedo sin consumirlo: solo mide su velocidad vertical para la inercia.
                awaitPointerEventScope {
                    var tracker: VelocityTracker? = null
                    var activePointer: PointerId? = null
                    var lastMoveUptime = 0L
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press) {
                            val change = event.changes.firstOrNull { it.pressed && !it.previousPressed }
                                ?: event.changes.firstOrNull()
                            if (change != null) {
                                activePointer = change.id
                                lastMoveUptime = change.uptimeMillis
                                pointerY = change.position.y
                                dragVelocityY = 0f
                                dragging = true
                                tracker = VelocityTracker().also {
                                    it.addPosition(change.uptimeMillis, change.position)
                                }
                            }
                        } else if (event.type == PointerEventType.Move) {
                            val currentTracker = tracker
                            val pointer = activePointer
                            if (currentTracker != null && pointer != null) {
                                val change = event.changes.firstOrNull { it.id == pointer }
                                if (change != null) {
                                    pointerY = change.position.y
                                    currentTracker.addPosition(change.uptimeMillis, change.position)
                                    lastMoveUptime = change.uptimeMillis
                                    dragVelocityY = currentTracker.calculateVelocity().y
                                }
                            }
                        } else if (event.type == PointerEventType.Release) {
                            val pointer = activePointer
                            val change = if (pointer != null) {
                                event.changes.firstOrNull { it.id == pointer }
                            } else {
                                null
                            }
                            // Si el dedo se quedó quieto antes de soltar no hay inercia;
                            // si venía moviéndose se conserva la última velocidad de arrastre.
                            if (change != null) {
                                pointerY = change.position.y
                                if (change.uptimeMillis - lastMoveUptime > 80L) {
                                    dragVelocityY = 0f
                                }
                            }
                            dragging = false
                            tracker = null
                            activePointer = null
                        }
                    }
                }
            }
            .pullToRefresh(
                isRefreshing = holding,
                state = state,
                threshold = RefreshThreshold,
                onRefresh = {
                    if (animationsEnabled) {
                        releaseStartPx = refreshOverscrollOffsetPx(
                            extraPullPx = extraPullPx.value,
                            dragVelocityPxPerSec = dragVelocityY,
                            scalePx = overscrollScalePx,
                        )
                        releaseVelocityPx = refreshReleaseVelocityPx(
                            dragVelocityPxPerSec = dragVelocityY,
                            scalePx = overscrollScalePx,
                        )
                    } else {
                        releaseStartPx = 0f
                        releaseVelocityPx = 0f
                    }
                    // El arrastre terminó al soltar: al volver a la cabecera debe salir del centro,
                    // sin conservar el desplazamiento lateral del último empuje.
                    centerPullY = Float.NaN
                    dragVelocityY = 0f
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
                    val overscrollPx = when {
                        !animationsEnabled -> 0f
                        holding -> if (releaseInProgress) settleOffset.value else releaseStartPx
                        dragging -> refreshOverscrollOffsetPx(
                            extraPullPx = extraPullPx.value,
                            dragVelocityPxPerSec = dragVelocityY,
                            scalePx = overscrollScalePx,
                        )
                        else -> 0f
                    }
                    IntOffset(
                        (point.x - overscrollPx - sizePx / 2f).roundToInt(),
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
