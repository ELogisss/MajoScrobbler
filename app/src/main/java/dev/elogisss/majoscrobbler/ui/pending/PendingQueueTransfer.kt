package dev.elogisss.majoscrobbler.ui.pending

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.backup.PendingHistoryImportOutcome
import dev.elogisss.majoscrobbler.ui.components.CompactButtonRow
import dev.elogisss.majoscrobbler.ui.components.ResponsiveButtonRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Exportar/Importar la cola pendiente en JSONL, compartido por Ajustes > Respaldo y por la
 * pantalla de Cola de pendientes. El desplegable de importación anima su expansión con el
 * motionScheme del tema (snap si el sistema quita animaciones).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PendingQueueTransfer(
    exportJsonl: suspend () -> String,
    importJsonl: suspend (String) -> PendingHistoryImportOutcome,
    modifier: Modifier = Modifier,
    showHelp: Boolean = true,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var exportNotice by rememberSaveable { mutableStateOf(false) }
    var exportError by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingJsonl by remember { mutableStateOf<String?>(null) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    var importText by rememberSaveable { mutableStateOf("") }
    var importMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var importError by rememberSaveable { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val jsonl = pendingJsonl
        pendingJsonl = null
        if (uri != null && jsonl != null) {
            scope.launch {
                val written = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            output.write(jsonl.toByteArray(Charsets.UTF_8))
                        } ?: error("No se pudo abrir el archivo")
                    }
                }.isSuccess
                exportNotice = written
                exportError = if (written) {
                    null
                } else {
                    resources.getString(R.string.settings_pending_export_file_error)
                }
            }
        }
    }
    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() } ?: error("No se pudo abrir el archivo")
                    }
                }
                result.onSuccess { text ->
                    importText = text
                    importError = null
                    importMessage = null
                }.onFailure {
                    importError = resources.getString(R.string.settings_pending_import_file_error)
                    importMessage = null
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showHelp) {
            Text(
                text = stringResource(R.string.settings_pending_jsonl_help),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ResponsiveButtonRow(
            firstLabel = stringResource(R.string.settings_pending_export),
            secondLabel = stringResource(R.string.settings_pending_import),
            onFirst = {
                exportNotice = false
                exportError = null
                scope.launch {
                    pendingJsonl = exportJsonl()
                    exportLauncher.launch("majoscrobbler-pending.jsonl")
                }
            },
            onSecond = { showImport = !showImport },
        )
        if (exportNotice) {
            TransferResultText(stringResource(R.string.settings_pending_export_saved))
        }
        exportError?.let { TransferResultText(it, isError = true) }
        AnimatedVisibility(
            visible = showImport,
            enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = importText,
                    onValueChange = {
                        importText = it
                        importError = null
                        importMessage = null
                    },
                    label = { Text(stringResource(R.string.settings_pending_import_text)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                )
                CompactButtonRow(
                    firstLabel = stringResource(R.string.settings_import_from_file),
                    secondLabel = stringResource(R.string.settings_pending_import_confirm),
                    onFirst = { importFileLauncher.launch(arrayOf("*/*")) },
                    onSecond = {
                        scope.launch {
                            when (val outcome = importJsonl(importText)) {
                                is PendingHistoryImportOutcome.Success -> {
                                    importMessage = resources.getString(
                                        R.string.settings_pending_import_success,
                                        outcome.imported,
                                        outcome.skippedDuplicates,
                                    )
                                    importError = null
                                    importText = ""
                                }

                                is PendingHistoryImportOutcome.Error -> {
                                    importError = outcome.message
                                    importMessage = null
                                }
                            }
                        }
                    },
                )
                importMessage?.let { TransferResultText(it) }
                importError?.let { TransferResultText(it, isError = true) }
            }
        }
    }
}

@Composable
private fun TransferResultText(text: String, isError: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
}
