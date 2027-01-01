package dev.elogisss.majoscrobbler.ui.status

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings as SettingsIcon
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.detection.ListenerRebinder
import dev.elogisss.majoscrobbler.detection.ScrobblerProblem
import dev.elogisss.majoscrobbler.ui.components.BadgeTone
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.MaxContentWidth
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import androidx.compose.foundation.layout.widthIn

private fun problemText(problem: ScrobblerProblem): Int = when (problem) {
    ScrobblerProblem.NO_ACCESS -> R.string.status_problem_no_access
    ScrobblerProblem.DISCONNECTED -> R.string.status_problem_disconnected
    ScrobblerProblem.NO_SERVER -> R.string.status_problem_no_server
}

/** Aviso global mientras el scrobbler no funciona. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScrobblerWarningBanner(
    viewModel: ScrobblerStatusViewModel,
    visible: Boolean,
    onFix: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    var shownProblem by remember { mutableStateOf(ScrobblerProblem.NO_ACCESS) }
    state.problem?.let { shownProblem = it }
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible && state.problem != null && !state.dismissed,
        enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
        exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.defaultEffectsSpec()),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ShapedIconBadge(
                            icon = Icons.Filled.Warning,
                            shape = badgeShapeFor(4),
                            tone = BadgeTone.TERTIARY,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.status_inactive),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(problemText(shownProblem)),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(onClick = viewModel::dismiss, shapes = ButtonDefaults.shapes()) {
                            Text(
                                text = stringResource(R.string.status_ignore),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                        Button(onClick = onFix, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.status_fix))
                        }
                    }
                }
            }
        }
    }
}

/** Submenú de Ajustes: estado, permisos y notificación fija. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScrobblerStatusContent(
    viewModel: ScrobblerStatusViewModel,
    onOpenConnection: () -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    var notificationDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationDenied = !granted
        if (granted) viewModel.setNotificationEnabled(true)
    }
    if (!state.loaded) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            LoadingIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }
    val problem = state.problem

    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = if (problem == null) Icons.Filled.Check else Icons.Filled.Warning,
                title = stringResource(
                    if (problem == null) R.string.status_active else R.string.status_inactive,
                ),
                summary = stringResource(
                    problem?.let(::problemText) ?: R.string.status_active_summary,
                ),
                summaryMaxLines = 4,
                containerColor = if (problem == null) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                },
                contentColor = if (problem == null) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
                onClick = when (problem) {
                    ScrobblerProblem.NO_ACCESS -> { { openNotificationAccess(context) } }
                    ScrobblerProblem.DISCONNECTED -> {
                        { ListenerRebinder.from(context).ensureConnected() }
                    }
                    ScrobblerProblem.NO_SERVER -> onOpenConnection
                    null -> null
                },
            ),
        ),
    )

    SectionLabel(stringResource(R.string.status_permissions_section))
    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = Icons.Filled.Notifications,
                title = stringResource(R.string.onboarding_notifications_title),
                summary = stringResource(
                    if (state.accessGranted) {
                        R.string.onboarding_notifications_granted
                    } else {
                        R.string.onboarding_notifications_missing
                    },
                ),
                onClick = { openNotificationAccess(context) },
            ),
            ListGroupEntry(
                icon = Icons.Filled.SettingsIcon,
                title = stringResource(R.string.status_battery_title),
                summary = stringResource(
                    if (state.batteryUnrestricted) {
                        R.string.status_battery_unrestricted
                    } else {
                        R.string.status_battery_restricted
                    },
                ),
                summaryMaxLines = 3,
                onClick = { openBattery(context, state.batteryUnrestricted) },
            ),
            ListGroupEntry(
                icon = Icons.Filled.Info,
                title = stringResource(R.string.status_dkma_title),
                summary = stringResource(R.string.status_dkma_summary),
                summaryMaxLines = 3,
                onClick = { openDontKillMyApp(context) },
            ),
        ),
        firstTone = 1,
    )

    SectionLabel(stringResource(R.string.status_notification_section))
    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = Icons.Filled.Refresh,
                title = stringResource(R.string.status_notification_title),
                summary = stringResource(
                    if (notificationDenied) {
                        R.string.status_notification_denied
                    } else {
                        R.string.status_notification_summary
                    },
                ),
                summaryMaxLines = 3,
                switchChecked = state.notificationEnabled,
                onSwitchChange = { enabled ->
                    if (
                        enabled &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        notificationDenied = false
                        viewModel.setNotificationEnabled(enabled)
                    }
                },
            ),
        ),
        firstTone = 4,
    )
}

private fun open(context: Context, intent: Intent): Boolean =
    runCatching { context.startActivity(intent) }.isSuccess

private fun openNotificationAccess(context: Context) {
    open(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
}

@SuppressLint("BatteryLife")
private fun openBattery(context: Context, unrestricted: Boolean) {
    val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    val request = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}"),
    )
    if (unrestricted || !open(context, request)) open(context, list)
}

private fun openDontKillMyApp(context: Context) {
    val maker = Uri.encode(Build.MANUFACTURER.lowercase().replace(' ', '-'))
    open(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://dontkillmyapp.com/$maker")))
}
