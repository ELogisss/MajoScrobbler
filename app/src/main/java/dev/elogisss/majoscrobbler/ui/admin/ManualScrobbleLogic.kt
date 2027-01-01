package dev.elogisss.majoscrobbler.ui.admin

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

/** Borrador normalizado de un scrobble manual listo para enviar a Maloja. */
data class ManualScrobbleDraft(
    val artists: List<String>,
    val title: String,
    val album: String?,
    val albumArtists: List<String>?,
    val time: Long?,
)

/** Añade un artisto o artista de álbum tras recortar espacios; ignora entradas vacías. */
fun addChip(list: List<String>, input: String): List<String> {
    val values = input
        .split('\n', '\t')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    return if (values.isEmpty()) list else list + values
}

/** Quita el chip en [index]; si no existe, devuelve la lista intacta. */
fun removeChipAt(list: List<String>, index: Int): List<String> {
    if (index !in list.indices) return list
    return list.filterIndexed { current, _ -> current != index }
}

/** Quita el último chip de la lista. */
fun removeLastChip(list: List<String>): List<String> = list.dropLast(1)

private val manualTimeFormatter: DateTimeFormatter = DateTimeFormatter
    .ofPattern("uuuu-MM-dd HH:mm")
    .withResolverStyle(ResolverStyle.STRICT)

/** Formatea una fecha/hora local con el formato interno del scrobble manual. */
fun formatManualDateTime(dateTimeLocal: LocalDateTime): String =
    manualTimeFormatter.format(dateTimeLocal)

/** Interpreta el formato interno del scrobble manual; `null` si no es válido. */
fun parseManualDateTime(dateTimeLocal: String): LocalDateTime? = try {
    LocalDateTime.parse(dateTimeLocal.trim(), manualTimeFormatter)
} catch (_: DateTimeParseException) {
    null
}

/** Convierte `yyyy-MM-dd HH:mm` en la zona indicada a segundos UNIX; `null` si no es válido. */
fun parseManualTime(
    dateTimeLocal: String,
    zone: ZoneId = ZoneId.systemDefault(),
): Long? = parseManualDateTime(dateTimeLocal)?.atZone(zone)?.toEpochSecond()

/**
 * Construye el borrador final a partir del formulario, incorporando los chips pendientes.
 * Devuelve `null` si faltan artistas o título, o si la hora personalizada no es válida.
 */
fun buildManualDraft(
    artists: List<String>,
    newArtistInput: String,
    title: String,
    album: String,
    albumArtists: List<String>,
    newAlbumArtistInput: String,
    useCustomTime: Boolean,
    dateTimeLocal: String,
    useTrackArtistsAsAlbumArtists: Boolean,
    zone: ZoneId,
): ManualScrobbleDraft? {
    val resolvedArtists = addChip(artists, newArtistInput)
    val resolvedTitle = title.trim()
    if (resolvedArtists.isEmpty() || resolvedTitle.isEmpty()) return null
    val resolvedAlbum = album.trim().takeIf { it.isNotEmpty() }
    val resolvedAlbumArtistsInput = addChip(albumArtists, newAlbumArtistInput)
    val resolvedAlbumArtists = when {
        resolvedAlbum == null -> null
        resolvedAlbumArtistsInput.isNotEmpty() -> resolvedAlbumArtistsInput
        useTrackArtistsAsAlbumArtists -> null
        else -> emptyList()
    }
    val resolvedTime = if (useCustomTime) {
        parseManualTime(dateTimeLocal, zone) ?: return null
    } else {
        null
    }
    return ManualScrobbleDraft(
        artists = resolvedArtists,
        title = resolvedTitle,
        album = resolvedAlbum,
        albumArtists = resolvedAlbumArtists,
        time = resolvedTime,
    )
}

/** Resultado del envío de un scrobble manual. */
sealed interface ManualScrobbleSubmitResult {
    data class Success(val desc: String) : ManualScrobbleSubmitResult
    data object AlreadyExists : ManualScrobbleSubmitResult
    data object AuthFailed : ManualScrobbleSubmitResult
    data object Conflict : ManualScrobbleSubmitResult
    data object NetworkError : ManualScrobbleSubmitResult
    data class ServerError(val code: Int) : ManualScrobbleSubmitResult
    data object NotConfigured : ManualScrobbleSubmitResult
}
