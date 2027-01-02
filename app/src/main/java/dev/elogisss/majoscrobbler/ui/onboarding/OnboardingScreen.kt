package dev.elogisss.majoscrobbler.ui.onboarding

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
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
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import dev.elogisss.majoscrobbler.ui.settings.AdminSettingsContent
import dev.elogisss.majoscrobbler.ui.settings.ConnectionProfileTab
import dev.elogisss.majoscrobbler.ui.settings.HeadersSettingsContent
import dev.elogisss.majoscrobbler.ui.settings.ProfileServerSettingsContent
import dev.elogisss.majoscrobbler.ui.settings.SettingsUiState
import dev.elogisss.majoscrobbler.ui.settings.SettingsViewModel
import dev.elogisss.majoscrobbler.ui.settings.isValidServerUrl
import dev.elogisss.majoscrobbler.ui.settings.normalizeServerUrl
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled
import kotlinx.coroutines.launch

/** Pasos del flujo guiado de bienvenida. */
internal enum class OnboardingStep { WELCOME, PERMISSIONS, SERVER }

internal fun nextOnboardingStep(step: OnboardingStep): OnboardingStep? =
    OnboardingStep.entries.getOrNull(step.ordinal + 1)

internal fun previousOnboardingStep(step: OnboardingStep): OnboardingStep? =
    OnboardingStep.entries.getOrNull(step.ordinal - 1)

