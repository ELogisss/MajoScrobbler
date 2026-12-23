package dev.elogisss.majoscrobbler.ui.apps

/** App instalada visible para el selector (datos puros, sin iconos). */
data class AppInfo(
    val packageName: String,
    val label: String,
    val isPlayer: Boolean = false,
)

/**
 * Detecta un reproductor de música o medios por la respuesta del sistema a los intents de
 * audio/vídeo/música o MediaBrowserService. No usa una lista fija de apps.
 */
fun isMusicPlayer(
    packageName: String,
    label: String = "",
    handlesAudioIntent: Boolean = false,
): Boolean = handlesAudioIntent

/** Filtra por nombre o paquete y ordena reproductores primero, luego alfabético. */
fun filterAndSortApps(apps: List<AppInfo>, query: String): List<AppInfo> {
    val needle = query.trim().lowercase()
    return apps
        .filter { app ->
            needle.isEmpty() ||
                app.label.lowercase().contains(needle) ||
                app.packageName.lowercase().contains(needle)
        }
        .sortedWith(
            compareByDescending<AppInfo> { it.isPlayer }
                .thenBy { it.label.lowercase() }
                .thenBy { it.packageName },
        )
}

/** Resultado visible del selector de apps en modo reglas (5 reproductoras + «Mostrar más»). */
data class VisibleApps(
    val apps: List<AppInfo>,
    val showMoreToggle: Boolean,
    val expanded: Boolean,
)

private fun collapsedPlayerApps(
    sorted: List<AppInfo>,
    selected: Set<String>,
    limit: Int,
): List<AppInfo> {
    val topPlayers = sorted.filter { it.isPlayer }.take(limit)
    val selectedApps = sorted.filter { it.packageName in selected }
    return (topPlayers + selectedApps)
        .distinctBy { it.packageName }
        .sortedWith(
            compareByDescending<AppInfo> { it.isPlayer }
                .thenBy { it.label.lowercase() }
                .thenBy { it.packageName },
        )
}

/**
 * Lista visible en el selector de reglas:
 * - con búsqueda, busca en todas las apps;
 * - cerrado, muestra hasta [limit] reproductoras detectadas por el sistema más las ya
 *   seleccionadas;
 * - abierto, muestra todas y ofrece volver a plegar si había ocultas.
 */
fun visibleApps(
    apps: List<AppInfo>,
    query: String,
    selected: Set<String>,
    expanded: Boolean,
    limit: Int = 5,
): VisibleApps {
    val sortedAll = filterAndSortApps(apps, "")
    val filtered = filterAndSortApps(apps, query)
    if (query.isNotBlank()) {
        return VisibleApps(apps = filtered, showMoreToggle = false, expanded = false)
    }
    val collapsed = collapsedPlayerApps(sortedAll, selected, limit)
    val canToggle = sortedAll.size > collapsed.size
    return if (expanded) {
        VisibleApps(apps = sortedAll, showMoreToggle = canToggle, expanded = true)
    } else {
        VisibleApps(apps = collapsed, showMoreToggle = canToggle, expanded = false)
    }
}

/** Alterna una app; en modo único sustituye la selección (y permite dejarla vacía). */
fun toggleAppSelection(
    selected: Set<String>,
    packageName: String,
    multiple: Boolean,
): Set<String> = when {
    packageName in selected -> selected - packageName
    multiple -> selected + packageName
    else -> setOf(packageName)
}

fun appDisplayName(packageName: String, apps: List<AppInfo>): String =
    apps.firstOrNull { it.packageName == packageName }?.label ?: packageName
