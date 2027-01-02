package dev.elogisss.majoscrobbler.ui.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Expressive plan (Selector de apps):
 * - Formas: icono de cada app en una insignia con forma de MaterialShapes (`badgeShapeFor`);
 *   lista en ListGroup/ListRow tonal; botones con ButtonDefaults.shapes().
 * - Movimiento: escala de la insignia seleccionada con defaultSpatialSpec de motionScheme.
 * - Componentes: TextField relleno con búsqueda, ListGroup/ListRow, Switch, TextButton
 *   para quitar selección, LoadingIndicator y tarjetas tonales para vacío/permiso/error.
 * - Énfasis: nombre de app titleMedium, contador de seleccionadas en primary y estados claros.
 * - Ajustes: solo tokens del tema; <queries> en el manifest (nunca QUERY_ALL_PACKAGES).
 */
data class InstalledApp(
    val info: AppInfo,
    val icon: ImageBitmap?,
)

sealed interface InstalledAppsState {
    data object Loading : InstalledAppsState
    data class Loaded(val apps: List<InstalledApp>) : InstalledAppsState
    data object Empty : InstalledAppsState
    data object NoPermission : InstalledAppsState
    data class Error(val message: String) : InstalledAppsState
}

data class InstalledAppsHandle(
    val state: InstalledAppsState,
    val reload: () -> Unit,
)

@Composable
fun rememberInstalledApps(): InstalledAppsHandle {
    val context = LocalContext.current
    var reloadToken by remember { mutableIntStateOf(0) }
    val state by produceState<InstalledAppsState>(InstalledAppsState.Loading, reloadToken) {
        value = InstalledAppsState.Loading
        value = try {
            withContext(Dispatchers.IO) { loadInstalledApps(context) }
        } catch (e: SecurityException) {
            InstalledAppsState.NoPermission
        } catch (e: Exception) {
            InstalledAppsState.Error(e.message.orEmpty())
        }
    }
    return InstalledAppsHandle(state = state, reload = { reloadToken++ })
}

private fun loadInstalledApps(context: Context): InstalledAppsState {
    val pm = context.packageManager
    // 0 (sin MATCH_DEFAULT_ONLY): los filtros MAIN/LAUNCHER y servicios multimedia no suelen
    // declarar CATEGORY_DEFAULT; con MATCH_DEFAULT_ONLY se ocultaban apps como YouTube Music.
    val launcher = pm.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
        0,
    )
    val audio = runCatching {
        pm.queryIntentActivities(
            Intent(Intent.ACTION_VIEW).setType("audio/*"),
            0,
        )
    }.getOrDefault(emptyList())
    val video = runCatching {
        pm.queryIntentActivities(
            Intent(Intent.ACTION_VIEW).setType("video/*"),
            0,
        )
    }.getOrDefault(emptyList())
    val musicCategory = runCatching {
        pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC),
            0,
        )
    }.getOrDefault(emptyList())
    val videoCategory = runCatching {
        pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.APP_VIDEO"),
            0,
        )
    }.getOrDefault(emptyList())
    val mediaBrowserServices = runCatching {
        pm.queryIntentServices(
            Intent("android.media.browse.MediaBrowserService"),
            0,
        )
    }.getOrDefault(emptyList())

    val mediaPackages = (
        audio + video + musicCategory + videoCategory + mediaBrowserServices
        ).mapNotNull { it.packageName() }.toSet()
    val resolved = linkedMapOf<String, ResolveInfo>()
    (launcher + audio + video + musicCategory + videoCategory + mediaBrowserServices).forEach { info ->
        val pkg = info.packageName() ?: return@forEach
        if (pkg != context.packageName) resolved.putIfAbsent(pkg, info)
    }

    val density = context.resources.displayMetrics.density
    val iconSize = (40 * density).toInt().coerceAtLeast(40)
    val apps = resolved.values.mapNotNull { info ->
        val pkg = info.packageName() ?: return@mapNotNull null
        val appInfo = runCatching {
            info.activityInfo?.applicationInfo ?: pm.getApplicationInfo(pkg, 0)
        }.getOrNull() ?: return@mapNotNull null
        val label = runCatching { appInfo.loadLabel(pm).toString() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: pkg
        val icon = runCatching {
            appInfo.loadIcon(pm).toImageBitmap(iconSize)
        }.getOrNull()
        InstalledApp(
            info = AppInfo(
                packageName = pkg,
                label = label,
                isPlayer = isMusicPlayer(
                    packageName = pkg,
                    label = label,
                    handlesAudioIntent = pkg in mediaPackages,
                ),
            ),
            icon = icon,
        )
    }
    return if (apps.isEmpty()) {
        InstalledAppsState.Empty
    } else {
        InstalledAppsState.Loaded(apps.sortedWith(compareBy { it.info.label.lowercase() }))
    }
}

private fun ResolveInfo.packageName(): String? =
    activityInfo?.applicationInfo?.packageName
        ?: activityInfo?.packageName
        ?: serviceInfo?.applicationInfo?.packageName
        ?: serviceInfo?.packageName

