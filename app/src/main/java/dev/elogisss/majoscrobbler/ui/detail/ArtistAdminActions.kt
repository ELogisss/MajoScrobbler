package dev.elogisss.majoscrobbler.ui.detail

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.SearchField
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_ARTIST_IMAGE_BYTES = 8 * 1024 * 1024

/**
 * Acciones extra de administración del artista:
 * asociar/desasociar álbumes y canciones (búsqueda + asociación en Maloja) y subir imagen.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun ArtistAdminActions(
    state: DetailUiState<ArtistInfo>,
    viewModel: ArtistDetailViewModel,
) {
    var associationKindName by rememberSaveable { mutableStateOf<String?>(null) }
    val associationKind = associationKindName?.let {
        runCatching { ArtistAssociationKind.valueOf(it) }.getOrNull()
    }
    var removeMode by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) { readImage(context, uri) }
                if (loaded != null) {
                    viewModel.uploadArtistImage(loaded.second, loaded.first)
                } else {
                    viewModel.uploadArtistImage(ByteArray(0), null)
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalButton(
            onClick = {
                removeMode = false
                viewModel.clearAssociationSearch()
                associationKindName = ArtistAssociationKind.ALBUM.name
            },
            modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Icon(
                imageVector = Icons.Filled.Album,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MinHeight)),
            )
            Text(
                text = stringResource(R.string.detail_admin_album_action),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        FilledTonalButton(
            onClick = {
                removeMode = false
                viewModel.clearAssociationSearch()
                associationKindName = ArtistAssociationKind.TRACK.name
            },
            modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MinHeight)),
            )
            Text(
                text = stringResource(R.string.detail_admin_track_action),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        FilledTonalButton(
            onClick = {
                picker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            enabled = !state.adminBusy,
            modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MinHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
        ) {
            Text(
                text = stringResource(R.string.detail_admin_image_action),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MinHeight),
            )
        }
    }

    if (associationKind != null) {
        ArtistAssociationDialog(
            kind = associationKind,
            remove = removeMode,
            onRemoveChange = { removeMode = it },
            search = state.adminAssocSearch,
            onQueryChange = { viewModel.onAssociationQueryChange(associationKind, it) },
            onDismiss = {
                associationKindName = null
                removeMode = false
                viewModel.clearAssociationSearch()
            },
            onSelect = { candidate ->
                val shouldRemove = removeMode
                associationKindName = null
                removeMode = false
                when (associationKind) {
                    ArtistAssociationKind.ALBUM -> viewModel.associateAlbum(candidate, shouldRemove)
                    ArtistAssociationKind.TRACK -> viewModel.associateTrack(candidate, shouldRemove)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArtistAssociationDialog(
    kind: ArtistAssociationKind,
    remove: Boolean,
    onRemoveChange: (Boolean) -> Unit,
    search: AdminAssociationSearchState,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSelect: (AdminAssociationCandidate) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(
                        when (kind) {
                            ArtistAssociationKind.ALBUM ->
                                R.string.detail_admin_assoc_albums_title
                            ArtistAssociationKind.TRACK ->
                                R.string.detail_admin_assoc_tracks_title
                        },
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OptionToggleGroup(
                    labels = listOf(
                        stringResource(R.string.detail_admin_assoc_associate),
                        stringResource(R.string.detail_admin_assoc_dissociate),
                    ),
                    selectedIndex = if (remove) 1 else 0,
                    onSelect = { index -> onRemoveChange(index == 1) },
                )
                SearchField(
                    query = search.query,
                    onQueryChange = onQueryChange,
                    placeholder = stringResource(
                        when (kind) {
                            ArtistAssociationKind.ALBUM ->
                                R.string.detail_admin_assoc_search_album
                            ArtistAssociationKind.TRACK ->
                                R.string.detail_admin_assoc_search_track
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    onSearch = {
                        if (search.query.isNotBlank()) onQueryChange(search.query)
                    },
                )
                when {
                    search.loading -> Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LoadingIndicator(
                            modifier = Modifier.size(24.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.detail_admin_assoc_searching),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    search.query.isBlank() -> Text(
                        text = stringResource(
                            when (kind) {
                                ArtistAssociationKind.ALBUM ->
                                    R.string.detail_admin_assoc_hint_album
                                ArtistAssociationKind.TRACK ->
                                    R.string.detail_admin_assoc_hint_track
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    search.error -> Text(
                        text = stringResource(R.string.detail_admin_assoc_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )

                    search.results.isEmpty() -> Text(
                        text = stringResource(R.string.detail_admin_assoc_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    else -> Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        ListGroup(
                            entries = search.results.mapIndexed { index, candidate ->
                                ListGroupEntry(
                                    icon = when (kind) {
                                        ArtistAssociationKind.ALBUM -> Icons.Filled.Album
                                        ArtistAssociationKind.TRACK -> Icons.Filled.MusicNote
                                    },
                                    title = candidate.title,
                                    summary = candidate.summary,
                                    titleMaxLines = 2,
                                    summaryMaxLines = 2,
                                    onClick = { onSelect(candidate) },
                                    tone = dev.elogisss.majoscrobbler.ui.components.badgeToneFor(index),
                                )
                            },
                            firstTone = 0,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.detail_admin_cancel))
                    }
                }
            }
        }
    }
}

private fun readImage(context: Context, uri: Uri): Pair<String, ByteArray>? = runCatching {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri)
        ?.takeIf { it.startsWith("image/") }
        ?: "image/jpeg"
    val bytes = resolver.openInputStream(uri)?.use { input ->
        readCapped(input, MAX_ARTIST_IMAGE_BYTES)
    } ?: return@runCatching null
    mime to bytes
}.getOrNull()

private fun readCapped(input: InputStream, maxBytes: Int): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > maxBytes) return null
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}
