package dev.elogisss.majoscrobbler.ui.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.Medals
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.SectionLabel

/**
 * Cabecera de las fichas de detalle: delega en [PageHeader] para compartir el botón de volver
 * en círculo tonal y el refresco con `LoadingIndicator` del resto de pantallas.
 */
@Composable
fun DetailHeader(
    title: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    refreshing: Boolean,
    refreshEnabled: Boolean = true,
) {
    PageHeader(
        title = title,
        onBack = onBack,
        onRefresh = onRefresh,
        refreshing = refreshing,
        refreshEnabled = refreshEnabled,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ViewerEntityImage(
    image: DetailImageState,
    contentDescription: String,
    placeholderIcon: ImageVector,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    val shape = MaterialShapes.Cookie9Sided.toShape()
    val contentAlpha by animateFloatAsState(
        targetValue = if (image is DetailImageState.Url) 1f else 0.85f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "detailImageAlpha",
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .alpha(contentAlpha),
        contentAlignment = Alignment.Center,
    ) {
        when (image) {
            DetailImageState.Loading -> {
                LoadingIndicator(
                    modifier = Modifier.size(48.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            DetailImageState.Placeholder -> {
                Icon(
                    imageVector = placeholderIcon,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(56.dp),
                )
            }

            DetailImageState.Error -> {
                DetailImageError(
                    placeholderIcon = placeholderIcon,
                    contentDescription = contentDescription,
                    onRetry = onRetry,
                )
            }

            is DetailImageState.Url -> {
                SubcomposeAsyncImage(
                    model = image.url,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    loading = {
                        LoadingIndicator(
                            modifier = Modifier.size(48.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    error = {
                        DetailImageError(
                            placeholderIcon = placeholderIcon,
                            contentDescription = contentDescription,
                            onRetry = onRetry,
                        )
                    },
                    success = { SubcomposeAsyncImageContent() },
                )
            }
        }
    }
}

@Composable
private fun DetailImageError(
    placeholderIcon: ImageVector,
    contentDescription: String,
    onRetry: (() -> Unit)?,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = placeholderIcon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(44.dp),
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry) {
                Text(
                    text = stringResource(R.string.retry),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
fun DetailStats(
    scrobbles: Int,
    position: Int?,
    topweeks: Int,
    medals: Medals,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionLabel(stringResource(R.string.detail_stats_section))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatCard(
                label = stringResource(R.string.detail_scrobbles),
                value = scrobbles.toString(),
                container = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.detail_position),
                value = position?.let {
                    stringResource(R.string.detail_position_value, it)
                } ?: stringResource(R.string.detail_position_none),
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
        }
        StatCard(
            label = stringResource(R.string.detail_topweeks),
            value = topweeks.toString(),
            container = MaterialTheme.colorScheme.tertiaryContainer,
            content = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.fillMaxWidth(),
        )
        val gold = medals.gold.size
        val silver = medals.silver.size
        val bronze = medals.bronze.size
        if (gold + silver + bronze > 0) {
            SectionLabel(stringResource(R.string.detail_medals))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MedalChip(stringResource(R.string.detail_medal_gold, gold), Modifier.weight(1f))
                MedalChip(stringResource(R.string.detail_medal_silver, silver), Modifier.weight(1f))
                MedalChip(stringResource(R.string.detail_medal_bronze, bronze), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
            )
        }
    }
}

@Composable
private fun MedalChip(label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
        )
    }
}

@Composable
fun DetailEntityText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(
        text = text,
        style = style,
        color = color,
        modifier = modifier,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}
