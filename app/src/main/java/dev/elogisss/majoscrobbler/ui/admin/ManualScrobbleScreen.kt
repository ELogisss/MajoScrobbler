package dev.elogisss.majoscrobbler.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.SearchTrack
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading

/**
 * Expressive plan (Scrobble manual):
 * - Formas: TonalCard para bloques de formulario, InputChip para artistas, filas y botones con
 *   ButtonDefaults.shapes()/FilledTonalButton; resultados de búsqueda en ListGroup con
 *   ShapedIconBadge de MaterialShapes.
 * - Movimiento: LoadingIndicator para envío y búsqueda; sin rebotes ni duraciones fijas fuera de
 *   motionScheme.
 * - Componentes: PageHeader con volver, SectionLabel, TonalCard, OutlinedTextField, InputChip,
 *   Checkbox en fila completa toggleable, Button, FilledTonalButton, ListGroup y estados del viewer.
 * - Énfasis: título headlineMedium, etiquetas de sección en primary, mensaje de resultado en
 *   primary/error y contador de búsqueda.
 * - Ajustes: solo tokens del tema, fondo transparente, imePadding y LocalBottomBarInset; todos
 *   los textos en strings.xml.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun ManualScrobbleScreen(
    onBack: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    viewModel: ManualScrobbleViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bottomInset = LocalBottomBarInset.current
    val buttonHeight = ButtonDefaults.MinHeight

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        color = Color.Transparent,
    ) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 24.dp,
                    top = 24.dp,
                    end = 24.dp,
                    bottom = 24.dp + bottomInset,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "header") {
                    PageHeader(
                        title = stringResource(R.string.manual_scrobble_title),
                        onBack = onBack,
                    )
                }

                item(key = "form") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionLabel(stringResource(R.string.manual_scrobble_section_track))
                        TonalCard {
                            ChipField(
                                label = stringResource(R.string.manual_scrobble_artists),
                                chips = state.artists,
                                input = state.artistInput,
                                onInputChange = viewModel::onArtistInputChange,
                                onAdd = viewModel::addArtist,
                                onRemove = viewModel::removeArtistAt,
                            )
                            OutlinedTextField(
                                value = state.title,
                                onValueChange = viewModel::onTitleChange,
                                label = { Text(stringResource(R.string.manual_scrobble_title_label)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            ChipField(
                                label = stringResource(R.string.manual_scrobble_album_artists),
                                chips = state.albumArtists,
                                input = state.albumArtistInput,
                                onInputChange = viewModel::onAlbumArtistInputChange,
                                onAdd = viewModel::addAlbumArtist,
                                onRemove = viewModel::removeAlbumArtistAt,
                            )
                            OutlinedTextField(
                                value = state.album,
                                onValueChange = viewModel::onAlbumChange,
                                label = { Text(stringResource(R.string.manual_scrobble_album)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                item(key = "options") {
                    TonalCard {
                        CheckboxRow(
                            label = stringResource(R.string.manual_scrobble_custom_time),
                            checked = state.useCustomTime,
                            onCheckedChange = viewModel::setUseCustomTime,
                        )
                        if (state.useCustomTime) {
                            OutlinedTextField(
                                value = state.customDateTime,
                                onValueChange = viewModel::onCustomDateTimeChange,
                                label = { Text(stringResource(R.string.manual_scrobble_custom_time_label)) },
                                placeholder = {
                                    Text(stringResource(R.string.manual_scrobble_custom_time_hint))
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        CheckboxRow(
                            label = stringResource(R.string.manual_scrobble_album_artists_fallback),
                            checked = state.useTrackArtistsFallback,
                            onCheckedChange = viewModel::setUseTrackArtistsFallback,
                        )
                    }
                }

                item(key = "actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = viewModel::scrobble,
                            enabled = !state.busy,
                            modifier = Modifier
                                .weight(1f)
                                .height(buttonHeight),
                            shapes = ButtonDefaults.shapes(),
                            contentPadding = ButtonDefaults.contentPaddingFor(buttonHeight),
                        ) {
                            Text(
                                text = stringResource(R.string.manual_scrobble_submit),
                                style = ButtonDefaults.textStyleFor(buttonHeight),
                            )
                        }
                        FilledTonalButton(
                            onClick = viewModel::repeatLast,
                            enabled = state.lastDraft != null && !state.busy,
                            modifier = Modifier
                                .weight(1f)
                                .height(buttonHeight),
                            shapes = ButtonDefaults.shapes(),
                            contentPadding = ButtonDefaults.contentPaddingFor(buttonHeight),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.manual_scrobble_repeat),
                                style = ButtonDefaults.textStyleFor(buttonHeight),
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                }

                if (state.busy) {
                    item(key = "busy") {
                        TonalCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LoadingIndicator(
                                    modifier = Modifier.size(32.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = stringResource(R.string.manual_scrobble_busy),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                state.message?.let { message ->
                    item(key = "message") {
                        val isError = message !is ManualScrobbleMessage.Success &&
                            message != ManualScrobbleMessage.AlreadyExists
                        TonalCard {
                            Text(
                                text = manualScrobbleMessageText(message),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isError) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                    }
                }

                item(key = "search_header") {
                    SectionLabel(stringResource(R.string.manual_scrobble_section_search))
                }
                item(key = "search_field") {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = {
                            Text(stringResource(R.string.manual_scrobble_search_placeholder))
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                            )
                        },
                    )
                }

                val section = state.searchSection
                when {
                    section == null -> item(key = "search_prompt") {
                        Text(
                            text = stringResource(R.string.manual_scrobble_search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    section.loading && section.data == null -> item(key = "search_loading") {
                        TonalCard { ViewerLoading() }
                    }

                    section.error != null && section.data == null -> item(key = "search_error") {
                        TonalCard {
                            ViewerErrorState(
                                error = section.error,
                                onRetry = { viewModel.onSearchQueryChange(state.searchQuery) },
                                onOpenSettings = onOpenSettings,
                            )
                        }
                    }

                    section.data != null -> {
                        val tracks = section.data.tracks
                        if (tracks.isEmpty()) {
                            item(key = "search_empty") {
                                TonalCard {
                                    ViewerEmptyState(
                                        title = stringResource(R.string.search_empty_title),
                                        message = stringResource(R.string.manual_scrobble_search_empty),
                                    )
                                }
                            }
                        } else {
                            item(key = "search_results") {
                                SearchTrackGroup(
                                    tracks = tracks,
                                    busy = state.busy,
                                    onScrobble = viewModel::scrobbleSearchTrack,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ChipField(
    label: String,
    chips: List<String>,
    input: String,
    onInputChange: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (chips.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                chips.forEachIndexed { index, chip ->
                    InputChip(
                        selected = false,
                        onClick = { onRemove(index) },
                        label = { Text(chip) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(
                                    R.string.manual_scrobble_remove_chip,
                                ),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        }
        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            label = { Text(label) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAdd() }),
            trailingIcon = {
                FilledTonalIconButton(
                    onClick = onAdd,
                    modifier = Modifier.size(48.dp),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.manual_scrobble_add_chip),
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { event ->
                    if (
                        event.type == KeyEventType.KeyDown &&
                        (event.key == Key.Enter || event.key == Key.Tab)
                    ) {
                        onAdd()
                        true
                    } else {
                        false
                    }
                },
        )
    }
}

@Composable
private fun CheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchTrackGroup(
    tracks: List<SearchTrack>,
    busy: Boolean,
    onScrobble: (SearchTrack) -> Unit,
) {
    val buttonHeight = ButtonDefaults.MinHeight
    ListGroup(
        entries = tracks.map { result ->
            val track = result.track
            ListGroupEntry(
                icon = Icons.Filled.MusicNote,
                title = track.title.ifBlank { "—" },
                summary = track.artists.joinToString(", ").takeIf { it.isNotBlank() },
                trailing = {
                    FilledTonalButton(
                        onClick = { onScrobble(result) },
                        enabled = !busy,
                        modifier = Modifier.height(buttonHeight),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = ButtonDefaults.contentPaddingFor(buttonHeight),
                    ) {
                        Text(
                            text = stringResource(R.string.manual_scrobble_submit),
                            style = ButtonDefaults.textStyleFor(buttonHeight),
                        )
                    }
                },
            )
        },
    )
}

@Composable
private fun manualScrobbleMessageText(message: ManualScrobbleMessage): String = when (message) {
    is ManualScrobbleMessage.Success -> message.desc
        ?: stringResource(R.string.manual_scrobble_message_success)
    ManualScrobbleMessage.AlreadyExists -> stringResource(R.string.manual_scrobble_message_exists)
    ManualScrobbleMessage.AuthFailed -> stringResource(R.string.manual_scrobble_message_auth)
    ManualScrobbleMessage.Conflict -> stringResource(R.string.manual_scrobble_message_conflict)
    ManualScrobbleMessage.NetworkError -> stringResource(R.string.manual_scrobble_message_network)
    is ManualScrobbleMessage.ServerError -> stringResource(
        R.string.manual_scrobble_message_server,
        message.statusCode,
    )
    ManualScrobbleMessage.NotConfigured -> stringResource(
        R.string.manual_scrobble_message_not_configured,
    )
    ManualScrobbleMessage.Validation -> stringResource(R.string.manual_scrobble_message_validation)
}
