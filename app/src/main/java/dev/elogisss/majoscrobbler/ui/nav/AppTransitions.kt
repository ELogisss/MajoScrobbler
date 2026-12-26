package dev.elogisss.majoscrobbler.ui.nav

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.MotionScheme
import dev.elogisss.majoscrobbler.ui.detail.DetailRoutes
import dev.elogisss.majoscrobbler.ui.insights.InsightsRoutes
import dev.elogisss.majoscrobbler.ui.top.TopHistoryRoutes

/** Rutas de ficha (artista, canción, álbum). */
internal fun isDetailRoute(route: String?): Boolean =
    route == DetailRoutes.ARTIST || route == DetailRoutes.TRACK || route == DetailRoutes.ALBUM

/**
 * True para las rutas cuya pantalla pinta sobre fondo transparente (el fondo ambiental de la
 * raíz se ve detrás). Dos rutas transparentes no deben fundirse a la vez.
 */
internal fun routeHasTransparentBackground(route: String?): Boolean = when (route) {
    null -> false
    NavRoutes.HOME,
    NavRoutes.ONBOARDING,
    NavRoutes.CHARTS,
    NavRoutes.HISTORY,
    NavRoutes.SETTINGS,
    NavRoutes.PENDING,
    NavRoutes.RULES,
    NavRoutes.SEARCH,
    NavRoutes.MANUAL_SCROBBLE,
    NavRoutes.ALBUMLESS_TRACKS,
    DetailRoutes.ARTIST,
    DetailRoutes.TRACK,
    DetailRoutes.ALBUM,
    TopHistoryRoutes.ROUTE,
    InsightsRoutes.PULSE,
    InsightsRoutes.PERFORMANCE,
    -> true
    else -> false
}

/**
 * Retraso de entrada cuando se pasa entre dos rutas transparentes: la saliente termina su
 * fundido antes de que la nueva empiece a aparecer, para que no se solapen.
 */
internal fun detailEnterDelayMillis(
    fromRoute: String?,
    toRoute: String?,
    animationsEnabled: Boolean,
    minimalMotion: Boolean = false,
): Int = if (
    animationsEnabled &&
    routeHasTransparentBackground(fromRoute) &&
    routeHasTransparentBackground(toRoute)
) {
    NAV_FADE_DURATION_MS
} else {
    0
}

internal fun settingsOverlayOffsetY(progress: Float, heightPx: Float): Float =
    -heightPx * (1f - progress.coerceIn(0f, 1f))

/**
 * Borde superior (px) de la zona descubierta de la pantalla principal de Ajustes mientras el
 * submenú se desliza: por debajo de `overlayProgress * alto` se ve la lista principal en su
 * posición de scroll actual.
 */
internal fun settingsMainClipTopY(overlayProgress: Float, heightPx: Float): Float =
    heightPx * overlayProgress.coerceIn(0f, 1f)

/** Alfa de la pantalla principal en movimiento estándar (solo fundido, sin desplazamiento). */
internal fun settingsMainFadeAlpha(overlayProgress: Float): Float =
    1f - overlayProgress.coerceIn(0f, 1f)

/** Convierte el progreso del gesto predictivo (0..1) en visibilidad del overlay (1..0). */
internal fun settingsBackProgressToOverlay(backProgress: Float): Float =
    (1f - backProgress).coerceIn(0f, 1f)

/** Spec de la transición vertical de submenús de Ajustes (misma curva aprobada de navegación). */
internal fun settingsOverlayMotionSpec(): TweenSpec<Float> = tween(
    durationMillis = NAV_SLIDE_DURATION_MS,
    easing = EaseOutExponential,
)

/** Curva ease-out exponencial para transiciones de navegación (petición explícita del usuario). */
internal val EaseOutExponential = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

internal const val NAV_SLIDE_DURATION_MS = 260
internal const val NAV_FADE_DURATION_MS = 190

/**
 * Duración del salto animado entre pestañas. Es la misma para 1, 2 o 3 páginas de distancia:
 * un spring no garantiza duración constante; aquí se comparte con el pager y la cápsula.
 */
internal const val TAB_SCROLL_DURATION_MS = NAV_SLIDE_DURATION_MS

/**
 * Spec compartida por `HorizontalPager.animateScrollToPage` y la píldora de `CapsuleNavBar`:
 * misma duración y curva ease-out exponencial para que páginas e indicador terminen juntos.
 */
internal fun tabScrollAnimationSpec(): TweenSpec<Float> = tween(
    durationMillis = TAB_SCROLL_DURATION_MS,
    easing = EaseOutExponential,
)

/**
 * Vuelta al origen cuando se cancela un gesto de predictive back a mitad de transición.
 * Dura solo la fracción restante del recorrido, con la misma curva que la navegación.
 */
internal fun predictiveBackCancelSpec(
    fraction: Float,
    totalDurationMillis: Long,
): TweenSpec<Float> = tween(
    durationMillis = (fraction * totalDurationMillis).toInt().coerceAtLeast(0),
    easing = EaseOutExponential,
)

/**
 * Transiciones horizontales compartidas por NavHost (pestañas y resto de rutas) y por las
 * subpantallas de Ajustes, para que todas las pantallas usen exactamente la misma animación.
 *
 * - `direction` +1: la pantalla entra desde la derecha y la saliente sale a la izquierda.
 * - `direction` -1: al volver, entra desde la izquierda y la saliente sale a la derecha.
 * - Movimiento: ease-out exponencial (sin rebotes elásticos de spring).
 * - Con `minimalMotion` (MotionStyle.STANDARD) solo hay fundido ease-out, sin desplazamiento.
 * - Con animaciones del sistema desactivadas todo es instantáneo (snap).
 */
fun horizontalEnter(
    motionScheme: MotionScheme,
    minimalMotion: Boolean,
    direction: Int,
    animationsEnabled: Boolean = true,
    startDelayMillis: Int = 0,
): EnterTransition {
    val resolvedDirection = if (direction == 0) 1 else direction
    return when {
        !animationsEnabled -> fadeIn(animationSpec = snap())
        minimalMotion -> fadeIn(
            animationSpec = tween(
                durationMillis = NAV_FADE_DURATION_MS,
                delayMillis = startDelayMillis,
                easing = EaseOutExponential,
            ),
        )
        else -> fadeIn(
            animationSpec = tween(
                durationMillis = NAV_FADE_DURATION_MS,
                delayMillis = startDelayMillis,
                easing = EaseOutExponential,
            ),
        ) + slideInHorizontally(
            animationSpec = tween(
                durationMillis = NAV_SLIDE_DURATION_MS,
                delayMillis = startDelayMillis,
                easing = EaseOutExponential,
            ),
        ) { resolvedDirection * it }
    }
}

fun horizontalExit(
    motionScheme: MotionScheme,
    minimalMotion: Boolean,
    direction: Int,
    animationsEnabled: Boolean = true,
): ExitTransition {
    val resolvedDirection = if (direction == 0) 1 else direction
    return when {
        !animationsEnabled -> fadeOut(animationSpec = snap())
        minimalMotion -> fadeOut(
            animationSpec = tween(
                durationMillis = NAV_FADE_DURATION_MS,
                easing = EaseOutExponential,
            ),
        )
        else -> fadeOut(
            animationSpec = tween(
                durationMillis = NAV_FADE_DURATION_MS,
                easing = EaseOutExponential,
            ),
        ) + slideOutHorizontally(
            animationSpec = tween(
                durationMillis = NAV_SLIDE_DURATION_MS,
                easing = EaseOutExponential,
            ),
        ) { -resolvedDirection * it }
    }
}
