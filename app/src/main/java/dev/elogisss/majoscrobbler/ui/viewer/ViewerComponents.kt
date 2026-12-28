package dev.elogisss.majoscrobbler.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.viewer.ViewerError
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ViewerLoading(
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.state_loading),
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LoadingIndicator(
            modifier = Modifier.size(64.dp),
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ViewerEmptyState(
    title: String,
    message: String? = null,
    modifier: Modifier = Modifier,
) {
    ViewerMessageCard(
        title = title,
        message = message,
        icon = Icons.Filled.Search,
        modifier = modifier,
    )
}

/** Placeholder tonal de sección mientras llegan los datos; no ocupa un spinner ni empuja. */
@Composable
fun ViewerSectionPlaceholder(
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer),
    )
}

/** Indicador superpuesto que no ocupa altura de layout (para actualizaciones en segundo plano). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OverlayUpdatingIndicator(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    LoadingIndicator(
        modifier = modifier.size(24.dp),
        color = MaterialTheme.colorScheme.primary,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ViewerErrorState(
    error: ViewerError,
    onRetry: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val title = when (error) {
        is ViewerError.Api -> stringResource(R.string.state_error_api_title)
        ViewerError.Network -> stringResource(R.string.state_error_network_title)
        ViewerError.NotConfigured -> stringResource(R.string.state_error_not_configured_title)
        ViewerError.ProxyAuthRequired -> stringResource(R.string.state_error_proxy_auth_title)
        ViewerError.ApiKeyRejected -> stringResource(R.string.state_error_api_key_title)
        ViewerError.Stale -> stringResource(R.string.state_error_stale_title)
    }
    val message = when (error) {
        is ViewerError.Api -> stringResource(
            R.string.state_error_api_message,
            error.error.statusCode,
        )

        ViewerError.Network -> stringResource(R.string.state_error_network_message)
        ViewerError.NotConfigured -> stringResource(R.string.state_error_not_configured_message)
        ViewerError.ProxyAuthRequired -> stringResource(R.string.state_error_proxy_auth_message)
        ViewerError.ApiKeyRejected -> stringResource(R.string.state_error_api_key_message)
        ViewerError.Stale -> stringResource(R.string.state_error_stale_message)
    }
    val (actionLabel, onAction) = if (error is ViewerError.NotConfigured) {
        (if (onOpenSettings != null) stringResource(R.string.state_error_open_settings) else null) to
            onOpenSettings
    } else {
        (if (onRetry != null) stringResource(R.string.retry) else null) to onRetry
    }
    ViewerMessageCard(
        title = title,
        message = message,
        icon = Icons.Filled.Warning,
        modifier = modifier,
        actionLabel = actionLabel,
        onAction = onAction,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ViewerMessageCard(
    title: String,
    message: String?,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val shape = MaterialShapes.Cookie9Sided.toShape()
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(40.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!message.isNullOrBlank()) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (actionLabel != null && onAction != null) {
            Button(
                onClick = onAction,
                modifier = Modifier.height(ButtonDefaults.MinHeight),
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
            ) {
                Text(
                    text = actionLabel,
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                )
            }
        }
    }
}

@Composable
fun OfflineBanner(
    onRetry: (() -> Unit)? = null,
    notice: String? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                text = notice ?: stringResource(R.string.offline_banner),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f),
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text(
                        text = stringResource(R.string.retry),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
    }
}

/** Formatea un timestamp UNIX de Maloja en la zona horaria local. */
fun formatScrobbleTime(epochSeconds: Long, locale: java.util.Locale = java.util.Locale.getDefault()): String {
    if (epochSeconds <= 0L) return ""
    return runCatching {
        Instant.ofEpochSecond(epochSeconds)
            .atZone(ZoneId.systemDefault())
            .format(
                DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                    .withLocale(locale),
            )
    }.getOrDefault(epochSeconds.toString())
}
