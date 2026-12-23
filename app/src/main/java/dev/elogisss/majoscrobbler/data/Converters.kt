package dev.elogisss.majoscrobbler.data

import androidx.room.TypeConverter
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Conversores de tipos de Room para [PendingScrobble]. */
class Converters {
    @TypeConverter
    fun artistsToString(artists: List<String>): String =
        Json.encodeToString(ListSerializer(String.serializer()), artists)

    @TypeConverter
    fun stringToArtists(value: String): List<String> =
        Json.decodeFromString(ListSerializer(String.serializer()), value)

    @TypeConverter
    fun statusToString(status: ScrobbleStatus): String = status.name

    @TypeConverter
    fun stringToStatus(value: String): ScrobbleStatus = ScrobbleStatus.valueOf(value)
}
