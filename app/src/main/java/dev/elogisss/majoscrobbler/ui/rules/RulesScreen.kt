package dev.elogisss.majoscrobbler.ui.rules

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explicit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.rules.RulePresets
import dev.elogisss.majoscrobbler.rules.RuleType
import dev.elogisss.majoscrobbler.rules.ScrobbleRule
import dev.elogisss.majoscrobbler.rules.hasActivePreset
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.apps.AppInfo
import dev.elogisss.majoscrobbler.ui.apps.AppSelector
import dev.elogisss.majoscrobbler.ui.apps.InstalledAppsState
import dev.elogisss.majoscrobbler.ui.apps.appDisplayName
import dev.elogisss.majoscrobbler.ui.apps.rememberInstalledApps
import dev.elogisss.majoscrobbler.ui.components.AppSnackbarEffect
import dev.elogisss.majoscrobbler.ui.components.AppSnackbarHost
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import dev.elogisss.majoscrobbler.ui.components.ConfirmDialog
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.PagedTabs
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.nav.horizontalEnter
import dev.elogisss.majoscrobbler.ui.nav.horizontalExit
import dev.elogisss.majoscrobbler.ui.nav.settingsOverlayMotionSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Expressive plan (Reglas):
 * - Formas: ShapedIconBadge con MaterialShapes distinto por regla/preset (badgeShapeFor),
 *   tarjetas tonales TonalCard y filas unidas ListGroup/ListRow; PageHeader con volver tonal;
 *   Button/FilledTonalButton con ButtonDefaults.shapes().
 * - Movimiento: pestañas y selectores con ToggleButton conectados cuyas formas cambian al pulsar;
 *   escalas de insignias de apps con motionScheme.defaultSpatialSpec().
 * - Componentes Expressive: PageHeader, SectionLabel, TonalCard, ListGroup/ListRow, ToggleButton
 *   conectados, Switch, AlertDialog de confirmación, LoadingIndicator y AppSelector reutilizable.
 * - Énfasis: título headlineMedium, etiquetas de sección en primary, resumen por regla con
 *   tipo/patrón/campos/opciones/apps y botón principal MediumContainerHeight.
 * - Ajustes: solo tokens del tema (colorScheme, typography, shapes, motionScheme), fondo
 *   transparente, CenteredMaxWidth, LocalBottomBarInset; textos en strings.xml.
 * - En Ajustes ancho va integrada en el panel derecho, sin flecha de volver.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RulesScreen(
    onBack: (() -> Unit)? = null,
    minimalMotion: Boolean = false,
    animationsEnabled: Boolean = true,
    viewModel: RulesViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val appsHandle = rememberInstalledApps()
    val editor = state.editor
    val editorVisible = editor != null
    val bottomInset = LocalBottomBarInset.current
    val motionScheme = MaterialTheme.motionScheme
    val snackbarHostState = remember { SnackbarHostState() }
    val savedMessage = if (state.savedNotice) stringResource(R.string.rules_saved) else null
    AppSnackbarEffect(
        message = savedMessage,
        hostState = snackbarHostState,
        onShown = viewModel::clearSavedNotice,
    )
    val backProgress = remember { Animatable(0f) }
    PredictiveBackHandler(enabled = editorVisible) { backEvent ->
        try {
            backEvent.collect { event -> backProgress.snapTo(event.progress) }
            viewModel.closeEditor()
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                if (animationsEnabled) {
                    backProgress.animateTo(0f, settingsOverlayMotionSpec())
                } else {
                    backProgress.snapTo(0f)
                }
            }
        } finally {
            withContext(NonCancellable) { backProgress.snapTo(0f) }
        }
    }
    var selectedTab by rememberSaveable { mutableStateOf(RulesTab.RULES) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val installedInfos = (appsHandle.state as? InstalledAppsState.Loaded)
        ?.apps
        ?.map { it.info }
        .orEmpty()

    if (pendingDeleteId != null) {
        val pendingRule = state.config.rules.firstOrNull { it.id == pendingDeleteId }
        val ruleName = pendingRule?.let { rule ->
            rule.name.ifBlank { ruleTypeLabel(rule) }
        }.orEmpty()
        ConfirmDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = stringResource(R.string.rules_delete_confirm_title),
            message = stringResource(R.string.rules_delete_confirm_message, ruleName),
            confirmLabel = stringResource(R.string.rules_delete_confirm_ok),
            dismissLabel = stringResource(R.string.rules_delete_confirm_cancel),
            onConfirm = {
                pendingDeleteId?.let(viewModel::deleteRule)
                pendingDeleteId = null
            },
            icon = Icons.Filled.Delete,
            destructive = true,
        )
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
        Box(modifier = Modifier.fillMaxSize()) {
            CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = editor,
                    contentKey = { it != null },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = backProgress.value * size.width
                        },
                    transitionSpec = {
                        val opening = targetState != null
                        val direction = if (opening) 1 else -1
                        horizontalEnter(
                            motionScheme = motionScheme,
                            minimalMotion = minimalMotion,
                            direction = direction,
                            animationsEnabled = animationsEnabled,
                        ) togetherWith horizontalExit(
                            motionScheme = motionScheme,
                            minimalMotion = minimalMotion,
                            direction = direction,
                            animationsEnabled = animationsEnabled,
                        )
                    },
                    label = "rulesEditor",
                ) { currentEditor ->
                    if (currentEditor != null) {
                        RuleEditorScreen(
                            editor = currentEditor,
                            appsState = appsHandle.state,
                            onReloadApps = appsHandle.reload,
                            onDraftChange = viewModel::onDraftChange,
                            onSampleChange = viewModel::onSampleChange,
                            onSave = viewModel::saveEditor,
                            onBack = viewModel::closeEditor,
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 24.dp, top = 24.dp, end = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                PageHeader(
                                    title = stringResource(R.string.rules_title),
                                    onBack = onBack,
                                )
                            }

                            PagedTabs(
                                tabs = RulesTab.entries.map { tab ->
                                    stringResource(
                                        when (tab) {
                                            RulesTab.RULES -> R.string.rules_tab_rules
                                            RulesTab.PRESETS -> R.string.rules_tab_presets
                                            RulesTab.TESTER -> R.string.rules_tab_tester
                                        },
                                    )
                                },
                                selectedIndex = selectedTab.ordinal,
                                onSelect = { selectedTab = RulesTab.entries[it] },
                                statePrefix = "rules",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(top = 16.dp),
                            ) { page ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 24.dp + bottomInset),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    when (RulesTab.entries[page]) {
                                        RulesTab.RULES -> RulesListTab(
                                            rules = state.config.rules,
                                            installedApps = installedInfos,
                                            onAdd = { viewModel.openNewRule(RuleType.REPLACEMENT) },
                                            onEdit = viewModel::openEditRule,
                                            onToggleEnabled = viewModel::toggleRuleEnabled,
                                            onMove = viewModel::moveRule,
                                            onRequestDelete = { pendingDeleteId = it },
                                            onShowPresets = { selectedTab = RulesTab.PRESETS },
                                        )

                                        RulesTab.PRESETS -> PresetsTab(
                                            rules = state.config.rules,
                                            onTogglePreset = viewModel::togglePreset,
                                        )

                                        RulesTab.TESTER -> TesterTab(
                                            state = state,
                                            appsState = appsHandle.state,
                                            installedApps = installedInfos,
                                            onReloadApps = appsHandle.reload,
                                            viewModel = viewModel,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            AppSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun RulesListTab(
    rules: List<ScrobbleRule>,
    installedApps: List<AppInfo>,
    onAdd: () -> Unit,
    onEdit: (ScrobbleRule) -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onMove: (String, Int) -> Unit,
    onRequestDelete: (String) -> Unit,
    onShowPresets: () -> Unit,
) {
    if (rules.isNotEmpty()) SectionLabel(stringResource(R.string.rules_current))
    if (rules.isEmpty()) {
        RulesHero(
            icon = Icons.Filled.AutoFixHigh,
            title = stringResource(R.string.rules_empty_title),
            text = stringResource(R.string.rules_empty),
        ) {
            FilledTonalButton(
                onClick = onShowPresets,
                modifier = Modifier.fillMaxWidth(),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.rules_see_presets))
            }
        }
    } else {
        ListGroup(
            entries = rules.mapIndexed { index, rule ->
                ListGroupEntry(
                    icon = ruleIcon(rule),
                    title = rule.name.ifBlank { ruleTypeLabel(rule) },
                    summary = describeRule(rule, installedApps),
                    modifier = Modifier.toggleable(
                        value = rule.enabled,
                        role = Role.Switch,
                        onValueChange = { onToggleEnabled(rule.id, it) },
                    ),
                    trailing = {
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = null,
                        )
                    },
                    extra = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            IconButton(
                                onClick = { onEdit(rule) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.rules_edit),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                onClick = { onMove(rule.id, -1) },
                                enabled = index > 0,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = stringResource(R.string.rules_move_up),
                                )
                            }
                            IconButton(
                                onClick = { onMove(rule.id, 1) },
                                enabled = index < rules.lastIndex,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.rules_move_down),
                                )
                            }
                            IconButton(
                                onClick = { onRequestDelete(rule.id) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = stringResource(R.string.rules_delete),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    },
                    badgeShape = badgeShapeFor(index),
                    tone = badgeToneFor(index),
                )
            },
        )
    }

    Button(
        onClick = onAdd,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier
            .fillMaxWidth()
            .height(ButtonDefaults.MinHeight),
        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
    ) {
        Icon(Icons.Filled.Add, contentDescription = null)
        Text(
            text = stringResource(R.string.rules_new_rule),
            style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PresetsTab(
    rules: List<ScrobbleRule>,
    onTogglePreset: (ScrobbleRule) -> Unit,
) {
    val active = RulePresets.all.count { rules.hasActivePreset(it.id) }
    val progress by animateFloatAsState(
        targetValue = active / RulePresets.all.size.coerceAtLeast(1).toFloat(),
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "presetsActive",
    )
    RulesHero(
        icon = Icons.Filled.AutoFixHigh,
        title = stringResource(R.string.rules_presets_active, active, RulePresets.all.size),
        text = stringResource(R.string.rules_presets_hint),
    ) {
        LinearWavyProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
    val sourceIds = setOf(RulePresets.extractArtistTitle.id, RulePresets.onlySongsKoda.id)
    val (source, clean) = RulePresets.all.partition { it.id in sourceIds }
    AdaptiveColumns(
        first = {
            SectionLabel(stringResource(R.string.rules_presets_clean_section))
            PresetGroup(clean, firstBadge = 0, rules = rules, onTogglePreset = onTogglePreset)
        },
        second = {
            SectionLabel(stringResource(R.string.rules_presets_source_section))
            PresetGroup(source, firstBadge = 5, rules = rules, onTogglePreset = onTogglePreset)
        },
    )
}

@Composable
private fun PresetGroup(
    presets: List<ScrobbleRule>,
    firstBadge: Int,
    rules: List<ScrobbleRule>,
    onTogglePreset: (ScrobbleRule) -> Unit,
) {
    ListGroup(
        entries = presets.mapIndexed { index, preset ->
            val active = rules.hasActivePreset(preset.id)
            ListGroupEntry(
                icon = presetIcon(preset),
                title = preset.name,
                summary = presetDescription(preset),
                summaryMaxLines = Int.MAX_VALUE,
                containerColor = if (active) MaterialTheme.colorScheme.secondaryContainer else null,
                contentColor = if (active) MaterialTheme.colorScheme.onSecondaryContainer else null,
                modifier = Modifier.toggleable(
                    value = active,
                    role = Role.Switch,
                    onValueChange = { onTogglePreset(preset) },
                ),
                trailing = {
                    Switch(
                        checked = active,
                        onCheckedChange = null,
                    )
                },
                badgeShape = badgeShapeFor(firstBadge + index),
                tone = badgeToneFor(firstBadge + index),
            )
        },
    )
}

private fun presetIcon(preset: ScrobbleRule): ImageVector = when (preset.id) {
    RulePresets.remastered.id -> Icons.Filled.AutoFixHigh
    RulePresets.singleEp.id -> Icons.Filled.Album
    RulePresets.explicitClean.id -> Icons.Filled.Explicit
    RulePresets.albumVersion.id -> Icons.Filled.LibraryMusic
    RulePresets.extractArtistTitle.id -> Icons.AutoMirrored.Filled.CallSplit
    RulePresets.onlySongsKoda.id -> Icons.Filled.MusicNote
    else -> ruleIcon(preset)
}

@Composable
private fun TesterTab(
    state: RulesUiState,
    appsState: InstalledAppsState,
    installedApps: List<AppInfo>,
    onReloadApps: () -> Unit,
    viewModel: RulesViewModel,
) {
    var showAppPicker by rememberSaveable { mutableStateOf(false) }
    SectionLabel(stringResource(R.string.rules_tester))
    TonalCard {
        RuleTextField(
            value = state.testTitle,
            onValueChange = viewModel::onTestTitleChange,
            label = { Text(stringResource(R.string.rules_test_title)) },
            modifier = Modifier.fillMaxWidth(),
        )
        RuleTextField(
            value = state.testArtist,
            onValueChange = viewModel::onTestArtistChange,
            label = { Text(stringResource(R.string.rules_test_artist)) },
            modifier = Modifier.fillMaxWidth(),
        )
        RuleTextField(
            value = state.testAlbum,
            onValueChange = viewModel::onTestAlbumChange,
            label = { Text(stringResource(R.string.rules_test_album)) },
            modifier = Modifier.fillMaxWidth(),
        )
        RuleTextField(
            value = state.testAlbumArtist,
            onValueChange = viewModel::onTestAlbumArtistChange,
            label = { Text(stringResource(R.string.rules_test_album_artist)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = if (state.testAppPackage.isBlank()) {
                stringResource(R.string.rules_test_no_app)
            } else {
                stringResource(
                    R.string.rules_test_selected_app,
                    appDisplayName(state.testAppPackage, installedApps),
                )
            },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        FilledTonalButton(
            onClick = { showAppPicker = !showAppPicker },
            modifier = Modifier
                .fillMaxWidth()
                .height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = stringResource(
                    if (showAppPicker) R.string.rules_test_hide_app else R.string.rules_test_choose_app,
                ),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
        AnimatedVisibility(
            visible = showAppPicker,
            enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
        ) {
            AppSelector(
                selected = state.testAppPackage.takeIf { it.isNotBlank() }?.let(::setOf).orEmpty(),
                onSelectionChange = { selection ->
                    viewModel.onTestAppChange(selection.firstOrNull().orEmpty())
                },
                appsState = appsState,
                onReload = onReloadApps,
                multiple = false,
                limitToPlayerPreview = true,
            )
        }
        Button(
            onClick = viewModel::runTest,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier
                .fillMaxWidth()
                .height(ButtonDefaults.MinHeight),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Text(
                modifier = Modifier.padding(start = 8.dp),
                text = stringResource(R.string.rules_test_run),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
    }
    state.testResult?.let { result ->
        SectionLabel(stringResource(R.string.rules_test_result_title))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Text(
                text = result,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(20.dp),
            )
        }
    }
}

private enum class RulesTab { RULES, PRESETS, TESTER }

private fun ruleIcon(rule: ScrobbleRule): ImageVector = when (rule) {
    is ScrobbleRule.Replacement -> Icons.Filled.Edit
    is ScrobbleRule.Extract -> Icons.Filled.Search
    is ScrobbleRule.Block -> Icons.Filled.Lock
}

@Composable
private fun ruleTypeLabel(rule: ScrobbleRule): String = stringResource(
    when (rule) {
        is ScrobbleRule.Replacement -> R.string.rules_summary_replacement
        is ScrobbleRule.Extract -> R.string.rules_summary_extract
        is ScrobbleRule.Block -> R.string.rules_summary_block
    },
)

@Composable
private fun describeRule(rule: ScrobbleRule, installedApps: List<AppInfo>): String {
    val parts = mutableListOf<String>()
    when (rule) {
        is ScrobbleRule.Replacement -> {
            parts += stringResource(R.string.rules_summary_replacement)
            val ops = rule.effectiveReplacements()
            for ((field, op) in ops) {
                parts += stringResource(
                    R.string.rules_summary_field_op,
                    ruleFieldLabel(field),
                    op.pattern,
                    op.replacement,
                )
            }
            parts += stringResource(
                if (rule.replaceAll) R.string.rules_summary_replace_all else R.string.rules_summary_replace_first,
            )
        }

        is ScrobbleRule.Extract -> {
            parts += stringResource(R.string.rules_summary_extract)
            parts += "«${rule.pattern}»"
        }

        is ScrobbleRule.Block -> {
            val field = rule.field?.let { ruleFieldLabel(it) }
                ?: stringResource(R.string.rules_describe_all_fields)
            parts += stringResource(
                if (rule.exact) R.string.rules_describe_block_exact else R.string.rules_describe_block_regex,
                rule.pattern,
                field,
            )
            rule.unlessMetadataKey?.let { key ->
                parts += stringResource(R.string.rules_summary_unless_metadata, key)
            }
        }
    }
    parts += stringResource(
        if (rule.caseSensitive) R.string.rules_summary_case_sensitive else R.string.rules_summary_case_insensitive,
    )
    parts += stringResource(
        if (rule.continueOnMatch) R.string.rules_summary_continue else R.string.rules_summary_stop,
    )
    parts += if (rule.apps.isEmpty()) {
        stringResource(R.string.rules_summary_all_apps)
    } else {
        stringResource(
            R.string.rules_summary_apps,
            rule.apps.map { appDisplayName(it, installedApps) }.sorted().joinToString(", "),
        )
    }
    return parts.joinToString(" · ")
}

@Composable
private fun presetDescription(preset: ScrobbleRule): String? = when (preset.id) {
    RulePresets.remastered.id -> stringResource(R.string.rules_preset_remastered_desc)
    RulePresets.singleEp.id -> stringResource(R.string.rules_preset_single_ep_desc)
    RulePresets.explicitClean.id -> stringResource(R.string.rules_preset_explicit_clean_desc)
    RulePresets.albumVersion.id -> stringResource(R.string.rules_preset_album_version_desc)
    RulePresets.extractArtistTitle.id -> stringResource(R.string.rules_preset_extract_desc)
    RulePresets.onlySongsKoda.id -> stringResource(R.string.rules_preset_only_songs_koda_desc)
    else -> null
}
