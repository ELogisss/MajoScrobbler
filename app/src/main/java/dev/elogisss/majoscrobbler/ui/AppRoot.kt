package dev.elogisss.majoscrobbler.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.ui.background.AmbientBackgroundLayer

/**
 * Alto que ocupa la barra inferior flotante (incluidos sus márgenes e inset de navegación).
 * Las pantallas con scroll lo usan como `contentPadding` inferior; las que no tienen barra
 * reciben `0.dp`.
 */
val LocalBottomBarInset = staticCompositionLocalOf { 0.dp }

/**
 * Raíz única de la app.
 *
 * Expressive plan:
 * - Formas: el fondo ambiental dibuja figuras de MaterialShapes detrás del contenido.
 * - Movimiento: el fondo usa el motionScheme del tema (lo implementa BG).
 * - Componentes: capa de fondo + contenedor de contenido con insets.
 * - Énfasis: el contenido queda sobre `surface`; el fondo no altera los roles de color.
 * - Ajustes: `AppearanceOptions` (tema, color, movimiento y fondo ambiental); tras 30 s sin
 *   interacción el fondo baja a 4 FPS y recupera el valor elegido al tocar.
 *
 * Insets: laterales y superiores siempre en la raíz; el inferior solo cuando la ruta no tiene
 * barra principal (en las pestañas lo gestiona la barra). Las pantallas no conocen insets.
 * Cuando hay barra inferior el teclado se dibuja por encima de ella: la barra se oculta y el
 * contenido sigue gestionando el teclado con su scroll, sin empujar la barra ni dejar huecos.
 */
@Composable
fun AppRoot(
    options: AppearanceOptions,
    showBottomBar: Boolean,
    content: @Composable () -> Unit,
) {
    val lastInteraction = remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    val contentInsets = if (showBottomBar) {
        WindowInsets.safeDrawing.only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
        )
    } else {
        WindowInsets.safeDrawing
    }

    CompositionLocalProvider(LocalBottomBarInset provides 0.dp) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type == PointerEventType.Press) {
                                lastInteraction.longValue = SystemClock.uptimeMillis()
                            }
                        }
                    }
                },
        ) {
            AmbientBackgroundLayer(options, interactionState = lastInteraction)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(contentInsets),
            ) {
                content()
            }
        }
    }
}

/** Publica el alto de la barra flotante para el contenido con scroll (lo usa NAV). */
@Composable
fun ProvideBottomBarInset(inset: Dp, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBottomBarInset provides inset, content = content)
}
