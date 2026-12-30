package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import dev.elogisss.majoscrobbler.ui.theme.LocalSpringIntensity
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled

/**
 * Spec espacial del tema ajustada por la intensidad de spring de Apariencia:
 * 0 % = más amortiguada y suave; 100 % = más rápida y con más rebote.
 */
@Composable
fun <T> expressiveSpatialSpec(): FiniteAnimationSpec<T> {
    if (!rememberSystemAnimationsEnabled()) return snap()
    val base = MaterialTheme.motionScheme.defaultSpatialSpec<T>()
    val intensity = LocalSpringIntensity.current.coerceIn(0f, 1f)
    return if (base is SpringSpec<T>) {
        SpringSpec(
            dampingRatio = (base.dampingRatio * (1.25f - 0.5f * intensity))
                .coerceAtLeast(0.05f),
            stiffness = (base.stiffness * (0.85f + 0.45f * intensity)).coerceAtLeast(1f),
            visibilityThreshold = base.visibilityThreshold,
        )
    } else {
        base
    }
}

/**
 * Animación estándar de cambios de tamaño para el contenido de una tarjeta, sección o fila.
 * Usa el spring espacial del `motionScheme` activo y respeta "quitar animaciones" del sistema.
 */
@Composable
fun Modifier.expressiveContentSize(
    alignment: Alignment = Alignment.TopStart,
): Modifier {
    return animateContentSize(animationSpec = expressiveSpatialSpec<IntSize>(), alignment = alignment)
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
        placementSpec = expressiveSpatialSpec(),
        fadeOutSpec = motion.defaultEffectsSpec(),
    )
}

/** Variante para cuadrículas perezosas; misma animación de aparición y recolocación. */
@Composable
fun LazyGridItemScope.expressiveItemModifier(): Modifier {
    val motion = MaterialTheme.motionScheme
    return Modifier.animateItem(
        fadeInSpec = motion.defaultEffectsSpec(),
        placementSpec = expressiveSpatialSpec(),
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
        expandVertically(expressiveSpatialSpec()) +
            fadeIn(motion.defaultEffectsSpec())
    } else {
        fadeIn(snap())
    }
    val exit = if (animationsEnabled) {
        shrinkVertically(expressiveSpatialSpec()) +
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
