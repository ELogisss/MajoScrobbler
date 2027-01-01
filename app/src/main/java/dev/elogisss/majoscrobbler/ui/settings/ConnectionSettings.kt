package dev.elogisss.majoscrobbler.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.MaxContentWidth
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.ResponsiveButtonRow
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import dev.elogisss.majoscrobbler.ui.components.expressiveSpatialSpec
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled

/** Columna desplazable y centrada que comparten la lista de servidores y el detalle. */
@Composable
private fun ConnectionColumn(
    bottomInset: Dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 24.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ConnectionProfilesPage(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onBack: (() -> Unit)?,
    bottomInset: Dp,
    onOpenProfile: (String) -> Unit,
) {
    ConnectionColumn(bottomInset) {
        PageHeader(
            title = stringResource(R.string.settings_label_connection),
            onBack = onBack,
        )
        val canDelete = canDeleteProfile(state.profiles)
        state.profiles.firstOrNull { it.active }?.let { profile ->
            ActiveServerCard(
                profile = profile,
                state = state,
                canDelete = canDelete,
                onOpen = { onOpenProfile(profile.id) },
                onRename = { viewModel.openRenameProfileDialog(profile.id) },
                onDelete = { viewModel.requestDeleteProfile(profile.id) },
            )
        }
        if (state.profileNotice) {
            StatusCard(
                icon = Icons.Filled.Check,
                text = stringResource(R.string.settings_profiles_switched),
                tone = StatusTone.SUCCESS,
            )
        }
        val others = state.profiles.filterNot { it.active }
        if (others.isNotEmpty()) {
            SectionLabel(stringResource(R.string.settings_profiles_others))
            val noUrl = stringResource(R.string.settings_profiles_no_url)
            ListGroup(
                entries = others.map { profile ->
                    ListGroupEntry(
                        icon = Icons.Filled.Dns,
                        title = profile.name,
                        summary = profile.url.ifBlank { noUrl },
                        onClick = {
                            viewModel.selectProfile(profile.id)
                            onOpenProfile(profile.id)
                        },
                        titleMaxLines = Int.MAX_VALUE,
                        summaryMaxLines = Int.MAX_VALUE,
                        trailing = {
                            Row {
                                ProfileIconAction(
                                    Icons.Filled.Edit,
                                    stringResource(R.string.settings_profiles_rename),
                                ) { viewModel.openRenameProfileDialog(profile.id) }
                                if (canDelete) {
                                    ProfileIconAction(
                                        Icons.Filled.Delete,
                                        stringResource(R.string.settings_profiles_delete),
                                    ) { viewModel.requestDeleteProfile(profile.id) }
                                }
                            }
                        },
                    )
                },
            )
        }
        Text(
            text = stringResource(R.string.settings_profiles_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LargeActionButton(
            text = stringResource(R.string.settings_profiles_add),
            icon = Icons.Filled.Add,
            onClick = viewModel::openAddProfileDialog,
            tonal = true,
        )
    }
}

/** Tarjeta destacada del servidor activo con un resumen de lo que tiene guardado. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActiveServerCard(
    profile: ServerProfileItem,
    state: SettingsUiState,
    canDelete: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().expressiveContentSize(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroBadge(
                    icon = Icons.Filled.Dns,
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                    container = MaterialTheme.colorScheme.primary,
                    content = MaterialTheme.colorScheme.onPrimary,
                )
                Box(modifier = Modifier.weight(1f))
                ProfileIconAction(
                    Icons.Filled.Edit,
                    stringResource(R.string.settings_profiles_rename),
                    onRename,
                )
                if (canDelete) {
                    ProfileIconAction(
                        Icons.Filled.Delete,
                        stringResource(R.string.settings_profiles_delete),
                        onDelete,
                    )
                }
            }
            Column {
                Text(
                    text = stringResource(R.string.settings_profiles_active),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(text = profile.name, style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = profile.url.ifBlank { stringResource(R.string.settings_profiles_no_url) },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.hasSavedApiKey) {
                    InfoPill(Icons.Filled.Key, stringResource(R.string.settings_api_key))
                }
                if (state.headers.isNotEmpty()) {
                    InfoPill(
                        Icons.Filled.Code,
                        "${stringResource(R.string.settings_tab_headers)} · ${state.headers.size}",
                    )
                }
                if (state.hasSavedAdminPassword) {
                    InfoPill(Icons.Filled.Lock, stringResource(R.string.settings_profiles_admin_pill))
                }
            }
            Button(
                onClick = onOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = ButtonDefaults.MediumContainerHeight),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(
                    text = stringResource(R.string.settings_profiles_configure),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                )
            }
        }
    }
}

@Composable
private fun InfoPill(icon: ImageVector, text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProfileIconAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        shapes = IconButtonDefaults.shapes(),
    ) {
        Icon(icon, contentDescription = description)
    }
}

@Composable
private fun HeroBadge(icon: ImageVector, shape: Shape, container: Color, content: Color) {
    Surface(
        modifier = Modifier.size(64.dp),
        shape = shape,
        color = container,
        contentColor = content,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
        }
    }
}

@Composable
internal fun ConnectionProfilePage(
    profile: ServerProfileItem,
    profileTab: ConnectionProfileTab,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    isHttp: Boolean,
    serverUrlValid: Boolean,
    showServerUrlError: Boolean,
    bottomInset: Dp,
    onBack: () -> Unit,
    onSelectProfileTab: (ConnectionProfileTab) -> Unit,
    onRequestHttpLogin: () -> Unit,
) {
    ConnectionColumn(bottomInset) {
        PageHeader(title = profile.name, onBack = onBack)
        OptionToggleGroup(
            labels = ConnectionProfileTab.entries.map { stringResource(it.labelRes) },
            selectedIndex = profileTab.ordinal,
            onSelect = { index ->
                ConnectionProfileTab.entries.getOrNull(index)?.let(onSelectProfileTab)
            },
        )
        val animations = rememberSystemAnimationsEnabled()
        val slide = expressiveSpatialSpec<androidx.compose.ui.unit.IntOffset>()
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(
            targetState = profileTab,
            transitionSpec = {
                if (!animations) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (slideInHorizontally(slide) { direction * it / 4 } + fadeIn(effects)) togetherWith
                        (slideOutHorizontally(slide) { -direction * it / 4 } + fadeOut(effects))
                }
            },
            label = "connectionProfileTab",
        ) { tab ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (tab) {
                    ConnectionProfileTab.SERVER -> ProfileServerSettingsContent(
                        state = state,
                        viewModel = viewModel,
                        isHttp = isHttp,
                        serverUrlValid = serverUrlValid,
                        showServerUrlError = showServerUrlError,
                    )

                    ConnectionProfileTab.HEADERS -> HeadersSettingsContent(state, viewModel)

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
    }
}

private enum class StatusTone { NEUTRAL, SUCCESS, ERROR }

/** Estado de una operación: insignia con forma Expressive (o indicador de carga) y texto. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusCard(
    icon: ImageVector,
    text: String,
    tone: StatusTone,
    loading: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (tone) {
        StatusTone.NEUTRAL -> scheme.surfaceContainerHigh to scheme.onSurface
        StatusTone.SUCCESS -> scheme.secondaryContainer to scheme.onSecondaryContainer
        StatusTone.ERROR -> scheme.errorContainer to scheme.onErrorContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth().expressiveContentSize(),
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val animations = rememberSystemAnimationsEnabled()
            val spatial = expressiveSpatialSpec<Float>()
            val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            AnimatedContent(
                targetState = icon to loading,
                transitionSpec = {
                    if (animations) {
                        (scaleIn(spatial) + fadeIn(effects)) togetherWith
                            (scaleOut(spatial) + fadeOut(effects))
                    } else {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    }
                },
                label = "statusBadge",
            ) { (badge, busy) ->
                if (busy) {
                    LoadingIndicator(modifier = Modifier.size(48.dp))
                } else {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = when (tone) {
                            StatusTone.NEUTRAL -> MaterialShapes.Cookie6Sided
                            StatusTone.SUCCESS -> MaterialShapes.Sunny
                            StatusTone.ERROR -> MaterialShapes.SoftBurst
                        }.toShape(),
                        color = content,
                        contentColor = container,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(badge, contentDescription = null)
                        }
                    }
                }
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LargeActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tonal: Boolean = false,
) {
    val height = ButtonDefaults.MediumContainerHeight
    val modifier = Modifier.fillMaxWidth().heightIn(min = height)
    val label: @Composable () -> Unit = {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)),
        )
        Text(
            text = text,
            style = ButtonDefaults.textStyleFor(height),
            modifier = Modifier.padding(start = ButtonDefaults.iconSpacingFor(height)),
        )
    }
    if (tonal) {
        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shapes = ButtonDefaults.shapes(),
        ) { label() }
    } else {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shapes = ButtonDefaults.shapes(),
        ) { label() }
    }
}

/** Campo de texto con icono; si es secreto, permite mostrar u ocultar lo escrito. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConnectionField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    secret: Boolean = false,
    placeholder: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    saved: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    val hidden = secret && !visible
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = supportingText?.let { { Text(it) } },
        isError = isError,
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = if (secret && value.isNotEmpty()) {
            {
                IconButton(onClick = { visible = !visible }, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = stringResource(
                            if (visible) R.string.settings_header_hide else R.string.settings_header_show,
                        ),
                    )
                }
            }
        } else if (saved) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = stringResource(R.string.settings_api_key_saved_icon),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        } else {
            null
        },
        singleLine = true,
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (secret) KeyboardType.Password else keyboardType,
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun ProfileServerSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    isHttp: Boolean,
    serverUrlValid: Boolean,
    showServerUrlError: Boolean,
) {
    SectionLabel(stringResource(R.string.settings_label_connection))
    TonalCard {
        ConnectionField(
            value = state.serverUrl,
            onValueChange = viewModel::onServerUrlChange,
            label = stringResource(R.string.settings_server_url),
            icon = Icons.Filled.Link,
            placeholder = stringResource(R.string.settings_server_url_hint),
            supportingText = if (showServerUrlError) {
                stringResource(R.string.settings_server_url_invalid)
            } else {
                null
            },
            isError = showServerUrlError,
            keyboardType = KeyboardType.Uri,
        )
        ConnectionField(
            value = state.apiKeyInput,
            onValueChange = viewModel::onApiKeyChange,
            label = stringResource(R.string.settings_api_key),
            icon = Icons.Filled.Key,
            secret = true,
            supportingText = if (!state.hasSavedApiKey) {
                stringResource(R.string.settings_api_key_not_saved)
            } else {
                null
            },
            saved = state.hasSavedApiKey,
        )
    }
    if (isHttp) {
        SettingsInfoCard(
            text = stringResource(R.string.settings_http_warning),
            tone = SettingsInfoTone.WARNING,
        )
    }

    val connection = state.connectionState
    val testing = connection == ConnectionState.Testing
    val message = when (connection) {
        ConnectionState.Idle -> null
        ConnectionState.Testing -> stringResource(R.string.settings_testing)
        ConnectionState.Ok -> stringResource(R.string.settings_test_ok)
        ConnectionState.AuthFailed -> stringResource(R.string.settings_test_auth)
        ConnectionState.ProxyAuthRequired -> stringResource(R.string.settings_test_proxy_auth)
        is ConnectionState.ServerError ->
            stringResource(R.string.settings_test_server_error, connection.statusCode)
        ConnectionState.NetworkError -> stringResource(R.string.settings_test_network)
        ConnectionState.InvalidUrl -> stringResource(R.string.settings_test_invalid_url)
    }
    if (message != null) {
        val ok = connection == ConnectionState.Ok
        StatusCard(
            icon = if (ok) Icons.Filled.Check else Icons.Filled.Warning,
            text = message,
            tone = when {
                testing -> StatusTone.NEUTRAL
                ok -> StatusTone.SUCCESS
                else -> StatusTone.ERROR
            },
            loading = testing,
        )
    }
    ResponsiveButtonRow(
        firstLabel = stringResource(R.string.settings_test),
        secondLabel = stringResource(R.string.settings_save),
        onFirst = viewModel::testConnection,
        onSecond = viewModel::save,
        firstEnabled = serverUrlValid && !testing,
        secondEnabled = serverUrlValid,
    )
    if (state.savedNotice) {
        StatusCard(
            icon = Icons.Filled.Check,
            text = stringResource(R.string.settings_saved),
            tone = StatusTone.SUCCESS,
        )
    }

    SectionLabel(stringResource(R.string.settings_label_images))
    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = Icons.Filled.Info,
                title = stringResource(R.string.settings_external_images_title),
                summary = stringResource(R.string.settings_external_images_summary),
                titleMaxLines = Int.MAX_VALUE,
                summaryMaxLines = Int.MAX_VALUE,
                badgeShape = badgeShapeFor(4),
                tone = badgeToneFor(4),
                switchChecked = state.externalImagesEnabled,
                onSwitchChange = viewModel::setExternalImagesEnabled,
            ),
        ),
    )
}

@Composable
internal fun HeadersSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    SectionLabel(stringResource(R.string.settings_headers_title))
    if (state.unreadableHeadersCount > 0) {
        SettingsInfoCard(
            text = stringResource(
                R.string.settings_headers_unreadable,
                state.unreadableHeadersCount,
            ),
            tone = SettingsInfoTone.WARNING,
        )
    }
    if (state.headers.isEmpty()) {
        StatusCard(
            icon = Icons.Filled.Code,
            text = stringResource(R.string.settings_headers_empty),
            tone = StatusTone.NEUTRAL,
        )
    }
    state.headers.forEachIndexed { index, header ->
        HeaderEditor(
            header = header,
            onNameChange = { viewModel.onHeaderNameChange(index, it) },
            onValueChange = { viewModel.onHeaderValueChange(index, it) },
            onRemove = { viewModel.removeHeader(index) },
        )
    }
    LargeActionButton(
        text = stringResource(R.string.settings_header_add),
        icon = Icons.Filled.Add,
        onClick = viewModel::addHeader,
        tonal = true,
    )

    SectionLabel(stringResource(R.string.settings_basic_title))
    TonalCard {
        ConnectionField(
            value = state.basicUserInput,
            onValueChange = viewModel::onBasicUserChange,
            label = stringResource(R.string.settings_basic_user),
            icon = Icons.Filled.Person,
        )
        ConnectionField(
            value = state.basicPasswordInput,
            onValueChange = viewModel::onBasicPasswordChange,
            label = stringResource(R.string.settings_basic_password),
            icon = Icons.Filled.Lock,
            secret = true,
        )
        LargeActionButton(
            text = stringResource(R.string.settings_basic_add),
            icon = Icons.Filled.Add,
            onClick = viewModel::addBasicAuthHeader,
            enabled = state.basicUserInput.isNotEmpty(),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeaderEditor(
    header: HeaderDraft,
    onNameChange: (String) -> Unit,
    onValueChange: (String) -> Unit,
    onRemove: () -> Unit,
) {
    TonalCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = header.name.ifBlank { stringResource(R.string.settings_header_new) },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(
                onClick = onRemove,
                modifier = Modifier.size(48.dp),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.settings_header_remove),
                )
            }
        }
        ConnectionField(
            value = header.name,
            onValueChange = onNameChange,
            label = stringResource(R.string.settings_header_name),
            icon = Icons.Filled.Code,
        )
        ConnectionField(
            value = header.value,
            onValueChange = onValueChange,
            label = stringResource(R.string.settings_header_value),
            icon = Icons.Filled.Key,
            secret = true,
        )
    }
}

@Composable
internal fun AdminSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    isHttp: Boolean,
    serverUrlValid: Boolean,
    onRequestHttpLogin: () -> Unit,
) {
    SectionLabel(stringResource(R.string.settings_admin_title))
    val active = state.adminState == AdminUiState.Active
    val loggingIn = state.adminState == AdminUiState.LoggingIn
    val failure = when (val admin = state.adminState) {
        AdminUiState.AccessDenied -> stringResource(R.string.settings_admin_access_denied)
        AdminUiState.NetworkError -> stringResource(R.string.settings_admin_network)
        AdminUiState.Invalid -> stringResource(R.string.settings_admin_invalid)
        is AdminUiState.ServerError ->
            stringResource(R.string.settings_admin_server_error, admin.statusCode)
        else -> null
    }
    StatusCard(
        icon = when {
            failure != null -> Icons.Filled.Warning
            active -> Icons.Filled.LockOpen
            else -> Icons.Filled.Lock
        },
        text = failure ?: stringResource(
            when {
                loggingIn -> R.string.settings_admin_logging_in
                active && !state.hasSavedAdminPassword -> R.string.settings_admin_active_not_saved
                active -> R.string.settings_admin_active
                state.adminState == AdminUiState.LoggedOut -> R.string.settings_admin_logged_out
                !state.hasSavedAdminPassword -> R.string.settings_admin_not_saved
                else -> R.string.settings_admin_saved
            },
        ),
        tone = when {
            failure != null -> StatusTone.ERROR
            active -> StatusTone.SUCCESS
            else -> StatusTone.NEUTRAL
        },
        loading = loggingIn,
    )
    if (isHttp) {
        SettingsInfoCard(
            text = stringResource(R.string.settings_admin_http_warning),
            tone = SettingsInfoTone.WARNING,
        )
    }
    TonalCard {
        ConnectionField(
            value = state.adminPasswordInput,
            onValueChange = viewModel::onAdminPasswordChange,
            label = stringResource(R.string.settings_admin_password),
            icon = Icons.Filled.Lock,
            secret = true,
            supportingText = if (state.hasSavedAdminPassword && state.adminPasswordInput.isEmpty()) {
                stringResource(R.string.settings_admin_password_saved_help)
            } else {
                null
            },
        )
    }
    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = Icons.Filled.Key,
                title = stringResource(R.string.settings_admin_remember),
                titleMaxLines = Int.MAX_VALUE,
                badgeShape = badgeShapeFor(1),
                tone = badgeToneFor(1),
                switchChecked = state.adminRememberPassword,
                onSwitchChange = viewModel::onAdminRememberChange,
            ),
        ),
    )
    LargeActionButton(
        text = stringResource(R.string.settings_admin_login),
        icon = Icons.Filled.LockOpen,
        onClick = { if (isHttp) onRequestHttpLogin() else viewModel.loginAdmin() },
        enabled = serverUrlValid &&
            !loggingIn &&
            (state.adminPasswordInput.isNotEmpty() || state.hasSavedAdminPassword),
    )
    if (state.hasSavedAdminPassword || active) {
        LargeActionButton(
            text = stringResource(R.string.settings_admin_logout),
            icon = Icons.Filled.Lock,
            onClick = viewModel::logoutAdmin,
            tonal = true,
        )
    }
}