private fun Drawable.toImageBitmap(size: Int): ImageBitmap? {
    val width = if (intrinsicWidth > 0) intrinsicWidth else size
    val height = if (intrinsicHeight > 0) intrinsicHeight else size
    val scale = size.toFloat() / maxOf(width, height).coerceAtLeast(1)
    val targetWidth = (width * scale).toInt().coerceAtLeast(1)
    val targetHeight = (height * scale).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, targetWidth, targetHeight)
    draw(canvas)
    return bitmap.asImageBitmap()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppSelector(
    selected: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    appsState: InstalledAppsState,
    modifier: Modifier = Modifier,
    multiple: Boolean = true,
    onReload: (() -> Unit)? = null,
    limitToPlayerPreview: Boolean = false,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val loaded = (appsState as? InstalledAppsState.Loaded)?.apps.orEmpty()
    val infos = remember(loaded) { loaded.map { it.info } }
    val visibleResult = remember(infos, query, selected, expanded, limitToPlayerPreview) {
        if (limitToPlayerPreview) {
            visibleApps(infos, query, selected, expanded)
        } else {
            VisibleApps(
                apps = filterAndSortApps(infos, query),
                showMoreToggle = false,
                expanded = false,
            )
        }
    }
    val visible = visibleResult.apps
    val iconByPackage = remember(loaded) { loaded.associate { it.info.packageName to it.icon } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (selected.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (selected.size == 1) {
                        stringResource(R.string.apps_selected_one)
                    } else {
                        stringResource(R.string.apps_selected_count, selected.size)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { onSelectionChange(emptySet()) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.apps_clear_selection))
                }
            }
        } else {
            Text(
                text = stringResource(R.string.apps_none_selected),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.apps_search)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {}),
            modifier = Modifier.fillMaxWidth(),
        )

        when (appsState) {
            InstalledAppsState.Loading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LoadingIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.apps_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            InstalledAppsState.Empty -> StateCard(
                message = stringResource(R.string.apps_empty),
                onReload = onReload,
            )

            InstalledAppsState.NoPermission -> StateCard(
                message = stringResource(R.string.apps_no_permission),
                onReload = onReload,
            )

            is InstalledAppsState.Error -> StateCard(
                message = stringResource(
                    R.string.apps_error,
                    appsState.message.ifBlank { stringResource(R.string.apps_error_unknown) },
                ),
                onReload = onReload,
            )

            is InstalledAppsState.Loaded -> {
                val canExpandEmpty = limitToPlayerPreview && visibleResult.showMoreToggle
                if (visible.isEmpty() && !canExpandEmpty) {
                    TonalCard {
                        Text(
                            text = stringResource(R.string.apps_no_results, query.trim()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    if (visible.isNotEmpty()) {
                        ListGroup(
                            entries = visible.mapIndexed { index, app ->
                                val isSelected = app.packageName in selected
                                ListGroupEntry(
                                    icon = null,
                                    title = app.label,
                                    summary = app.packageName,
                                    summaryMaxLines = 1,
                                    onClick = {
                                        onSelectionChange(
                                            toggleAppSelection(selected, app.packageName, multiple),
                                        )
                                    },
                                    leading = {
                                        AppIconBadge(
                                            icon = iconByPackage[app.packageName],
                                            shapeIndex = index,
                                            selected = isSelected,
                                        )
                                    },
                                    trailing = {
                                        Switch(
                                            checked = isSelected,
                                            onCheckedChange = null,
                                        )
                                    },
                                    badgeShape = badgeShapeFor(index),
                                    tone = badgeToneFor(index),
                                )
                            },
                        )
                    }
                    if (canExpandEmpty) {
                        val showLess = visibleResult.expanded
                        TextButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = if (showLess) {
                                    Icons.Filled.KeyboardArrowUp
                                } else {
                                    Icons.Filled.KeyboardArrowDown
                                },
                                contentDescription = null,
                            )
                            Text(
                                text = stringResource(
                                    if (showLess) R.string.apps_show_less else R.string.apps_show_more,
                                ),
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIconBadge(
    icon: ImageBitmap?,
    shapeIndex: Int,
    selected: Boolean,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "appIconScale",
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .scale(scale)
            .background(
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                shape = badgeShapeFor(shapeIndex),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Image(
                painter = remember(icon) { BitmapPainter(icon) },
                contentDescription = null,
                modifier = Modifier.size(30.dp),
            )
        } else {
            ShapedIconBadge(
                icon = Icons.Filled.Search,
                shape = badgeShapeFor(shapeIndex),
                tone = badgeToneFor(shapeIndex),
            )
        }
    }
}

@Composable
private fun StateCard(
    message: String,
    onReload: (() -> Unit)?,
) {
    TonalCard {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onReload != null) {
            FilledTonalButton(
                onClick = onReload,
                modifier = Modifier.heightIn(min = 48.dp),
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(
                    ButtonDefaults.MinHeight,
                ),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Text(
                    text = stringResource(R.string.apps_reload),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}
