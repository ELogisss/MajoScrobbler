package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled

/**
 * Duración del crossfade de Coil derivada del motionScheme del tema; 0 si el sistema quita
 * animaciones. Si el spec del tema no expone duración, usa el valor estándar de Coil.
 */
@Composable
fun rememberMotionCrossfadeMillis(): Int {
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val spec: FiniteAnimationSpec<Float> = MaterialTheme.motionScheme.defaultEffectsSpec()
    return remember(animationsEnabled, spec) {
        if (!animationsEnabled) {
            0
        } else {
            when (spec) {
                is TweenSpec<*> -> spec.durationMillis
                else -> 200
            }
        }
    }
}
