package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.viewer.ImageResolution

/**
 * Imagen pequeña de entidad (avatar/portada de fila) con estados distintos:
 * cargando (`LoadingIndicator`), placeholder (contenido de reserva, p. ej. inicial o ranking),
 * URL y error con botón de reintento.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EntityImageBadge(
    resolution: ImageResolution?,
    hasImageId: Boolean,
    contentDescription: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    loadingSize: Dp = 24.dp,
    placeholder: @Composable () -> Unit,
    onRetry: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val crossfadeMillis = rememberMotionCrossfadeMillis()
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        when {
            !hasImageId -> placeholder()
            resolution == null -> placeholder()

            resolution is ImageResolution.Placeholder -> placeholder()
            resolution is ImageResolution.Url -> {
                val request = ImageRequest.Builder(context)
                    .data(resolution.url)
                    .crossfade(crossfadeMillis)
                    .build()
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    loading = {
                        // Una imagen ya cacheada no enseña spinner: aparece con crossfade.
                        if (resolution.fromCache) {
                            placeholder()
                        } else {
                            LoadingIndicator(
                                modifier = Modifier.size(loadingSize),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    error = {
                        if (onRetry != null) {
                            ImageErrorContent(onRetry = onRetry)
                        } else {
                            placeholder()
                        }
                    },
                    success = { SubcomposeAsyncImageContent() },
                )
            }

            resolution is ImageResolution.Error -> {
                if (onRetry != null) {
                    ImageErrorContent(onRetry = onRetry)
                } else {
                    placeholder()
                }
            }

            else -> placeholder()
        }
    }
}

@Composable
private fun ImageErrorContent(onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                onClickLabel = stringResource(R.string.retry),
                onClick = onRetry,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = stringResource(R.string.retry),
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(24.dp),
        )
    }
}
