package dev.elogisss.majoscrobbler.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.TonalCard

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
 * Usa botones con `ButtonDefaults.shapes()`, `LoadingIndicator` durante la operación y
 * `AlertDialog` con confirmación explícita para fusionar (operación destructiva).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EntityAdminControls(
    currentName: String,
    renameLabel: String,
    mergeFields: List<EntityMergeField>,
    adminAvailable: Boolean,
    busy: Boolean,
    message: EntityAdminMessage?,
    onRename: (String) -> Unit,
    onMerge: (List<String>) -> Unit,
    onDismissMessage: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
) {
    SectionLabel(stringResource(R.string.detail_admin_section))
    TonalCard {
        if (!adminAvailable) {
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
                    Text(
                        text = stringResource(R.string.detail_admin_open_settings),
                        style = ButtonDefaults.textStyleFor(
                            ButtonDefaults.MinHeight,
                        ),
                    )
                }
            }
        } else {
            if (busy) {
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
            } else {
                var showRename by remember { mutableStateOf(false) }
                var showMerge by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FilledTonalButton(
                        onClick = { showRename = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(ButtonDefaults.MinHeight),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = ButtonDefaults.contentPaddingFor(
                            ButtonDefaults.MinHeight,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_admin_rename),
                            style = ButtonDefaults.textStyleFor(
                                ButtonDefaults.MinHeight,
                            ),
                        )
                    }
                    FilledTonalButton(
                        onClick = { showMerge = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(ButtonDefaults.MinHeight),
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = ButtonDefaults.contentPaddingFor(
                            ButtonDefaults.MinHeight,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_admin_merge),
                            style = ButtonDefaults.textStyleFor(
                                ButtonDefaults.MinHeight,
                            ),
                        )
                    }
                }

                if (showRename) {
                    var input by remember { mutableStateOf(currentName) }
                    AlertDialog(
                        onDismissRequest = { showRename = false },
                        title = { Text(stringResource(R.string.detail_admin_rename_title)) },
                        text = {
                            OutlinedTextField(
                                value = input,
                                onValueChange = { input = it },
                                label = { Text(renameLabel) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    if (input.isNotBlank()) {
                                        showRename = false
                                        onRename(input)
                                    }
                                },
                                enabled = input.isNotBlank(),
                            ) {
                                Text(stringResource(R.string.detail_admin_rename_confirm))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRename = false }) {
                                Text(stringResource(R.string.detail_admin_cancel))
                            }
                        },
                    )
                }

                if (showMerge) {
                    var inputs by remember {
                        mutableStateOf(mergeFields.map { it.initialValue })
                    }
                    AlertDialog(
                        onDismissRequest = { showMerge = false },
                        title = { Text(stringResource(R.string.detail_admin_merge_title)) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = stringResource(R.string.detail_admin_merge_message),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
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
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showMerge = false
                                    onMerge(inputs)
                                },
                                enabled = inputs.all { it.isNotBlank() },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                            ) {
                                Text(stringResource(R.string.detail_admin_merge_confirm))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showMerge = false }) {
                                Text(stringResource(R.string.detail_admin_cancel))
                            }
                        },
                    )
                }
            }
        }
    }

    if (message != null) {
        val isError = message !is EntityAdminMessage.Renamed && message !is EntityAdminMessage.Merged
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = message.toText(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            TextButton(onClick = onDismissMessage) {
                Text(stringResource(R.string.detail_admin_dismiss))
            }
        }
    }
}

@Composable
private fun EntityAdminMessage.toText(): String = when (this) {
    EntityAdminMessage.Renamed -> stringResource(R.string.detail_admin_rename_success)
    EntityAdminMessage.Merged -> stringResource(R.string.detail_admin_merge_success)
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
