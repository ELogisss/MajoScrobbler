package dev.elogisss.majoscrobbler.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled

/**
 * Frase de Inicio con transición de carrusel vertical: la anterior sale hacia arriba con
 * desenfoque y fundido y la nueva entra desde abajo. Usa el motionScheme del tema y respeta
 * «quitar animaciones».
 */
@Composable
fun AnimatedHomeGreeting(
    text: String,
    style: TextStyle,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val motionScheme = MaterialTheme.motionScheme
    var current by remember { mutableStateOf(text) }
    var outgoing by remember { mutableStateOf<String?>(null) }
    var target by remember { mutableStateOf(text) }
    val progress = remember { Animatable(1f) }
    val color = MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current
    val lineHeight = with(density) {
        if (style.lineHeight.isSpecified) {
            style.lineHeight.toDp()
        } else {
            (style.fontSize.toPx() * 1.3f).toDp()
        }
    }
    // Reserva siempre el alto de `maxLines` líneas para que el contenido inferior no suba
    // ni baje cuando la frase cambia entre una y dos líneas.
    val minHeight = lineHeight * maxLines

    LaunchedEffect(text) {
        if (text == target) return@LaunchedEffect
        val previous = target
        target = text
        current = text
        if (!animationsEnabled) {
            outgoing = null
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        outgoing = previous
        progress.snapTo(0f)
        progress.animateTo(1f, motionScheme.defaultSpatialSpec<Float>())
        outgoing = null
    }

    Box(
        modifier = modifier.fillMaxWidth().heightIn(min = minHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        outgoing?.let { old ->
            Text(
                text = old,
                style = style,
                color = color,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        alpha = 1f - p
                        translationY = -p * size.height
                    }
                    .blur((progress.value.coerceIn(0f, 1f) * 12f).dp),
            )
        }
        val entering = outgoing != null
        val p = if (entering) progress.value.coerceIn(0f, 1f) else 1f
        Text(
            text = current,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = p
                    translationY = (1f - p) * size.height
                }
                .blur(((1f - p) * 12f).dp),
        )
    }
}
