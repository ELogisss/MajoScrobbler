package dev.elogisss.majoscrobbler.ui.onboarding

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.detection.ScrobbleDetectionService
import dev.elogisss.majoscrobbler.ui.BrandMark
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.BrandLogo
import dev.elogisss.majoscrobbler.ui.components.BrandLogoBadge
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import dev.elogisss.majoscrobbler.ui.components.ConfirmDialog
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.settings.ConnectionState
import dev.elogisss.majoscrobbler.ui.settings.SettingsInfoCard
import dev.elogisss.majoscrobbler.ui.settings.SettingsInfoTone
import dev.elogisss.majoscrobbler.ui.settings.SettingsUiState
import dev.elogisss.majoscrobbler.ui.settings.SettingsViewModel
import dev.elogisss.majoscrobbler.ui.settings.isValidServerUrl
import dev.elogisss.majoscrobbler.ui.settings.normalizeServerUrl
import kotlinx.coroutines.launch

/** Pasos del flujo guiado de bienvenida. */
internal enum class OnboardingStep { WELCOME, PERMISSIONS, SERVER }

internal fun nextOnboardingStep(step: OnboardingStep): OnboardingStep? =
    OnboardingStep.entries.getOrNull(step.ordinal + 1)

internal fun previousOnboardingStep(step: OnboardingStep): OnboardingStep? =
    OnboardingStep.entries.getOrNull(step.ordinal - 1)

