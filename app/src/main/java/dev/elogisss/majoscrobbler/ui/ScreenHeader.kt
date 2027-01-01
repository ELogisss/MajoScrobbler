package dev.elogisss.majoscrobbler.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.components.LocalPullRefreshAnchor

/**
 * Cabecera común de las pantallas principales.
 *
 * Expressive plan: título con el estilo del tema (`headlineMedium` por defecto, configurable para
 * la frase de Inicio) y acción de refresco como `IconButton` de 48dp con `LoadingIndicator` de
 * formas mientras carga; colores y tipografía salen de `MaterialTheme`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false,
    refreshEnabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    titleStyle: TextStyle = MaterialTheme.typography.headlineMedium,
    titleMaxLines: Int = 2,
    titleContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leading != null) {
            leading()
        }
        if (titleContent != null) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.weight(1f),
            ) {
                titleContent()
            }
        } else {
            Text(
                text = title,
                style = titleStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (actions != null) {
            actions()
        }
        if (onRefresh != null) {
            val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            // Con el gesto, este botón se desplaza: mientras su copia está fuera, aquí se oculta.
            val anchor = LocalPullRefreshAnchor.current
            val indicatorOut = anchor?.indicatorOut == true
            IconButton(
                onClick = onRefresh,
                enabled = refreshEnabled && !refreshing && !indicatorOut,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                ),
                modifier = Modifier
                    .size(48.dp)
                    .onGloballyPositioned { anchor?.buttonCenterInRoot = it.boundsInRoot().center }
                    .graphicsLayer { alpha = if (indicatorOut) 0f else 1f },
                shapes = IconButtonDefaults.shapes(),
            ) {
                AnimatedContent(
                    targetState = refreshing,
                    transitionSpec = {
                        fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec)
                    },
                    label = "refreshAction",
                ) { loading ->
                    if (loading) {
                        LoadingIndicator(
                            modifier = Modifier.size(24.dp),
                            color = LocalContentColor.current,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.home_refresh),
                            tint = LocalContentColor.current,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}
