package dev.elogisss.majoscrobbler.backup

import dev.elogisss.majoscrobbler.data.PendingScrobble
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

@Serializable
data class PendingHistoryEntry(
    val version: Int = CURRENT_VERSION,
    val artists: List<String>,
    val title: String,
    val album: String? = null,
    @SerialName("album_artists")
    val albumArtists: List<String> = emptyList(),
    @SerialName("duration_seconds")
    val durationSeconds: Long? = null,
    @SerialName("length_seconds")
    val lengthSeconds: Long? = null,
    val time: Long,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

sealed interface PendingHistoryParseResult {
    data class Success(val entries: List<PendingHistoryEntry>) : PendingHistoryParseResult
    data class Failure(val line: Int, val message: String) : PendingHistoryParseResult
}

/** Códec JSON Lines de la cola pendiente (un objeto JSON por línea, esquema versionado). */
object PendingHistoryJsonl {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun export(items: List<PendingScrobble>): String =
        items.joinToString("\n") { item ->
            json.encodeToString(
                PendingHistoryEntry.serializer(),
                PendingHistoryEntry(
                    artists = item.artists,
                    title = item.title,
                    album = item.album,
                    albumArtists = item.albumArtists,
                    durationSeconds = item.durationSeconds,
                    lengthSeconds = item.lengthSeconds,
                    time = item.time,
                ),
            )
        }

    fun parse(text: String): PendingHistoryParseResult {
        val entries = mutableListOf<PendingHistoryEntry>()
        text.lines().forEachIndexed { index, rawLine ->
            val lineNumber = index + 1
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEachIndexed
            val element = try {
                json.parseToJsonElement(line).jsonObject
            } catch (_: Exception) {
                return PendingHistoryParseResult.Failure(
                    line = lineNumber,
                    message = "JSON inválido en la línea $lineNumber",
                )
            }
            val versionElement = element["version"]
            val version = if (versionElement is JsonPrimitive && !versionElement.isString) {
                versionElement.intOrNull
            } else {
                null
            }
            if (version != PendingHistoryEntry.CURRENT_VERSION) {
                return PendingHistoryParseResult.Failure(
                    line = lineNumber,
                    message = if (version == null) {
                        "Falta la versión en la línea $lineNumber"
                    } else {
                        "Versión no soportada: $version"
                    },
                )
            }
            val entry = try {
                json.decodeFromJsonElement(PendingHistoryEntry.serializer(), element)
            } catch (_: Exception) {
                return PendingHistoryParseResult.Failure(
                    line = lineNumber,
                    message = "JSON inválido en la línea $lineNumber",
                )
            }
            when {
                entry.artists.isEmpty() || entry.artists.any { it.isBlank() } ->
                    return PendingHistoryParseResult.Failure(
                        line = lineNumber,
                        message = "La línea $lineNumber no tiene el campo obligatorio artists",
                    )

                entry.title.isBlank() ->
                    return PendingHistoryParseResult.Failure(
                        line = lineNumber,
                        message = "La línea $lineNumber no tiene el campo obligatorio title",
                    )

                entry.time <= 0L ->
                    return PendingHistoryParseResult.Failure(
                        line = lineNumber,
                        message = "La línea $lineNumber tiene un time inválido",
                    )

                entry.durationSeconds != null && entry.durationSeconds < 0L ->
                    return PendingHistoryParseResult.Failure(
                        line = lineNumber,
                        message = "La línea $lineNumber tiene duration_seconds inválido",
                    )

                entry.lengthSeconds != null && entry.lengthSeconds < 0L ->
                    return PendingHistoryParseResult.Failure(
                        line = lineNumber,
                        message = "La línea $lineNumber tiene length_seconds inválido",
                    )
            }
            entries += entry
        }
        return PendingHistoryParseResult.Success(entries)
    }
}
