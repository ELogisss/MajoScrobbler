package dev.elogisss.majoscrobbler.ui.nav

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.appearance.NavBarStyle

/** Ancho mínimo (dp) para navegación lateral: cápsula vertical o rail legacy. */
const val WIDE_NAV_MIN_WIDTH_DP = 600

/**
 * La barra principal se oculta dentro de los submenús de Ajustes cuando la pantalla está en
 * vertical (móvil en retrato), tanto si es cápsula como si es la barra clásica.
 *
 * También se oculta cuando se abre una pestaña principal en modo secundario (por ejemplo,
 * Historial filtrado desde una ficha o estadísticas), donde la barra inferior no corresponde.
 */
fun shouldShowMainNavigation(
    portrait: Boolean,
    onSettingsTab: Boolean,
    settingsInSubmenu: Boolean,
    inFilteredSecondary: Boolean = false,
): Boolean = !inFilteredSecondary && !(portrait && onSettingsTab && settingsInSubmenu)

/** Disposición de la navegación principal según ancho y estilo configurado. */
enum class MainNavLayout {
    BOTTOM_CAPSULE,
    BOTTOM_LEGACY,
    VERTICAL_CAPSULE,
    RAIL,
}

/** True si la disposición pinta una barra inferior que gestiona el inset inferior. */
val MainNavLayout.usesBottomBar: Boolean
    get() = this == MainNavLayout.BOTTOM_CAPSULE || this == MainNavLayout.BOTTOM_LEGACY

/** El ocultado automático por scroll solo aplica a las barras inferiores; lateral queda fija. */
fun scrollHidesMainNavigation(layout: MainNavLayout, hideNavOnScroll: Boolean): Boolean =
    hideNavOnScroll && layout.usesBottomBar

/**
 * Desplazamiento de salida de la cápsula inferior: suma margen extra para que desaparezca
 * completamente incluso con insets de navegación de 3 botones o barra de gestos.
 */
fun capsuleSlideOffset(fullHeightPx: Int, extraClearancePx: Int): Int =
    fullHeightPx + extraClearancePx.coerceAtLeast(0)

/**
 * Elige la navegación principal:
 * - por debajo de 600dp no cambia nada: cápsula abajo o barra legacy abajo;
 * - desde 600dp: cápsula vertical con estilo CAPSULE y rail con estilo LEGACY.
 */
fun mainNavLayout(width: Dp, style: NavBarStyle): MainNavLayout = when {
    width >= WIDE_NAV_MIN_WIDTH_DP.dp -> when (style) {
        NavBarStyle.CAPSULE -> MainNavLayout.VERTICAL_CAPSULE
        NavBarStyle.LEGACY -> MainNavLayout.RAIL
    }

    style == NavBarStyle.CAPSULE -> MainNavLayout.BOTTOM_CAPSULE
    else -> MainNavLayout.BOTTOM_LEGACY
}
