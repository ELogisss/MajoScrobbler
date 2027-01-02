package dev.elogisss.majoscrobbler.ui.nav

import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.vector.ImageVector
import dev.elogisss.majoscrobbler.R
import kotlin.math.abs

/** Rutas principales y auxiliares de la app. */
object NavRoutes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val CHARTS = "charts"
    const val HISTORY = "history"
    const val PENDING = "pending"
    const val SETTINGS = "settings"
    const val RULES = "rules"
    const val SEARCH = "search"
    const val MANUAL_SCROBBLE = "manual_scrobble"
    const val ALBUMLESS_TRACKS = "albumless_tracks"
}

/** Pestaña principal de la barra de navegación. */
data class MainTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
)

val MainTabs: List<MainTab> = listOf(
    MainTab(NavRoutes.HOME, R.string.nav_home, Icons.Filled.Home),
    MainTab(NavRoutes.CHARTS, R.string.nav_charts, Icons.Filled.Star),
    MainTab(NavRoutes.HISTORY, R.string.nav_history, Icons.Filled.DateRange),
    MainTab(NavRoutes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)

/** Índice de una pestaña principal, o `null` si la ruta no es una de las cuatro. */
fun mainTabIndex(route: String?): Int? =
    MainTabs.indexOfFirst { it.route == route }.takeIf { it >= 0 }

fun isMainTabRoute(route: String?): Boolean = mainTabIndex(route) != null

/**
 * Dirección horizontal de la transición entre pestañas:
 * +1 si la pestaña destino está a la derecha (entra desde la derecha),
 * -1 si está a la izquierda (entra desde la izquierda), 0 si no aplica.
 */
fun tabTransitionDirection(fromRoute: String?, toRoute: String?): Int {
    val from = mainTabIndex(fromRoute) ?: return 0
    val to = mainTabIndex(toRoute) ?: return 0
    return to.compareTo(from).let { if (it > 0) 1 else if (it < 0) -1 else 0 }
}

/**
 * Dirección horizontal de cualquier transición de ruta:
 * - entre las 4 pestañas: según su posición (mayor índice entra desde la derecha);
 * - resto de rutas: +1 al avanzar (entra desde la derecha) y -1 al volver (desde la izquierda).
 * Función pura compartida por NavHost y por las subpantallas de Ajustes.
 */
fun routeTransitionDirection(fromRoute: String?, toRoute: String?, isPop: Boolean): Int {
    if (isMainTabRoute(fromRoute) && isMainTabRoute(toRoute)) {
        val tabDirection = tabTransitionDirection(fromRoute, toRoute)
        return if (tabDirection == 0) 1 else tabDirection
    }
    return if (isPop) -1 else 1
}

/** Distancia mínima (dp) de un swipe horizontal para cambiar de pestaña. */
const val TAB_SWIPE_THRESHOLD_DP = 64

/**
 * Pestaña destino para un swipe horizontal sobre una pestaña principal:
 * arrastrar hacia la izquierda (dragX negativo) avanza a la siguiente; hacia la derecha retrocede.
 * Devuelve `null` si no se supera el umbral, si no estamos en una pestaña principal o en los extremos.
 */
fun swipeTabTarget(currentRoute: String?, dragXPx: Float, thresholdPx: Float): String? {
    val index = mainTabIndex(currentRoute) ?: return null
    if (thresholdPx <= 0f) return null
    return when {
        dragXPx <= -thresholdPx -> MainTabs.getOrNull(index + 1)?.route
        dragXPx >= thresholdPx -> MainTabs.getOrNull(index - 1)?.route
        else -> null
    }
}

/**
 * Decide si un toque en la barra inferior debe lanzar un scroll animado del pager.
 * - En reposo basta con que la pestaña pedida no sea la actual.
 * - Con una animación en curso, un nuevo toque solo se ignora si ya vamos exactamente a esa
 *   pestaña; si el dedo pide otra, se cancela/redirige para que contenido e indicador terminen
 *   en la última pestaña tocada.
 */
fun shouldStartTabJump(
    targetIndex: Int,
    currentPage: Int,
    pendingTarget: Int?,
    animationActive: Boolean,
    currentPageOffsetFraction: Float = 0f,
): Boolean = if (animationActive) {
    pendingTarget != targetIndex
} else {
    targetIndex != currentPage || abs(currentPageOffsetFraction) > 0.0001f
}

/**
 * Decide si un salto entre pestañas se anima con `animateScrollToPage`: solo los saltos de 0 o 1
 * página con animaciones activas. Un salto de 2+ páginas animado recorrería y compondría las
 * páginas intermedias (con `beyondViewportPageCount = 0`) en un frame, así que se hace snap.
 * Con "quitar animaciones" del sistema siempre se hace snap.
 */
fun shouldAnimateTabJump(
    distance: Int,
    animationsEnabled: Boolean,
): Boolean = animationsEnabled && distance in 0..1

/**
 * Decide si un salto lejano (2+ páginas) usa la entrada con fade + escala leve tras el snap.
 * Solo con animaciones activas; con "quitar animaciones" el salto es instantáneo.
 */
fun shouldAnimateFarJumpTransition(
    distance: Int,
    animationsEnabled: Boolean,
): Boolean = animationsEnabled && distance > 1

/**
 * True si el pager principal puede arrastrarse: en Ajustes se bloquea dentro de un submenú, en
 * Historial con filtro activo y en las vistas secundarias filtradas (mini Charts / mini Historial).
 */
fun mainPagerUserScrollEnabled(
    currentRoute: String?,
    settingsInSubmenu: Boolean,
    historyFilterActive: Boolean = false,
    secondaryFilterActive: Boolean = false,
): Boolean = !secondaryFilterActive &&
    !(currentRoute == NavRoutes.SETTINGS && settingsInSubmenu) &&
    !(currentRoute == NavRoutes.HISTORY && historyFilterActive)

/** Umbral de ancho por debajo del cual AUTO muestra solo iconos (sin nombres). */
const val ULTRA_NARROW_WIDTH_DP = 360

/** Control opcional para que una pantalla pida mostrar la barra tras navegación interna. */
class NavBarVisibilityController(val show: () -> Unit)

val LocalNavBarVisibilityController = staticCompositionLocalOf<NavBarVisibilityController?> { null }

/** Estado del origen de un HOME filtrado abierto desde una ficha. */
data class FilterOriginState(
    val route: String,
    val page: Int,
    val filterActive: Boolean = true,
)

val FilterOriginStateSaver: Saver<FilterOriginState?, Any> = Saver(
    save = { origin ->
        if (origin == null) {
            emptyList<Any>()
        } else {
            listOf(origin.route, origin.page, origin.filterActive)
        }
    },
    restore = { saved ->
        (saved as? List<*>)?.takeIf { it.size == 3 }?.let { values ->
            FilterOriginState(
                route = values[0] as String,
                page = values[1] as Int,
                filterActive = values[2] as Boolean,
            )
        }
    },
)

/** Solo se permite volver si la entrada actual está RESUMED (evita dobles pop). */
fun canNavigateBack(currentState: Lifecycle.State?): Boolean =
    currentState == Lifecycle.State.RESUMED

/** Rutas sin argumentos que se abren con launchSingleTop; las fichas nunca. */
fun usesSingleTop(route: String): Boolean = route == NavRoutes.HOME ||
    route == NavRoutes.PENDING ||
    route == NavRoutes.RULES ||
    route == NavRoutes.SEARCH ||
    route == NavRoutes.MANUAL_SCROBBLE ||
    route == NavRoutes.ALBUMLESS_TRACKS ||
    route == NavRoutes.ONBOARDING

/** Guarda la ruta y la pestaña de origen al abrir un HOME filtrado desde una ficha. */
fun nextFilterOrigin(
    current: FilterOriginState?,
    fromRoute: String?,
    currentPage: Int,
): FilterOriginState? {
    if (fromRoute == null || fromRoute == NavRoutes.HOME) return current
    return FilterOriginState(
        route = fromRoute,
        page = current?.page ?: currentPage,
        filterActive = true,
    )
}

/** Cambio de pestaña (toque o gesto): olvida solo el filtro que vino de una ficha. */
fun afterTabChange(origin: FilterOriginState?): FilterOriginState? =
    if (origin?.filterActive == true) origin.copy(filterActive = false) else origin

fun shouldClearOriginFilter(origin: FilterOriginState?): Boolean = origin?.filterActive == true

/** Página que hay que restaurar al salir del HOME filtrado, o null si no aplica. */
fun restorePageOnFilteredHomeExit(
    origin: FilterOriginState?,
    pageCount: Int,
): Int? = origin?.page?.takeIf { it in 0 until pageCount }
