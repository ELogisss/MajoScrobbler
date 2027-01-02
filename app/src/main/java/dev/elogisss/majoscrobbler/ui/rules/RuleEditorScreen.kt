package dev.elogisss.majoscrobbler.ui.rules

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.rules.FieldReplacementDraft
import dev.elogisss.majoscrobbler.rules.PREVIEW_APP_PACKAGE
import dev.elogisss.majoscrobbler.rules.RuleDraft
import dev.elogisss.majoscrobbler.rules.RuleDraftProblem
import dev.elogisss.majoscrobbler.rules.RuleField
import dev.elogisss.majoscrobbler.rules.RuleOutcome
import dev.elogisss.majoscrobbler.rules.RulePreviewSample
import dev.elogisss.majoscrobbler.rules.RuleType
import dev.elogisss.majoscrobbler.rules.ScrobbleCandidate
import dev.elogisss.majoscrobbler.rules.previewRuleDraft
import dev.elogisss.majoscrobbler.rules.toCandidate
import dev.elogisss.majoscrobbler.rules.validateRuleDraft
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.apps.AppSelector
import dev.elogisss.majoscrobbler.ui.apps.InstalledAppsState
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard

/**
 * Expressive plan (Editor de reglas):
 * - Formas: PageHeader con volver tonal, bloques de campo en superficies tonales con esquinas del
 *   tema, ToggleButton conectados con formas que cambian al seleccionar, ButtonDefaults.shapes().
 * - Movimiento: atenuación de la vista previa con defaultEffectsSpec de motionScheme cuando el
 *   borrador no es válido; los ToggleButton animan su forma.
 * - Componentes: PageHeader, SectionLabel, TonalCard, OutlinedTextField con isError/supportingText
 *   junto al campo, grupo conectado de ToggleButtons, Switch y AppSelector reutilizable.
 * - Énfasis: tipo como grupo conectado destacado, campos titleMedium, vista previa Antes/Después
 *   en contenedores tonales diferenciados.
 * - Ajustes: tokens del tema únicamente; respeta color, formas y movimiento del tema.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RuleEditorScreen(
    editor: RuleEditorUiState,
    appsState: InstalledAppsState,
    onReloadApps: () -> Unit,
    onDraftChange: (RuleDraft) -> Unit,
    onSampleChange: (RulePreviewSample) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
) {
    val draft = editor.draft
    val validation = remember(draft) { validateRuleDraft(draft) }
    val preview = remember(draft, editor.sample) { previewRuleDraft(draft, editor.sample) }
    val previewAlpha by animateFloatAsState(
        targetValue = if (validation.isValid) 1f else 0.55f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "rulePreviewAlpha",
    )
    val bottomInset = LocalBottomBarInset.current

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
                    title = stringResource(
                        if (editor.editingId == null) {
                            R.string.rules_editor_new
                        } else {
                            R.string.rules_editor_edit
                        },
                    ),
                    onBack = onBack,
                )

                SectionLabel(stringResource(R.string.rules_basic_section))
                TonalCard {
                    RuleTextField(
                        value = draft.name,
                        onValueChange = { onDraftChange(draft.copy(name = it)) },
                        label = { Text(stringResource(R.string.rules_name)) },
                        supportingText = {
                            Text(stringResource(R.string.rules_name_hint))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                SectionLabel(stringResource(R.string.rules_type_section))
                RuleTypeSelector(
                    selected = draft.type,
                    onSelect = { onDraftChange(draft.copy(type = it)) },
                )
                Text(
                    text = stringResource(
                        when (draft.type) {
                            RuleType.REPLACEMENT -> R.string.rules_type_replacement_hint
                            RuleType.EXTRACT -> R.string.rules_type_extract_hint
                            RuleType.BLOCK -> R.string.rules_type_block_hint
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                when (draft.type) {
                    RuleType.REPLACEMENT -> {
                        SectionLabel(stringResource(R.string.rules_fields_section))
                        RuleUiFieldOrder.forEach { field ->
                            ReplacementFieldBlock(
                                field = field,
                                op = draft.field(field),
                                error = validation.fieldErrors[field],
                                onPatternChange = { value ->
                                    onDraftChange(
                                        draft.withField(
                                            field,
                                            draft.field(field).copy(pattern = value),
                                        ),
                                    )
                                },
                                onReplacementChange = { value ->
                                    onDraftChange(
                                        draft.withField(
                                            field,
                                            draft.field(field).copy(replacement = value),
                                        ),
                                    )
                                },
                            )
                        }
                    }

                    RuleType.EXTRACT -> {
                        SectionLabel(stringResource(R.string.rules_extract_section))
                        TonalCard {
                            RuleTextField(
                                value = draft.extractPattern,
                                onValueChange = { onDraftChange(draft.copy(extractPattern = it)) },
                                label = { Text(stringResource(R.string.rules_extract_label)) },
                                placeholder = {
                                    Text(stringResource(R.string.rules_extract_example))
                                },
                                isError = validation.extractError != null,
                                supportingText = {
                                    Text(
                                        validation.extractError
                                            ?: stringResource(R.string.rules_extract_example),
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = stringResource(R.string.rules_extract_help),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    RuleType.BLOCK -> {
                        SectionLabel(stringResource(R.string.rules_block_section))
                        TonalCard {
                            Text(
                                text = stringResource(R.string.rules_block_field_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            BlockFieldSelector(
                                selected = draft.blockField,
                                onSelect = { onDraftChange(draft.copy(blockField = it)) },
                            )
                            Text(
                                text = stringResource(R.string.rules_block_match_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            BinaryToggleRow(
                                firstLabel = stringResource(R.string.rules_block_exact),
                                firstSelected = draft.blockExact,
                                secondLabel = stringResource(R.string.rules_block_regex),
                                secondSelected = !draft.blockExact,
                                onSelectFirst = { onDraftChange(draft.copy(blockExact = true)) },
                                onSelectSecond = { onDraftChange(draft.copy(blockExact = false)) },
                            )
                            RuleTextField(
                                value = draft.blockPattern,
                                onValueChange = { onDraftChange(draft.copy(blockPattern = it)) },
                                label = { Text(stringResource(R.string.rules_block_pattern_label)) },
                                isError = validation.blockError != null,
                                supportingText = validation.blockError?.let { error ->
                                    { Text(error) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            RuleTextField(
                                value = draft.blockUnlessMetadataKey,
                                onValueChange = { onDraftChange(draft.copy(blockUnlessMetadataKey = it)) },
                                label = { Text(stringResource(R.string.rules_block_unless_metadata_label)) },
                                supportingText = {
                                    Text(stringResource(R.string.rules_block_unless_metadata_hint))
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                SectionLabel(stringResource(R.string.rules_options_section))
                TonalCard {
                    if (draft.type == RuleType.REPLACEMENT) {
                        Text(
                            text = stringResource(R.string.rules_replace_all_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        BinaryToggleRow(
                            firstLabel = stringResource(R.string.rules_replace_all),
                            firstSelected = draft.replaceAll,
                            secondLabel = stringResource(R.string.rules_replace_first),
                            secondSelected = !draft.replaceAll,
                            onSelectFirst = { onDraftChange(draft.copy(replaceAll = true)) },
                            onSelectSecond = { onDraftChange(draft.copy(replaceAll = false)) },
                        )
                    }
                    SwitchOptionRow(
                        title = stringResource(R.string.rules_case_sensitive),
                        description = stringResource(R.string.rules_case_sensitive_hint),
                        checked = draft.caseSensitive,
                        onCheckedChange = { onDraftChange(draft.copy(caseSensitive = it)) },
                    )
                    SwitchOptionRow(
                        title = stringResource(R.string.rules_continue_on_match),
                        description = stringResource(R.string.rules_continue_on_match_hint),
                        checked = draft.continueOnMatch,
                        onCheckedChange = { onDraftChange(draft.copy(continueOnMatch = it)) },
                    )
                }

                var appsExpanded by rememberSaveable { mutableStateOf(false) }
                ExpandableSection(
                    icon = Icons.Filled.Apps,
                    badgeIndex = 5,
                    title = stringResource(R.string.rules_apps_section),
                    summary = when (draft.apps.size) {
                        0 -> stringResource(R.string.rules_apps_all)
                        1 -> stringResource(R.string.apps_selected_one)
                        else -> stringResource(R.string.apps_selected_count, draft.apps.size)
                    },
                    expanded = appsExpanded,
                    onToggle = { appsExpanded = !appsExpanded },
                ) {
                    Text(
                        text = stringResource(R.string.rules_apps_help),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    AppSelector(
                        selected = draft.apps,
                        onSelectionChange = { onDraftChange(draft.copy(apps = it)) },
                        appsState = appsState,
                        onReload = onReloadApps,
                        multiple = true,
                        limitToPlayerPreview = true,
                    )
                }

                SectionLabel(stringResource(R.string.rules_preview_section))
                PreviewCard(
                    sample = editor.sample,
                    preview = preview,
                    alpha = previewAlpha,
                )

                var sampleExpanded by rememberSaveable { mutableStateOf(false) }
                ExpandableSection(
                    icon = Icons.Filled.Science,
                    badgeIndex = 7,
                    title = stringResource(R.string.rules_sample_edit),
                    summary = editor.sample.title,
                    expanded = sampleExpanded,
                    onToggle = { sampleExpanded = !sampleExpanded },
                ) {
                    RuleTextField(
                        value = editor.sample.title,
                        onValueChange = { onSampleChange(editor.sample.copy(title = it)) },
                        label = { Text(stringResource(R.string.rules_sample_title)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    RuleTextField(
                        value = editor.sample.artist,
                        onValueChange = { onSampleChange(editor.sample.copy(artist = it)) },
                        label = { Text(stringResource(R.string.rules_sample_artist)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    RuleTextField(
                        value = editor.sample.album,
                        onValueChange = { onSampleChange(editor.sample.copy(album = it)) },
                        label = { Text(stringResource(R.string.rules_sample_album)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    RuleTextField(
                        value = editor.sample.albumArtist,
                        onValueChange = { onSampleChange(editor.sample.copy(albumArtist = it)) },
                        label = { Text(stringResource(R.string.rules_sample_album_artist)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (validation.generalError == RuleDraftProblem.NO_REPLACEMENT_FIELDS) {
                    ErrorNotice(stringResource(R.string.rules_error_no_replacements))
                }
                editor.saveError?.let { ErrorNotice(it) }

                Button(
                    onClick = onSave,
                    enabled = validation.isValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ButtonDefaults.MinHeight),
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.contentPaddingFor(
                        ButtonDefaults.MinHeight,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.rules_save),
                        style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RuleTypeSelector(
    selected: RuleType,
    onSelect: (RuleType) -> Unit,
) {
    val types = RuleType.entries
    OptionToggleGroup(
        labels = types.map { type ->
            stringResource(
                when (type) {
                    RuleType.REPLACEMENT -> R.string.rules_type_replacement
                    RuleType.EXTRACT -> R.string.rules_type_extract
                    RuleType.BLOCK -> R.string.rules_type_block
                },
            )
        },
        selectedIndex = types.indexOf(selected),
        onSelect = { index -> onSelect(types[index]) },
    )
}

@Composable
private fun ReplacementFieldBlock(
    field: RuleField,
    op: FieldReplacementDraft,
    error: String?,
    onPatternChange: (String) -> Unit,
    onReplacementChange: (String) -> Unit,
) {
    var expanded by rememberSaveable(field.name) {
        mutableStateOf(field == RuleField.TITLE || op.pattern.isNotEmpty())
    }
    ExpandableSection(
        icon = Icons.Filled.Edit,
        badgeIndex = field.ordinal,
        title = ruleFieldLabel(field),
        summary = if (op.pattern.isEmpty()) {
            stringResource(R.string.rules_field_unchanged)
        } else {
            "${op.pattern} → ${op.replacement}"
        },
        expanded = expanded || error != null,
        onToggle = { expanded = !expanded },
    ) {
            RuleTextField(
                value = op.pattern,
                onValueChange = onPatternChange,
                label = { Text(stringResource(R.string.rules_field_search)) },
                isError = error != null,
                supportingText = when {
                    error != null -> {
                        { Text(error) }
                    }

                    op.pattern.isEmpty() -> {
                        { Text(stringResource(R.string.rules_field_empty_hint)) }
                    }

                    else -> null
                },
                modifier = Modifier.fillMaxWidth(),
            )
            RuleTextField(
                value = op.replacement,
                onValueChange = onReplacementChange,
                label = { Text(stringResource(R.string.rules_field_replace)) },
                modifier = Modifier.fillMaxWidth(),
            )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BlockFieldSelector(
    selected: RuleField?,
    onSelect: (RuleField?) -> Unit,
) {
    val options: List<RuleField?> = listOf<RuleField?>(null) + RuleUiFieldOrder
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, field ->
            ToggleButton(
                checked = field == selected,
                onCheckedChange = { onSelect(field) },
                shapes = connectedShapesFor(index, options.size),
                modifier = Modifier.height(ButtonDefaults.MinHeight),
                contentPadding = ToggleButtonDefaults.contentPaddingFor(
                    ButtonDefaults.MinHeight,
                ),
            ) {
                Text(
                    text = if (field == null) {
                        stringResource(R.string.rules_field_all)
                    } else {
                        ruleFieldLabel(field)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BinaryToggleRow(
    firstLabel: String,
    firstSelected: Boolean,
    secondLabel: String,
    secondSelected: Boolean,
    onSelectFirst: () -> Unit,
    onSelectSecond: () -> Unit,
) {
    OptionToggleGroup(
        labels = listOf(firstLabel, secondLabel),
        selectedIndex = when {
            firstSelected -> 0
            secondSelected -> 1
            else -> -1
        },
        onSelect = { index -> if (index == 0) onSelectFirst() else onSelectSecond() },
    )
}

@Composable
private fun SwitchOptionRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun PreviewCard(
    sample: RulePreviewSample,
    preview: RuleOutcome?,
    alpha: Float,
) {
    val before = remember(sample) { sample.toCandidate(PREVIEW_APP_PACKAGE) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.rules_preview_before),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                CandidateSummary(
                    candidate = before,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(alpha),
            shape = MaterialTheme.shapes.large,
            color = if (preview is RuleOutcome.Blocked) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.rules_preview_after),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (preview is RuleOutcome.Blocked) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )
                when (preview) {
                    null -> Text(
                        text = stringResource(R.string.rules_preview_invalid),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )

                    is RuleOutcome.Blocked -> Text(
                        text = stringResource(R.string.rules_preview_blocked),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )

                    is RuleOutcome.Keep -> {
                        CandidateSummary(
                            candidate = preview.candidate,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            secondaryColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.rules_preview_no_changes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }

                    is RuleOutcome.Replaced -> CandidateSummary(
                        candidate = preview.candidate,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        secondaryColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun CandidateSummary(
    candidate: ScrobbleCandidate,
    contentColor: Color,
    secondaryColor: Color,
) {
    val artists = candidate.artists.joinToString(", ")
    Text(
        text = if (artists.isEmpty()) {
            candidate.title
        } else {
            "$artists — ${candidate.title}"
        },
        style = MaterialTheme.typography.titleMedium,
        color = contentColor,
    )
    Text(
        text = candidate.album?.let { stringResource(R.string.rules_preview_album, it) }
            ?: stringResource(R.string.rules_preview_no_album),
        style = MaterialTheme.typography.bodyMedium,
        color = secondaryColor,
    )
    if (candidate.albumArtists.isNotEmpty()) {
        Text(
            text = stringResource(
                R.string.rules_preview_album_artist,
                candidate.albumArtists.joinToString(", "),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryColor,
        )
    }
}

@Composable
private fun ErrorNotice(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun connectedShapesFor(index: Int, count: Int) = when {
    count <= 1 -> ToggleButtonDefaults.shapesFor(ButtonDefaults.MinHeight)
    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
    index == count - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
}

private val RuleUiFieldOrder = listOf(
    RuleField.TITLE,
    RuleField.ARTIST,
    RuleField.ALBUM,
    RuleField.ALBUM_ARTIST,
)

@Composable
fun ruleFieldLabel(field: RuleField): String = when (field) {
    RuleField.ARTIST -> stringResource(R.string.rules_field_artist)
    RuleField.TITLE -> stringResource(R.string.rules_field_title)
    RuleField.ALBUM -> stringResource(R.string.rules_field_album)
    RuleField.ALBUM_ARTIST -> stringResource(R.string.rules_field_album_artist)
}
