package dev.elogisss.majoscrobbler.ui.settings

import dev.elogisss.majoscrobbler.metadata.MetadataProvider
import dev.elogisss.majoscrobbler.settings.METADATA_SOURCE_MALOJA

/** Papel de una fuente de portadas según los interruptores actuales. */
internal enum class MetadataSourceRole { FIRST, FALLBACK, PAUSED, DISABLED }

internal data class MetadataSourceRowState(
    val storage: String,
    val enabled: Boolean,
    val role: MetadataSourceRole,
    /** Posición de consulta, o null si ahora mismo no se usa. */
    val position: Int?,
)

internal data class MetadataSourcesLayout(
    val rows: List<MetadataSourceRowState>,
    /** Fuentes que aún necesitan credenciales. */
    val missing: List<MetadataProvider>,
)

/**
 * [externalEnabled] es el maestro de los servicios de terceros; Maloja no depende de él.
 */
internal fun metadataSourcesLayout(
    order: List<String>,
    disabled: Set<String>,
    externalEnabled: Boolean,
    hasLastfmKey: Boolean,
    hasSpotifyCredentials: Boolean,
): MetadataSourcesLayout {
    val missing = buildList {
        if (!hasSpotifyCredentials) add(MetadataProvider.SPOTIFY)
        if (!hasLastfmKey) add(MetadataProvider.LASTFM)
    }
    val missingNames = missing.map { it.storageName }
    var used = 0
    val rows = order.filterNot { it in missingNames }.map { storage ->
        val enabled = storage !in disabled
        val inUse = enabled && (externalEnabled || storage == METADATA_SOURCE_MALOJA)
        val position = if (inUse) ++used else null
        val role = when {
            !enabled -> MetadataSourceRole.DISABLED
            position == null -> MetadataSourceRole.PAUSED
            position == 1 -> MetadataSourceRole.FIRST
            else -> MetadataSourceRole.FALLBACK
        }
        MetadataSourceRowState(storage, enabled, role, position)
    }
    return MetadataSourcesLayout(rows, missing)
}

/**
 * Traduce un movimiento entre filas visibles al desplazamiento dentro del orden completo,
 * que también contiene las fuentes sin credenciales.
 */
internal fun metadataMoveOffset(
    fullOrder: List<String>,
    rows: List<MetadataSourceRowState>,
    storage: String,
    offset: Int,
): Int {
    val from = rows.indexOfFirst { it.storage == storage }
    val target = rows.getOrNull(from + offset)
    if (from < 0 || target == null) return 0
    return fullOrder.indexOf(target.storage) - fullOrder.indexOf(storage)
}
