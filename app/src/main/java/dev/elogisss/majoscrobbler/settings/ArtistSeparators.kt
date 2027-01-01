package dev.elogisss.majoscrobbler.settings

/** Separadores activos al dividir acreditaciones con varios artistas. */
data class ArtistSeparators(
    val comma: Boolean = true,
    val ampersand: Boolean = true,
    val feat: Boolean = true,
    val cross: Boolean = true,
)

fun ArtistSeparators.isEnabled(separator: ArtistSeparator): Boolean = when (separator) {
    ArtistSeparator.COMMA -> comma
    ArtistSeparator.AMPERSAND -> ampersand
    ArtistSeparator.FEAT -> feat
    ArtistSeparator.CROSS -> cross
}

fun ArtistSeparators.with(separator: ArtistSeparator, enabled: Boolean): ArtistSeparators =
    when (separator) {
        ArtistSeparator.COMMA -> copy(comma = enabled)
        ArtistSeparator.AMPERSAND -> copy(ampersand = enabled)
        ArtistSeparator.FEAT -> copy(feat = enabled)
        ArtistSeparator.CROSS -> copy(cross = enabled)
    }

private val FeatSeparatorRegex = Regex(
    pattern = "(?i)\\s+(?:feat\\.?|ft\\.?|featuring)\\s+",
)

/**
 * Divide una acreditación de artistas según los separadores activos, limpiando espacios,
 * descartando vacíos y evitando duplicados sin distinguir mayúsculas.
 */
fun splitArtists(value: String?, separators: ArtistSeparators): List<String> =
    splitArtists(listOfNotNull(value), separators)

fun splitArtists(values: List<String>, separators: ArtistSeparators): List<String> {
    val delimiters = buildList {
        if (separators.comma) add(",")
        if (separators.ampersand) add("&")
        if (separators.cross) add("×")
    }
    val parts = values.flatMap { raw ->
        val afterFeat = if (separators.feat) raw.split(FeatSeparatorRegex) else listOf(raw)
        if (delimiters.isEmpty()) {
            afterFeat
        } else {
            afterFeat.flatMap { part -> part.split(*delimiters.toTypedArray()) }
        }
    }
    return parts
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
}
