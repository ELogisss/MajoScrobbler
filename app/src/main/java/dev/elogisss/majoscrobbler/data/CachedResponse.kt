package dev.elogisss.majoscrobbler.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Respuesta JSON de la API de Maloja guardada en disco para el viewer. */
@Entity(
    tableName = "cached_responses",
    indices = [Index(value = ["fetchedAt"])],
)
data class CachedResponse(
    @PrimaryKey val cacheKey: String,
    val kind: String,
    val payloadJson: String,
    val fetchedAt: Long,
    val sizeBytes: Long,
)