/**
 * Expressive plan (Bienvenida guiada):
 * - Formas: héroe Cookie12Sided con satélites, insignias y puntos de avance en píldora.
 * - Movimiento: springs del motionScheme en la entrada del héroe, los puntos y las tarjetas;
 *   sin animación si el sistema las desactiva.
 * - Componentes: HorizontalPager, Button, FilledTonalIconButton, OptionToggleGroup, TonalCard.
 * - Responsivo: la portada pasa a dos columnas desde 600 dp.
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
    var batteryGranted by remember { mutableStateOf(isBatteryUnrestricted(context)) }
    val bottomInset = LocalBottomBarInset.current
    val animationsEnabled = rememberSystemAnimationsEnabled()
    var stepName by rememberSaveable { mutableStateOf(OnboardingStep.WELCOME.name) }
    val initialStep = remember {
        runCatching { OnboardingStep.valueOf(stepName) }.getOrDefault(OnboardingStep.WELCOME)
    }
    val pagerState = rememberPagerState(
        initialPage = initialStep.ordinal,
        pageCount = { OnboardingStep.entries.size },
    )
    val step = OnboardingStep.entries.getOrElse(pagerState.currentPage) {
        OnboardingStep.WELCOME
    }
    val motionScheme = MaterialTheme.motionScheme
    val isHttp = normalizeServerUrl(state.serverUrl).startsWith("http://", ignoreCase = true)
    val serverUrlValid = isValidServerUrl(state.serverUrl)
    val showServerUrlError = state.serverUrl.isNotEmpty() && !serverUrlValid
    var finishAfterSave by remember { mutableStateOf(false) }
    var pendingHttpAdminLogin by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            OnboardingStep.entries.getOrNull(page)?.let { stepName = it.name }
        }
    }
    val goToStep: (OnboardingStep) -> Unit = { target ->
        scope.launch {
            if (animationsEnabled) {
                pagerState.animateScrollToPage(
                    page = target.ordinal,
                    animationSpec = motionScheme.defaultSpatialSpec(),
                )
            } else {
                pagerState.scrollToPage(target.ordinal)
            }
        }
    }
    BackHandler(enabled = step != OnboardingStep.WELCOME) {
        previousOnboardingStep(step)?.let(goToStep)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsGranted = isNotificationAccessGranted(context)
        batteryGranted = isBatteryUnrestricted(context)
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

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        color = Color.Transparent,
    ) {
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
                StepDots(current = step.ordinal)

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    pageSpacing = 24.dp,
                    key = { page -> OnboardingStep.entries[page].name },
                ) { page ->
                    when (OnboardingStep.entries[page]) {
                        OnboardingStep.WELCOME -> OnboardingWelcomeContent(animationsEnabled)
                        OnboardingStep.PERMISSIONS -> OnboardingPermissionsContent(
                            notificationsGranted = notificationsGranted,
                            batteryGranted = batteryGranted,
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
                            onRequestHttpLogin = { pendingHttpAdminLogin = true },
                        )
                    }
                }

                OnboardingNavigation(
                    onBack = previousOnboardingStep(step)?.let { previous ->
                        { goToStep(previous) }
                    },
                    primaryLabel = stringResource(
                        when (step) {
                            OnboardingStep.WELCOME -> R.string.onboarding_start
                            OnboardingStep.PERMISSIONS -> R.string.onboarding_next
                            OnboardingStep.SERVER -> if (state.serverUrl.isBlank()) {
                                R.string.welcome_skip
                            } else {
                                R.string.onboarding_finish
                            }
                        },
                    ),
                    onPrimary = {
                        val next = nextOnboardingStep(step)
                        when {
                            next != null -> goToStep(next)
                            state.serverUrl.isBlank() || state.savedNotice -> finish()
                            serverUrlValid -> {
                                finishAfterSave = true
                                viewModel.save()
                            }
                        }
                    },
                    primaryEnabled = step != OnboardingStep.SERVER ||
                        state.serverUrl.isBlank() || serverUrlValid,
                )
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
    if (pendingHttpAdminLogin) {
        ConfirmDialog(
            onDismissRequest = { pendingHttpAdminLogin = false },
            title = stringResource(R.string.settings_admin_http_confirm_title),
            message = stringResource(R.string.settings_admin_http_confirm_message),
            confirmLabel = stringResource(R.string.settings_admin_http_confirm_send),
            dismissLabel = stringResource(R.string.settings_admin_http_confirm_cancel),
            onConfirm = {
                pendingHttpAdminLogin = false
                viewModel.loginAdmin()
            },
            icon = Icons.Filled.Warning,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StepDots(current: Int) {
    val description = stringResource(
        R.string.onboarding_step_progress,
        current + 1,
        OnboardingStep.entries.size,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        OnboardingStep.entries.forEach { entry ->
            val width by animateDpAsState(
                targetValue = if (entry.ordinal == current) 40.dp else 10.dp,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "stepDot",
            )
            Box(
                modifier = Modifier
                    .height(10.dp)
                    .width(width.coerceAtLeast(0.dp))
                    .background(
                        color = if (entry.ordinal <= current) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        shape = CircleShape,
                    ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnboardingWelcomeContent(animationsEnabled: Boolean) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val heroSize = min(min(if (wide) maxWidth / 2 else maxWidth * 0.72f, maxHeight * 0.5f), 300.dp)
        val text: @Composable () -> Unit = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_welcome_headline),
                    style = MaterialTheme.typography.displaySmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.welcome_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight),
            verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (wide) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    WelcomeHero(heroSize, animationsEnabled)
                    Box(modifier = Modifier.weight(1f)) { text() }
                }
            } else {
                WelcomeHero(heroSize, animationsEnabled)
                text()
            }
        }
    }
}

/** Logo sobre una galleta expresiva; cada toque la hace girar con un muelle. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomeHero(size: Dp, animationsEnabled: Boolean) {
    var turns by rememberSaveable { mutableIntStateOf(0) }
    var entered by remember { mutableStateOf(!animationsEnabled) }
    LaunchedEffect(Unit) { entered = true }
    val rotation by animateFloatAsState(
        targetValue = if (entered) turns * 90f else -90f,
        animationSpec = if (animationsEnabled) {
            MaterialTheme.motionScheme.slowSpatialSpec()
        } else {
            snap()
        },
        label = "heroRotation",
    )
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.6f,
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "heroScale",
    )
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = rotation }
                .clip(MaterialShapes.Cookie12Sided.toShape())
                .background(scheme.primaryContainer)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { if (animationsEnabled) turns++ },
        )
        BrandMark(size = size * 0.5f, tint = scheme.onPrimaryContainer)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(size * 0.22f)
                .graphicsLayer { rotationZ = -rotation }
                .background(scheme.tertiary, MaterialShapes.Clover4Leaf.toShape()),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(size * 0.18f)
                .graphicsLayer { rotationZ = rotation }
                .background(scheme.secondary, MaterialShapes.Sunny.toShape()),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnboardingPermissionsContent(
    notificationsGranted: Boolean,
    batteryGranted: Boolean,
    onOpenNotifications: () -> Unit,
    onOpenBattery: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.onboarding_permissions_title),
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(
                R.string.welcome_permissions_count,
                listOf(notificationsGranted, batteryGranted).count { it },
            ),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        PermissionCard(
            icon = Icons.Filled.Notifications,
            badgeIndex = 0,
            title = stringResource(R.string.onboarding_notifications_title),
            body = stringResource(R.string.onboarding_notifications_body),
            granted = notificationsGranted,
            actionLabel = stringResource(R.string.onboarding_notifications_open),
            onAction = onOpenNotifications,
        )
        PermissionCard(
            icon = Icons.Filled.Lock,
            badgeIndex = 1,
            title = stringResource(R.string.onboarding_battery_title),
            body = stringResource(R.string.onboarding_battery_body),
            granted = batteryGranted,
            actionLabel = stringResource(R.string.onboarding_battery_open),
            onAction = onOpenBattery,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionCard(
    icon: ImageVector,
    badgeIndex: Int,
    title: String,
    body: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .expressiveContentSize(),
        shape = if (granted) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.large,
        color = if (granted) scheme.primaryContainer else scheme.surfaceContainerHigh,
        contentColor = if (granted) scheme.onPrimaryContainer else scheme.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ShapedIconBadge(
                    icon = if (granted) Icons.Filled.Check else icon,
                    shape = badgeShapeFor(badgeIndex),
                    tone = badgeToneFor(badgeIndex),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (granted) {
                            stringResource(R.string.onboarding_notifications_granted)
                        } else {
                            body
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (!granted) {
                Button(
                    onClick = onAction,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun OnboardingServerContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    isHttp: Boolean,
    serverUrlValid: Boolean,
    showServerUrlError: Boolean,
    onRequestHttpLogin: () -> Unit,
) {
    var tabName by rememberSaveable { mutableStateOf(ConnectionProfileTab.SERVER.name) }
    val tab = runCatching { ConnectionProfileTab.valueOf(tabName) }
        .getOrDefault(ConnectionProfileTab.SERVER)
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
                style = MaterialTheme.typography.headlineMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = stringResource(R.string.welcome_server_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OptionToggleGroup(
            labels = ConnectionProfileTab.entries.map { stringResource(it.labelRes) },
            selectedIndex = tab.ordinal,
            onSelect = { index ->
                ConnectionProfileTab.entries.getOrNull(index)?.let { tabName = it.name }
            },
        )
        when (tab) {
            ConnectionProfileTab.SERVER -> ProfileServerSettingsContent(
                state = state,
                viewModel = viewModel,
                isHttp = isHttp,
                serverUrlValid = serverUrlValid,
                showServerUrlError = showServerUrlError,
            )

            ConnectionProfileTab.HEADERS -> HeadersSettingsContent(
                state = state,
                viewModel = viewModel,
            )

            ConnectionProfileTab.ADMIN -> AdminSettingsContent(
                state = state,
                viewModel = viewModel,
                isHttp = isHttp,
                serverUrlValid = serverUrlValid,
                onRequestHttpLogin = onRequestHttpLogin,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnboardingNavigation(
    onBack: (() -> Unit)?,
    primaryLabel: String,
    onPrimary: () -> Unit,
    primaryEnabled: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            FilledTonalIconButton(
                onClick = onBack,
                modifier = Modifier.size(ButtonDefaults.MediumContainerHeight),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.onboarding_back),
                )
            }
        }
        Button(
            onClick = onPrimary,
            enabled = primaryEnabled,
            modifier = Modifier
                .weight(1f)
                .height(ButtonDefaults.MediumContainerHeight),
            shapes = ButtonDefaults.shapes(),
        ) {
            Text(text = primaryLabel, style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun isBatteryUnrestricted(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) == true

private fun isNotificationAccessGranted(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners",
    ) ?: return false
    val expected = ComponentName(context, ScrobbleDetectionService::class.java)
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
}
