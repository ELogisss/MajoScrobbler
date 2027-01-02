package dev.elogisss.majoscrobbler.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.apps.AppSelector
import dev.elogisss.majoscrobbler.ui.apps.rememberInstalledApps
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize

/** A partir de este ancho el resumen y la lista van en dos columnas. */
private val TwoColumnMinWidth = 600.dp

/** Submenú «Filtro de apps»: resumen del efecto, pestañas, lista y guardado. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AppsSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    val appsHandle = rememberInstalledApps()
    val tabs = AppsFilterTab.entries
    var selectedTabName by rememberSaveable { mutableStateOf(AppsFilterTab.ALLOWED.name) }
    val selectedTab = tabs.firstOrNull { it.name == selectedTabName } ?: AppsFilterTab.ALLOWED

    val overview: @Composable () -> Unit = {
        FilterSummaryCard(allowed = state.allowedApps, blocked = state.blockedApps)
        OptionToggleGroup(
            labels = tabs.map { tab ->
                val count = when (tab) {
                    AppsFilterTab.ALLOWED -> state.allowedApps.size
                    AppsFilterTab.BLOCKED -> state.blockedApps.size
                }
                stringResource(R.string.settings_apps_tab_count, stringResource(tab.labelRes), count)
            },
            selectedIndex = selectedTab.ordinal,
            onSelect = { selectedTabName = tabs[it].name },
        )
    }
    val list: @Composable () -> Unit = {
        SectionLabel(stringResource(R.string.settings_apps_section))
        when (selectedTab) {
            AppsFilterTab.ALLOWED -> AppSelector(
                selected = state.allowedApps,
                onSelectionChange = viewModel::onAllowedAppsChange,
                appsState = appsHandle.state,
                onReload = appsHandle.reload,
                multiple = true,
                limitToPlayerPreview = true,
            )

            AppsFilterTab.BLOCKED -> AppSelector(
                selected = state.blockedApps,
                onSelectionChange = viewModel::onBlockedAppsChange,
                appsState = appsHandle.state,
                onReload = appsHandle.reload,
                multiple = true,
                limitToPlayerPreview = true,
            )
        }
    }
    val save: @Composable () -> Unit = {
        Button(
            onClick = viewModel::saveApps,
            modifier = Modifier.fillMaxWidth(),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
        ) {
            Icon(Icons.Filled.Check, contentDescription = null)
            Text(
                text = stringResource(R.string.rules_apps_save),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (state.appsSavedNotice) {
            SettingsInfoCard(text = stringResource(R.string.settings_saved))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth >= TwoColumnMinWidth) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    modifier = Modifier.weight(2f),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    overview()
                    save()
                }
                Column(
                    modifier = Modifier.weight(3f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    list()
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                overview()
                list()
                save()
            }
        }
    }
}

/** Explica en una frase qué apps contarán con la selección actual. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FilterSummaryCard(allowed: Set<String>, blocked: Set<String>) {
    // Igual que AppFilterConfig: lo bloqueado gana y sin permitidas pasa todo lo demás.
    val title = when {
        allowed.isNotEmpty() -> {
            val count = (allowed - blocked).size
            pluralStringResource(R.plurals.settings_apps_only, count, count)
        }

        blocked.isNotEmpty() ->
            pluralStringResource(R.plurals.settings_apps_except, blocked.size, blocked.size)

        else -> stringResource(R.string.settings_apps_all)
    }
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val icon = if (allowed.isEmpty() && blocked.isNotEmpty()) {
        Icons.Filled.Block
    } else {
        Icons.Filled.FilterList
    }
    Surface(
        modifier = Modifier.fillMaxWidth().expressiveContentSize(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        MaterialShapes.Cookie9Sided.toShape(),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = title,
                    transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
                    label = "appsFilterSummary",
                ) { text ->
                    Text(text = text, style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    text = stringResource(R.string.settings_apps_save_hint),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
