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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings as SettingsIcon
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.detection.ListenerRebinder
import dev.elogisss.majoscrobbler.detection.ScrobblerProblem
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.MaxContentWidth
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize

/** Permisos que se comprueban: notificaciones y batería. */
private const val PERMISSION_COUNT = 2

/** A partir de este ancho el aviso pone la acción en la misma fila. */
private val WideMinWidth = 600.dp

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
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) {
                BoxWithConstraints {
                    val wide = maxWidth >= WideMinWidth
                    Column(
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ErrorBadge()
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.status_inactive),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(problemText(shownProblem)),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            if (wide) FixButton(onFix)
                            IconButton(
                                onClick = viewModel::dismiss,
                                modifier = Modifier.size(48.dp),
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.status_ignore),
                                )
                            }
                        }
                        if (!wide) FixButton(onFix, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ErrorBadge() {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(MaterialTheme.colorScheme.error, MaterialShapes.SoftBurst.toShape()),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onError,
            modifier = Modifier.size(24.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FixButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        ),
    ) {
        Text(stringResource(R.string.status_fix))
    }
}

/** Estado principal: figura que cambia con el estado, titular grande y acción directa. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusHero(
    problem: ScrobblerProblem?,
    readyCount: Int,
    onFix: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val active = problem == null
    val container by animateColorAsState(
        targetValue = if (active) scheme.primaryContainer else scheme.errorContainer,
        animationSpec = motion.defaultEffectsSpec(),
        label = "statusContainer",
    )
    val content = if (active) scheme.onPrimaryContainer else scheme.onErrorContainer
    val accent = if (active) scheme.primary else scheme.error
    val onAccent = if (active) scheme.onPrimary else scheme.onError
    val progress by animateFloatAsState(
        targetValue = readyCount / PERMISSION_COUNT.toFloat(),
        animationSpec = motion.slowSpatialSpec(),
        label = "statusReady",
    )
    val scaleSpec = motion.defaultSpatialSpec<Float>()
    val fadeSpec = motion.defaultEffectsSpec<Float>()

    Surface(
        modifier = Modifier.fillMaxWidth().expressiveContentSize(),
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        contentColor = content,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedContent(
                targetState = active,
                transitionSpec = {
                    (scaleIn(scaleSpec) + fadeIn(fadeSpec)) togetherWith
                        (scaleOut(scaleSpec) + fadeOut(fadeSpec))
                },
                label = "statusShape",
            ) { isActive ->
                val shape = if (isActive) MaterialShapes.Cookie12Sided else MaterialShapes.SoftBurst
                Box(
                    modifier = Modifier.size(112.dp).background(accent, shape.toShape()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Filled.Check else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = onAccent,
                        modifier = Modifier.size(48.dp),
                    )
                }
            }
            Text(
                text = stringResource(
                    if (active) R.string.status_active else R.string.status_inactive,
                ),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(problem?.let(::problemText) ?: R.string.status_active_summary),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            LinearWavyProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = accent,
                trackColor = scheme.surfaceContainerHighest,
            )
            Text(
                text = stringResource(R.string.status_ready_count, readyCount, PERMISSION_COUNT),
                style = MaterialTheme.typography.labelLarge,
            )
            if (onFix != null) FixButton(onFix, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun CheckMark(ready: Boolean) {
    Icon(
        imageVector = if (ready) Icons.Filled.CheckCircle else Icons.Filled.Warning,
        contentDescription = null,
        tint = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        modifier = Modifier.size(24.dp),
    )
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

    StatusHero(
        problem = problem,
        readyCount = listOf(state.accessGranted, state.batteryUnrestricted).count { it },
        onFix = when (problem) {
            ScrobblerProblem.NO_ACCESS -> { { openNotificationAccess(context) } }
            ScrobblerProblem.DISCONNECTED -> {
                { ListenerRebinder.from(context).ensureConnected() }
            }
            ScrobblerProblem.NO_SERVER -> onOpenConnection
            null -> null
        },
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
                trailing = { CheckMark(state.accessGranted) },
                summaryMaxLines = 4,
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
                trailing = { CheckMark(state.batteryUnrestricted) },
            ),
            ListGroupEntry(
                icon = Icons.Filled.Info,
                title = stringResource(R.string.status_dkma_title),
                summary = stringResource(R.string.status_dkma_summary),
                summaryMaxLines = 4,
                onClick = { openDontKillMyApp(context) },
                trailing = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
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
