package dev.elogisss.majoscrobbler.ui.onboarding

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.detection.ScrobbleDetectionService
import dev.elogisss.majoscrobbler.ui.BrandMark
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import kotlinx.coroutines.launch
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth

/**
 * Expressive plan (Bienvenida):
 * - Formas: BrandMark en la cabecera y ShapedIconBadge con formas de MaterialShapes distintas
 *   para notificaciones y batería; estado del permiso en contenedor tonal con forma del tema.
 * - Movimiento: botones Expressive con shapes() que cambian de forma al pulsar.
 * - Componentes: PageHeader con BrandMark, SectionLabel, TonalCard, ShapedIconBadge y Button
 *   de tamaño Large para Continuar.
 * - Énfasis: titular headlineMedium, cuerpo legible y estado de permiso como etiqueta tonal.
 * - Ajustes: solo tokens del tema; textos reutilizados de strings.xml y strings_restyle_r4.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var notificationsGranted by remember { mutableStateOf(isNotificationAccessGranted(context)) }
    val bottomInset = LocalBottomBarInset.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsGranted = isNotificationAccessGranted(context)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 24.dp,
                    top = 24.dp,
                    end = 24.dp,
                    bottom = 24.dp + bottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PageHeader(
                title = stringResource(R.string.onboarding_title),
                leading = { BrandMark(size = 44.dp) },
            )
            Text(
                text = stringResource(R.string.onboarding_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionLabel(stringResource(R.string.onboarding_permissions_label))
            OnboardingCard(
                icon = Icons.Filled.Notifications,
                badgeIndex = 0,
                title = stringResource(R.string.onboarding_notifications_title),
                body = stringResource(R.string.onboarding_notifications_body),
                status = stringResource(
                    if (notificationsGranted) {
                        R.string.onboarding_notifications_granted
                    } else {
                        R.string.onboarding_notifications_missing
                    },
                ),
                statusGranted = notificationsGranted,
                actionLabel = stringResource(R.string.onboarding_notifications_open),
                onAction = {
                    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    runCatching { context.startActivity(intent) }
                },
            )

            OnboardingCard(
                icon = Icons.Filled.Lock,
                badgeIndex = 1,
                title = stringResource(R.string.onboarding_battery_title),
                body = stringResource(R.string.onboarding_battery_body),
                status = null,
                statusGranted = false,
                actionLabel = stringResource(R.string.onboarding_battery_open),
                onAction = {
                    val request = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}"),
                    )
                    if (!runCatching { context.startActivity(request) }.isSuccess) {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    }
                },
            )

            Button(
                onClick = {
                    scope.launch {
                        (context.applicationContext as MajoScrobblerApp)
                            .container.settingsRepository.setOnboardingCompleted(true)
                        onDone()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ButtonDefaults.LargeContainerHeight),
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.LargeContainerHeight),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_continue),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.LargeContainerHeight),
                )
            }
        }
    
        }}
}

@Composable
private fun OnboardingCard(
    icon: ImageVector,
    badgeIndex: Int,
    title: String,
    body: String,
    status: String?,
    statusGranted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    TonalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ShapedIconBadge(
                icon = icon,
                shape = badgeShapeFor(badgeIndex),
                tone = badgeToneFor(badgeIndex),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        status?.let {
            val container = if (statusGranted) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.tertiaryContainer
            }
            val content = if (statusGranted) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onTertiaryContainer
            }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = container,
            ) {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelLarge,
                    color = content,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Button(
            onClick = onAction,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.height(ButtonDefaults.MinHeight),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = actionLabel,
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
    }
}

private fun isNotificationAccessGranted(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners",
    ) ?: return false
    val expected = ComponentName(context, ScrobbleDetectionService::class.java)
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
}
