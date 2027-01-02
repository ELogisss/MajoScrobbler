package dev.elogisss.majoscrobbler.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.SearchTrack
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import dev.elogisss.majoscrobbler.ui.components.AppSnackbarEffect
import dev.elogisss.majoscrobbler.ui.components.AppSnackbarHost
import dev.elogisss.majoscrobbler.ui.components.CenteredMaxWidth
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.PageHeader
import dev.elogisss.majoscrobbler.ui.components.SearchField
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.viewer.ViewerEmptyState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerErrorState
import dev.elogisss.majoscrobbler.ui.viewer.ViewerLoading
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Expressive plan (Scrobble manual):
 * - Formas: TonalCard para bloques de formulario, InputChip para artistas, ListGroup con filas
 *   tonal y Switch para opciones, ButtonGroup conectado para Scrobble/Repetir y
 *   FilledTonalIconButton de 48dp en resultados.
 * - Movimiento: LoadingIndicator dentro del botón de envío y Snackbar para el resultado; sin
 *   tarjetas que empujen el contenido; resto con motionScheme del tema.
 * - Componentes: PageHeader, SectionLabel, TonalCard, OutlinedTextField, InputChip, ListGroup,
 *   Switch, ButtonGroup, DatePickerDialog, TimePicker, SnackbarHost, ListGroup y estados viewer.
 * - Énfasis: título headlineMedium, etiquetas de sección en primary y resultado en Snackbar.
 * - Ajustes: solo tokens del tema, fondo transparente, imePadding y LocalBottomBarInset; todos
 *   los textos en strings.xml.
 */
@OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class,
)
@Composable
fun ManualScrobbleScreen(
    onBack: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    viewModel: ManualScrobbleViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bottomInset = LocalBottomBarInset.current
    val buttonHeight = ButtonDefaults.MinHeight
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        configuration.locales[0]?.takeIf { it.toLanguageTag().startsWith("es") }
            ?.let { Locale.forLanguageTag(it.toLanguageTag()) }
            ?: Locale.forLanguageTag("es")
    }
    val dateTime = remember(state.customDateTime) {
        parseManualDateTime(state.customDateTime) ?: LocalDateTime.now()
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val messageText = state.message?.let { manualScrobbleMessageText(it) }
    AppSnackbarEffect(
        message = messageText,
        hostState = snackbarHostState,
        onShown = viewModel::clearMessage,
    )
    BackHandler(enabled = state.searchQuery.isNotBlank()) {
        focusManager.clearFocus()
        keyboard?.hide()
        viewModel.onSearchQueryChange("")
    }
    val searchHasOutcome = state.searchSection?.let { it.data != null || it.error != null } == true
    LaunchedEffect(searchHasOutcome) {
        if (searchHasOutcome) {
            listState.animateScrollToItem(5)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        color = Color.Transparent,
    ) {
        CenteredMaxWidth(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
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
                                    label = {
                                        Text(stringResource(R.string.manual_scrobble_title_label))
                                    },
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
                                    label = {
                                        Text(stringResource(R.string.manual_scrobble_album))
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    item(key = "options") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ListGroup(
                                entries = listOf(
                                    ListGroupEntry(
                                        icon = Icons.Filled.Schedule,
                                        title = stringResource(
                                            R.string.manual_scrobble_custom_time,
                                        ),
                                        titleMaxLines = 3,
                                        switchChecked = state.useCustomTime,
                                        onSwitchChange = viewModel::setUseCustomTime,
                                    ),
                                    ListGroupEntry(
                                        icon = Icons.Filled.Album,
                                        title = stringResource(
                                            R.string.manual_scrobble_album_artists_fallback,
                                        ),
                                        titleMaxLines = 3,
                                        switchChecked = state.useTrackArtistsFallback,
                                        onSwitchChange = viewModel::setUseTrackArtistsFallback,
                                    ),
                                ),
                                firstTone = 3,
                            )
                            if (state.useCustomTime) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FilledTonalButton(
                                        onClick = { showDatePicker = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(buttonHeight),
                                        shapes = ButtonDefaults.shapes(),
                                        contentPadding = ButtonDefaults.contentPaddingFor(
                                            ButtonDefaults.ExtraSmallContainerHeight,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CalendarMonth,
                                            contentDescription = null,
                                            modifier = Modifier.size(
                                                ButtonDefaults.iconSizeFor(buttonHeight),
                                            ),
                                        )
                                        Text(
                                            text = dateTime.toLocalDate().format(
                                                DateTimeFormatter.ofLocalizedDate(
                                                    FormatStyle.MEDIUM,
                                                ).withLocale(locale),
                                            ),
                                            style = ButtonDefaults.textStyleFor(buttonHeight),
                                            modifier = Modifier.padding(
                                                start = ButtonDefaults.iconSpacingFor(
                                                    buttonHeight,
                                                ),
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { showTimePicker = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(buttonHeight),
                                        shapes = ButtonDefaults.shapes(),
                                        contentPadding = ButtonDefaults.contentPaddingFor(
                                            ButtonDefaults.ExtraSmallContainerHeight,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AccessTime,
                                            contentDescription = null,
                                            modifier = Modifier.size(
                                                ButtonDefaults.iconSizeFor(buttonHeight),
                                            ),
                                        )
                                        Text(
                                            text = dateTime.toLocalTime().format(
                                                DateTimeFormatter.ofPattern("HH:mm"),
                                            ),
                                            style = ButtonDefaults.textStyleFor(buttonHeight),
                                            modifier = Modifier.padding(
                                                start = ButtonDefaults.iconSpacingFor(
                                                    buttonHeight,
                                                ),
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "actions") {
                        ButtonGroup(
                            modifier = Modifier.fillMaxWidth(),
                            overflowIndicator = { menuState ->
                                ButtonGroupDefaults.OverflowIndicator(menuState)
                            },
                            horizontalArrangement = Arrangement.spacedBy(
                                ButtonGroupDefaults.ConnectedSpaceBetween,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val groupScope = this
                            customItem(
                                buttonGroupContent = {
                                    Button(
                                        onClick = viewModel::scrobble,
                                        enabled = !state.busy,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = with(groupScope) {
                                            Modifier.weight(1f)
                                        }.height(buttonHeight),
                                        contentPadding = ButtonDefaults.contentPaddingFor(
                                            buttonHeight,
                                        ),
                                    ) {
                                        if (state.busy) {
                                            LoadingIndicator(
                                                modifier = Modifier.size(
                                                    ButtonDefaults.iconSizeFor(buttonHeight),
                                                ),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        } else {
                                            Text(
                                                text = stringResource(
                                                    R.string.manual_scrobble_submit,
                                                ),
                                                style = ButtonDefaults.textStyleFor(buttonHeight),
                                            )
                                        }
                                    }
                                },
                                menuContent = { menuState ->
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(R.string.manual_scrobble_submit),
                                            )
                                        },
                                        enabled = !state.busy,
                                        onClick = {
                                            viewModel.scrobble()
                                            menuState.dismiss()
                                        },
                                    )
                                },
                            )
                            customItem(
                                buttonGroupContent = {
                                    FilledTonalButton(
                                        onClick = viewModel::repeatLast,
                                        enabled = state.lastDraft != null && !state.busy,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = with(groupScope) {
                                            Modifier.weight(1f)
                                        }.height(buttonHeight),
                                        contentPadding = ButtonDefaults.contentPaddingFor(
                                            buttonHeight,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(
                                                ButtonDefaults.iconSizeFor(buttonHeight),
                                            ),
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.manual_scrobble_repeat,
                                            ),
                                            style = ButtonDefaults.textStyleFor(buttonHeight),
                                            modifier = Modifier.padding(
                                                start = ButtonDefaults.iconSpacingFor(
                                                    buttonHeight,
                                                ),
                                            ),
                                        )
                                    }
                                },
                                menuContent = { menuState ->
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(R.string.manual_scrobble_repeat),
                                            )
                                        },
                                        enabled = state.lastDraft != null && !state.busy,
                                        onClick = {
                                            viewModel.repeatLast()
                                            menuState.dismiss()
                                        },
                                    )
                                },
                            )
                        }
                    }

                    item(key = "search_header") {
                        SectionLabel(stringResource(R.string.manual_scrobble_section_search))
                    }
                    item(key = "search_field") {
                        SearchField(
                            query = state.searchQuery,
                            onQueryChange = viewModel::onSearchQueryChange,
                            placeholder = stringResource(
                                R.string.manual_scrobble_search_placeholder,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            onSearch = {
                                viewModel.onSearchQueryChange(state.searchQuery)
                            },
                        )
                    }

                    val section = state.searchSection
                    if (section != null) {
                        when {
                            section.loading && section.data == null -> item(key = "search_loading") {
                                TonalCard { ViewerLoading() }
                            }

                            section.error != null && section.data == null -> item(
                                key = "search_error",
                            ) {
                                TonalCard {
                                    ViewerErrorState(
                                        error = section.error,
                                        onRetry = {
                                            viewModel.onSearchQueryChange(state.searchQuery)
                                        },
                                        onOpenSettings = onOpenSettings,
                                    )
                                }
                            }

                            section.data != null -> {
                                val tracks = section.data.tracks
                                if (tracks.isEmpty()) {
                                    item(key = "search_empty") {
                                        ViewerEmptyState(
                                            title = stringResource(R.string.search_empty_title),
                                            message = stringResource(
                                                R.string.manual_scrobble_search_empty,
                                            ),
                                        )
                                    }
                                } else {
                                    item(key = "search_results") {
                                        Box(
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                                    placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                                    fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                                ),
                                        ) {
                                            SearchTrackGroup(
                                                tracks = tracks,
                                                busy = state.busy,
                                                onScrobble = { track ->
                                                    focusManager.clearFocus()
                                                    keyboard?.hide()
                                                    viewModel.scrobbleSearchTrack(track)
                                                },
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

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = dateTime.toLocalDate()
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val selected = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            viewModel.setCustomDate(selected)
                        }
                        showDatePicker = false
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(R.string.manual_scrobble_pick_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(R.string.manual_scrobble_pick_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = dateTime.hour,
            initialMinute = dateTime.minute,
            is24Hour = true,
        )
        TimePickerDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.manual_scrobble_custom_time_label)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setCustomTime(
                            LocalTime.of(timePickerState.hour, timePickerState.minute),
                        )
                        showTimePicker = false
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(R.string.manual_scrobble_pick_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showTimePicker = false },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(R.string.manual_scrobble_pick_cancel))
                }
            },
        ) {
            TimePicker(state = timePickerState)
        }
    }
}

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
                Box(modifier = Modifier.padding(end = 12.dp)) {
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchTrackGroup(
    tracks: List<SearchTrack>,
    busy: Boolean,
    onScrobble: (SearchTrack) -> Unit,
) {
    ListGroup(
        entries = tracks.map { result ->
            val track = result.track
            ListGroupEntry(
                icon = Icons.Filled.MusicNote,
                title = track.title.ifBlank { "—" },
                summary = track.artists.joinToString(", ").takeIf { it.isNotBlank() },
                trailing = {
                    FilledTonalIconButton(
                        onClick = { onScrobble(result) },
                        enabled = !busy,
                        modifier = Modifier.size(48.dp),
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.manual_scrobble_submit),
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
