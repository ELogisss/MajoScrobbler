package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled

/**
 * Animación estándar de cambios de tamaño para el contenido de una tarjeta, sección o fila.
 * Usa el spring espacial del `motionScheme` activo y respeta "quitar animaciones" del sistema.
 */
@Composable
fun Modifier.expressiveContentSize(
    alignment: Alignment = Alignment.TopStart,
): Modifier {
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val spec = if (animationsEnabled) {
        MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    } else {
        snap()
    }
    return animateContentSize(animationSpec = spec, alignment = alignment)
}

/**
 * Animación estándar para elementos de una `LazyColumn`/`LazyRow`: fundido al aparecer o
 * desaparecer y desplazamiento animado del resto cuando un elemento cambia de tamaño o se quita.
 */
@Composable
fun LazyItemScope.expressiveItemModifier(): Modifier {
    val motion = MaterialTheme.motionScheme
    return Modifier.animateItem(
        fadeInSpec = motion.defaultEffectsSpec(),
        placementSpec = motion.defaultSpatialSpec(),
        fadeOutSpec = motion.defaultEffectsSpec(),
    )
}

/**
 * Igual que `AnimatedVisibility` pero con expansión/contracción vertical usando el motionScheme
 * del tema y sin animación si el sistema las tiene desactivadas.
 */
@Composable
fun ExpressiveAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val motion = MaterialTheme.motionScheme
    val enter = if (animationsEnabled) {
        expandVertically(motion.defaultSpatialSpec()) +
            fadeIn(motion.defaultEffectsSpec())
    } else {
        fadeIn(snap())
    }
    val exit = if (animationsEnabled) {
        shrinkVertically(motion.defaultSpatialSpec()) +
            fadeOut(motion.defaultEffectsSpec())
    } else {
        fadeOut(snap())
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit,
        content = content,
    )
}