/**
 * Expressive plan (Bienvenida guiada):
 * - Formas: BrandMark en la cabecera, ShapedIconBadge con MaterialShapes distintos para el
 *   plan, permisos y servidor; tarjetas tonales con esquinas del tema.
 * - Movimiento: transición entre pasos con slide + fade usando defaultSpatialSpec/fastEffectsSpec
 *   del motionScheme; botones Expressive con shapes() que cambian al pulsar.
 * - Componentes: PageHeader, SectionLabel, TonalCard, ShapedIconBadge, OptionToggleGroup no
 *   aplica; botones Button/FilledTonalButton, LinearWavyProgressIndicator para el avance.
 * - Énfasis: titular headlineSmall por paso, insignias de color y estado de conexión legible.
 * - Ajustes: solo tokens del tema; textos en strings.xml/strings_restyle_r4; densidad y
 *   movimiento del usuario se respetan en tamaños y transiciones.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingScreen(
    onDone: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var notificationsGranted by remember { mutableStateOf(isNotificationAccessGranted(context)) }
    val bottomInset = LocalBottomBarInset.current
    var stepName by rememberSaveable { mutableStateOf(OnboardingStep.WELCOME.name) }
    val step = runCatching { OnboardingStep.valueOf(stepName) }.getOrDefault(OnboardingStep.WELCOME)
    val motionScheme = MaterialTheme.motionScheme
    val isHttp = normalizeServerUrl(state.serverUrl).startsWith("http://", ignoreCase = true)
    val serverUrlValid = isValidServerUrl(state.serverUrl)
    val showServerUrlError = state.serverUrl.isNotEmpty() && !serverUrlValid
    var finishAfterSave by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsGranted = isNotificationAccessGranted(context)
    }

    val finish: () -> Unit = {
        scope.launch {
            (context.applicationContext as MajoScrobblerApp)
                .container.settingsRepository.setOnboardingCompleted(true)
            onDone()
        }
    }

    LaunchedEffect(state.savedNotice, finishAfterSave) {
        if (finishAfterSave && state.savedNotice) {
            finishAfterSave = false
            finish()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(
                            R.string.onboarding_step_progress,
                            step.ordinal + 1,
                            OnboardingStep.entries.size,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    LinearWavyProgressIndicator(
                        progress = {
                            (step.ordinal + 1) / OnboardingStep.entries.size.toFloat()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }

                AnimatedContent(
                    targetState = step,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    transitionSpec = {
                        val forward = targetState.ordinal > initialState.ordinal
                        val enter = slideInHorizontally(
                            animationSpec = motionScheme.defaultSpatialSpec(),
                        ) { width -> if (forward) width / 4 else -width / 4 } +
                            fadeIn(animationSpec = motionScheme.fastEffectsSpec())
                        val exit = slideOutHorizontally(
                            animationSpec = motionScheme.defaultSpatialSpec(),
                        ) { width -> if (forward) -width / 4 else width / 4 } +
                            fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                        enter togetherWith exit
                    },
                    label = "onboardingStep",
                ) { current ->
                    when (current) {
                        OnboardingStep.WELCOME -> OnboardingWelcomeContent()
                        OnboardingStep.PERMISSIONS -> OnboardingPermissionsContent(
                            notificationsGranted = notificationsGranted,
                            onOpenNotifications = {
                                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                runCatching { context.startActivity(intent) }
                            },
                            onOpenBattery = {
                                val request = Intent(
                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:${context.packageName}"),
                                )
                                if (!runCatching { context.startActivity(request) }.isSuccess) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                                        )
                                    }
                                }
                            },
                        )

                        OnboardingStep.SERVER -> OnboardingServerContent(
                            state = state,
                            viewModel = viewModel,
                            isHttp = isHttp,
                            serverUrlValid = serverUrlValid,
                            showServerUrlError = showServerUrlError,
                        )
                    }
                }

                when (step) {
                    OnboardingStep.WELCOME -> Button(
                        onClick = {
                            nextOnboardingStep(step)?.let { stepName = it.name }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ButtonDefaults.LargeContainerHeight),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = ButtonDefaults.contentPaddingFor(
                            ButtonDefaults.LargeContainerHeight,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_start),
                            style = ButtonDefaults.textStyleFor(ButtonDefaults.LargeContainerHeight),
                        )
                    }

                    OnboardingStep.PERMISSIONS -> OnboardingNavigation(
                        backLabel = stringResource(R.string.onboarding_back),
                        onBack = {
                            previousOnboardingStep(step)?.let { stepName = it.name }
                        },
                        primaryLabel = stringResource(R.string.onboarding_next),
                        onPrimary = {
                            nextOnboardingStep(step)?.let { stepName = it.name }
                        },
                    )

                    OnboardingStep.SERVER -> OnboardingNavigation(
                        backLabel = stringResource(R.string.onboarding_back),
                        onBack = {
                            previousOnboardingStep(step)?.let { stepName = it.name }
                        },
                        primaryLabel = stringResource(R.string.onboarding_finish),
                        onPrimary = {
                            when {
                                state.serverUrl.isBlank() || state.savedNotice -> finish()
                                serverUrlValid -> {
                                    finishAfterSave = true
                                    viewModel.save()
                                }
                            }
                        },
                        primaryEnabled = state.serverUrl.isBlank() || serverUrlValid,
                    )
                }
            }
        }
    }

    if (state.pendingServerChange) {
        ConfirmDialog(
            onDismissRequest = {
                finishAfterSave = false
                viewModel.dismissServerChange()
            },
            title = stringResource(R.string.settings_server_change_confirm_title),
            message = stringResource(R.string.settings_server_change_confirm_message),
            confirmLabel = stringResource(R.string.settings_server_change_confirm_continue),
            dismissLabel = stringResource(R.string.settings_server_change_confirm_cancel),
            onConfirm = viewModel::confirmServerChange,
            onDismiss = {
                finishAfterSave = false
                viewModel.dismissServerChange()
            },
            icon = Icons.Filled.Warning,
            destructive = true,
        )
    }
}

@Composable
private fun OnboardingWelcomeContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TonalCard {
            Text(
                text = stringResource(R.string.onboarding_welcome_headline),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.onboarding_welcome_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TonalCard {
            OnboardingPlanRow(
                icon = Icons.Filled.Notifications,
                badgeIndex = 0,
                title = stringResource(R.string.onboarding_plan_permissions_title),
                body = stringResource(R.string.onboarding_plan_permissions_body),
            )
            OnboardingPlanRow(
                icon = Icons.Filled.Dns,
                badgeIndex = 1,
                title = stringResource(R.string.onboarding_plan_server_title),
                body = stringResource(R.string.onboarding_plan_server_body),
            )
            OnboardingPlanRow(
                icon = Icons.Filled.CheckCircle,
                badgeIndex = 2,
                title = stringResource(R.string.onboarding_plan_ready_title),
                body = stringResource(R.string.onboarding_plan_ready_body),
            )
        }
    }
}

@Composable
private fun OnboardingPlanRow(
    icon: ImageVector,
    badgeIndex: Int,
    title: String,
    body: String,
) {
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
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnboardingPermissionsContent(
    notificationsGranted: Boolean,
    onOpenNotifications: () -> Unit,
    onOpenBattery: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.onboarding_permissions_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.onboarding_permissions_body),
            style = MaterialTheme.typography.bodyMedium,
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
            onAction = onOpenNotifications,
        )
        OnboardingCard(
            icon = Icons.Filled.Lock,
            badgeIndex = 1,
            title = stringResource(R.string.onboarding_battery_title),
            body = stringResource(R.string.onboarding_battery_body),
            status = null,
            statusGranted = false,
            actionLabel = stringResource(R.string.onboarding_battery_open),
            onAction = onOpenBattery,
        )
    }
}

@Composable
private fun OnboardingServerContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    isHttp: Boolean,
    serverUrlValid: Boolean,
    showServerUrlError: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BrandLogoBadge(
                logo = BrandLogo.MALOJA,
                shape = badgeShapeFor(0),
                tone = badgeToneFor(0),
                logoSize = 30.dp,
            )
            Text(
                text = stringResource(R.string.onboarding_server_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = stringResource(R.string.onboarding_server_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SectionLabel(stringResource(R.string.onboarding_server_section))
        TonalCard {
            OutlinedTextField(
                value = state.serverUrl,
                onValueChange = viewModel::onServerUrlChange,
                label = { Text(stringResource(R.string.settings_server_url)) },
                placeholder = { Text(stringResource(R.string.settings_server_url_hint)) },
                isError = showServerUrlError,
                supportingText = if (showServerUrlError) {
                    { Text(stringResource(R.string.settings_server_url_invalid)) }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.apiKeyInput,
                onValueChange = viewModel::onApiKeyChange,
                label = { Text(stringResource(R.string.settings_api_key)) },
                supportingText = if (!state.hasSavedApiKey) {
                    { Text(stringResource(R.string.settings_api_key_not_saved)) }
                } else {
                    null
                },
                trailingIcon = if (state.hasSavedApiKey) {
                    {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = stringResource(R.string.settings_api_key_saved_icon),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    null
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (isHttp) {
            SettingsInfoCard(
                text = stringResource(R.string.settings_http_warning),
                tone = SettingsInfoTone.WARNING,
            )
        }
        OnboardingConnectionResult(state.connectionState)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledTonalButton(
                onClick = viewModel::testConnection,
                enabled = serverUrlValid && state.connectionState != ConnectionState.Testing,
                modifier = Modifier
                    .weight(1f)
                    .height(ButtonDefaults.MinHeight),
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
            ) {
                Text(
                    text = stringResource(R.string.settings_test),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                )
            }
            Button(
                onClick = viewModel::save,
                enabled = serverUrlValid,
                modifier = Modifier
                    .weight(1f)
                    .height(ButtonDefaults.MinHeight),
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
            ) {
                Text(
                    text = stringResource(R.string.settings_save),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                )
            }
        }
        if (state.savedNotice) {
            Text(
                text = stringResource(R.string.settings_saved),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun OnboardingConnectionResult(connection: ConnectionState) {
    val message = when (connection) {
        ConnectionState.Idle -> null
        ConnectionState.Testing -> stringResource(R.string.onboarding_testing_connection)
        ConnectionState.Ok -> stringResource(R.string.settings_test_ok)
        ConnectionState.AuthFailed -> stringResource(R.string.settings_test_auth)
        ConnectionState.ProxyAuthRequired -> stringResource(R.string.settings_test_proxy_auth)
        is ConnectionState.ServerError -> stringResource(
            R.string.settings_test_server_error,
            connection.statusCode,
        )
        ConnectionState.NetworkError -> stringResource(R.string.settings_test_network)
        ConnectionState.InvalidUrl -> stringResource(R.string.settings_test_invalid_url)
    }
    if (message != null) {
        val isError = connection != ConnectionState.Testing && connection != ConnectionState.Ok
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            },
        )
    }
}

@Composable
private fun OnboardingNavigation(
    backLabel: String,
    onBack: () -> Unit,
    primaryLabel: String,
    onPrimary: () -> Unit,
    primaryEnabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalButton(
            onClick = onBack,
            modifier = Modifier
                .weight(1f)
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = backLabel,
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
        Button(
            onClick = onPrimary,
            enabled = primaryEnabled,
            modifier = Modifier
                .weight(1f)
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = primaryLabel,
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
    }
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
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ButtonDefaults.MinHeight),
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
