package dev.elogisss.majoscrobbler.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.components.ConfirmDialog
import dev.elogisss.majoscrobbler.ui.components.ListRow
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.listGroupShape

/** Campo de un formulario de fusión; el orden se conserva al devolver los valores. */
data class EntityMergeField(
    val label: String,
    val initialValue: String,
    /** Si es false, admite varias líneas (una por artista) sin romper comas del nombre. */
    val singleLine: Boolean = true,
)

/**
 * Sección "Administrar" compartida por Artista, Canción y Álbum.
 *
 * Cada acción es una fila tonal con `ShapedIconBadge` (forma y tono por índice) y el grupo usa
 * `listGroupShape`; `LoadingIndicator` durante la operación y `ConfirmDialog` con confirmación
 * explícita para fusionar (operación destructiva).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EntityAdminControls(
    currentName: String,
    renameLabel: String,
    mergeFields: List<EntityMergeField>,
    adminAvailable: Boolean,
    busy: Boolean,
    onRename: (String) -> Unit,
    onMerge: (List<String>) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    extraRowCount: Int = 0,
    extraContent: (@Composable ColumnScope.(startIndex: Int, totalCount: Int) -> Unit)? = null,
) {
    SectionLabel(stringResource(R.string.detail_admin_section))
    if (!adminAvailable) {
        TonalCard {
            Text(
                text = stringResource(R.string.detail_admin_requires_login),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (onOpenSettings != null) {
                FilledTonalButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ButtonDefaults.MinHeight),
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.contentPaddingFor(
                        ButtonDefaults.MinHeight,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(
                            ButtonDefaults.iconSizeFor(ButtonDefaults.MinHeight),
                        ),
                    )
                    Spacer(
                        modifier = Modifier.width(
                            ButtonDefaults.iconSpacingFor(ButtonDefaults.MinHeight),
                        ),
                    )
                    Text(
                        text = stringResource(R.string.detail_admin_open_settings),
                        style = ButtonDefaults.textStyleFor(
                            ButtonDefaults.MinHeight,
                        ),
                    )
                }
            }
        }
    } else if (busy) {
        TonalCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LoadingIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.detail_admin_busy),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else {
        var showRename by rememberSaveable { mutableStateOf(false) }
        var showMerge by rememberSaveable { mutableStateOf(false) }
        val totalCount = 2 + extraRowCount
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ListRow(
                icon = Icons.Filled.Edit,
                title = stringResource(R.string.detail_admin_rename),
                summary = null,
                shape = listGroupShape(0, totalCount),
                badgeShape = badgeShapeFor(0),
                tone = badgeToneFor(0),
                onClick = { showRename = true },
            )
            ListRow(
                icon = Icons.AutoMirrored.Filled.CallMerge,
                title = stringResource(R.string.detail_admin_merge),
                summary = null,
                shape = listGroupShape(1, totalCount),
                badgeShape = badgeShapeFor(1),
                tone = badgeToneFor(1),
                onClick = { showMerge = true },
            )
            if (extraContent != null) {
                extraContent(2, totalCount)
            }
        }

        if (showRename) {
            var input by rememberSaveable { mutableStateOf(currentName) }
            ConfirmDialog(
                onDismissRequest = { showRename = false },
                title = stringResource(R.string.detail_admin_rename_title),
                confirmLabel = stringResource(R.string.detail_admin_rename_confirm),
                dismissLabel = stringResource(R.string.detail_admin_cancel),
                onConfirm = {
                    if (input.isNotBlank()) {
                        showRename = false
                        onRename(input)
                    }
                },
                confirmEnabled = input.isNotBlank(),
                icon = Icons.Filled.Edit,
                content = {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text(renameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            )
        }

        if (showMerge) {
            var inputs by rememberSaveable(
                stateSaver = listSaver<List<String>, String>(
                    save = { it },
                    restore = { it },
                ),
            ) {
                mutableStateOf(mergeFields.map { it.initialValue })
            }
            ConfirmDialog(
                onDismissRequest = { showMerge = false },
                title = stringResource(R.string.detail_admin_merge_title),
                message = stringResource(R.string.detail_admin_merge_message),
                confirmLabel = stringResource(R.string.detail_admin_merge_confirm),
                dismissLabel = stringResource(R.string.detail_admin_cancel),
                onConfirm = {
                    showMerge = false
                    onMerge(inputs)
                },
                confirmEnabled = inputs.all { it.isNotBlank() },
                icon = Icons.Filled.Delete,
                destructive = true,
                content = {
                    mergeFields.forEachIndexed { index, field ->
                        OutlinedTextField(
                            value = inputs.getOrElse(index) { "" },
                            onValueChange = { value ->
                                inputs = inputs.mapIndexed { itemIndex, item ->
                                    if (itemIndex == index) value else item
                                }
                            },
                            label = { Text(field.label) },
                            singleLine = field.singleLine,
                            minLines = if (field.singleLine) 1 else 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
            )
        }
    }
}

@Composable
internal fun EntityAdminMessage.toText(): String = when (this) {
    EntityAdminMessage.Renamed -> stringResource(R.string.detail_admin_rename_success)
    EntityAdminMessage.Merged -> stringResource(R.string.detail_admin_merge_success)
    EntityAdminMessage.AlbumAssociated -> stringResource(R.string.detail_admin_album_associated)
    EntityAdminMessage.AlbumDissociated -> stringResource(R.string.detail_admin_album_dissociated)
    EntityAdminMessage.TrackAssociated -> stringResource(R.string.detail_admin_track_associated)
    EntityAdminMessage.TrackDissociated -> stringResource(R.string.detail_admin_track_dissociated)
    EntityAdminMessage.ImageUploaded -> stringResource(R.string.detail_admin_image_uploaded)
    EntityAdminMessage.ImageInvalid -> stringResource(R.string.detail_admin_image_invalid)
    is EntityAdminMessage.EntityExists -> if (value.isNullOrBlank()) {
        stringResource(R.string.detail_admin_entity_exists)
    } else {
        stringResource(R.string.detail_admin_entity_exists_named, value)
    }

    EntityAdminMessage.InvalidTarget -> stringResource(R.string.detail_admin_invalid_target)
    EntityAdminMessage.SameTarget -> stringResource(R.string.detail_admin_same_target)
    EntityAdminMessage.NotConfigured -> stringResource(R.string.detail_admin_not_configured)
    EntityAdminMessage.AccessDenied -> stringResource(R.string.detail_admin_access_denied)
    EntityAdminMessage.ProxyAuthRequired -> stringResource(R.string.detail_admin_proxy_auth)
    EntityAdminMessage.NetworkError -> stringResource(R.string.detail_admin_network)
    is EntityAdminMessage.ServerError ->
        stringResource(R.string.detail_admin_server_error, statusCode)

    is EntityAdminMessage.ApiError -> stringResource(R.string.detail_admin_api_error, statusCode)
}
